# Add project specific ProGuard rules here.

# Keep Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.lumi.tv.**$$serializer { *; }
-keepclassmembers class com.lumi.tv.** {
    *** Companion;
}
-keepclasseswithmembers class com.lumi.tv.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn org.codehaus.mojo.animal_sniffer.*
-dontwarn okhttp3.internal.platform.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# ExoPlayer / Media3
-keep class androidx.media3.** { *; }

# Coil
-keep class coil3.** { *; }
-dontwarn coil3.PlatformContext
