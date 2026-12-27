package app.hereisswapnil.dot.feature.home.data.config;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import app.hereisswapnil.dot.Configs;
import app.hereisswapnil.dot.core.config.AppKeyResolver;
import app.hereisswapnil.dot.core.config.ConfigSection;
import app.hereisswapnil.dot.core.config.ConfigValues;
import app.hereisswapnil.dot.feature.home.data.datasource.HomeLocalDataSource;
import app.hereisswapnil.dot.feature.home.data.datasource.ShortcutDataSource;

/**
 * Home feature's slice of the launcher config (favourites, dock, icon pages).
 */
public final class FavoritesConfigSection implements ConfigSection {

    @Override
    public String sectionKey() { return "home"; }

    @Override
    public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) {
        ConfigValues.expect(root, "home", JSONObject.class);
        ConfigValues.expect(root, "dock", JSONArray.class);
        ConfigValues.expect(root.optJSONObject("home"), "dock", JSONArray.class);
        ConfigValues.expect(root, "pages", JSONObject.class, JSONArray.class);
        ConfigValues.expect(root, "icon_pages", JSONArray.class);
        AppKeyResolver resolver = new AppKeyResolver(ctx);
        parseFavorites(root, ed, resolver);
        parseDock(root, ed, ctx, resolver);
        parseDockLongPress(root, ed);
        parsePages(root, ed, resolver);
    }

    @Override
    public JSONObject export(Context ctx) {
        HomeLocalDataSource ds = new HomeLocalDataSource(ctx);
        AppKeyResolver resolver = new AppKeyResolver(ctx);
        JSONObject out = new JSONObject();
        try {
            JSONArray favArr = new JSONArray();
            for (String k : ds.loadFavoriteKeys()) {
                favArr.put(resolver.toExportIdentifier(k));
            }
            out.put("favorites", favArr);

            JSONArray dockArr = new JSONArray();
            for (String d : ds.loadDockKeys()) {
                dockArr.put(d);
            }
            out.put("dock", dockArr);

            JSONObject longPress = new JSONObject();
            for (java.util.Map.Entry<String, String> action : ds.loadDockLongPressActions().entrySet()) {
                longPress.put(action.getKey(), action.getValue());
            }
            if (longPress.length() > 0) out.put("dock_long_press", longPress);

            JSONArray pagesArr = new JSONArray();
            for (String pid : ds.loadPageIds()) {
                JSONObject page = new JSONObject();
                page.put("id", pid);
                page.put("name", ds.loadPageName(pid));
                JSONArray appArr = new JSONArray();
                for (String k : ds.loadKeyList(HomeLocalDataSource.pageListKey(pid))) {
                    appArr.put(resolver.toExportIdentifier(k));
                }
                page.put("apps", appArr);
                pagesArr.put(page);
            }
            out.put("pages", pagesArr);
        } catch (Exception e) { throw new IllegalStateException("Incomplete export", e); }
        return out;
    }

    private static void parseFavorites(JSONObject root, SharedPreferences.Editor ed, AppKeyResolver resolver) {
        JSONArray favs = ConfigValues.strings(root, "favorites");
        if (favs == null) {
            JSONObject home = root.optJSONObject("home");
            if (home != null) favs = ConfigValues.strings(home, "favorites");
        }
        if (favs == null) return;

        List<String> keys = new ArrayList<>();
        for (int i = 0; i < favs.length(); i++) {
            String k = resolver.resolveAppKey(favs.optString(i, "").trim());
            if (k == null) ConfigValues.warn(ed,"Unavailable favorite " + favs.optString(i));
            else if (keys.contains(k)) ConfigValues.warn(ed,"Duplicate favorite " + favs.optString(i));
            else keys.add(k);
        }
        if (keys.size() > Configs.MAX_FAVORITES) ConfigValues.warn(ed,"Only the first " + Configs.MAX_FAVORITES + " entries will fit");
        if (keys.size() > Configs.MAX_FAVORITES) keys = keys.subList(0, Configs.MAX_FAVORITES);
        ed.putString(HomeLocalDataSource.KEY_FAVORITES, String.join("\n", keys));
    }

    private static void parseDock(JSONObject root, SharedPreferences.Editor ed, Context ctx, AppKeyResolver resolver) {
        JSONArray dock = root.optJSONArray("dock");
        if (dock == null) {
            JSONObject home = root.optJSONObject("home");
            if (home != null) dock = home.optJSONArray("dock");
        }
        if (dock == null) return;

        List<String> entries = new ArrayList<>();
        for (int i = 0; i < dock.length(); i++) {
            int count = entries.size();
            Object obj = dock.opt(i);
            if (obj instanceof String) {
                String item = ((String) obj).trim();
                if (ShortcutDataSource.isShortcut(item)) {
                    String[] fields = item.split("\t", -1);
                    if (fields.length != 3 || item.contains("\n") || fields[0].isEmpty()
                            || fields[1].isEmpty() || !fields[2].matches("[0-9]+"))
                        throw new IllegalArgumentException("Invalid shortcut");
                    Long.parseLong(fields[2]);
                    entries.add(item);
                } else if (item.contains("::")) {
                    String[] pp = item.split("::", 2);
                    String entry = resolveShortcutEntry(ctx, pp[0], pp[1]);
                    if (entry != null) entries.add(entry);
                } else {
                    String k = resolver.resolveAppKey(item);
                    if (k != null) entries.add(k);
                }
            } else if (obj instanceof JSONObject) {
                JSONObject d = (JSONObject) obj;
                String type = d.optString("type", "app");
                String pkg  = d.optString("package", "").trim();
                if (pkg.isEmpty()) throw new IllegalArgumentException("Missing package at dock[" + i + "]");
                if ("shortcut".equalsIgnoreCase(type)) {
                    String entry = resolveShortcutEntry(ctx, pkg, d.optString("shortcut_id", "").trim());
                    if (entry != null) entries.add(entry);
                } else {
                    String k = resolver.resolveAppKey(pkg);
                    if (k != null) entries.add(k);
                }
            } else {
                throw new IllegalArgumentException("Invalid dock entry at index " + i);
            }
            if (entries.size() == count) ConfigValues.warn(ed,"Unavailable dock entry " + (i + 1));
        }
        if (entries.size() > Configs.MAX_DOCK) ConfigValues.warn(ed,"Only the first " + Configs.MAX_DOCK + " entries will fit");
        if (entries.size() > Configs.MAX_DOCK) entries = entries.subList(0, Configs.MAX_DOCK);
        ed.putString(HomeLocalDataSource.KEY_DOCK, String.join("\n", entries));
    }

    private static void parsePages(JSONObject root, SharedPreferences.Editor ed, AppKeyResolver resolver) {
        JSONArray pagesArray = root.optJSONArray("pages");
        if (pagesArray == null) {
            JSONObject pObj = root.optJSONObject("pages");
            if (pObj != null) {
                pagesArray = pObj.optJSONArray("pages_right_of_home");
                if (pagesArray == null) pagesArray = pObj.optJSONArray("icon_pages");
            }
        }
        if (pagesArray == null) pagesArray = root.optJSONArray("icon_pages");
        if (pagesArray == null) return;

        List<String> pageIds = new ArrayList<>();
        for (int i = 0; i < pagesArray.length(); i++) {
            JSONObject p = pagesArray.optJSONObject(i);
            if (p == null) throw new IllegalArgumentException("Invalid page at index " + i);
            String pid = p.optString("id", "").trim();
            if (pid.isEmpty()) pid = (i == 0) ? "0" : Long.toString(System.currentTimeMillis() + i, 36);
            String name = p.optString("name", p.optString("title", "Page")).trim();
            if (pageIds.contains(pid) || pid.contains("\n")) throw new IllegalArgumentException("Invalid or duplicate page id");
            pageIds.add(pid);
            ed.putString("pagename:" + pid, name);

            JSONArray apps = ConfigValues.strings(p, "apps");
            List<String> pageKeys = new ArrayList<>();
            if (apps != null) {
                for (int j = 0; j < apps.length(); j++) {
                    String k = resolver.resolveAppKey(apps.optString(j, "").trim());
                    if (k == null) ConfigValues.warn(ed,"Unavailable on " + name + " · " + apps.optString(j));
                    else if (pageKeys.contains(k)) ConfigValues.warn(ed,"Duplicate on " + name);
                    else pageKeys.add(k);
                }
            }
            if (pageKeys.size() > Configs.MAX_ICONS_PER_PAGE) ConfigValues.warn(ed,"Only the first " + Configs.MAX_ICONS_PER_PAGE + " entries will fit");
            if (pageKeys.size() > Configs.MAX_ICONS_PER_PAGE) {
                pageKeys = pageKeys.subList(0, Configs.MAX_ICONS_PER_PAGE);
            }
            ed.putString(HomeLocalDataSource.pageListKey(pid), String.join("\n", pageKeys));
        }
        if (!pageIds.isEmpty()) ed.putString(HomeLocalDataSource.KEY_PAGES, String.join("\n", pageIds));
    }

    private static void parseDockLongPress(JSONObject root, SharedPreferences.Editor ed) {
        JSONObject mappings = root.optJSONObject("dock_long_press");
        if (mappings == null) {
            JSONObject home = root.optJSONObject("home");
            if (home != null) mappings = home.optJSONObject("dock_long_press");
        }
        if (mappings == null) return;

        JSONObject valid = new JSONObject();
        Iterator<String> keys = mappings.keys();
        while (keys.hasNext()) {
            String entry = keys.next();
            String action = mappings.optString(entry, "").trim();
            if (entry.trim().isEmpty() || action.isEmpty()) {
                ConfigValues.warn(ed, "Invalid dock long-press mapping");
                continue;
            }
            try {
                valid.put(entry, action);
            } catch (Exception ignored) {
                ConfigValues.warn(ed, "Invalid dock long-press mapping");
            }
        }
        ed.putString(HomeLocalDataSource.KEY_DOCK_LONG_PRESS, valid.toString());
    }

    private static String resolveShortcutEntry(Context ctx, String pkg, String shortcutId) {
        for (ShortcutInfo s : ShortcutDataSource.forApp(ctx, pkg, android.os.Process.myUserHandle())) {
            if (shortcutId.equals(s.getId())) return ShortcutDataSource.entry(s, ctx);
        }
        return null;
    }
}
