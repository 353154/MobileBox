# Preserve generic signatures, annotations, and inner classes for Gson / TypeToken / Hilt / Compose
-dontobfuscate
-keepattributes Signature, InnerClasses, EnclosingMethod, Exceptions
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepattributes *Annotation*

# Keep Gson & TypeToken generic signatures intact
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.reflect.TypeToken { *; }
-keepclassmembers class * extends com.google.gson.reflect.TypeToken { *; }

# Keep app classes & data models
-keep class com.damon.mobilebox.** { *; }

# OkHttp / Coil / Media3 warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Strip verbose/debug logs in Release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
