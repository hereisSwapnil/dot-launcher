package app.hereisswapnil.dot.feature.audio.data.repository;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.platform.LockService;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.audio.data.datasource.BluetoothAudioDataSource;
import app.hereisswapnil.dot.feature.audio.data.datasource.HeadsetProtocolChannel;
import app.hereisswapnil.dot.feature.audio.data.datasource.HeadsetRegistry;
import app.hereisswapnil.dot.feature.audio.data.datasource.HeadsetSpec;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetDevice;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;
import app.hereisswapnil.dot.feature.audio.domain.repository.AudioRepository;

/**
 * Coordinates Bluetooth audio broadcasts, SDP-UUID-matched headset control channels,
 * and accessibility-backed "zap" reconnects.
 */
public final class AudioRepositoryImpl implements AudioRepository {

    private static final String KEY_ZAP_ENABLED     = "zapEnabled";
    private static final String KEY_ZAP_PREFER_LAST = "zapPreferLast";
    private static final String KEY_ZAP_TARGETS     = "zapTargets";
    private static final String KEY_LAST_HEADSET    = "lastHeadset";

    private final Context context;
    private final SharedPreferences prefs;
    private final PresetRegistry presets;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final BluetoothAudioDataSource dataSource;
    private final HeadsetRegistry registry;
    private final Map<String, HeadsetProtocolChannel> controls = new HashMap<>();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

    private List<HeadsetDevice> cachedDevices = new ArrayList<>();

    public AudioRepositoryImpl(Context context, PresetRegistry presets) {
        this.context = context.getApplicationContext();
        this.prefs = PrefKeys.prefs(this.context);
        this.presets = presets;
        this.registry = new HeadsetRegistry(this.context);
        this.dataSource = new BluetoothAudioDataSource(this.context, () -> main.post(this::reconcileAndNotify));
    }

    @Override
    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    @Override
    public void start() {
        dataSource.start();
    }

    @Override
    public void stop() {
        dataSource.stop();
        for (HeadsetProtocolChannel ch : controls.values()) ch.stop();
        controls.clear();
    }

    @Override
    public void sync() {
        dataSource.sync();
    }

    @Override
    public boolean isPermissionGranted() {
        return dataSource.allowed();
    }

    @Override
    public List<HeadsetDevice> getConnectedDevices() {
        return cachedDevices;
    }

    @Override
    public HeadsetDevice getCurrentDevice() {
        HeadsetDevice controllable = null;
        for (HeadsetDevice d : cachedDevices) {
            if (d.isControllable) controllable = d;
        }
        return controllable != null ? controllable : (cachedDevices.isEmpty() ? null : cachedDevices.get(0));
    }

    @Override
    public ZapResult zap() {
        PresetRegistry.Defaults def = presets.defaults();
        if (!prefs.getBoolean(KEY_ZAP_ENABLED, def.zapEnabled)) return ZapResult.UNAVAILABLE;
        BluetoothManager bm = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter ad = bm != null ? bm.getAdapter() : null;
        if (ad == null) return ZapResult.UNAVAILABLE;
        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            return ZapResult.NO_PERMISSION;
        }
        if (!ad.isEnabled()) return ZapResult.BLUETOOTH_DISABLED;
        if (!dataSource.devices.isEmpty()) return ZapResult.ALREADY_CONNECTED;

        String last = prefs.getString(KEY_LAST_HEADSET, "");
        boolean preferLast = prefs.getBoolean(KEY_ZAP_PREFER_LAST, def.zapPreferLast);
        String targetsStr = prefs.getString(KEY_ZAP_TARGETS, "");
        List<String> targets = new ArrayList<>();
        if (!targetsStr.isEmpty()) {
            for (String t : targetsStr.split(",")) {
                if (!t.trim().isEmpty()) targets.add(t.trim().toLowerCase(java.util.Locale.ROOT));
            }
        }
        if (targets.isEmpty()) return ZapResult.NO_TARGETS_CONFIGURED;

        List<String> names = new ArrayList<>();
        for (BluetoothDevice d : ad.getBondedDevices()) {
            String name = dataSource.name(d);
            String addr = d.getAddress();
            boolean match = false;
            for (String t : targets) {
                if (addr.equalsIgnoreCase(t) || name.toLowerCase(java.util.Locale.ROOT).contains(t)) {
                    match = true;
                    break;
                }
            }
            if (!match) continue;
            if (preferLast && addr.equals(last)) names.add(0, name);
            else names.add(name);
        }
        if (names.isEmpty()) return ZapResult.NO_PAIRED_MATCH;

        return LockService.connect(names) ? ZapResult.STARTED : ZapResult.ACCESSIBILITY_REQUIRED;
    }

    @Override
    public void setMode(HeadsetMode mode) {
        if (mode == null) return;
        for (HeadsetProtocolChannel ch : controls.values()) {
            if (ch.ready && ch.spec.modes.contains(mode)) {
                ch.set(mode);
            }
        }
    }

    private void reconcileAndNotify() {
        for (Iterator<Map.Entry<String, HeadsetProtocolChannel>> it = controls.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, HeadsetProtocolChannel> e = it.next();
            if (!dataSource.devices.containsKey(e.getKey())) {
                e.getValue().stop();
                it.remove();
            }
        }
        for (Map.Entry<String, BluetoothDevice> e : dataSource.devices.entrySet()) {
            if (controls.containsKey(e.getKey())) continue;
            BluetoothDevice dev = e.getValue();
            HeadsetSpec spec = registry.match(dev);
            Log.i("DotHeadset", "device '" + dataSource.name(dev) + "' matchedUuid=" + (spec != null ? spec.uuid : "none"));
            if (spec != null) {
                HeadsetProtocolChannel ch = new HeadsetProtocolChannel(
                        dev, spec, main, this::reconcileAndNotify);
                controls.put(e.getKey(), ch);
                ch.start();
            }
        }

        List<HeadsetDevice> out = new ArrayList<>();
        for (Map.Entry<String, BluetoothDevice> e : dataSource.devices.entrySet()) {
            String addr = e.getKey();
            BluetoothDevice dev = e.getValue();
            String devName = dataSource.name(dev);
            Integer b = dataSource.battery.get(addr);
            HeadsetProtocolChannel ch = controls.get(addr);
            HeadsetSpec spec = ch != null ? ch.spec : registry.match(dev);
            if (spec != null && !addr.equals(prefs.getString(KEY_LAST_HEADSET, ""))) {
                prefs.edit().putString(KEY_LAST_HEADSET, addr).apply();
            }
            HeadsetDevice.Builder builder = new HeadsetDevice.Builder()
                    .name(devName)
                    .address(addr)
                    .companionApp(spec != null ? spec.companionApp : null)
                    .supportedModes(spec != null ? spec.modes : null)
                    .isConnected(true);
            if (b != null) builder.batteryCombined(b);
            if (ch != null) {
                if (ch.left != null) builder.batteryLeft(ch.left);
                if (ch.right != null) builder.batteryRight(ch.right);
                if (ch.caseLevel != null) builder.batteryCase(ch.caseLevel);
                builder.isControllable(ch.ready)
                        .activeMode(ch.activeMode);
            }
            out.add(builder.build());
        }
        this.cachedDevices = out;
        for (Listener l : listeners) {
            l.onDevicesChanged(out);
        }
    }
}
