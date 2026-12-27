package app.hereisswapnil.dot.feature.gestures.data.config;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.List;

import app.hereisswapnil.dot.core.config.ConfigSection;
import app.hereisswapnil.dot.core.config.ConfigValues;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.gestures.data.datasource.GestureCatalog;

/**
 * Gestures feature's slice of the launcher config, driven uniformly by {@link GestureCatalog}.
 */
public final class GesturesConfigSection implements ConfigSection {

    private final GestureCatalog catalog;

    public GesturesConfigSection(GestureCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public String sectionKey() { return "gestures"; }

    @Override
    public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) {
        ConfigValues.expect(root, "gestures", JSONObject.class);
        JSONObject g = root.optJSONObject("gestures");
        if (g != null) {
            for (GestureCatalog.Entry entry : catalog.all()) {
                Object val = findValue(g, entry.configKey, entry.nestedAliases);
                ed.putString(entry.prefKey,
                        val != null ? resolveAction(val, entry.boolTrueAction) : entry.defaultAction);
            }
        }

        for (GestureCatalog.Entry entry : catalog.all()) {
            Object topVal = findValue(root, null, entry.topLevelAliases);
            if (topVal != null) {
                ed.putString(entry.prefKey, resolveAction(topVal, entry.boolTrueAction));
            }
        }
    }

    @Override
    public JSONObject export(Context ctx) {
        SharedPreferences p = PrefKeys.prefs(ctx);
        JSONObject out = new JSONObject();
        try {
            JSONObject g = new JSONObject();
            for (GestureCatalog.Entry entry : catalog.all()) {
                g.put(entry.configKey, p.getString(entry.prefKey, entry.defaultAction));
            }
            out.put("gestures", g);
        } catch (Exception e) { throw new IllegalStateException("Incomplete export", e); }
        return out;
    }

    private static Object findValue(JSONObject obj, String primaryKey, List<String> aliases) {
        if (primaryKey != null && obj.has(primaryKey)) return obj.opt(primaryKey);
        for (String alias : aliases) {
            if (obj.has(alias)) return obj.opt(alias);
        }
        return null;
    }

    private static String resolveAction(Object val, String boolTrueAction) {
        if (val instanceof Boolean) return ((Boolean) val) ? boolTrueAction : "none";
        if (val instanceof String)  return ((String) val).trim();
        throw new IllegalArgumentException("Expected a gesture action or boolean");
    }
}
