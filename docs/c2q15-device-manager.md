# c2q15 device manager (build 313)

Classic HID uses one active host on the Samsung stack. The device manager always shows the paired list when registered. Selecting the active row disconnects; selecting another row releases reports, waits for the existing HID link to disconnect, and requests the new connection. Nonzero HID input is dropped while switching. A 20-second timeout ends a stalled transfer. No bond removal or host input broadcasting is performed.

The source branch is based on the partial c2q14 Kotlin recovery, not a complete reconstruction of c2q13. The installable c2q15 APK was produced from c2q14-test.apk, preserving its existing features and package ID (dev.lofa.c2q_hid_client.bluetooth_c214) and debug signing identity. Its DEX changes include the new HostSwitch helper and corresponding connection dialog and controller hooks. The local recovery directory retains the old APK and the binary patch script. This is a binary-patched test, not a complete source build. The original c2q14 registration fix remains in place.

The APK signature and manifest are verified; live switching between two physical hosts remains to be tested. The Note20 and Note10 foreground HID services were running, so existing sessions were not interrupted by an update.
