package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DoctextParser
import com.example.data.model.DoctextCatalog
import com.example.data.model.DoctextSnippet
import com.example.designsystem.InkCompactTag
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkTheme

private enum class DoctextTriggerKind(val symbol: Char, val headerTitle: String) {
    TAG('#', "# ETIQUETAS"),
    PERSON('@', "@ PERSONAS"),
    SNIPPET('/', "/ SNIPPETS")
}

private data class ActiveDoctextTrigger(
    val kind: DoctextTriggerKind,
    val startIndex: Int,
    val query: String
)

private sealed interface DoctextSuggestion {
    val primaryText: String
    val secondaryText: String?

    data class Tag(val tag: String) : DoctextSuggestion {
        override val primaryText: String = tag
        override val secondaryText: String? = null
    }

    data class Person(val name: String) : DoctextSuggestion {
        override val primaryText: String = name
        override val secondaryText: String? = null
    }

    data class Snippet(val snippet: DoctextSnippet) : DoctextSuggestion {
        override val primaryText: String = snippet.title
        override val secondaryText: String = snippet.content
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
    }
}

/**
 * Pure Ink multiline note editor with live `.doctext` quick-insert autocomplete:
 *  - `#` opens etiquetas.md suggestions
 *  - `@` opens personas.md suggestions (Name column only)
 *  - `/` opens snippets.md suggestions (with {{date}} and {{cursor}} expansion)
 */
@Composable
fun DoctextNoteEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    catalog: DoctextCatalog,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String = "study_note_body_input"
) {
    val colors = InkTheme.colors
    val noteBoxShape = InkTheme.shapes.control(roundedRadius = 10.dp, pillRadius = 16.dp)
    val menuShape = InkTheme.shapes.container(roundedRadius = 10.dp, pillRadius = 14.dp)

    // Tracks trigger positions that were just completed or explicitly dismissed so typing after
    // inserting "@Nombre Completo " does not immediately reopen the dropdown.
    var suppressedTriggers by remember { mutableStateOf<Set<Int>>(emptySet()) }

    // Prune stale suppressed offsets if the user deleted text back past them
    LaunchedEffect(value.text.length) {
        if (suppressedTriggers.isNotEmpty()) {
            val pruned = suppressedTriggers.filter { idx ->
                idx < value.text.length && value.text[idx] in charArrayOf('#', '@', '/')
            }.toSet()
            if (pruned.size != suppressedTriggers.size) {
                suppressedTriggers = pruned
            }
        }
    }

    val activeTrigger = remember(value.text, value.selection, suppressedTriggers) {
        detectActiveTrigger(value, suppressedTriggers)
    }

    val normalizedTags = remember(catalog) {
        catalog.normalizedTags.ifEmpty { catalog.tags.map { it to DoctextParser.normalizeForSearch(it) } }
    }
    val normalizedPeople = remember(catalog) {
        catalog.normalizedPeople.ifEmpty { catalog.people.map { it to DoctextParser.normalizeForSearch(it) } }
    }
    val normalizedSnippets = remember(catalog) {
        catalog.normalizedSnippets.ifEmpty {
            catalog.snippets.map { snippet ->
                snippet to DoctextParser.normalizeForSearch("${snippet.title} ${snippet.content.take(120)}")
            }
        }
    }

    val suggestionsResult = remember(activeTrigger, normalizedTags, normalizedPeople, normalizedSnippets) {
        if (activeTrigger == null) {
            Pair(emptyList<DoctextSuggestion>(), 0)
        } else {
            val tokens = DoctextParser.normalizeForSearch(activeTrigger.query)
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }

            fun matches(haystack: String): Boolean =
                tokens.isEmpty() || tokens.all { haystack.contains(it) }

            when (activeTrigger.kind) {
                DoctextTriggerKind.TAG -> {
                    val all = normalizedTags.filter { matches(it.second) }.map { DoctextSuggestion.Tag(it.first) }
                    all.take(35) to all.size
                }
                DoctextTriggerKind.PERSON -> {
                    val all = normalizedPeople.filter { matches(it.second) }.map { DoctextSuggestion.Person(it.first) }
                    all.take(35) to all.size
                }
                DoctextTriggerKind.SNIPPET -> {
                    val all = normalizedSnippets.filter { matches(it.second) }.map { DoctextSuggestion.Snippet(it.first) }
                    all.take(35) to all.size
                }
            }
        }
    }

    val insertTriggerSymbol: (Char) -> Unit = { symbol ->
        val text = value.text
        val start = value.selection.start.coerceIn(0, text.length)
        val end = value.selection.end.coerceIn(start, text.length)
        val needsLeadingSpace = start > 0 && !text[start - 1].isWhitespace() && text[start - 1] !in charArrayOf('(', '[')
        val inserted = if (needsLeadingSpace) " $symbol" else "$symbol"
        val newText = text.substring(0, start) + inserted + text.substring(end)
        val newCursor = start + inserted.length
        val triggerPos = newCursor - 1
        suppressedTriggers = suppressedTriggers - triggerPos
        onValueChange(TextFieldValue(text = newText, selection = TextRange(newCursor)))
    }

    val applySuggestion: (ActiveDoctextTrigger, DoctextSuggestion) -> Unit = { trigger, suggestion ->
        val text = value.text
        val cursor = value.selection.start.coerceIn(trigger.startIndex, text.length)
        val before = text.substring(0, trigger.startIndex)
        val after = text.substring(cursor)

        when (suggestion) {
            is DoctextSuggestion.Tag -> {
                val insertion = "${suggestion.tag} "
                val newText = before + insertion + after
                val newCursor = before.length + insertion.length
                suppressedTriggers = suppressedTriggers + trigger.startIndex
                onValueChange(TextFieldValue(text = newText, selection = TextRange(newCursor)))
            }
            is DoctextSuggestion.Person -> {
                val insertion = "@${suggestion.name} "
                val newText = before + insertion + after
                val newCursor = before.length + insertion.length
                suppressedTriggers = suppressedTriggers + trigger.startIndex
                onValueChange(TextFieldValue(text = newText, selection = TextRange(newCursor)))
            }
            is DoctextSuggestion.Snippet -> {
                val (expanded, relCursor) = DoctextParser.expandSnippet(suggestion.snippet.content)
                val newText = before + expanded + after
                val newCursor = (before.length + relCursor).coerceIn(0, newText.length)
                // Suppress any trigger symbols that may exist inside the expanded snippet prior to cursor
                val innerTriggerOffsets = buildSet {
                    for (i in before.length until newCursor) {
                        if (newText[i] in charArrayOf('#', '@', '/')) add(i)
                    }
                }
                suppressedTriggers = suppressedTriggers + innerTriggerOffsets
                onValueChange(TextFieldValue(text = newText, selection = TextRange(newCursor)))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (catalog.hasAnyItems) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (catalog.tags.isNotEmpty()) {
                    InkCompactTag(
                        label = "# Etiqueta",
                        selected = activeTrigger?.kind == DoctextTriggerKind.TAG,
                        onClick = { insertTriggerSymbol('#') },
                        modifier = Modifier.testTag("doctext_trigger_tag")
                    )
                }
                if (catalog.people.isNotEmpty()) {
                    InkCompactTag(
                        label = "@ Persona",
                        selected = activeTrigger?.kind == DoctextTriggerKind.PERSON,
                        onClick = { insertTriggerSymbol('@') },
                        modifier = Modifier.testTag("doctext_trigger_person")
                    )
                }
                if (catalog.snippets.isNotEmpty()) {
                    InkCompactTag(
                        label = "/ Snippet",
                        selected = activeTrigger?.kind == DoctextTriggerKind.SNIPPET,
                        onClick = { insertTriggerSymbol('/') },
                        modifier = Modifier.testTag("doctext_trigger_snippet")
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 96.dp)
                .clip(noteBoxShape)
                .background(colors.ink.copy(alpha = 0.05f), noteBoxShape)
                .border(InkTheme.spacing.strokeDefault, colors.hairline, noteBoxShape)
                .padding(12.dp)
        ) {
            if (value.text.isEmpty()) {
                Text(
                    text = placeholder,
                    style = InkTheme.typography.body,
                    color = colors.inkMuted
                )
            }
            BasicTextField(
                value = value,
                onValueChange = { updated ->
                    // If user edited back onto a suppressed trigger index, allow it again
                    val cursorPos = updated.selection.start
                    val cleanedSuppressed = suppressedTriggers.filter { it < cursorPos }.toSet()
                    if (cleanedSuppressed.size != suppressedTriggers.size) {
                        suppressedTriggers = cleanedSuppressed
                    }
                    onValueChange(updated)
                },
                textStyle = InkTheme.typography.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.ink),
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag)
            )
        }

        if (activeTrigger != null) {
            if (!catalog.hasAnyItems) {
                Text(
                    text = "Configura tu carpeta .doctext en Ajustes para autocompletar con #, @ y /.",
                    style = InkTheme.typography.caption,
                    color = colors.inkMuted,
                    modifier = Modifier.testTag("doctext_unconfigured_hint")
                )
            } else {
                val (visibleSuggestions, totalMatches) = suggestionsResult
                val countLabel = if (totalMatches > visibleSuggestions.size) {
                    "${visibleSuggestions.size} de $totalMatches"
                } else {
                    "$totalMatches"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(menuShape)
                        .background(colors.paper, menuShape)
                        .border(InkTheme.spacing.strokeStrong, colors.borderStrong, menuShape)
                        .testTag("doctext_autocomplete_menu")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.ink.copy(alpha = 0.06f))
                            .padding(start = 12.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${activeTrigger.kind.headerTitle} · $countLabel",
                            style = InkTheme.typography.badge.copy(fontWeight = FontWeight.Bold),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        InkIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Cerrar sugerencias",
                            bordered = false,
                            onClick = {
                                suppressedTriggers = suppressedTriggers + activeTrigger.startIndex
                            },
                            modifier = Modifier.testTag("doctext_close_menu")
                        )
                    }
                    HorizontalDivider(color = colors.hairline)

                    if (visibleSuggestions.isEmpty()) {
                        Text(
                            text = "Sin coincidencias para \"${activeTrigger.query}\".",
                            style = InkTheme.typography.caption,
                            color = colors.inkMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 176.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            visibleSuggestions.forEachIndexed { index, suggestion ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { applySuggestion(activeTrigger, suggestion) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("doctext_suggestion_$index"),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = suggestion.primaryText,
                                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val preview = suggestion.secondaryText
                                    if (!preview.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = preview,
                                            style = InkTheme.typography.caption,
                                            color = colors.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (index < visibleSuggestions.lastIndex) {
                                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun detectActiveTrigger(
    value: TextFieldValue,
    suppressedTriggers: Set<Int>
): ActiveDoctextTrigger? {
    if (!value.selection.collapsed) return null
    val text = value.text
    val cursor = value.selection.start.coerceIn(0, text.length)
    if (cursor == 0) return null

    // Scan backwards on the current line only (up to 48 characters)
    val minIndex = (cursor - 48).coerceAtLeast(0)
    for (i in (cursor - 1) downTo minIndex) {
        val ch = text[i]
        if (ch == '\n' || ch == '\r') return null

        val kind = when (ch) {
            '#' -> DoctextTriggerKind.TAG
            '@' -> DoctextTriggerKind.PERSON
            '/' -> DoctextTriggerKind.SNIPPET
            else -> null
        } ?: continue

        // Must be at start of text/line or preceded by whitespace, '(' or '['
        val validBoundary = i == 0 || text[i - 1].isWhitespace() || text[i - 1] in charArrayOf('(', '[')
        if (!validBoundary) continue

        if (i in suppressedTriggers) return null

        val query = text.substring(i + 1, cursor)

        // If user typed a space immediately after the symbol (e.g. "# Heading" or " / "), don't trigger
        if (query.startsWith(" ") || query.startsWith("\t")) return null

        // Tags never contain spaces; once a space is typed, close the tag menu naturally
        if (kind == DoctextTriggerKind.TAG && query.any { it.isWhitespace() }) return null

        // People / Snippets allow multi-word filtering, but stop on double-space
        if (query.contains("  ")) return null

        return ActiveDoctextTrigger(
            kind = kind,
            startIndex = i,
            query = query
        )
    }
    return null
}
