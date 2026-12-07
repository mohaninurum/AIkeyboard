# Preserve Flutter, JNI, and App Entrypoints
-keep class io.flutter.app.** { *; }
-keep class io.flutter.plugin.** { *; }
-keep class io.flutter.util.** { *; }
-keep class io.flutter.view.** { *; }
-keep class io.flutter.embedding.** { *; }
-keep class com.example.keyboard.system_keyboard.** { *; }
-keep class com.github.dart_lang.jni.** { *; }

# Preserve ML Kit & Digital Ink Recognition
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keepnames class * extends com.google.mlkit.common.sdkinternal.MlKitContext { *; }

# Preserve Gson & KeepForGsonParsing model metadata
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keep class com.google.gson.** { *; }
-keep @com.google.mlkit.vision.digitalink.common.downloading.DigitalInkManifestParser$KeepForGsonParsing class * { *; }
-keepclassmembers class com.google.mlkit.vision.digitalink.** { *; }

# Preserve Glide
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}

# Kotlin & Native
-keepclassmembers class * {
    native <methods>;
}
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn dalvik.system.VMStack
-dontwarn com.google.common.flogger.**
