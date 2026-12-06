package me.arianb.usb_hid_client.hid_utils;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothProfile;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One active classic HID host. Reflection is limited to our own controller so the
 * same helper can be used in the binary recovery of c2q13 and the Kotlin source.
 * All link transitions run on the main thread; input reports are gated during them.
 */
public final class HostSwitch {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ConcurrentHashMap<Object, Transfer> transfers = new ConcurrentHashMap<>();
    private static Object field(Object c, String name) throws Exception {
        Field f = c.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(c);
    }
    private static void call(Object c, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = c.getClass().getMethod(name, types); m.invoke(c, args);
    }
    private static void message(Object c, String s) {
        try { call(c, "updateMessage", new Class<?>[]{String.class}, s); } catch (Exception ignored) {}
    }
    private static void refresh(Object c) {
        try { call(c, "refreshHosts", new Class<?>[0]); } catch (Exception ignored) {}
    }
    private static BluetoothHidDevice proxy(Object c) throws Exception {
        return (BluetoothHidDevice) field(c, "service");
    }
    private static BluetoothDevice host(Object c) throws Exception {
        return (BluetoothDevice) field(c, "host");
    }
    private static boolean same(BluetoothDevice d, String address) {
        return d != null && address != null && address.equals(d.getAddress());
    }
    private static String name(BluetoothDevice d) {
        String n=d.getName(); return n==null?d.getAddress():n;
    }
    public static String label(Object c, BluetoothDevice d, String name) {
        try {
            Transfer t=transfers.get(c);
            if (t!=null && same(d,t.target)) return "Switching to — "+name;
            BluetoothHidDevice s=proxy(c);
            BluetoothDevice active=host(c);
            if (same(active,d.getAddress())) return "Active · Disconnect — "+name;
            if (s!=null && s.getConnectionState(d)==BluetoothProfile.STATE_CONNECTING)
                return "Connecting — "+name;
            return (active==null?"Connect — ":"Switch to — ")+name;
        } catch (Exception e) { return "Paired — "+name; }
    }
    public static boolean block(Object c, byte[] report) {
        if (!transfers.containsKey(c)) return false;
        // Release reports are safe and must still reach the old host.
        for(byte b:report) if(b!=0) return true;
        return false;
    }
    public static void cancel(Object c) { transfers.remove(c); }
    public static void select(Object c, String address) {
        if (Looper.myLooper()!=Looper.getMainLooper()) { MAIN.post(()->select(c,address)); return; }
        if (transfers.containsKey(c)) { message(c,"A device switch is already in progress"); return; }
        try {
            BluetoothHidDevice s=proxy(c);
            if(s==null) { message(c,"Enable Bluetooth HID first"); return; }
            BluetoothDevice old=host(c);
            if(old==null) {
                for(BluetoothDevice d:s.getConnectedDevices()) { old=d; break; }
            }
            if(old==null) {
                for(BluetoothDevice d:s.getDevicesMatchingConnectionStates(new int[]{BluetoothProfile.STATE_CONNECTING,BluetoothProfile.STATE_DISCONNECTING})) {
                    message(c,"A Bluetooth connection is changing. Try again shortly."); return;
                }
                call(c,"connectDirect",new Class<?>[]{String.class},address); return;
            }
            String target=same(old,address)?null:address;
            Transfer t=new Transfer(c,s,old,target);
            synchronized(c) {
                call(c,"releaseAll",new Class<?>[0]);
                transfers.put(c,t);
                if(!s.disconnect(old)) { transfers.remove(c,t); message(c,"Disconnect request rejected; still connected to "+name(old)); refresh(c); return; }
            }
            message(c,target==null?"Disconnecting "+name(old):"Switching devices; disconnecting "+name(old));
            refresh(c);
            MAIN.postDelayed(t,150);
        } catch(Exception e) { cancel(c); message(c,"Device switch failed: "+e.getClass().getSimpleName()); refresh(c); }
    }
    private static final class Transfer implements Runnable {
        final Object c; final BluetoothHidDevice s; final BluetoothDevice old; final String target;
        final long deadline=SystemClock.elapsedRealtime()+20000;
        boolean connecting;
        Transfer(Object c,BluetoothHidDevice s,BluetoothDevice old,String target) {this.c=c;this.s=s;this.old=old;this.target=target;}
        void finish(String text) { transfers.remove(c,this); message(c,text); refresh(c); }
        public void run() {
            if(transfers.get(c)!=this) return;
            try {
                if(proxy(c)!=s || Boolean.TRUE.equals(field(c,"closed"))) {cancel(c);return;}
                BluetoothDevice active=host(c);
                if(connecting && same(active,target) && s.getConnectionState(active)==BluetoothProfile.STATE_CONNECTED) {
                    finish("Connected to "+name(active));return;
                }
                if(SystemClock.elapsedRealtime()>deadline) {
                    finish(active==null?"Switch timed out. Select a paired device again.":"Switch timed out. Active: "+name(active));return;
                }
                if(!connecting && s.getConnectionState(old)==BluetoothProfile.STATE_DISCONNECTED && active==null) {
                    if(target==null) {finish("Disconnected. Select a paired device.");return;}
                    connecting=true;
                    call(c,"connectDirect",new Class<?>[]{String.class},target);
                    refresh(c);
                }
                MAIN.postDelayed(this,200);
            } catch(Exception e) {finish("Device switch failed. Refresh paired devices.");}
        }
    }
}
