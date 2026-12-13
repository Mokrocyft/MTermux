# Preserve JNI native method names and public Android framework callbacks
-keepclasseswithmembernames,includedescriptorclasses class * {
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
