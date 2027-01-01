# Piva Search ProGuard / R8 Security & Privacy Hardening Rules

# Hide original source file names in stack traces
-renamesourcefileattribute SourceFile

# Strip verbose debug/info logging calls from release builds so zero sensitive details leak to Logcat
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Preserve Firestore/Moshi @Keep model classes
-keep @androidx.annotation.Keep class * { *; }
