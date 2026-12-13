# Disable all obfuscation — keep original package, class, method, and field names readable
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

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

# Strip verbose/debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
