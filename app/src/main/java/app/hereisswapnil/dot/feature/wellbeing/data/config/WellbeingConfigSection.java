package app.hereisswapnil.dot.feature.wellbeing.data.config;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import app.hereisswapnil.dot.core.config.AppKeyResolver;
import app.hereisswapnil.dot.core.config.ConfigSection;
import app.hereisswapnil.dot.core.config.ConfigValues;
import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.preferences.PrefKeys;

/**
 * Digital wellbeing slice of the launcher config (screen time + mindful delay).
 */
public final class WellbeingConfigSection implements ConfigSection {

    private static final String KEY_SCREENTIME   = "screentime";
    private static final String KEY_DELAY_SEC    = "delaySec";
    private static final String KEY_STRICT_DELAY = "strictDelay";
    private static final String KEY_DELAYED      = "delayed";

    private final PresetRegistry presets;

    public WellbeingConfigSection(PresetRegistry presets) {
        this.presets = presets;
    }

    @Override
    public String sectionKey() {
        return "wellbeing";
    }

    @Override
    public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) {
        PresetRegistry.Defaults def = presets.defaults();

        ConfigValues.expect(root, "digital_wellbeing", JSONObject.class);
        ConfigValues.expect(root, "screen_time", Boolean.class);
        ConfigValues.expect(root, "strict_delay", Boolean.class);
        if (root.has("screen_time")) {
            ed.putBoolean(KEY_SCREENTIME, root.optBoolean("screen_time", def.screenTime));
        } else if (root.has("show_screentime")) {
            ed.putBoolean(KEY_SCREENTIME, root.optBoolean("show_screentime", def.screenTime));
        }

        if (root.has("delay_seconds")) {
            ed.putInt(KEY_DELAY_SEC, ConfigValues.seconds(root, "delay_seconds"));
        }
        if (root.has("strict_delay")) {
            ed.putBoolean(KEY_STRICT_DELAY, root.optBoolean("strict_delay", def.strictDelay));
        }

        ConfigValues.expect(root, "app_delays", JSONObject.class);
        JSONObject overrides = root.optJSONObject("app_delays");
        if (overrides != null) {
            AppKeyResolver apps = new AppKeyResolver(ctx);
            for (String key : PrefKeys.prefs(ctx).getAll().keySet()) {
                if (key.startsWith("seconds:") || key.startsWith("confirm:")) ed.remove(key);
            }
            for (java.util.Iterator<String> it = overrides.keys(); it.hasNext();) {
                String id = it.next(), key = apps.resolveAppKey(id);
                JSONObject rule = overrides.optJSONObject(id);
                if (rule == null) throw new IllegalArgumentException("Invalid delay rule");
                ConfigValues.expect(rule,"confirm",Boolean.class);
                if (key == null) continue;
                if (rule.has("seconds")) ed.putInt("seconds:" + key,ConfigValues.seconds(rule,"seconds"));
                ed.putBoolean("confirm:" + key,rule.optBoolean("confirm",false));
            }
        }
        AppKeyResolver resolver = null;
        if (root.has("delayed_apps")) {
            JSONArray delayed = ConfigValues.strings(root, "delayed_apps");
            if (delayed != null) {
                resolver = new AppKeyResolver(ctx);
                applyDelayed(delayed, resolver, ed);
            }
        }

        JSONObject wb = root.optJSONObject("digital_wellbeing");
        if (wb != null) {
            if (wb.has("show_screentime")) {
                ed.putBoolean(KEY_SCREENTIME, wb.optBoolean("show_screentime", def.screenTime));
            }
            ConfigValues.expect(wb, "mindful_delay", JSONObject.class);
            JSONObject mindful = wb.optJSONObject("mindful_delay");
            if (mindful != null) {
                ConfigValues.expect(mindful, "strict_mode", Boolean.class);
                if (mindful.has("duration_seconds")) {
                    ed.putInt(KEY_DELAY_SEC, ConfigValues.seconds(mindful, "duration_seconds"));
                }
                if (mindful.has("strict_mode")) {
                    ed.putBoolean(KEY_STRICT_DELAY, mindful.optBoolean("strict_mode", def.strictDelay));
                }
                JSONArray delayed = ConfigValues.strings(mindful, "delayed_apps");
                if (delayed != null) {
                    if (resolver == null) resolver = new AppKeyResolver(ctx);
                    applyDelayed(delayed, resolver, ed);
                }
            }
        }
    }

    private static void applyDelayed(JSONArray arr, AppKeyResolver resolver, SharedPreferences.Editor ed) {
        Set<String> set = new HashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            String k = resolver.resolveAppKey(arr.optString(i, "").trim());
            if (k != null) set.add(k);
        }
        ed.putStringSet(KEY_DELAYED, set);
    }

    @Override
    public JSONObject export(Context ctx) {
        PresetRegistry.Defaults def = presets.defaults();
        SharedPreferences p = PrefKeys.prefs(ctx);
        AppKeyResolver resolver = new AppKeyResolver(ctx);
        JSONObject out = new JSONObject();
        try {
            out.put("screen_time", p.getBoolean(KEY_SCREENTIME, def.screenTime));
            out.put("delay_seconds", p.getInt(KEY_DELAY_SEC, def.delaySeconds));
            out.put("strict_delay", p.getBoolean(KEY_STRICT_DELAY, def.strictDelay));
            JSONArray delayedArr = new JSONArray();
            JSONObject overrides = new JSONObject();
            for (String k : p.getStringSet(KEY_DELAYED, Collections.emptySet())) {
                delayedArr.put(resolver.toExportIdentifier(k));
                JSONObject rule = new JSONObject();
                if (p.contains("seconds:" + k)) rule.put("seconds", p.getInt("seconds:" + k,0));
                if (p.getBoolean("confirm:" + k,false)) rule.put("confirm",true);
                if (rule.length() > 0) overrides.put(k,rule);
            }
            out.put("delayed_apps", delayedArr);
            out.put("app_delays", overrides);
        } catch (Exception e) { throw new IllegalStateException("Incomplete export", e); }
        return out;
    }
}
