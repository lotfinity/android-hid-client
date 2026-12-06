# HostSwitch is shared with the recovered APK; keep its app-owned reflection bridge.
-keepclassmembers class me.arianb.usb_hid_client.hid_utils.BluetoothHidController {
    android.bluetooth.BluetoothHidDevice service;
    android.bluetooth.BluetoothDevice host;
    boolean closed;
    public void connectDirect(java.lang.String);
    public void updateMessage(java.lang.String);
    public void refreshHosts();
    public void releaseAll();
}
