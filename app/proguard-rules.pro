# JNA resolves libsodium entry points by Java method name.
-keep interface com.auth.thekami.fileio.SodiumApi { *; }
-keep class com.sun.jna.** { *; }

# JNA also ships desktop window helpers. Android has no AWT and the Ente
# importer never calls those helpers; keep reporting other missing classes.
-dontwarn java.awt.Component
-dontwarn java.awt.GraphicsEnvironment
-dontwarn java.awt.HeadlessException
-dontwarn java.awt.Window
