package app.hereisswapnil.dot.feature.orders.data.datasource;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import app.hereisswapnil.dot.core.preferences.PrefKeys;

/**
 * Map-backed registry of delivery tracking apps, ETA parsing rules, and defaults
 * loaded from {@code assets/delivery_apps.json} and optionally extended via {@code config.json}.
 */
public final class DeliveryAppRegistry {

    private static final String TAG = "DotOrders";
    private static final String ASSET_FILE = "delivery_apps.json";

    public static final String KEY_DELIVERY_ENABLED   = "deliveryEnabled";
    public static final String KEY_ORDER_PACKAGES     = "orderPackages";
    public static final String KEY_DELIVERY_APPS_JSON = "deliveryAppsConfig";

    private final Context context;
    private final SharedPreferences prefs;
    private boolean defaultEnabled;
    private Pattern defaultEtaPattern;
    private final Map<String, DeliveryAppSpec> defaultApps = new LinkedHashMap<>();

    public DeliveryAppRegistry(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = PrefKeys.prefs(this.context);
        loadAssetDefaults();
    }

    private void loadAssetDefaults() {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(context.getAssets().open(ASSET_FILE), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            JSONObject root = new JSONObject(sb.toString());
            JSONObject defs = root.getJSONObject("defaults");
            this.defaultEnabled = defs.getBoolean("enabled");
            this.defaultEtaPattern = Pattern.compile(defs.getString("eta_regex"), Pattern.CASE_INSENSITIVE);
            parseAppsObject(root.getJSONObject("apps"), defaultApps, defaultEtaPattern);
        } catch (Exception e) {
            throw new IllegalStateException("Failed loading " + ASSET_FILE, e);
        }
    }

    public boolean defaultEnabled() {
        return defaultEnabled;
    }

    public boolean isEnabled() {
        return prefs.getBoolean(KEY_DELIVERY_ENABLED, defaultEnabled);
    }

    public void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DELIVERY_ENABLED, enabled).apply();
    }

    public Map<String, DeliveryAppSpec> loadActiveMap() {
        Map<String, DeliveryAppSpec> map = new LinkedHashMap<>(defaultApps);

        String customAppsJson = prefs.getString(KEY_DELIVERY_APPS_JSON, null);
        if (customAppsJson != null && !customAppsJson.isEmpty()) {
            try {
                parseAppsObject(new JSONObject(customAppsJson), map, defaultEtaPattern);
            } catch (Exception e) {
                Log.w(TAG, "Invalid custom delivery apps JSON", e);
            }
        }

        Set<String> customPkgs = prefs.getStringSet(KEY_ORDER_PACKAGES, null);
        if (customPkgs != null && !customPkgs.isEmpty()) {
            Map<String, DeliveryAppSpec> filtered = new LinkedHashMap<>();
            for (String pkg : customPkgs) {
                DeliveryAppSpec existing = map.get(pkg);
                filtered.put(pkg, existing != null ? existing : new DeliveryAppSpec(pkg, defaultEtaPattern));
            }
            return Collections.unmodifiableMap(filtered);
        }
        return Collections.unmodifiableMap(map);
    }

    public DeliveryAppSpec match(String packageName) {
        if (!isEnabled() || packageName == null) return null;
        return loadActiveMap().get(packageName);
    }

    private static void parseAppsObject(JSONObject obj,
                                        Map<String, DeliveryAppSpec> out,
                                        Pattern defaultPattern) {
        if (obj == null) return;
        for (Iterator<String> it = obj.keys(); it.hasNext(); ) {
            String pkg = it.next().trim();
            if (pkg.isEmpty()) continue;
            JSONObject entry = obj.optJSONObject(pkg);
            String regex = entry != null ? entry.optString("eta_regex", "").trim() : "";
            Pattern p = regex.isEmpty() ? defaultPattern : Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
            out.put(pkg, new DeliveryAppSpec(pkg, p));
        }
    }
}
