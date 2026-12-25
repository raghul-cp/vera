# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.vera.open.data.model.**$$serializer { *; }
-keepclassmembers class com.vera.open.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.vera.open.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
