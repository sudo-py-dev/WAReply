# Release shrinking rules for WAReply, on top of proguard-android-optimize.txt and the rules that
# ship inside each library (AndroidX, Compose, kotlinx.serialization). AGP 9 already runs R8 in full
# mode with -repackageclasses and optimized resource shrinking, so only app-specific rules go here.

# Drop verbose, debug and info logging, mostly from libraries. WAReply's own code has no Log.d or
# Log.v, and its Log.i calls sit behind build flags that are false in release. Warnings and errors
# stay: they never carry message text, names or numbers. Calls whose result is used are kept.
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int) return false;
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
