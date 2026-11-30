package app.hereisswapnil.dot;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.os.Process;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Declarative configuration manager for Dot Launcher.
 * Parses, validates, applies, and exports setup using native Android org.json.
 * Supports both clean flat configs and nested structures, with automatic
 * comment-stripping.
 */
public final class ConfigManager {
    static final String TAG = "DotConfig";

    public static boolean applyFile(Context c, File file) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null)
                sb.append(line).append('\n');
            return apply(c, sb.toString());
        } catch (Exception e) {
            Log.e(TAG, "Failed reading config file: " + file.getAbsolutePath(), e);
            return false;
        }
    }

    public static boolean apply(Context c, String jsonStr) {
        try {
            String clean = stripComments(jsonStr);
            JSONObject root = new JSONObject(clean);
            return apply(c, root);
        } catch (Exception e) {
            Log.e(TAG, "Invalid config JSON", e);
            return false;
        }
    }

    public static boolean apply(Context c, JSONObject root) {
        try {
            SharedPreferences p = App.prefs(c);
            SharedPreferences.Editor ed = p.edit();

            // Index installed apps
            List<App> installed = App.load(c);
            Map<String, String> keyByPkg = new HashMap<>();
            Map<String, App> appByKey = new HashMap<>();
            for (App a : installed) {
                keyByPkg.putIfAbsent(a.pkg, a.key);
                appByKey.put(a.key, a);
            }

            // 1. Theme & Colors (supports "theme": "dark" | "light" | "black" | "#121212")
            int themeIdx = Configs.THEME_DARK;
            int themeColor = Configs.COLOR_DARK_BG;

            Object themeVal = root.has("theme") ? root.get("theme") : null;
            if (themeVal == null && root.has("appearance")) {
                themeVal = root.optJSONObject("appearance") != null ? root.optJSONObject("appearance").opt("theme")
                        : null;
            }

            if (themeVal != null) {
                if (themeVal instanceof Number) {
                    themeIdx = Math.max(0, Math.min(2, ((Number) themeVal).intValue()));
                    ed.putInt("theme", themeIdx);
                    ed.putBoolean("customColorsEnabled", false);
                    themeColor = Configs.THEME_COLORS[themeIdx][0];
                } else if (themeVal instanceof String) {
                    String s = ((String) themeVal).trim();
                    if (s.startsWith("#")) {
                        // Custom hex background theme
                        ed.putBoolean("customColorsEnabled", true);
                        ed.putString("customBgHex", s);
                        try {
                            themeColor = (int) Long.parseLong(s.replace("#", ""), 16) | 0xFF000000;
                        } catch (Exception ignored) {
                        }
                    } else {
                        themeIdx = Configs.parseTheme(s, Configs.THEME_DARK);
                        ed.putInt("theme", themeIdx);
                        ed.putBoolean("customColorsEnabled", false);
                        themeColor = Configs.THEME_COLORS[themeIdx][0];
                    }
                }
            }

            // Optional direct background & foreground overrides
            if (root.has("background")) {
                String bg = root.optString("background");
                ed.putBoolean("customColorsEnabled", true);
                ed.putString("customBgHex", bg);
                try {
                    themeColor = (int) Long.parseLong(bg.replace("#", ""), 16) | 0xFF000000;
                } catch (Exception ignored) {
                }
            }
            if (root.has("foreground")) {
                ed.putBoolean("customColorsEnabled", true);
                ed.putString("customFgHex", root.optString("foreground"));
            }

            // Check nested custom_colors if present
            JSONObject appearance = root.optJSONObject("appearance");
            if (appearance != null && appearance.has("custom_colors")) {
                JSONObject cc = appearance.optJSONObject("custom_colors");
                if (cc != null && cc.optBoolean("enabled", false)) {
                    ed.putBoolean("customColorsEnabled", true);
                    if (cc.has("background_hex")) {
                        String bg = cc.optString("background_hex");
                        ed.putString("customBgHex", bg);
                        try {
                            themeColor = (int) Long.parseLong(bg.replace("#", ""), 16) | 0xFF000000;
                        } catch (Exception ignored) {
                        }
                    }
                    if (cc.has("foreground_hex"))
                        ed.putString("customFgHex", cc.optString("foreground_hex"));
                }
            }

            // 2. Wallpaper mode
            if (root.has("wallpaper")) {
                ed.putBoolean("wallpaper", root.optBoolean("wallpaper", true));
            } else if (appearance != null && appearance.has("wallpaper_mode")) {
                ed.putBoolean("wallpaper", appearance.optBoolean("wallpaper_mode", true));
            }

            boolean matchWall = root.optBoolean("match_system_wallpaper", false)
                    || (appearance != null && appearance.optBoolean("match_system_wallpaper", false));
            ed.putBoolean("matchSystemWallpaper", matchWall);
            if (matchWall) {
                final int colorToSet = themeColor;
                new Thread(() -> {
                    try {
                        Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                        b.eraseColor(colorToSet);
                        WallpaperManager.getInstance(c).setBitmap(b, null, true,
                                WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                        Log.i(TAG, "Wallpaper updated to color: " + Integer.toHexString(colorToSet));
                    } catch (Exception ex) {
                        Log.w(TAG, "Failed setting system wallpaper", ex);
                    }
                }).start();
            }

            // 3. Typography & Sizing
            Object fontVal = root.has("font_scale") ? root.get("font_scale") : null;
            if (fontVal == null && appearance != null)
                fontVal = appearance.opt("font_scale");
            if (fontVal != null) {
                if (fontVal instanceof Number) {
                    ed.putInt("font", Math.max(0, Math.min(2, ((Number) fontVal).intValue())));
                } else if (fontVal instanceof String) {
                    ed.putInt("font", Configs.parseFontScale((String) fontVal, 1));
                }
            }

            String alignVal = root.has("alignment") ? root.optString("alignment")
                    : (appearance != null ? appearance.optString("alignment") : null);
            if (alignVal != null) {
                ed.putInt("align", Configs.parseAlignment(alignVal, Configs.ALIGN_LEFT));
            }

            // Icon styling (optional)
            if (root.has("icon_saturation"))
                ed.putFloat("iconSaturation",
                        (float) root.optDouble("icon_saturation", Configs.DEFAULT_ICON_SATURATION));
            if (root.has("icon_alpha"))
                ed.putFloat("iconAlpha", (float) root.optDouble("icon_alpha", Configs.DEFAULT_ICON_ALPHA));
            if (appearance != null && appearance.has("icon_styling")) {
                JSONObject is = appearance.optJSONObject("icon_styling");
                if (is != null) {
                    if (is.has("saturation"))
                        ed.putFloat("iconSaturation",
                                (float) is.optDouble("saturation", Configs.DEFAULT_ICON_SATURATION));
                    if (is.has("alpha"))
                        ed.putFloat("iconAlpha", (float) is.optDouble("alpha", Configs.DEFAULT_ICON_ALPHA));
                }
            }

            // 4. Clock & Date (simplified: "clock": "12h" | "24h" | "off", "date": "full" |
            // "short" | "off")
            if (root.has("clock")) {
                Object clk = root.get("clock");
                if (clk instanceof Boolean) {
                    ed.putBoolean("showClock", (Boolean) clk);
                } else if (clk instanceof String) {
                    String s = ((String) clk).trim().toLowerCase();
                    if (s.equals("off") || s.equals("hidden") || s.equals("none")) {
                        ed.putBoolean("showClock", false);
                    } else {
                        ed.putBoolean("showClock", true);
                        String fmt = Configs.resolveClockFormat(s);
                        ed.putString("clockFormat12", fmt);
                        ed.putString("clockFormat24", fmt);
                    }
                }
            }

            if (root.has("date")) {
                Object dt = root.get("date");
                if (dt instanceof Boolean) {
                    ed.putBoolean("showDate", (Boolean) dt);
                } else if (dt instanceof String) {
                    String s = ((String) dt).trim().toLowerCase();
                    if (s.equals("off") || s.equals("hidden") || s.equals("none")) {
                        ed.putBoolean("showDate", false);
                    } else {
                        ed.putBoolean("showDate", true);
                        ed.putString("dateFormat", Configs.resolveDateFormat(s));
                    }
                }
            }

            // Backward compatibility for nested clock_and_date
            JSONObject clockAndDate = root.optJSONObject("clock_and_date");
            if (clockAndDate != null) {
                if (clockAndDate.has("show_clock"))
                    ed.putBoolean("showClock", clockAndDate.optBoolean("show_clock", true));
                if (clockAndDate.has("clock_format_12h"))
                    ed.putString("clockFormat12", clockAndDate.optString("clock_format_12h", Configs.CLOCK_12H));
                if (clockAndDate.has("clock_format_24h"))
                    ed.putString("clockFormat24", clockAndDate.optString("clock_format_24h", Configs.CLOCK_24H));
                if (clockAndDate.has("show_date"))
                    ed.putBoolean("showDate", clockAndDate.optBoolean("show_date", true));
                if (clockAndDate.has("date_format"))
                    ed.putString("dateFormat", clockAndDate.optString("date_format", Configs.DATE_FULL));
            }

            // 5. Digital Wellbeing (Screen time & Mindful delay)
            if (root.has("screen_time")) {
                ed.putBoolean("screentime", root.optBoolean("screen_time", true));
            } else if (root.has("show_screentime")) {
                ed.putBoolean("screentime", root.optBoolean("show_screentime", true));
            }

            // Gestures: double-tap to lock, double back tap, swipe gestures
            if (root.has("double_tap_to_lock")) {
                boolean dtLock = root.optBoolean("double_tap_to_lock", true);
                ed.putString("gestureDoubleTap", dtLock ? "lock_screen" : "none");
            }
            if (root.has("double_back_tap")) {
                Object btVal = root.get("double_back_tap");
                if (btVal instanceof Boolean) {
                    ed.putString("gestureBackTap", ((Boolean) btVal) ? "screenshot" : "none");
                } else if (btVal instanceof String) {
                    ed.putString("gestureBackTap", ((String) btVal).trim());
                }
            } else if (root.has("back_tap")) {
                Object btVal = root.get("back_tap");
                if (btVal instanceof Boolean) {
                    ed.putString("gestureBackTap", ((Boolean) btVal) ? "screenshot" : "none");
                } else if (btVal instanceof String) {
                    ed.putString("gestureBackTap", ((String) btVal).trim());
                }
            }
            if (root.has("gestures")) {
                JSONObject g = root.optJSONObject("gestures");
                if (g != null) {
                    if (g.has("double_tap")) {
                        Object dt = g.get("double_tap");
                        if (dt instanceof Boolean) {
                            ed.putString("gestureDoubleTap", ((Boolean) dt) ? "lock_screen" : "none");
                        } else {
                            ed.putString("gestureDoubleTap", g.optString("double_tap", "lock_screen"));
                        }
                    }
                    if (g.has("double_back_tap")) {
                        Object bt = g.get("double_back_tap");
                        if (bt instanceof Boolean) {
                            ed.putString("gestureBackTap", ((Boolean) bt) ? "screenshot" : "none");
                        } else {
                            ed.putString("gestureBackTap", g.optString("double_back_tap", "none"));
                        }
                    } else if (g.has("back_tap")) {
                        Object bt = g.get("back_tap");
                        if (bt instanceof Boolean) {
                            ed.putString("gestureBackTap", ((Boolean) bt) ? "screenshot" : "none");
                        } else {
                            ed.putString("gestureBackTap", g.optString("back_tap", "none"));
                        }
                    }
                    if (g.has("swipe_down")) {
                        Object sd = g.get("swipe_down");
                        if (sd instanceof Boolean) {
                            ed.putString("gestureSwipeDown", ((Boolean) sd) ? "notification_shade" : "none");
                        } else {
                            ed.putString("gestureSwipeDown", g.optString("swipe_down", "notification_shade"));
                        }
                    }
                    if (g.has("swipe_up")) {
                        Object su = g.get("swipe_up");
                        if (su instanceof Boolean) {
                            ed.putString("gestureSwipeUp", ((Boolean) su) ? "app_drawer" : "none");
                        } else {
                            ed.putString("gestureSwipeUp", g.optString("swipe_up", "app_drawer"));
                        }
                    }
                }
            }

            if (root.has("delay_seconds")) {
                ed.putInt("delaySec", root.optInt("delay_seconds", Configs.DELAY_MEDIUM));
            }
            if (root.has("strict_delay")) {
                ed.putBoolean("strictDelay", root.optBoolean("strict_delay", false));
            }
            if (root.has("delayed_apps")) {
                JSONArray delayed = root.optJSONArray("delayed_apps");
                if (delayed != null) {
                    Set<String> delayedSet = new HashSet<>();
                    for (int i = 0; i < delayed.length(); i++) {
                        String item = delayed.optString(i, "").trim();
                        String k = resolveAppKey(item, keyByPkg, appByKey);
                        if (k != null)
                            delayedSet.add(k);
                    }
                    ed.putStringSet("delayed", delayedSet);
                }
            }

            // Backward compatibility for nested digital_wellbeing
            JSONObject wellbeing = root.optJSONObject("digital_wellbeing");
            if (wellbeing != null) {
                if (wellbeing.has("show_screentime"))
                    ed.putBoolean("screentime", wellbeing.optBoolean("show_screentime", true));
                JSONObject mindful = wellbeing.optJSONObject("mindful_delay");
                if (mindful != null) {
                    if (mindful.has("duration_seconds"))
                        ed.putInt("delaySec", mindful.optInt("duration_seconds", Configs.DELAY_MEDIUM));
                    if (mindful.has("strict_mode"))
                        ed.putBoolean("strictDelay", mindful.optBoolean("strict_mode", false));
                    JSONArray delayed = mindful.optJSONArray("delayed_apps");
                    if (delayed != null) {
                        Set<String> delayedSet = new HashSet<>();
                        for (int i = 0; i < delayed.length(); i++) {
                            String item = delayed.optString(i, "").trim();
                            String k = resolveAppKey(item, keyByPkg, appByKey);
                            if (k != null)
                                delayedSet.add(k);
                        }
                        ed.putStringSet("delayed", delayedSet);
                    }
                }
            }

            // 6. Bluetooth Zap (devices to connect on Zap click)
            Object zapVal = root.has("zap_bluetooth") ? root.get("zap_bluetooth")
                    : (root.has("zap_devices") ? root.get("zap_devices") : null);

            if (zapVal instanceof Boolean) {
                boolean en = (Boolean) zapVal;
                ed.putBoolean("zapEnabled", en);
                if (!en)
                    ed.putString("zapTargets", "");
            } else if (zapVal instanceof JSONArray) {
                JSONArray zapTargets = (JSONArray) zapVal;
                List<String> list = new ArrayList<>();
                for (int i = 0; i < zapTargets.length(); i++) {
                    String t = zapTargets.optString(i, "").trim();
                    if (!t.isEmpty())
                        list.add(t);
                }
                ed.putString("zapTargets", String.join(",", list));
                ed.putBoolean("zapEnabled", !list.isEmpty());
            } else if (root.has("bluetooth")) {
                JSONObject bt = root.optJSONObject("bluetooth");
                if (bt != null) {
                    if (bt.has("zap_enabled"))
                        ed.putBoolean("zapEnabled", bt.optBoolean("zap_enabled", true));
                    if (bt.has("prefer_last_connected"))
                        ed.putBoolean("zapPreferLast", bt.optBoolean("prefer_last_connected", true));
                    JSONArray zapTargets = bt.optJSONArray("target_devices");
                    if (zapTargets != null) {
                        List<String> list = new ArrayList<>();
                        for (int i = 0; i < zapTargets.length(); i++) {
                            String t = zapTargets.optString(i, "").trim();
                            if (!t.isEmpty())
                                list.add(t);
                        }
                        ed.putString("zapTargets", String.join(",", list));
                    }
                }
            }

            // 7. Delivery Tracking (simplified: boolean or array of packages)
            Object dt = root.has("delivery_tracking") ? root.get("delivery_tracking") : null;
            if (dt instanceof Boolean) {
                ed.putBoolean("deliveryEnabled", (Boolean) dt);
                if ((Boolean) dt)
                    ed.putStringSet("orderPackages", new HashSet<>(Configs.DEFAULT_DELIVERY_PACKAGES));
            } else if (dt instanceof JSONArray) {
                JSONArray arr = (JSONArray) dt;
                Set<String> pkgs = new HashSet<>();
                for (int i = 0; i < arr.length(); i++) {
                    String s = arr.optString(i, "").trim();
                    if (!s.isEmpty())
                        pkgs.add(s);
                }
                ed.putBoolean("deliveryEnabled", true);
                ed.putStringSet("orderPackages", pkgs);
            } else if (dt instanceof JSONObject) {
                JSONObject dObj = (JSONObject) dt;
                ed.putBoolean("deliveryEnabled", dObj.optBoolean("enabled", true));
                JSONArray arr = dObj.optJSONArray("monitored_packages");
                if (arr != null) {
                    Set<String> pkgs = new HashSet<>();
                    for (int i = 0; i < arr.length(); i++) {
                        String s = arr.optString(i, "").trim();
                        if (!s.isEmpty())
                            pkgs.add(s);
                    }
                    ed.putStringSet("orderPackages", pkgs);
                }
            }

            // 8. Home Favorites
            JSONArray favs = root.has("favorites") ? root.optJSONArray("favorites") : null;
            if (favs == null && root.has("home")) {
                JSONObject h = root.optJSONObject("home");
                if (h != null)
                    favs = h.optJSONArray("favorites");
            }
            if (favs != null) {
                List<String> favKeys = new ArrayList<>();
                for (int i = 0; i < favs.length(); i++) {
                    String item = favs.optString(i, "").trim();
                    String k = resolveAppKey(item, keyByPkg, appByKey);
                    if (k != null && !favKeys.contains(k))
                        favKeys.add(k);
                }
                if (favKeys.size() > Configs.MAX_FAVORITES)
                    favKeys = favKeys.subList(0, Configs.MAX_FAVORITES);
                ed.putString("favs", String.join("\n", favKeys));
            }

            // 9. Dock
            JSONArray dock = root.has("dock") ? root.optJSONArray("dock") : null;
            if (dock == null && root.has("home")) {
                JSONObject h = root.optJSONObject("home");
                if (h != null)
                    dock = h.optJSONArray("dock");
            }
            if (dock != null) {
                List<String> dockEntries = new ArrayList<>();
                for (int i = 0; i < dock.length(); i++) {
                    Object obj = dock.get(i);
                    if (obj instanceof String) {
                        String item = ((String) obj).trim();
                        if (Dock.isShortcut(item)) {
                            dockEntries.add(item);
                        } else if (item.contains("::")) {
                            String[] pp = item.split("::", 2);
                            String entry = resolveShortcutEntry(c, pp[0], pp[1]);
                            if (entry != null)
                                dockEntries.add(entry);
                        } else {
                            String k = resolveAppKey(item, keyByPkg, appByKey);
                            if (k != null)
                                dockEntries.add(k);
                        }
                    } else if (obj instanceof JSONObject) {
                        JSONObject d = (JSONObject) obj;
                        String type = d.optString("type", "app");
                        String pkg = d.optString("package", "").trim();
                        if ("shortcut".equalsIgnoreCase(type)) {
                            String shortcutId = d.optString("shortcut_id", "").trim();
                            String entry = resolveShortcutEntry(c, pkg, shortcutId);
                            if (entry != null)
                                dockEntries.add(entry);
                        } else {
                            String k = resolveAppKey(pkg, keyByPkg, appByKey);
                            if (k != null)
                                dockEntries.add(k);
                        }
                    }
                }
                if (dockEntries.size() > Configs.MAX_DOCK) {
                    dockEntries = dockEntries.subList(0, Configs.MAX_DOCK);
                }
                ed.putString("dock", String.join("\n", dockEntries));
            }

            // 10. Pages (simplified array of {"name": "...", "apps": [...]})
            JSONArray pagesArray = root.has("pages") && root.optJSONArray("pages") != null ? root.optJSONArray("pages")
                    : null;
            if (pagesArray == null && root.has("pages") && root.optJSONObject("pages") != null) {
                pagesArray = root.optJSONObject("pages").optJSONArray("pages_right_of_home");
                if (pagesArray == null)
                    pagesArray = root.optJSONObject("pages").optJSONArray("icon_pages");
            }
            if (pagesArray == null && root.has("icon_pages")) {
                pagesArray = root.optJSONArray("icon_pages");
            }

            if (pagesArray != null) {
                List<String> pageIds = new ArrayList<>();
                for (int i = 0; i < pagesArray.length(); i++) {
                    JSONObject pObj = pagesArray.optJSONObject(i);
                    if (pObj == null)
                        continue;
                    String pid = pObj.optString("id", "").trim();
                    if (pid.isEmpty()) {
                        pid = (i == 0) ? "0" : Long.toString(System.currentTimeMillis() + i, 36);
                    }
                    String title = pObj.optString("name", pObj.optString("title", "Page")).trim();
                    pageIds.add(pid);
                    ed.putString("pagename:" + pid, title);

                    JSONArray apps = pObj.optJSONArray("apps");
                    List<String> pageKeys = new ArrayList<>();
                    if (apps != null) {
                        for (int j = 0; j < apps.length(); j++) {
                            String item = apps.optString(j, "").trim();
                            String k = resolveAppKey(item, keyByPkg, appByKey);
                            if (k != null && !pageKeys.contains(k))
                                pageKeys.add(k);
                        }
                    }
                    if (pageKeys.size() > Configs.MAX_ICONS_PER_PAGE) {
                        pageKeys = pageKeys.subList(0, Configs.MAX_ICONS_PER_PAGE);
                    }
                    ed.putString(App.listKey(pid), String.join("\n", pageKeys));
                }
                if (!pageIds.isEmpty()) {
                    ed.putString("pages", String.join("\n", pageIds));
                }
            }

            // 11. Hidden Apps
            JSONArray hidden = root.has("hidden_apps") ? root.optJSONArray("hidden_apps") : null;
            if (hidden == null && root.has("app_drawer")) {
                JSONObject dr = root.optJSONObject("app_drawer");
                if (dr != null)
                    hidden = dr.optJSONArray("hidden_apps");
            }
            if (hidden != null) {
                Set<String> hiddenSet = new HashSet<>();
                for (int i = 0; i < hidden.length(); i++) {
                    String item = hidden.optString(i, "").trim();
                    String k = resolveAppKey(item, keyByPkg, appByKey);
                    if (k != null)
                        hiddenSet.add(k);
                }
                ed.putStringSet("hidden", hiddenSet);
            }

            // 12. Custom Labels
            JSONObject labels = root.has("custom_labels") ? root.optJSONObject("custom_labels") : null;
            if (labels == null && root.has("app_drawer")) {
                JSONObject dr = root.optJSONObject("app_drawer");
                if (dr != null)
                    labels = dr.optJSONObject("custom_labels");
            }
            if (labels != null) {
                for (String prefKey : p.getAll().keySet()) {
                    if (prefKey.startsWith("label:"))
                        ed.remove(prefKey);
                }
                for (Iterator<String> it = labels.keys(); it.hasNext();) {
                    String pkgOrKey = it.next();
                    String customLabel = labels.optString(pkgOrKey, "").trim();
                    String k = resolveAppKey(pkgOrKey, keyByPkg, appByKey);
                    if (k != null && !customLabel.isEmpty()) {
                        ed.putString("label:" + k, customLabel);
                    }
                }
            }

            // Commit all changes atomically
            ed.apply();
            Log.i(TAG, "Config successfully applied to SharedPreferences");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed applying config to preferences", e);
            return false;
        }
    }

    public static JSONObject export(Context c) {
        try {
            SharedPreferences p = App.prefs(c);
            JSONObject root = new JSONObject();

            List<App> installed = App.load(c);
            Map<String, String> pkgByKey = new HashMap<>();
            for (App a : installed)
                pkgByKey.put(a.key, a.pkg);

            // 1. Theme & Appearance
            if (p.getBoolean("customColorsEnabled", false)) {
                root.put("theme", p.getString("customBgHex", "#121212"));
            } else {
                int themeIdx = p.getInt("theme", 0);
                root.put("theme", themeIdx == 1 ? "light" : (themeIdx == 2 ? "black" : "dark"));
            }
            root.put("wallpaper", p.getBoolean("wallpaper", false));
            if (p.getBoolean("matchSystemWallpaper", false)) {
                root.put("match_system_wallpaper", true);
            }
            int fontIdx = p.getInt("font", 1);
            root.put("font_scale", fontIdx == 0 ? "small" : (fontIdx == 2 ? "large" : "medium"));
            int alignIdx = p.getInt("align", 0);
            root.put("alignment", alignIdx == 1 ? "center" : (alignIdx == 2 ? "right" : "left"));

            // 2. Clock & Date
            boolean showClock = p.getBoolean("showClock", true);
            String clkFmt = p.getString("clockFormat12", Configs.CLOCK_12H);
            root.put("clock", !showClock ? "off" : (clkFmt.equals(Configs.CLOCK_24H) ? "24h" : "12h"));

            boolean showDate = p.getBoolean("showDate", true);
            String dtFmt = p.getString("dateFormat", Configs.DATE_FULL);
            root.put("date", !showDate ? "off" : (dtFmt.equals(Configs.DATE_SHORT) ? "short" : "full"));

            // 3. Digital Wellbeing
            root.put("screen_time", p.getBoolean("screentime", true));
            root.put("delay_seconds", p.getInt("delaySec", Configs.DELAY_SHORT));
            JSONArray delayedArr = new JSONArray();
            for (String k : App.set(p, "delayed")) {
                delayedArr.put(pkgByKey.getOrDefault(k, k.contains("/") ? k.substring(0, k.indexOf('/')) : k));
            }
            root.put("delayed_apps", delayedArr);
            // 4. Gestures
            JSONObject gesturesObj = new JSONObject();
            gesturesObj.put("double_tap", p.getString("gestureDoubleTap", "lock_screen"));
            gesturesObj.put("swipe_down", p.getString("gestureSwipeDown", "notification_shade"));
            gesturesObj.put("swipe_up", p.getString("gestureSwipeUp", "app_drawer"));
            gesturesObj.put("double_back_tap", p.getString("gestureBackTap", "none"));
            root.put("gestures", gesturesObj);

            // 4. Bluetooth Zap
            boolean zapEn = p.getBoolean("zapEnabled", true);
            String targets = p.getString("zapTargets", "");
            if (!zapEn) {
                root.put("zap_bluetooth", false);
            } else {
                JSONArray targetArr = new JSONArray();
                if (!targets.isEmpty()) {
                    for (String t : targets.split(","))
                        targetArr.put(t.trim());
                }
                root.put("zap_bluetooth", targetArr);
            }

            // 5. Delivery Tracking
            root.put("delivery_tracking", p.getBoolean("deliveryEnabled", true));

            // 6. Favorites
            JSONArray favArr = new JSONArray();
            for (String k : App.keys(p, "favs")) {
                favArr.put(pkgByKey.getOrDefault(k, k.contains("/") ? k.substring(0, k.indexOf('/')) : k));
            }
            root.put("favorites", favArr);

            // 7. Dock
            JSONArray dockArr = new JSONArray();
            for (String d : App.keys(p, "dock")) {
                if (Dock.isShortcut(d)) {
                    String[] parts = d.split("\t");
                    dockArr.put(parts[0] + "::" + parts[1]);
                } else {
                    dockArr.put(pkgByKey.getOrDefault(d, d.contains("/") ? d.substring(0, d.indexOf('/')) : d));
                }
            }
            root.put("dock", dockArr);

            // 8. Pages
            JSONArray pagesArr = new JSONArray();
            for (String pid : App.pages(p)) {
                JSONObject page = new JSONObject();
                page.put("name", App.pageName(p, pid));
                JSONArray appArr = new JSONArray();
                for (String k : App.keys(p, App.listKey(pid))) {
                    appArr.put(pkgByKey.getOrDefault(k, k.contains("/") ? k.substring(0, k.indexOf('/')) : k));
                }
                page.put("apps", appArr);
                pagesArr.put(page);
            }
            root.put("pages", pagesArr);

            // 9. Hidden Apps
            JSONArray hiddenArr = new JSONArray();
            for (String k : App.set(p, "hidden")) {
                hiddenArr.put(pkgByKey.getOrDefault(k, k.contains("/") ? k.substring(0, k.indexOf('/')) : k));
            }
            root.put("hidden_apps", hiddenArr);

            // 10. Custom Labels
            JSONObject labelObj = new JSONObject();
            for (App a : installed) {
                String lbl = p.getString("label:" + a.key, null);
                if (lbl != null) {
                    boolean isPrimary = a.key.endsWith("#0") || a.user.equals(Process.myUserHandle());
                    String exportKey = isPrimary ? a.pkg : (a.pkg + "#clone");
                    labelObj.put(exportKey, lbl);
                }
            }
            root.put("custom_labels", labelObj);

            return root;
        } catch (Exception e) {
            Log.e(TAG, "Failed exporting config", e);
            return new JSONObject();
        }
    }

    public static boolean exportFile(Context c, File file) {
        try {
            JSONObject root = export(c);
            if (file.getParentFile() != null && !file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed exporting config to file: " + file.getAbsolutePath(), e);
            return false;
        }
    }

    /**
     * Strips single line (//) and multi-line comments from JSON string.
     */
    public static String stripComments(String json) {
        if (json == null)
            return "";
        return json.replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("(?m)^\\s*//.*$", "");
    }

    private static String resolveAppKey(String identifier, Map<String, String> keyByPkg, Map<String, App> appByKey) {
        if (identifier == null || identifier.trim().isEmpty())
            return null;
        identifier = identifier.trim();

        // 1. Direct match with a full key (e.g. "com.whatsapp/com.whatsapp.Main#0" or
        // "#95")
        if (appByKey.containsKey(identifier))
            return identifier;

        // 2. Profile-qualified package: "com.whatsapp#clone", "com.whatsapp#dual",
        // "com.whatsapp#work", "com.whatsapp#95", "com.whatsapp#0"
        if (identifier.contains("#")) {
            String[] parts = identifier.split("#", 2);
            String targetPkg = parts[0].trim();
            String qualifier = parts[1].toLowerCase().trim();

            for (App a : appByKey.values()) {
                if (a.pkg.equalsIgnoreCase(targetPkg) || a.cn.flattenToString().equalsIgnoreCase(targetPkg)) {
                    String serial = a.key.contains("#") ? a.key.substring(a.key.lastIndexOf('#') + 1) : "0";
                    boolean isPrimary = "0".equals(serial) || a.user.equals(Process.myUserHandle());

                    if (isPrimary
                            && ("0".equals(qualifier) || "main".equals(qualifier) || "personal".equals(qualifier))) {
                        return a.key;
                    }
                    if (!isPrimary) {
                        if (qualifier.equals(serial))
                            return a.key;
                        if ("clone".equals(qualifier) || "dual".equals(qualifier) || "dual_app".equals(qualifier)) {
                            return a.key;
                        }
                        if ("work".equals(qualifier)) {
                            return a.key;
                        }
                    }
                }
            }
        }

        // 3. Plain package name: prefer the personal/primary profile app (serial 0)
        for (App a : appByKey.values()) {
            if (a.pkg.equalsIgnoreCase(identifier) && (a.key.endsWith("#0") || a.user.equals(Process.myUserHandle()))) {
                return a.key;
            }
        }

        // 4. Fallback to keyByPkg
        if (keyByPkg.containsKey(identifier))
            return keyByPkg.get(identifier);

        // 5. Try matching package if identifier is a component name
        if (identifier.contains("/")) {
            String pkg = identifier.substring(0, identifier.indexOf('/'));
            for (App a : appByKey.values()) {
                if (a.pkg.equalsIgnoreCase(pkg) && (a.key.endsWith("#0") || a.user.equals(Process.myUserHandle()))) {
                    return a.key;
                }
            }
            if (keyByPkg.containsKey(pkg))
                return keyByPkg.get(pkg);
        }

        return null;
    }

    private static String resolveShortcutEntry(Context c, String pkg, String shortcutId) {
        try {
            for (ShortcutInfo si : Dock.forApp(c, pkg, Process.myUserHandle())) {
                if (si.getId().equals(shortcutId)) {
                    return Dock.entry(si, c);
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
