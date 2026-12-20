# DOCListen R8 / ProGuard keep rules

# Keep line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Keep Kotlin Metadata (required by Moshi KotlinJsonAdapterFactory and Kotlin reflection)
-keep class kotlin.Metadata { *; }

# Keep Moshi / Retrofit API models & remote DTOs
-keep class com.example.data.remote.** { *; }
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.** { *; }

# Keep WorkManager workers instantiated by reflection
-keep class com.example.data.worker.** { *; }
-keep public class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Media3 / Playback Service
-keep class com.example.player.** { *; }

# Retrofit & OkHttp safe rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
