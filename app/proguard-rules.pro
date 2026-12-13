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

# Strip Kotlin runtime null-check intrinsics & verbose/debug logs in release R8 full mode
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    static void checkNotNull(...);
    static void checkNotNullParameter(...);
    static void checkNotNullExpressionValue(...);
    static void checkExpressionValueIsNotNull(...);
    static void checkReturnedValueIsNotNull(...);
}
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
