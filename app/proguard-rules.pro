# Preserve Android components and custom views referenced by the manifest.
-keep class com.deff.browsera.** extends android.app.Activity { *; }
-keep class com.deff.browsera.** extends android.view.View { *; }
-keep class com.deff.browsera.DownloadKeepAliveService { *; }

# aria2 JNI entry points are called from native code by name.
-keep class cn.enaium.aria2.Jni { *; }
-keep class cn.enaium.aria2.RawUriData { *; }
-keep class cn.enaium.aria2.RawFileData { *; }
-keep class cn.enaium.aria2.RawBtMetaInfoData { *; }
