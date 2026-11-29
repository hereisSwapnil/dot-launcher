package app.hereisswapnil.dot;

import android.Manifest;
import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Connected Bluetooth audio devices and their battery, driven only by system broadcasts:
 * no polling, no service. Battery comes from the headset's own reports (one combined number).
 */
final class Audio {
    static final String BATTERY_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    static final String EXTRA_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL";

    final Context c;
    final Runnable changed;
    /** address -> device, in connection order. */
    final Map<String, BluetoothDevice> devices = new LinkedHashMap<>();
    final Map<String, Integer> battery = new LinkedHashMap<>();

    Audio(Context c, Runnable changed) {
        this.c = c;
        this.changed = changed;
    }

    boolean allowed() {
        return c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent i) {
            BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
            if (d == null) return;
            String a = d.getAddress();
            switch (i.getAction()) {
                case BATTERY_CHANGED: {
                    int b = i.getIntExtra(EXTRA_BATTERY, -1);
                    if (b >= 0) battery.put(a, b); else battery.remove(a);
                    break;
                }
                case BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED:
                case BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED: {
                    int s = i.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
                    if (s == BluetoothProfile.STATE_CONNECTED) devices.put(a, d);
                    else if (s == BluetoothProfile.STATE_DISCONNECTED) { devices.remove(a); battery.remove(a); }
                    break;
                }
                case BluetoothDevice.ACTION_ACL_DISCONNECTED:
                    devices.remove(a);
                    battery.remove(a);
                    break;
            }
            changed.run();
        }
    };

    void start() {
        IntentFilter f = new IntentFilter();
        f.addAction(BATTERY_CHANGED);
        f.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        // EXPORTED: these come from the Bluetooth process (its own uid), which NOT_EXPORTED would drop.
        // They're protected broadcasts, so only the system can send them anyway.
        c.registerReceiver(rx, f, Context.RECEIVER_EXPORTED);
        sync();
    }

    void stop() { c.unregisterReceiver(rx); }

    /** Read what is connected right now and make the list match it exactly (adds and removes). */
    void sync() {
        if (!allowed()) { android.util.Log.i("DotHeadset", "no BLUETOOTH_CONNECT"); return; }
        BluetoothAdapter ad = c.getSystemService(BluetoothManager.class).getAdapter();
        if (ad == null || !ad.isEnabled()) { devices.clear(); battery.clear(); changed.run(); return; }
        java.util.Set<String> found = new java.util.HashSet<>();
        int[] pending = {2};
        for (int profile : new int[]{BluetoothProfile.A2DP, BluetoothProfile.HEADSET}) {
            boolean ok = ad.getProfileProxy(c, new BluetoothProfile.ServiceListener() {
                @Override public void onServiceConnected(int p, BluetoothProfile proxy) {
                    for (BluetoothDevice d : proxy.getConnectedDevices()) {
                        found.add(d.getAddress());
                        devices.put(d.getAddress(), d);
                        Integer b = readBattery(d);
                        if (b != null) battery.put(d.getAddress(), b);
                    }
                    ad.closeProfileProxy(p, proxy);
                    if (--pending[0] == 0) {
                        devices.keySet().retainAll(found); // drop anything that disconnected unseen
                        battery.keySet().retainAll(found);
                    }
                    changed.run();
                }

                @Override public void onServiceDisconnected(int p) {}
            }, profile);
            if (!ok) pending[0]--;
        }
    }

    /** Hidden on some builds; the broadcast fills it in otherwise. */
    static Integer readBattery(BluetoothDevice d) {
        try {
            int b = (int) d.getClass().getMethod("getBatteryLevel").invoke(d);
            return b >= 0 ? b : null;
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean audio(BluetoothDevice d) {
        try {
            return d.getBluetoothClass() != null
                    && d.getBluetoothClass().getMajorDeviceClass() == android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO;
        } catch (SecurityException e) {
            return false;
        }
    }

    /** "Swapnil's Buds Core" -> "Buds Core". */
    String name(BluetoothDevice d) {
        String n;
        try {
            n = d.getAlias();
            if (n == null) n = d.getName();
        } catch (SecurityException e) {
            n = null;
        }
        if (n == null) return "Headphones";
        return n.replaceFirst("^[^']{1,24}['’]s\\s+", "");
    }
}
