package app.hereisswapnil.dot.feature.audio.data.config;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import app.hereisswapnil.dot.core.config.ConfigSection;
import app.hereisswapnil.dot.core.config.ConfigValues;
import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.audio.data.datasource.HeadsetRegistry;

/**
 * Audio / Bluetooth zap and headset protocol map slice of the launcher config.
 */
public final class AudioConfigSection implements ConfigSection {

    public static final String SHOW_BUTTON = "showHeadphoneButton";
    private static final String KEY_ZAP_ENABLED     = "zapEnabled";
    private static final String KEY_ZAP_PREFER_LAST = "zapPreferLast";
    private static final String KEY_ZAP_TARGETS     = "zapTargets";

    private final PresetRegistry presets;

    public AudioConfigSection(PresetRegistry presets) {
        this.presets = presets;
    }

    @Override
    public String sectionKey() {
        return "audio";
    }

    @Override
    public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) {
        ConfigValues.expect(root, "zap_bluetooth", Boolean.class, JSONArray.class);
        PresetRegistry.Defaults def = presets.defaults();
        ConfigValues.expect(root, "show_headphone_button", Boolean.class);
        if (root.has("show_headphone_button"))
            ed.putBoolean(SHOW_BUTTON, root.optBoolean("show_headphone_button"));
        Object zapVal = root.has("zap_bluetooth") ? root.opt("zap_bluetooth")
                : (root.has("zap_devices") ? root.opt("zap_devices") : null);

        if (zapVal instanceof Boolean) {
            boolean en = (Boolean) zapVal;
            ed.putBoolean(KEY_ZAP_ENABLED, en);
            if (!en) ed.putString(KEY_ZAP_TARGETS, "");
        } else if (zapVal instanceof JSONArray) {
            JSONArray zapTargets = (JSONArray) zapVal;
            List<String> list = new ArrayList<>();
            for (int i = 0; i < zapTargets.length(); i++) {
                String t = zapTargets.optString(i, "").trim();
                if (!t.isEmpty()) list.add(t);
            }
            ed.putString(KEY_ZAP_TARGETS, String.join(",", list));
            ed.putBoolean(KEY_ZAP_ENABLED, !list.isEmpty());
        } else if (root.has("bluetooth")) {
            JSONObject bt = root.optJSONObject("bluetooth");
            if (bt != null) {
                if (bt.has("zap_enabled")) {
                    ed.putBoolean(KEY_ZAP_ENABLED, bt.optBoolean("zap_enabled", def.zapEnabled));
                }
                if (bt.has("prefer_last_connected")) {
                    ed.putBoolean(KEY_ZAP_PREFER_LAST, bt.optBoolean("prefer_last_connected", def.zapPreferLast));
                }
                JSONArray zapTargets = bt.optJSONArray("target_devices");
                if (zapTargets != null) {
                    List<String> list = new ArrayList<>();
                    for (int i = 0; i < zapTargets.length(); i++) {
                        String t = zapTargets.optString(i, "").trim();
                        if (!t.isEmpty()) list.add(t);
                    }
                    ed.putString(KEY_ZAP_TARGETS, String.join(",", list));
                }
                JSONObject headsets = bt.optJSONObject("headsets");
                if (headsets != null) {
                    ed.putString(HeadsetRegistry.KEY_HEADSETS_CONFIG, headsets.toString());
                }
            }
        }

        if (root.has("zap_prefer_last")) {
            ed.putBoolean(KEY_ZAP_PREFER_LAST, root.optBoolean("zap_prefer_last", def.zapPreferLast));
        }

        JSONObject topHeadsets = root.optJSONObject("headsets");
        if (topHeadsets != null) {
            ed.putString(HeadsetRegistry.KEY_HEADSETS_CONFIG, topHeadsets.toString());
        }
    }

    @Override
    public JSONObject export(Context ctx) {
        PresetRegistry.Defaults def = presets.defaults();
        SharedPreferences p = PrefKeys.prefs(ctx);
        JSONObject out = new JSONObject();
        try {
            out.put("show_headphone_button", p.getBoolean(SHOW_BUTTON, true));
            boolean zapEn = p.getBoolean(KEY_ZAP_ENABLED, def.zapEnabled);
            String targets = p.getString(KEY_ZAP_TARGETS, "");
            if (!zapEn) {
                out.put("zap_bluetooth", false);
            } else if (targets.isEmpty()) {
                out.put("zap_bluetooth", true);
            } else {
                JSONArray arr = new JSONArray();
                if (!targets.isEmpty()) {
                    for (String t : targets.split(",")) arr.put(t.trim());
                }
                out.put("zap_bluetooth", arr);
            }
            out.put("zap_prefer_last", p.getBoolean(KEY_ZAP_PREFER_LAST, def.zapPreferLast));

            String headsetsJson = p.getString(HeadsetRegistry.KEY_HEADSETS_CONFIG, null);
            if (headsetsJson != null && !headsetsJson.isEmpty()) {
                out.put("headsets", new JSONObject(headsetsJson));
            }
        } catch (Exception e) { throw new IllegalStateException("Incomplete export", e); }
        return out;
    }
}
