# General rules
-keepattributes JavascriptInterface
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes SourceFile,LineNumberTable

# WebView & JavaScript interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep MainActivity bridge classes
-keep class com.rasvibe.MainActivity$* { *; }
-keepclassmembers class com.rasvibe.MainActivity$* { *; }

# Keep App components and public methods
-keep class com.rasvibe.** {
    public *;
    protected *;
}
-keepclassmembers class com.rasvibe.** {
    public *;
    protected *;
}

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-keepclassmembers class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**

# Firebase & Play Services
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
