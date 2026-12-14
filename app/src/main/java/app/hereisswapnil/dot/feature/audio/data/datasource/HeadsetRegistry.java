package app.hereisswapnil.dot.feature.audio.data.datasource;

import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.ParcelUuid;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;

/**
 * Map-backed registry of known headset protocols keyed by SDP service UUID.
 * Loaded from {@code assets/headsets.json} and optionally extended via {@code config.json}.
 */
public final class HeadsetRegistry {

    private static final String TAG = "DotHeadset";
    private static final String ASSET_FILE = "headsets.json";
    public  static final String KEY_HEADSETS_CONFIG = "headsetsConfig";

    private final Context context;
    private final SharedPreferences prefs;

    public HeadsetRegistry(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = PrefKeys.prefs(this.context);
    }

    public Map<UUID, HeadsetSpec> loadMap() {
        Map<UUID, HeadsetSpec> map = new LinkedHashMap<>();
        parseJsonIntoMap(readAsset(), map);
        String overrideJson = prefs.getString(KEY_HEADSETS_CONFIG, null);
        if (overrideJson != null && !overrideJson.isEmpty()) {
            parseJsonIntoMap(overrideJson, map);
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Match a bonded/connected Bluetooth device strictly by its advertised SDP service UUIDs
     * (independent of user-assigned alias or display name).
     */
    public HeadsetSpec match(BluetoothDevice device) {
        if (device == null) return null;
        ParcelUuid[] uuids;
        try {
            uuids = device.getUuids();
        } catch (SecurityException e) {
            return null;
        }
        if (uuids == null || uuids.length == 0) return null;

        Map<UUID, HeadsetSpec> map = loadMap();
        for (ParcelUuid pu : uuids) {
            if (pu == null) continue;
            HeadsetSpec spec = map.get(pu.getUuid());
            if (spec != null) return spec;
        }
        return null;
    }

    private String readAsset() {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(context.getAssets().open(ASSET_FILE), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } catch (Exception e) {
            Log.e(TAG, "Failed reading " + ASSET_FILE, e);
            return null;
        }
    }

    private static void parseJsonIntoMap(String raw, Map<UUID, HeadsetSpec> out) {
        if (raw == null || raw.trim().isEmpty()) return;
        try {
            JSONObject obj = new JSONObject(raw);
            for (Iterator<String> it = obj.keys(); it.hasNext(); ) {
                String key = it.next();
                JSONObject entry = obj.optJSONObject(key);
                if (entry == null) continue;

                String protoStr = entry.optString("protocol", "").trim().toLowerCase(Locale.ROOT);
                String uuidStr = entry.has("uuid") ? entry.optString("uuid", "").trim() : key.trim();
                if (protoStr.isEmpty() || uuidStr.isEmpty()) continue;

                HeadsetSpec.Protocol protocol;
                if ("samsung".equals(protoStr)) {
                    protocol = HeadsetSpec.Protocol.SAMSUNG;
                } else if ("airoha".equals(protoStr)) {
                    protocol = HeadsetSpec.Protocol.AIROHA;
                } else {
                    continue;
                }

                UUID uuid = UUID.fromString(uuidStr);
                List<HeadsetMode> modes = parseModes(entry.optJSONArray("modes"));
                String companion = entry.has("companion_app")
                        ? entry.optString("companion_app", "").trim()
                        : null;
                if (companion != null && companion.isEmpty()) companion = null;

                out.put(uuid, new HeadsetSpec(protocol, uuid, modes, companion));
            }
        } catch (Exception e) {
            Log.w(TAG, "Invalid headset registry JSON", e);
        }
    }

    private static List<HeadsetMode> parseModes(JSONArray arr) {
        List<HeadsetMode> modes = new ArrayList<>();
        if (arr == null) return modes;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject m = arr.optJSONObject(i);
            if (m == null) continue;
            String id = m.optString("id", "").trim();
            String label = m.optString("label", "").trim();
            if (id.isEmpty() || label.isEmpty() || !m.has("code")) continue;
            int code = m.optInt("code");

            int[] payload = null;
            JSONArray payloadArr = m.optJSONArray("payload");
            if (payloadArr != null) {
                payload = new int[payloadArr.length()];
                for (int j = 0; j < payloadArr.length(); j++) {
                    payload[j] = payloadArr.optInt(j);
                }
            }
            modes.add(new HeadsetMode(id, label, code, payload));
        }
        return modes;
    }
}
