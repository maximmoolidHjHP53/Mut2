# Mut2 release rules for R8 (full mode).
# Add a rule only when R8 strips something that is loaded by name at runtime.

# Kotlin serialization: keep the generated serializers for @Serializable models
# (Supabase rows such as ProfileDto and FeedPostDto).
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mut2.**$$serializer { *; }
-keepclassmembers class com.mut2.** { *** Companion; }
-keepclasseswithmembers class com.mut2.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# JNI: native method names must match the C++ symbols.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Ktor, atomicfu and slf4j are optional at runtime on Android.
-dontwarn io.ktor.**
-dontwarn kotlinx.atomicfu.**
-dontwarn org.slf4j.**

-keep class com.mut2.core.sys.** { *; }


# Keep @Serializable classes intact (R8 renamed them, which broke JSON decoding)
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers @kotlinx.serialization.Serializable class * { *; }
-keep class **$$serializer { *; }
