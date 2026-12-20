package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.DoctextCatalog
import com.example.data.model.DoctextSnippet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reads and parses the three Markdown quick-insert files from a user-selected `.doctext` directory
 * via Android SAF (zero broad storage permissions):
 *  - `etiquetas.md` -> `#` tags (Markdown bullet list)
 *  - `personas.md`  -> `@` people (Markdown pipe table, first "Nombre Completo" column only)
 *  - `snippets.md`  -> `/` snippets (`## Title` sections with fenced code blocks, supporting {{date}} and {{cursor}})
 */
object DoctextParser {

    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val separatorCellRegex = Regex("^:?-{2,}:?$")
    private val datePlaceholderRegex = Regex("\\{\\{\\s*date\\s*}}", RegexOption.IGNORE_CASE)
    private val cursorPlaceholderRegex = Regex("\\{\\{\\s*cursor\\s*}}", RegexOption.IGNORE_CASE)

    suspend fun loadCatalog(
        context: Context,
        treeUri: Uri,
        fallbackFolderName: String = ""
    ): DoctextCatalog = withContext(Dispatchers.IO) {
        val rootDir = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return@withContext DoctextCatalog(folderName = fallbackFolderName, isLoaded = false)

        val resolvedDir = resolveDoctextDirectory(rootDir)
        val files = runCatching { resolvedDir.listFiles().toList() }.getOrDefault(emptyList())

        val tagsFile = findNamedFile(files, "etiquetas")
        val peopleFile = findNamedFile(files, "personas")
        val snippetsFile = findNamedFile(files, "snippets")

        val tags = tagsFile?.let { readTextFile(context, it.uri) }?.let(::parseEtiquetas).orEmpty()
        val people = peopleFile?.let { readTextFile(context, it.uri) }?.let(::parsePersonas).orEmpty()
        val snippets = snippetsFile?.let { readTextFile(context, it.uri) }?.let(::parseSnippets).orEmpty()

        val displayName = resolvedDir.name?.takeIf { it.isNotBlank() }
            ?: rootDir.name?.takeIf { it.isNotBlank() }
            ?: fallbackFolderName.ifBlank { ".doctext" }

        DoctextCatalog(
            tags = tags,
            people = people,
            snippets = snippets,
            normalizedTags = tags.map { it to normalizeForSearch(it) },
            normalizedPeople = people.map { it to normalizeForSearch(it) },
            normalizedSnippets = snippets.map { s -> s to normalizeForSearch("${s.title} ${s.content.take(120)}") },
            folderName = displayName,
            isLoaded = true
        )
    }

    private fun resolveDoctextDirectory(rootDir: DocumentFile): DocumentFile {
        val directChildren = runCatching { rootDir.listFiles().toList() }.getOrDefault(emptyList())
        val hasDirectFiles = findNamedFile(directChildren, "etiquetas") != null ||
            findNamedFile(directChildren, "personas") != null ||
            findNamedFile(directChildren, "snippets") != null
        if (hasDirectFiles) return rootDir

        // If the user selected the parent folder containing `.doctext`, descend automatically
        val nested = directChildren.firstOrNull { child ->
            child.isDirectory && child.name?.trim()?.lowercase(Locale.ROOT) in setOf(".doctext", "doctext")
        }
        return nested ?: rootDir
    }

    private fun findNamedFile(files: List<DocumentFile>, baseName: String): DocumentFile? {
        val target = baseName.lowercase(Locale.ROOT)
        // Prefer exact .md match first, then .txt, then any prefix match (e.g. etiquetas_xxx.md)
        return files.firstOrNull { f ->
            f.isFile && f.name?.lowercase(Locale.ROOT) == "$target.md"
        } ?: files.firstOrNull { f ->
            f.isFile && f.name?.lowercase(Locale.ROOT) == "$target.txt"
        } ?: files.firstOrNull { f ->
            val name = f.name?.lowercase(Locale.ROOT).orEmpty()
            f.isFile && name.startsWith(target) && (name.endsWith(".md") || name.endsWith(".txt"))
        }
    }

    private fun readTextFile(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                reader.readText()
            }
        }
    }.getOrNull()

    fun parseEtiquetas(raw: String): List<String> {
        val result = LinkedHashSet<String>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            // Skip Markdown headings like "# Etiquetas"
            if (trimmed.startsWith("# ") || trimmed.startsWith("##")) return@forEach

            val cleaned = when {
                trimmed.startsWith("- ") -> trimmed.removePrefix("- ").trim()
                trimmed.startsWith("* ") -> trimmed.removePrefix("* ").trim()
                trimmed.startsWith("+ ") -> trimmed.removePrefix("+ ").trim()
                trimmed.startsWith("#") -> trimmed
                else -> return@forEach
            }
            if (cleaned.isNotBlank()) {
                val normalizedTag = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                result.add(normalizedTag)
            }
        }
        return result.toList()
    }

    fun parsePersonas(raw: String): List<String> {
        val result = LinkedHashSet<String>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (!trimmed.startsWith("|")) return@forEach
            val parts = trimmed.split('|')
            if (parts.size < 2) return@forEach
            val firstCol = parts[1].trim()
            if (firstCol.isEmpty()) return@forEach
            if (separatorCellRegex.matches(firstCol)) return@forEach
            val lower = firstCol.lowercase(Locale.ROOT)
            if (lower == "nombre completo" || lower == "nombre") return@forEach
            result.add(firstCol)
        }
        // Fallback: if no Markdown table rows were present, allow bullet list entries
        if (result.isEmpty()) {
            raw.lineSequence().forEach { line ->
                val trimmed = line.trim()
                val item = when {
                    trimmed.startsWith("- ") -> trimmed.removePrefix("- ").trim()
                    trimmed.startsWith("* ") -> trimmed.removePrefix("* ").trim()
                    else -> ""
                }
                if (item.isNotBlank()) result.add(item)
            }
        }
        return result.toList()
    }

    fun parseSnippets(raw: String): List<DoctextSnippet> {
        val snippets = mutableListOf<DoctextSnippet>()
        val lines = raw.lines()
        var currentTitle: String? = null
        var inCodeFence = false
        var hasFoundFenceForCurrent = false
        val fenceBuffer = StringBuilder()
        val fallbackBuffer = StringBuilder()

        fun flushCurrent() {
            val title = currentTitle?.trim().orEmpty()
            if (title.isEmpty()) return
            val body = if (hasFoundFenceForCurrent) {
                fenceBuffer.toString().trimEnd('\r', '\n')
            } else {
                fallbackBuffer.toString().trim()
            }
            if (body.isNotBlank()) {
                snippets.add(DoctextSnippet(title = title, content = body))
            }
        }

        for (line in lines) {
            val trimmed = line.trim()
            if (inCodeFence) {
                if (trimmed.startsWith("```")) {
                    inCodeFence = false
                } else {
                    if (fenceBuffer.isNotEmpty()) fenceBuffer.append('\n')
                    fenceBuffer.append(line.trimEnd('\r'))
                }
                continue
            }

            if (trimmed.startsWith("## ")) {
                flushCurrent()
                currentTitle = trimmed.removePrefix("## ").trim()
                hasFoundFenceForCurrent = false
                fenceBuffer.clear()
                fallbackBuffer.clear()
            } else if (currentTitle != null) {
                if (trimmed.startsWith("```")) {
                    inCodeFence = true
                    hasFoundFenceForCurrent = true
                    if (fenceBuffer.isNotEmpty()) fenceBuffer.append('\n')
                } else if (!hasFoundFenceForCurrent && trimmed.isNotEmpty()) {
                    if (fallbackBuffer.isNotEmpty()) fallbackBuffer.append('\n')
                    fallbackBuffer.append(line.trimEnd('\r'))
                }
            }
        }
        flushCurrent()
        return snippets
    }

    /**
     * Expands dynamic snippet tokens (`{{date}}` -> yyyy-MM-dd, `{{cursor}}` -> target caret offset).
     * Returns Pair(expandedText, relativeCursorOffset).
     */
    fun expandSnippet(rawContent: String): Pair<String, Int> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val withDate = datePlaceholderRegex.replace(rawContent, today)
        val cursorMatch = cursorPlaceholderRegex.find(withDate)
        return if (cursorMatch != null) {
            val cursorPos = cursorMatch.range.first
            val cleaned = withDate.removeRange(cursorMatch.range)
            cleaned to cursorPos
        } else {
            withDate to withDate.length
        }
    }

    fun normalizeForSearch(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return diacriticsRegex.replace(normalized, "").lowercase(Locale.ROOT)
    }
}
