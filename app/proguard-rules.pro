# Pigeon Memory - R8 keep rules (full mode)
#
# ML Kit Text Recognition resolves components / IPC endpoints reflectively by
# class name (MlKitInitProvider, component registrars). R8 full mode renames and
# removes those if not kept.

# ---------------------------------------------------------------- app
-keep class com.tommer.pigeonmemory.data.** { *; }

# ---------------------------------------------------------------- ML Kit common + Text Recognition
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.mlkit.vision.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }

# Binder/Parcelable IPC: CREATOR is looked up reflectively.
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ---------------------------------------------------------------- attributes
# Signatures + annotations are needed for generic/proto reflection and for
# ML Kit's annotation-driven component lookup; InnerClasses/EnclosingMethod for
# nested IPC and generated proto builders.
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod
-keepattributes MethodParameters
# Uncomment if you want readable crash reports (slightly larger APK):
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---------------------------------------------------------------- dontwarn
# Classes referenced only when GMS / optional ML Kit modules are present on the device.
-dontwarn com.google.android.gms.internal.mlkit_**

# MediaPipe LLM Inference（JNI + 反射，R8 唔好剝走）
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
