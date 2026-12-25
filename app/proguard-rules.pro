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
-keep,includedescriptorclasses class com.vera.open.voice.**$$serializer { *; }
-keepclassmembers class com.vera.open.voice.** {
    *** Companion;
}
-keepclasseswithmembers class com.vera.open.voice.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.vera.open.data.memory.**$$serializer { *; }
-keepclassmembers class com.vera.open.data.memory.** {
    *** Companion;
}
-keepclasseswithmembers class com.vera.open.data.memory.** {
    kotlinx.serialization.KSerializer serializer(...);
}
