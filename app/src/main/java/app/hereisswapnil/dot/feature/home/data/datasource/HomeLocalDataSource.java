package app.hereisswapnil.dot.feature.home.data.datasource;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.json.JSONArray;

import app.hereisswapnil.dot.core.preferences.PrefKeys;

/**
 * Reads and writes home-screen favourites, dock entries, and icon pages from SharedPreferences.
 */
public final class HomeLocalDataSource {

    public static final String KEY_FAVORITES = "favs";
    public static final String KEY_DOCK      = "dock";
    public static final String KEY_DOCK_LONG_PRESS = "dock_long_press";
    public static final String KEY_PAGES     = "pages";

    private final SharedPreferences prefs;

    public HomeLocalDataSource(Context context) {
        this.prefs = PrefKeys.prefs(context.getApplicationContext());
    }

    // ── Generic ordered key lists ─────────────────────────────────────

    public List<String> loadKeyList(String prefKey) {
        String raw = prefs.getString(prefKey, "");
        if (raw == null || raw.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(raw.split("\n")));
    }

    public void saveKeyList(String prefKey, List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            prefs.edit().remove(prefKey).apply();
            return;
        }
        prefs.edit().putString(prefKey, String.join("\n", keys)).apply();
    }

    // ── Favorites ─────────────────────────────────────────────────────

    public List<String> loadFavoriteKeys() {
        return loadKeyList(KEY_FAVORITES);
    }

    public void saveFavoriteKeys(List<String> keys) {
        saveKeyList(KEY_FAVORITES, keys);
    }

    public List<String> addKey(String key) {
        List<String> list = loadFavoriteKeys();
        if (!list.contains(key)) {
            list.add(key);
            saveFavoriteKeys(list);
        }
        return list;
    }

    public List<String> removeKey(String key) {
        List<String> list = loadFavoriteKeys();
        list.remove(key);
        saveFavoriteKeys(list);
        return list;
    }

    public List<String> reorderKey(String key, int newIndex) {
        List<String> list = loadFavoriteKeys();
        int oldIndex = list.indexOf(key);
        if (oldIndex < 0) return list;
        list.remove(oldIndex);
        int clamped = Math.max(0, Math.min(newIndex, list.size()));
        list.add(clamped, key);
        saveFavoriteKeys(list);
        return list;
    }

    // ── Dock ──────────────────────────────────────────────────────────

    public List<String> loadDockKeys() {
        return loadKeyList(KEY_DOCK);
    }

    public void saveDockKeys(List<String> entries) {
        saveKeyList(KEY_DOCK, entries);
    }

    public Map<String, String> loadDockLongPressActions() {
        Map<String, String> actions = new HashMap<>();
        try {
            JSONObject object = new JSONObject(prefs.getString(KEY_DOCK_LONG_PRESS, "{}"));
            JSONArray entries = object.names();
            if (entries == null) return actions;
            for (int i = 0; i < entries.length(); i++) {
                String entry = entries.optString(i, "");
                String action = object.optString(entry, "").trim();
                if (!entry.isEmpty() && !action.isEmpty()) actions.put(entry, action);
            }
        } catch (Exception ignored) {
            // Invalid persisted mappings are treated as no custom actions.
        }
        return actions;
    }

    public void saveDockLongPressActions(Map<String, String> actions) {
        JSONObject object = new JSONObject();
        if (actions != null) {
            for (Map.Entry<String, String> action : actions.entrySet()) {
                if (action.getKey() != null && !action.getKey().isEmpty()
                        && action.getValue() != null && !action.getValue().trim().isEmpty()) {
                    try {
                        object.put(action.getKey(), action.getValue().trim());
                    } catch (Exception ignored) {
                        // Skip malformed mappings rather than blocking config application.
                    }
                }
            }
        }
        prefs.edit().putString(KEY_DOCK_LONG_PRESS, object.toString()).apply();
    }

    // ── Icon pages ────────────────────────────────────────────────────

    public static String pageListKey(String pageId) {
        return "0".equals(pageId) ? "icons" : "icons:" + pageId;
    }

    public List<String> loadPageIds() {
        List<String> ids = loadKeyList(KEY_PAGES);
        if (ids.isEmpty()) ids.add("0");
        return ids;
    }

    public String loadPageName(String pageId) {
        return prefs.getString("pagename:" + pageId, "0".equals(pageId) ? "Apps" : "Page");
    }

    public void savePageName(String pageId, String name) {
        prefs.edit().putString("pagename:" + pageId, name).apply();
    }

    public void savePageOrder(List<String> pageIds) {
        saveKeyList(KEY_PAGES, pageIds);
    }

    public void deletePageData(String pageId, List<String> remainingIds) {
        prefs.edit()
                .putString(KEY_PAGES, String.join("\n", remainingIds))
                .remove(pageListKey(pageId))
                .remove("pagename:" + pageId)
                .apply();
    }
}
