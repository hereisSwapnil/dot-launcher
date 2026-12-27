package app.hereisswapnil.dot.feature.drawer.data.config;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import app.hereisswapnil.dot.core.config.AppKeyResolver;
import app.hereisswapnil.dot.core.config.ConfigSection;
import app.hereisswapnil.dot.core.config.ConfigValues;
import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.core.preferences.PrefKeys;

/**
 * Drawer feature's slice of the launcher config (hidden apps & custom labels).
 */
public final class DrawerConfigSection implements ConfigSection {

    private static final String KEY_HIDDEN       = "hidden";
    private static final String KEY_LABEL_PREFIX = "label:";

    @Override
    public String sectionKey() {
        return "drawer";
    }

    @Override
    public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) {
        AppKeyResolver resolver = null;

        ConfigValues.expect(root, "app_drawer", JSONObject.class);
        ConfigValues.expect(root, "custom_labels", JSONObject.class);
        ConfigValues.expect(root.optJSONObject("app_drawer"), "custom_labels", JSONObject.class);
        JSONArray hidden = ConfigValues.strings(root, "hidden_apps");
        if (hidden == null) {
            JSONObject dr = root.optJSONObject("app_drawer");
            if (dr != null) hidden = ConfigValues.strings(dr, "hidden_apps");
        }
        if (hidden != null) {
            resolver = new AppKeyResolver(ctx);
            Set<String> hiddenSet = new HashSet<>();
            for (int i = 0; i < hidden.length(); i++) {
                String k = resolver.resolveAppKey(hidden.optString(i, "").trim());
                if (k != null) hiddenSet.add(k);
            }
            ed.putStringSet(KEY_HIDDEN, hiddenSet);
        }

        JSONObject labels = root.optJSONObject("custom_labels");
        if (labels == null) {
            JSONObject dr = root.optJSONObject("app_drawer");
            if (dr != null) labels = dr.optJSONObject("custom_labels");
        }
        if (labels != null) {
            if (resolver == null) resolver = new AppKeyResolver(ctx);
            SharedPreferences p = PrefKeys.prefs(ctx);
            for (String prefKey : p.getAll().keySet()) {
                if (prefKey.startsWith(KEY_LABEL_PREFIX)) {
                    ed.remove(prefKey);
                }
            }
            for (Iterator<String> it = labels.keys(); it.hasNext(); ) {
                String pkgOrKey = it.next();
                ConfigValues.expect(labels, pkgOrKey, String.class);
                String customLabel = labels.optString(pkgOrKey, "").trim();
                String k = resolver.resolveAppKey(pkgOrKey);
                if (k != null && !customLabel.isEmpty()) {
                    ed.putString(KEY_LABEL_PREFIX + k, customLabel);
                }
            }
        }
    }

    @Override
    public JSONObject export(Context ctx) {
        SharedPreferences p = PrefKeys.prefs(ctx);
        AppKeyResolver resolver = new AppKeyResolver(ctx);
        JSONObject out = new JSONObject();
        try {
            JSONArray hiddenArr = new JSONArray();
            for (String k : p.getStringSet(KEY_HIDDEN, Collections.emptySet())) {
                hiddenArr.put(resolver.toExportIdentifier(k));
            }
            out.put("hidden_apps", hiddenArr);

            JSONObject labelObj = new JSONObject();
            for (InstalledApp a : resolver.getApps()) {
                String lbl = p.getString(KEY_LABEL_PREFIX + a.key, null);
                if (lbl != null) {
                    String exportKey = a.isPrimaryProfile() ? a.pkg : (a.pkg + "#clone");
                    labelObj.put(exportKey, lbl);
                }
            }
            out.put("custom_labels", labelObj);
        } catch (Exception ignored) {}
        return out;
    }
}
