# JNA resolves libsodium entry points by Java method name.
-keep interface com.auth.thekami.fileio.SodiumApi { *; }
-keep class com.sun.jna.** { *; }
