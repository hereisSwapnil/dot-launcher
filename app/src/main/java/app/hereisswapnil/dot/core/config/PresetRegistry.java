package app.hereisswapnil.dot.core.config;

import android.content.Context;
import android.view.Gravity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads launcher appearance presets and default settings from {@code assets/presets.json}.
 */
public final class PresetRegistry {

    private static final String ASSET_FILE = "presets.json";

    public static final class ThemePreset {
        public final String       id;
        public final String       label;
        public final int          bgColor;
        public final int          fgColor;
        public final boolean      lightSystemBars;
        public final List<String> aliases;

        ThemePreset(String id, String label, int bgColor, int fgColor, boolean lightSystemBars, List<String> aliases) {
            this.id              = id;
            this.label           = label;
            this.bgColor         = bgColor;
            this.fgColor         = fgColor;
            this.lightSystemBars = lightSystemBars;
            this.aliases         = aliases;
        }
    }

    public static final class FontScalePreset {
        public final String id;
        public final String label;
        public final float  scale;

        FontScalePreset(String id, String label, float scale) {
            this.id    = id;
            this.label = label;
            this.scale = scale;
        }
    }

    public static final class AlignmentPreset {
        public final String id;
        public final String label;
        public final int    gravity;

        AlignmentPreset(String id, String label, int gravity) {
            this.id      = id;
            this.label   = label;
            this.gravity = gravity;
        }
    }

    public static final class Defaults {
        public final int     themeIndex;
        public final int     fontScaleIndex;
        public final int     alignmentIndex;
        public final boolean wallpaper;
        public final boolean showClock;
        public final String  clockFormat12;
        public final String  clockFormat24;
        public final boolean showDate;
        public final String  dateFormat;
        public final int     delaySeconds;
        public final boolean strictDelay;
        public final boolean screenTime;
        public final float   iconSaturation;
        public final float   iconAlpha;
        public final boolean zapEnabled;
        public final boolean zapPreferLast;

        Defaults(int themeIndex,
                 int fontScaleIndex,
                 int alignmentIndex,
                 boolean wallpaper,
                 boolean showClock,
                 String clockFormat12,
                 String clockFormat24,
                 boolean showDate,
                 String dateFormat,
                 int delaySeconds,
                 boolean strictDelay,
                 boolean screenTime,
                 float iconSaturation,
                 float iconAlpha,
                 boolean zapEnabled,
                 boolean zapPreferLast) {
            this.themeIndex     = themeIndex;
            this.fontScaleIndex = fontScaleIndex;
            this.alignmentIndex = alignmentIndex;
            this.wallpaper      = wallpaper;
            this.showClock      = showClock;
            this.clockFormat12  = clockFormat12;
            this.clockFormat24  = clockFormat24;
            this.showDate       = showDate;
            this.dateFormat     = dateFormat;
            this.delaySeconds   = delaySeconds;
            this.strictDelay    = strictDelay;
            this.screenTime     = screenTime;
            this.iconSaturation = iconSaturation;
            this.iconAlpha      = iconAlpha;
            this.zapEnabled     = zapEnabled;
            this.zapPreferLast  = zapPreferLast;
        }
    }

    private final List<ThemePreset>     themes       = new ArrayList<>();
    private final List<FontScalePreset> fontScales   = new ArrayList<>();
    private final List<AlignmentPreset> alignments   = new ArrayList<>();
    private final List<Integer>         delays       = new ArrayList<>();
    private final Map<String, String>   clockFormats = new LinkedHashMap<>();
    private final Map<String, String>   dateFormats  = new LinkedHashMap<>();
    private Defaults                    defaults;

    public PresetRegistry(Context context) {
        load(context.getApplicationContext());
    }

    private void load(Context context) {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(context.getAssets().open(ASSET_FILE), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            JSONObject root = new JSONObject(sb.toString());

            JSONArray tArr = root.getJSONArray("themes");
            for (int i = 0; i < tArr.length(); i++) {
                JSONObject o = tArr.getJSONObject(i);
                List<String> aliases = new ArrayList<>();
                JSONArray aArr = o.optJSONArray("aliases");
                if (aArr != null) {
                    for (int j = 0; j < aArr.length(); j++) {
                        aliases.add(aArr.getString(j).trim().toLowerCase(Locale.ROOT));
                    }
                }
                themes.add(new ThemePreset(
                        o.getString("id"),
                        o.getString("label"),
                        parseColor(o.getString("bg")),
                        parseColor(o.getString("fg")),
                        o.getBoolean("light_system_bars"),
                        Collections.unmodifiableList(aliases)
                ));
            }
            if (themes.isEmpty()) throw new IllegalStateException("presets.json must define at least one theme");

            JSONArray fArr = root.getJSONArray("font_scales");
            for (int i = 0; i < fArr.length(); i++) {
                JSONObject o = fArr.getJSONObject(i);
                fontScales.add(new FontScalePreset(
                        o.getString("id"),
                        o.getString("label"),
                        (float) o.getDouble("scale")
                ));
            }
            if (fontScales.isEmpty()) throw new IllegalStateException("presets.json must define at least one font_scale");

            JSONArray aArr = root.getJSONArray("alignments");
            for (int i = 0; i < aArr.length(); i++) {
                JSONObject o = aArr.getJSONObject(i);
                String g = o.getString("gravity").toLowerCase(Locale.ROOT);
                int grav = "center".equals(g) ? Gravity.CENTER_HORIZONTAL
                        : ("end".equals(g) || "right".equals(g) ? Gravity.END : Gravity.START);
                alignments.add(new AlignmentPreset(
                        o.getString("id"),
                        o.getString("label"),
                        grav
                ));
            }
            if (alignments.isEmpty()) throw new IllegalStateException("presets.json must define at least one alignment");

            JSONArray dArr = root.getJSONArray("delay_presets");
            for (int i = 0; i < dArr.length(); i++) {
                delays.add(dArr.getInt(i));
            }

            readStringMap(root.getJSONObject("clock_formats"), clockFormats);
            readStringMap(root.getJSONObject("date_formats"), dateFormats);

            JSONObject def = root.getJSONObject("defaults");
            this.defaults = new Defaults(
                    findThemeIndex(def.getString("theme"), 0),
                    findFontScaleIndex(def.getString("font_scale"), 0),
                    findAlignmentIndex(def.getString("alignment"), 0),
                    def.getBoolean("wallpaper"),
                    def.getBoolean("show_clock"),
                    def.getString("clock_12h"),
                    def.getString("clock_24h"),
                    def.getBoolean("show_date"),
                    def.getString("date_format"),
                    def.getInt("delay_seconds"),
                    def.getBoolean("strict_delay"),
                    def.getBoolean("screen_time"),
                    (float) def.getDouble("icon_saturation"),
                    (float) def.getDouble("icon_alpha"),
                    def.getBoolean("zap_enabled"),
                    def.getBoolean("zap_prefer_last")
            );
        } catch (Exception e) {
            throw new IllegalStateException("Failed loading " + ASSET_FILE, e);
        }
    }

    private static void readStringMap(JSONObject obj, Map<String, String> out) throws Exception {
        for (Iterator<String> it = obj.keys(); it.hasNext(); ) {
            String k = it.next();
            out.put(k.toLowerCase(Locale.ROOT), obj.getString(k));
        }
    }

    public static int parseColor(String hex) {
        return (int) Long.parseLong(hex.replace("#", "").trim(), 16) | 0xFF000000;
    }

    public static int parseColor(String hex, int fallback) {
        if (hex == null || hex.isEmpty()) return fallback;
        try {
            return parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }

    public Defaults defaults() {
        return defaults;
    }

    public List<ThemePreset> getThemes() {
        return Collections.unmodifiableList(themes);
    }

    public ThemePreset getTheme(int index) {
        int clamped = Math.max(0, Math.min(themes.size() - 1, index));
        return themes.get(clamped);
    }

    public int findThemeIndex(String name, int fallback) {
        if (name == null) return fallback;
        String s = name.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < themes.size(); i++) {
            ThemePreset t = themes.get(i);
            if (t.id.equalsIgnoreCase(s) || t.aliases.contains(s)) return i;
        }
        return fallback;
    }

    public List<FontScalePreset> getFontScales() {
        return Collections.unmodifiableList(fontScales);
    }

    public FontScalePreset getFontScale(int index) {
        int clamped = Math.max(0, Math.min(fontScales.size() - 1, index));
        return fontScales.get(clamped);
    }

    public int findFontScaleIndex(String name, int fallback) {
        if (name == null) return fallback;
        String s = name.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < fontScales.size(); i++) {
            if (fontScales.get(i).id.equalsIgnoreCase(s)) return i;
        }
        return fallback;
    }

    public List<AlignmentPreset> getAlignments() {
        return Collections.unmodifiableList(alignments);
    }

    public AlignmentPreset getAlignment(int index) {
        int clamped = Math.max(0, Math.min(alignments.size() - 1, index));
        return alignments.get(clamped);
    }

    public int findAlignmentIndex(String name, int fallback) {
        if (name == null) return fallback;
        String s = name.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < alignments.size(); i++) {
            if (s.contains(alignments.get(i).id)) return i;
        }
        return fallback;
    }

    public List<Integer> getDelayPresets() {
        return Collections.unmodifiableList(delays);
    }

    public String resolveClockFormat(String mode) {
        if (mode == null) return defaults.clockFormat12;
        String s = mode.trim().toLowerCase(Locale.ROOT);
        String mapped = clockFormats.get(s);
        if (mapped != null) return mapped;
        return s.length() > 2 ? mode.trim() : defaults.clockFormat12;
    }

    public String clockModeForExport(String fmt) {
        if (fmt == null) return clockModeForExport(defaults.clockFormat12);
        for (Map.Entry<String, String> e : clockFormats.entrySet()) {
            if (e.getValue().equals(fmt) && e.getKey().length() >= 3) {
                return e.getKey();
            }
        }
        return fmt;
    }

    public String resolveDateFormat(String mode) {
        if (mode == null) return defaults.dateFormat;
        String s = mode.trim().toLowerCase(Locale.ROOT);
        String mapped = dateFormats.get(s);
        if (mapped != null) return mapped;
        return s.length() > 4 ? mode.trim() : defaults.dateFormat;
    }

    public String dateModeForExport(String fmt) {
        if (fmt == null) return dateModeForExport(defaults.dateFormat);
        for (Map.Entry<String, String> e : dateFormats.entrySet()) {
            if (e.getValue().equals(fmt)) {
                return e.getKey();
            }
        }
        return fmt;
    }
}
