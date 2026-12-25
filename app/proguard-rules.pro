# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.linkdrop.app.**$$serializer { *; }
-keepclassmembers class com.linkdrop.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.linkdrop.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep youtubedl-android
-keep class com.yausername.** { *; }
