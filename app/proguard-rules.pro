# Keep Kotlinx Serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Live2D Cubism SDK JNI bindings if present
-keep class com.live2d.sdk.cubism.** { *; }

# Keep Room entities & DAOs
-keep class com.max.assistant.data.local.** { *; }
