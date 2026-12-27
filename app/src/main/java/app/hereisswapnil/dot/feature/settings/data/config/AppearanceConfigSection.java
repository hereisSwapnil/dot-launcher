package app.hereisswapnil.dot.feature.settings.data.config;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import java.io.IOException;
import java.util.Locale;

import org.json.JSONObject;

import app.hereisswapnil.dot.core.config.ConfigSection;
import app.hereisswapnil.dot.core.config.ConfigValues;
import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.preferences.PrefKeys;

/**
 * Settings feature's slice of the launcher config, driven by {@link PresetRegistry}.
 */
public final class AppearanceConfigSection implements ConfigSection {

    private static final String KEY_THEME                 = "theme";
    private static final String KEY_FONT                  = "font";
    private static final String KEY_ALIGN                 = "align";
    private static final String KEY_WALLPAPER             = "wallpaper";
    private static final String KEY_MATCH_WALLPAPER       = "matchSystemWallpaper";
    private static final String KEY_SHOW_CLOCK            = "showClock";
    private static final String KEY_CLOCK_12              = "clockFormat12";
    private static final String KEY_CLOCK_24              = "clockFormat24";
    private static final String KEY_SHOW_DATE             = "showDate";
    private static final String KEY_DATE_FORMAT           = "dateFormat";
    private static final String KEY_CUSTOM_COLORS_ENABLED = "customColorsEnabled";
    private static final String KEY_CUSTOM_BG_HEX         = "customBgHex";
    private static final String KEY_CUSTOM_FG_HEX         = "customFgHex";
    private static final String KEY_ICON_SATURATION       = "iconSaturation";
    private static final String KEY_ICON_ALPHA            = "iconAlpha";

    private final PresetRegistry presets;

    public AppearanceConfigSection(PresetRegistry presets) {
        this.presets = presets;
    }

    @Override
    public String sectionKey() { return "appearance"; }

    @Override
    public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) {
        ConfigValues.expect(root, "appearance", JSONObject.class);
        ConfigValues.expect(root, "wallpaper", Boolean.class);
        ConfigValues.expect(root, "match_system_wallpaper", Boolean.class);
        JSONObject appearance = root.optJSONObject("appearance");
        ConfigValues.expect(appearance, "match_system_wallpaper", Boolean.class);
        ConfigValues.expect(root,"next_alarm",Boolean.class);
        if (root.has("next_alarm")) ed.putBoolean("nextAlarm",root.optBoolean("next_alarm"));
        parseTheme(root, appearance, ed);
        parseTypography(root, appearance, ed);
        parseIconStyling(root, appearance, ed);
        parseClockAndDate(root, ed);
        parseWallpaper(root, appearance, ed);
    }

    @Override
    public JSONObject export(Context ctx) {
        PresetRegistry.Defaults def = presets.defaults();
        SharedPreferences p = PrefKeys.prefs(ctx);
        JSONObject out = new JSONObject();
        try {
            if (p.getBoolean(KEY_CUSTOM_COLORS_ENABLED, false)) {
                String bgHex = p.getString(KEY_CUSTOM_BG_HEX, null);
                if (bgHex != null && !bgHex.isEmpty()) {
                    out.put("theme", bgHex);
                    out.put("background", bgHex);
                }
                String fgHex = p.getString(KEY_CUSTOM_FG_HEX, null);
                if (fgHex != null && !fgHex.isEmpty()) {
                    out.put("foreground", fgHex);
                }
            } else {
                int themeIdx = p.getInt(KEY_THEME, def.themeIndex);
                out.put("theme", presets.getTheme(themeIdx).id);
            }

            out.put("next_alarm",p.getBoolean("nextAlarm",false));
            out.put("wallpaper", p.getBoolean(KEY_WALLPAPER, def.wallpaper));
            if (p.getBoolean(KEY_MATCH_WALLPAPER, false)) {
                out.put("match_system_wallpaper", true);
            }

            out.put("font_scale", presets.getFontScale(p.getInt(KEY_FONT, def.fontScaleIndex)).id);
            out.put("alignment", presets.getAlignment(p.getInt(KEY_ALIGN, def.alignmentIndex)).id);

            out.put("icon_saturation", p.getFloat(KEY_ICON_SATURATION, def.iconSaturation));
            out.put("icon_alpha", p.getFloat(KEY_ICON_ALPHA, def.iconAlpha));

            boolean showClock = p.getBoolean(KEY_SHOW_CLOCK, def.showClock);
            String clk12 = p.getString(KEY_CLOCK_12, def.clockFormat12);
            String clk24 = p.getString(KEY_CLOCK_24, def.clockFormat24);
            if (!showClock) {
                out.put("clock", "off");
            } else if (clk12.equals(clk24)) {
                out.put("clock", presets.clockModeForExport(clk12));
            } else {
                out.put("clock", presets.clockModeForExport(clk12));
                JSONObject cad = new JSONObject();
                cad.put("show_clock", true);
                cad.put("clock_format_12h", clk12);
                cad.put("clock_format_24h", clk24);
                out.put("clock_and_date", cad);
            }

            boolean showDate = p.getBoolean(KEY_SHOW_DATE, def.showDate);
            String dtFmt = p.getString(KEY_DATE_FORMAT, def.dateFormat);
            out.put("date", !showDate ? "off" : presets.dateModeForExport(dtFmt));
        } catch (Exception e) { throw new IllegalStateException("Incomplete export", e); }
        return out;
    }

    private static String color(String value) {
        if (!value.trim().matches("#?[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
            throw new IllegalArgumentException("Invalid color");
        }
        return value.trim();
    }

    private void parseTheme(JSONObject root, JSONObject app, SharedPreferences.Editor ed) {
        ConfigValues.expect(root, "theme", String.class, Number.class);
        ConfigValues.expect(app, "theme", String.class, Number.class);
        int maxIdx = presets.getThemes().size() - 1;
        Object themeVal = root.has("theme") ? root.opt("theme")
                : (app != null ? app.opt("theme") : null);

        if (themeVal instanceof Number) {
            int idx = Math.max(0, Math.min(maxIdx, ((Number) themeVal).intValue()));
            ed.putInt(KEY_THEME, idx);
            ed.putBoolean(KEY_CUSTOM_COLORS_ENABLED, false);
        } else if (themeVal instanceof String) {
            String s = ((String) themeVal).trim();
            if (s.startsWith("#")) {
                ed.putBoolean(KEY_CUSTOM_COLORS_ENABLED, true);
                ed.putString(KEY_CUSTOM_BG_HEX, color(s));
            } else {
                int idx = presets.findThemeIndex(s, -1);
                if (idx < 0) throw new IllegalArgumentException("Unknown theme");
                ed.putInt(KEY_THEME, idx);
                ed.putBoolean(KEY_CUSTOM_COLORS_ENABLED, false);
            }
        }

        if (root.has("background")) {
            String bg = root.optString("background");
            ed.putBoolean(KEY_CUSTOM_COLORS_ENABLED, true);
            ed.putString(KEY_CUSTOM_BG_HEX, color(bg));
        }
        if (root.has("foreground")) {
            ed.putBoolean(KEY_CUSTOM_COLORS_ENABLED, true);
            ed.putString(KEY_CUSTOM_FG_HEX, color(root.optString("foreground")));
        }

        JSONObject cc = app != null ? app.optJSONObject("custom_colors") : null;
        if (cc != null && cc.optBoolean("enabled", false)) {
            ed.putBoolean(KEY_CUSTOM_COLORS_ENABLED, true);
            if (cc.has("background_hex")) {
                String bg = cc.optString("background_hex");
                ed.putString(KEY_CUSTOM_BG_HEX, color(bg));
            }
            if (cc.has("foreground_hex")) {
                ed.putString(KEY_CUSTOM_FG_HEX, color(cc.optString("foreground_hex")));
            }
        }
    }

    private void parseTypography(JSONObject root, JSONObject app, SharedPreferences.Editor ed) {
        PresetRegistry.Defaults def = presets.defaults();
        int maxFont = presets.getFontScales().size() - 1;
        Object fontVal = root.has("font_scale") ? root.opt("font_scale")
                : (app != null ? app.opt("font_scale") : null);
        if (fontVal instanceof Number) {
            ed.putInt(KEY_FONT, Math.max(0, Math.min(maxFont, ((Number) fontVal).intValue())));
        } else if (fontVal instanceof String) {
            ed.putInt(KEY_FONT, presets.findFontScaleIndex((String) fontVal, def.fontScaleIndex));
        }

        String alignVal = root.has("alignment") ? root.optString("alignment")
                : (app != null ? app.optString("alignment", null) : null);
        if (alignVal != null && !alignVal.isEmpty()) {
            ed.putInt(KEY_ALIGN, presets.findAlignmentIndex(alignVal, def.alignmentIndex));
        }
    }

    private void parseIconStyling(JSONObject root, JSONObject app, SharedPreferences.Editor ed) {
        PresetRegistry.Defaults def = presets.defaults();
        if (root.has("icon_saturation")) {
            ed.putFloat(KEY_ICON_SATURATION, (float) root.optDouble("icon_saturation", def.iconSaturation));
        }
        if (root.has("icon_alpha")) {
            ed.putFloat(KEY_ICON_ALPHA, (float) root.optDouble("icon_alpha", def.iconAlpha));
        }

        JSONObject is = app != null ? app.optJSONObject("icon_styling") : null;
        if (is != null) {
            if (is.has("saturation")) {
                ed.putFloat(KEY_ICON_SATURATION, (float) is.optDouble("saturation", def.iconSaturation));
            }
            if (is.has("alpha")) {
                ed.putFloat(KEY_ICON_ALPHA, (float) is.optDouble("alpha", def.iconAlpha));
            }
        }
    }

    private void parseClockAndDate(JSONObject root, SharedPreferences.Editor ed) {
        PresetRegistry.Defaults def = presets.defaults();
        if (root.has("clock")) parseClock(root.opt("clock"), ed);
        if (root.has("date"))  parseDate(root.opt("date"), ed);

        JSONObject cad = root.optJSONObject("clock_and_date");
        if (cad != null) {
            if (cad.has("show_clock"))       ed.putBoolean(KEY_SHOW_CLOCK, cad.optBoolean("show_clock", def.showClock));
            if (cad.has("clock_format_12h")) ed.putString(KEY_CLOCK_12, cad.optString("clock_format_12h", def.clockFormat12));
            if (cad.has("clock_format_24h")) ed.putString(KEY_CLOCK_24, cad.optString("clock_format_24h", def.clockFormat24));
            if (cad.has("show_date"))        ed.putBoolean(KEY_SHOW_DATE, cad.optBoolean("show_date", def.showDate));
            if (cad.has("date_format"))      ed.putString(KEY_DATE_FORMAT, cad.optString("date_format", def.dateFormat));
        }
    }

    private void parseClock(Object clk, SharedPreferences.Editor ed) {
        if (clk instanceof Boolean) {
            ed.putBoolean(KEY_SHOW_CLOCK, (Boolean) clk);
        } else if (clk instanceof String) {
            String s = ((String) clk).trim().toLowerCase(Locale.ROOT);
            boolean show = !s.equals("off") && !s.equals("hidden") && !s.equals("none");
            ed.putBoolean(KEY_SHOW_CLOCK, show);
            if (show) {
                String fmt = presets.resolveClockFormat(s);
                ed.putString(KEY_CLOCK_12, fmt);
                ed.putString(KEY_CLOCK_24, fmt);
            }
        }
    }

    private void parseDate(Object dt, SharedPreferences.Editor ed) {
        if (dt instanceof Boolean) {
            ed.putBoolean(KEY_SHOW_DATE, (Boolean) dt);
        } else if (dt instanceof String) {
            String s = ((String) dt).trim().toLowerCase(Locale.ROOT);
            boolean show = !s.equals("off") && !s.equals("hidden") && !s.equals("none");
            ed.putBoolean(KEY_SHOW_DATE, show);
            if (show) ed.putString(KEY_DATE_FORMAT, presets.resolveDateFormat(s));
        }
    }

    private void parseWallpaper(JSONObject root,
                                JSONObject app,
                                SharedPreferences.Editor ed) {
        PresetRegistry.Defaults def = presets.defaults();
        if (root.has("wallpaper")) {
            ed.putBoolean(KEY_WALLPAPER, root.optBoolean("wallpaper", def.wallpaper));
        } else if (app != null && app.has("wallpaper_mode")) {
            ed.putBoolean(KEY_WALLPAPER, app.optBoolean("wallpaper_mode", def.wallpaper));
        }

        boolean matchWall = root.optBoolean("match_system_wallpaper", false)
                || (app != null && app.optBoolean("match_system_wallpaper", false));
        ed.putBoolean(KEY_MATCH_WALLPAPER, matchWall);
    }

    @Override
    public void afterCommit(Context ctx) throws IOException {
        SharedPreferences prefs = PrefKeys.prefs(ctx);
        if (!prefs.getBoolean(KEY_MATCH_WALLPAPER, false)) return;

        int theme = prefs.getInt(KEY_THEME, presets.defaults().themeIndex);
        int color = presets.getTheme(theme).bgColor;
        if (prefs.getBoolean(KEY_CUSTOM_COLORS_ENABLED, false)) {
            color = PresetRegistry.parseColor(prefs.getString(KEY_CUSTOM_BG_HEX, ""), color);
        }
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(color);
        try {
            int id = WallpaperManager.getInstance(ctx).setBitmap(bitmap, null, true,
                    WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
            if (id == 0) throw new IOException("Wallpaper update rejected");
        } finally {
            bitmap.recycle();
        }
    }
}
