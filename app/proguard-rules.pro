# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class io.github.ranjandas.halftone.**$$serializer { *; }
-keepclassmembers class io.github.ranjandas.halftone.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.ranjandas.halftone.** {
    kotlinx.serialization.KSerializer serializer(...);
}
