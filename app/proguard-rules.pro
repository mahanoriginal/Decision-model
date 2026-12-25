-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mahanoriginal.verdict.domain.**$$serializer { *; }
-keepclassmembers class com.mahanoriginal.verdict.domain.** {
    *** Companion;
}
-keepclasseswithmembers class com.mahanoriginal.verdict.domain.** {
    kotlinx.serialization.KSerializer serializer(...);
}
