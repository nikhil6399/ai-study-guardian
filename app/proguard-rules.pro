# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep WebView @JavascriptInterface bridge methods for StudyTube
-keepclassmembers class com.studyguardian.ai.ui.screens.StudyTubeJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*

# Keep Unity Ads SDK callbacks and banner/rewarded classes
-keepattributes SourceFile,LineNumberTable
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-dontwarn com.unity3d.services.**

# Keep Kotlinx Serialization routes and models
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.studyguardian.ai.**$$serializer { *; }
-keepclassmembers class com.studyguardian.ai.** {
    *** Companion;
}
