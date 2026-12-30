# Keep kotlinx.serialization & Supabase DTOs
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.local.replens.**$$serializer { *; }
-keepclassmembers class com.local.replens.** {
    *** Companion;
}
-keepclasseswithmembers class com.local.replens.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp & Ktor
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn io.ktor.**
