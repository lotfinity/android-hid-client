# c2q14 HID recovery

The upstream c2q integration branch ended at c2q9 (307); installed c2q13 (311) was newer. Android logs show registerApp followed by unregisterApp before the native registration callback. Samsung Android 13 framework decompilation shows the registerApp call may return false despite dispatching the binder request. The current framework JAR matched the previously analyzed copy byte-for-byte.

This source branch reconstructs the shared HID controller and foreground notification service from the installed build, and waits for onAppStatusChanged or the existing 10-second timeout even if registerApp returns false. It is a partial recovery: newer floating controls, accessibility integration, media keys and other c2q10–13 changes are not fully ported. The separate binary patch to the original installed APK preserves those features and changes only the registration conditional, manifest test package and version. Do not replace the original with this partial source build.

The binary patch is not a full source build. The original signing key was not present on the Acer; the binary test uses a distinct package and local debug certificate. Live registration and host input testing remain necessary.
