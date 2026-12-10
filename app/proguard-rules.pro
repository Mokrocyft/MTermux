# Preserve JNI native method names and public Android framework callbacks
-keepclasseswithmembernames class * {
    native <methods>;
}
-keepclassmembers class com.mtermux.app.TermuxActivity {
    public void postInvalidateOnAnimation();
}
-keepclassmembers class com.mtermux.app.TermuxActivity$* {
    public void postInvalidateOnAnimation();
}
-allowaccessmodification
-repackageclasses 'com.mtermux.internal'
