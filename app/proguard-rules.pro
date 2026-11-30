# Pigeon Memory - R8 keep rules (full mode)
#
# ML Kit GenAI Prompt API (genai-prompt 1.0.0-beta4) and ML Kit Text Recognition
# resolve components / IPC endpoints reflectively by class name (MlKitInitProvider,
# component registrars, AICore binder proxies). R8 full mode renames and removes
# those, which makes Generation.getClient().checkStatus() report UNAVAILABLE.
# The AAR consumer rules only cover generated proto fields, hence the rules below.

# ---------------------------------------------------------------- app
-keep class com.tommer.pigeonmemory.data.** { *; }

# ---------------------------------------------------------------- ML Kit GenAI (Prompt API)
-keep class com.google.mlkit.genai.** { *; }
-keep class com.google.mlkit.genai.proto.** { *; }

# GMS internal implementations of the GenAI API (IPC proxies, task wrappers,
# proto messages, feature-status plumbing). Listed explicitly, then a catch-all
# for sibling mlkit_* internal packages used by the GenAI/vision artifacts.
-keep class com.google.android.gms.internal.mlkit_genai_prompt.** { *; }
-keep class com.google.android.gms.internal.mlkit_genai_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }

# AICore client / IPC surface (Gemini Nano lives in AICore, reached via Binder).
# Kept defensively: if the classes are absent at compile time this is a no-op.
-keep class com.google.android.aicore.** { *; }
-keep class com.google.android.apps.aicore.** { *; }

# ---------------------------------------------------------------- ML Kit common + Text Recognition
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.mlkit.vision.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text.** { *; }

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
#-keepattributes SourceFile,LineNumberTable
#-renamesourcefileattribute SourceFile

# ---------------------------------------------------------------- dontwarn
# Classes referenced only when AICore / GMS / optional ML Kit modules are
# present on the device.
-dontwarn com.google.mlkit.genai.**
-dontwarn com.google.android.gms.internal.mlkit_**
-dontwarn com.google.android.aicore.**
-dontwarn com.google.android.apps.aicore.**

# MediaPipe LLM Inference（JNI + 反射，R8 唔好剝走）
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
