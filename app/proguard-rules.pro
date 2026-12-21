# ===== 知行课堂 Release 混淆规则 =====
# 原则：只保留反射/序列化必需的符号，其余照常压缩混淆。

# 行号信息保留，便于线上崩溃定位
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepattributes Exceptions,AnnotationDefault

# ---------- 业务数据模型（Gson 反射序列化，字段名必须保留） ----------
-keep class com.zhixing.smartlearning.data.model.** { *; }
-keep class com.zhixing.smartlearning.data.remote.** { *; }
-keep class com.zhixing.smartlearning.data.dto.** { *; }
-keepclassmembers class com.zhixing.smartlearning.data.** {
    <fields>;
    <init>(...);
}
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
# Gson TypeToken 泛型信息
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# ---------- Retrofit ----------
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,RuntimeVisibleTypeAnnotations
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-if interface * { @retrofit2.http.* public *** *(...); }
-keep,allowobfuscation interface <1>
-keepclasseswithmembers,includedescriptorclasses class * {
    @retrofit2.http.* <methods>;
}

# ---------- OkHttp / Okio ----------
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# ---------- 协程 ----------
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# ---------- Room ----------
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# ---------- Media3 / ExoPlayer ----------
-dontwarn com.google.android.exoplayer2.**
-dontwarn androidx.media3.**
-keep class androidx.media3.exoplayer.** { *; }

# ---------- ZEGO Express SDK（JNI 回调依赖原始类名与方法名） ----------
-keep class com.zego.** { *; }
-keep class im.zego.** { *; }
-dontwarn com.zego.**
-dontwarn im.zego.**

# ---------- 应用入口与组件 ----------
-keep class com.zhixing.smartlearning.SmartLearningApp { *; }
-keep class com.zhixing.smartlearning.MainActivity { *; }
-keep class com.zhixing.smartlearning.data.settings.** { *; }

# ---------- 其他 ----------
-dontwarn kotlin.**
-dontwarn org.jetbrains.annotations.**
-keepclassmembers class **.R$* { public static <fields>; }
-keepnames class * implements android.os.Parcelable
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
