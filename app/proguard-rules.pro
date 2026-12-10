# Preserve line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable,*Annotation*
-renamesourcefileattribute SourceFile

# Keep Application & Main Activity
-keep class com.example.DocuScanApp { *; }
-keep class com.example.MainActivity { *; }

# Keep Room Database, DAOs, Entities & generated implementation classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.data.** { *; }
-keep class *_Impl { *; }
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}

# Keep ViewModels and their public constructors
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# OpenCV Android (JNI callbacks & native wrappers)
-keep class org.opencv.** { *; }
-dontwarn org.opencv.**

# ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.firebase.**

# CameraX
-dontwarn androidx.camera.**

# WorkManager
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
