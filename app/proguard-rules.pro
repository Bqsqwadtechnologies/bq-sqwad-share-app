# Keep metadata required by annotations, Kotlin signatures and library adapters.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations

# Preserve JNI entry points without disabling obfuscation for the application package.
-keepclasseswithmembernames class * {
    native <methods>;
}

# Preserve enum APIs used by platform and serialization adapters.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Google Mobile Ads SDK.
-keep class com.google.android.gms.ads.** { *; }
-dontwarn com.google.android.gms.**
