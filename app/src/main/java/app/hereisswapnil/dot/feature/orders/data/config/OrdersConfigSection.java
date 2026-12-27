package app.hereisswapnil.dot.feature.orders.data.config;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

import app.hereisswapnil.dot.core.config.ConfigSection;
import app.hereisswapnil.dot.core.config.ConfigValues;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.orders.data.datasource.DeliveryAppRegistry;

/**
 * Delivery order tracking slice of the launcher config.
 */
public final class OrdersConfigSection implements ConfigSection {

    private final DeliveryAppRegistry registry;

    public OrdersConfigSection(DeliveryAppRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String sectionKey() {
        return "orders";
    }

    @Override
    public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) {
        ConfigValues.expect(root, "delivery_tracking", Boolean.class, JSONArray.class, JSONObject.class);
        boolean defEnabled = registry.defaultEnabled();
        Object dt = root.has("delivery_tracking") ? root.opt("delivery_tracking") : null;
        if (dt instanceof Boolean) {
            boolean enabled = (Boolean) dt;
            ed.putBoolean(DeliveryAppRegistry.KEY_DELIVERY_ENABLED, enabled);
            ed.remove(DeliveryAppRegistry.KEY_ORDER_PACKAGES);
        } else if (dt instanceof JSONArray) {
            Set<String> pkgs = toStringSet((JSONArray) dt);
            ed.putBoolean(DeliveryAppRegistry.KEY_DELIVERY_ENABLED, true);
            ed.putStringSet(DeliveryAppRegistry.KEY_ORDER_PACKAGES, pkgs);
        } else if (dt instanceof JSONObject) {
            JSONObject dObj = (JSONObject) dt;
            ed.putBoolean(DeliveryAppRegistry.KEY_DELIVERY_ENABLED, dObj.optBoolean("enabled", defEnabled));
            JSONArray arr = dObj.optJSONArray("monitored_packages");
            if (arr != null) {
                ed.putStringSet(DeliveryAppRegistry.KEY_ORDER_PACKAGES, toStringSet(arr));
            }
            JSONObject apps = dObj.optJSONObject("apps");
            if (apps != null) {
                ed.putString(DeliveryAppRegistry.KEY_DELIVERY_APPS_JSON, apps.toString());
            }
        }

        JSONObject topApps = root.optJSONObject("delivery_apps");
        if (topApps != null) {
            ed.putString(DeliveryAppRegistry.KEY_DELIVERY_APPS_JSON, topApps.toString());
        }
    }

    @Override
    public JSONObject export(Context ctx) {
        SharedPreferences p = PrefKeys.prefs(ctx);
        JSONObject out = new JSONObject();
        try {
            boolean enabled = p.getBoolean(DeliveryAppRegistry.KEY_DELIVERY_ENABLED, registry.defaultEnabled());
            Set<String> customPkgs = p.getStringSet(DeliveryAppRegistry.KEY_ORDER_PACKAGES, null);
            String appsJson = p.getString(DeliveryAppRegistry.KEY_DELIVERY_APPS_JSON, null);

            if ((customPkgs == null || customPkgs.isEmpty()) && (appsJson == null || appsJson.isEmpty())) {
                out.put("delivery_tracking", enabled);
            } else {
                JSONObject dt = new JSONObject();
                dt.put("enabled", enabled);
                if (customPkgs != null && !customPkgs.isEmpty()) {
                    JSONArray arr = new JSONArray();
                    for (String pkg : customPkgs) arr.put(pkg);
                    dt.put("monitored_packages", arr);
                }
                if (appsJson != null && !appsJson.isEmpty()) {
                    dt.put("apps", new JSONObject(appsJson));
                }
                out.put("delivery_tracking", dt);
            }
        } catch (Exception e) { throw new IllegalStateException("Incomplete export", e); }
        return out;
    }

    private static Set<String> toStringSet(JSONArray arr) {
        Set<String> pkgs = new HashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim();
            if (!s.isEmpty()) pkgs.add(s);
        }
        return pkgs;
    }
}
