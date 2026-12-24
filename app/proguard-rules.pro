# GeckoView exposes callback and JNI entry points that must remain available.
-keep class org.mozilla.geckoview.** { *; }
-keep interface org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.geckoview.**
# Preserve Android components and custom views referenced by the manifest/runtime.
-keep class com.deff.browsera.** extends android.app.Activity { *; }
-keep class com.deff.browsera.** extends android.view.View { *; }
