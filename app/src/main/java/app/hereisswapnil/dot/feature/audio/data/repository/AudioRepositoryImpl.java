package app.hereisswapnil.dot.feature.audio.data.repository;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.SharedPreferences;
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
        return connect(null);
    }

    private BluetoothAdapter adapter() {
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        return manager == null ? null : manager.getAdapter();
    }

    private String alias(BluetoothDevice device) {
        try {
            String name = device.getAlias();
            return name == null ? device.getName() : name;
        } catch (SecurityException revoked) {
            return null;
        }
    }

    @Override
    public List<HeadsetDevice> pairedAudio() {
        List<HeadsetDevice> result = new ArrayList<>();
        BluetoothAdapter ad = adapter();
        if (ad == null || !isPermissionGranted() || !ad.isEnabled()) return result;
        String targets = prefs.getString(KEY_ZAP_TARGETS,"");
        try {
            for (BluetoothDevice device : ad.getBondedDevices()) {
                String name = alias(device);
                if (name == null || name.isBlank()) continue;
                String address = device.getAddress();
                var type = device.getBluetoothClass();
                boolean connected = dataSource.devices.containsKey(address);
                if (!connected && !matches(targets,address,name)) {
                    if (type == null) continue;
                    int major = type.getMajorDeviceClass();
                    if (major != BluetoothClass.Device.Major.AUDIO_VIDEO
                            && !(major == BluetoothClass.Device.Major.UNCATEGORIZED
                            && type.hasService(BluetoothClass.Service.AUDIO))) continue;
                }
                result.add(new HeadsetDevice.Builder().name(name).address(address).isConnected(connected).build());
            }
        } catch (SecurityException revoked) {
            return java.util.Collections.emptyList();
        }
        result.sort(java.util.Comparator.comparing((HeadsetDevice d) -> !d.isConnected)
                .thenComparing(d -> d.name,String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    static boolean matches(String targets,String address,String name) {
        for (String raw : targets.split(",")) {
            String target = raw.trim();
            if (!target.isEmpty() && (target.equalsIgnoreCase(address)
                    || name.toLowerCase(java.util.Locale.ROOT).contains(target.toLowerCase(java.util.Locale.ROOT))))
                return true;
        }
        return false;
    }

    @Override
    public ZapResult connect(String address) {
        PresetRegistry.Defaults def = presets.defaults();
        if (!prefs.getBoolean(KEY_ZAP_ENABLED, def.zapEnabled)) return ZapResult.UNAVAILABLE;
        BluetoothAdapter ad = adapter();
        if (ad == null) return ZapResult.UNAVAILABLE;
        if (!isPermissionGranted()) return ZapResult.NO_PERMISSION;
        if (!ad.isEnabled()) return ZapResult.BLUETOOTH_DISABLED;
        if (address == null ? !dataSource.devices.isEmpty() : dataSource.devices.containsKey(address))
            return ZapResult.ALREADY_CONNECTED;
        String last = prefs.getString(KEY_LAST_HEADSET, "");
        boolean preferLast = prefs.getBoolean(KEY_ZAP_PREFER_LAST, def.zapPreferLast);
        String targets = prefs.getString(KEY_ZAP_TARGETS, "");
        if (address == null && targets.isEmpty()) return ZapResult.NO_TARGETS_CONFIGURED;
        List<String> names = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.Set<String> ambiguous = new java.util.HashSet<>();
        try {
            for (BluetoothDevice device : ad.getBondedDevices()) {
                String name = alias(device);
                if (name == null || name.isBlank()) continue;
                if (!seen.add(name)) ambiguous.add(name);
                String addr = device.getAddress();
                if (address != null ? !addr.equals(address) : !matches(targets,addr,name)) continue;
                if (preferLast && addr.equals(last)) names.add(0,name);
                else names.add(name);
            }
        } catch (SecurityException revoked) {
            return ZapResult.NO_PERMISSION;
        }
        if (names.isEmpty()) return ZapResult.NO_PAIRED_MATCH;
        if (ambiguous.contains(names.get(0))) return ZapResult.ACCESSIBILITY_REQUIRED;
        names.removeAll(ambiguous);
        if (address != null && !matches(targets,address,names.get(0))) {
            prefs.edit().putString(KEY_ZAP_TARGETS,targets.isEmpty() ? address : targets + "," + address).apply();
        }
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
            if (cachedDevices.stream().noneMatch(old -> old.address.equals(addr)) && !addr.equals(prefs.getString(KEY_LAST_HEADSET, ""))) {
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
