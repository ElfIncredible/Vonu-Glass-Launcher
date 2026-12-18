# Vonu Glass Launcher release rules.
# The launcher's services are named in AndroidManifest.xml, which R8 already keeps.
# Remove debug logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
