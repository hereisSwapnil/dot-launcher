package app.hereisswapnil.dot.feature.audio.data.datasource;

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
import android.os.Build;
import android.os.ParcelUuid;
import android.util.Log;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Tracks connected Bluetooth audio devices, their SDP UUIDs, and their battery levels
 * via system broadcasts and profile queries (zero background polling).
 */
public final class BluetoothAudioDataSource {

    public static final String BATTERY_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    public static final String EXTRA_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL";

    private final Context context;
    private final Runnable changed;
    private boolean registered;

    public final Map<String, BluetoothDevice> devices = new LinkedHashMap<>();
    public final Map<String, Integer> battery = new LinkedHashMap<>();

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override
        @SuppressWarnings("deprecation")
        public void onReceive(Context ctx, Intent i) {
            BluetoothDevice d = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ? i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class)
                    : i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (d == null) return;
            String a = d.getAddress();
            String action = i.getAction();
            if (action == null) return;
            switch (action) {
                case BATTERY_CHANGED: {
                    int b = i.getIntExtra(EXTRA_BATTERY, -1);
                    if (b >= 0) battery.put(a, b);
                    else battery.remove(a);
                    break;
                }
                case BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED:
                case BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED: {
                    int s = i.getIntExtra(BluetoothProfile.EXTRA_STATE, -1);
                    if (s == BluetoothProfile.STATE_CONNECTED) {
                        devices.put(a, d);
                        ensureSdpUuids(d);
                    } else if (s == BluetoothProfile.STATE_DISCONNECTED) {
                        devices.remove(a);
                        battery.remove(a);
                    }
                    break;
                }
                case BluetoothDevice.ACTION_UUID:
                    if (devices.containsKey(a)) {
                        devices.put(a, d);
                    }
                    break;
                case BluetoothDevice.ACTION_ACL_DISCONNECTED:
                    devices.remove(a);
                    battery.remove(a);
                    break;
            }
            changed.run();
        }
    };

    public BluetoothAudioDataSource(Context context, Runnable changed) {
        this.context = context.getApplicationContext();
        this.changed = changed;
    }

    public boolean allowed() {
        return context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    public void start() {
        if (registered) return;
        IntentFilter f = new IntentFilter();
        f.addAction(BATTERY_CHANGED);
        f.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
        f.addAction(BluetoothDevice.ACTION_UUID);
        f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(rx, f, Context.RECEIVER_EXPORTED);
        } else {
            context.registerReceiver(rx, f);
        }
        registered = true;
        sync();
    }

    public void stop() {
        if (!registered) return;
        try {
            context.unregisterReceiver(rx);
        } catch (Exception ignored) {}
        registered = false;
    }

    public void sync() {
        if (!allowed()) {
            Log.i("DotHeadset", "no BLUETOOTH_CONNECT");
            return;
        }
        BluetoothManager bm = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter ad = bm != null ? bm.getAdapter() : null;
        if (ad == null || !ad.isEnabled()) {
            devices.clear();
            battery.clear();
            changed.run();
            return;
        }
        Set<String> found = new HashSet<>();
        int[] pending = {2};
        for (int profile : new int[]{BluetoothProfile.A2DP, BluetoothProfile.HEADSET}) {
            boolean ok = ad.getProfileProxy(context, new BluetoothProfile.ServiceListener() {
                @Override
                public void onServiceConnected(int p, BluetoothProfile proxy) {
                    for (BluetoothDevice d : proxy.getConnectedDevices()) {
                        found.add(d.getAddress());
                        devices.put(d.getAddress(), d);
                        ensureSdpUuids(d);
                        Integer b = readBattery(d);
                        if (b != null) battery.put(d.getAddress(), b);
                    }
                    ad.closeProfileProxy(p, proxy);
                    if (--pending[0] == 0) {
                        devices.keySet().retainAll(found);
                        battery.keySet().retainAll(found);
                    }
                    changed.run();
                }

                @Override
                public void onServiceDisconnected(int p) {}
            }, profile);
            if (!ok) pending[0]--;
        }
    }

    private static void ensureSdpUuids(BluetoothDevice d) {
        try {
            ParcelUuid[] uuids = d.getUuids();
            if (uuids == null || uuids.length == 0) {
                d.fetchUuidsWithSdp();
            }
        } catch (SecurityException ignored) {}
    }

    private static Integer readBattery(BluetoothDevice d) {
        try {
            int b = (int) d.getClass().getMethod("getBatteryLevel").invoke(d);
            return b >= 0 ? b : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public String name(BluetoothDevice d) {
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
