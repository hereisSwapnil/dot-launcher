package app.hereisswapnil.dot.feature.settings.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import app.hereisswapnil.dot.core.config.ConfigManager;
import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.settings.domain.repository.SettingsRepository;

/**
 * SharedPreferences-backed implementation of {@link SettingsRepository}
 * driven by {@link PresetRegistry} and its {@code defaults}.
 */
public final class SettingsRepositoryImpl
        implements SettingsRepository, SharedPreferences.OnSharedPreferenceChangeListener {

    private static final String KEY_THEME                 = "theme";
    private static final String KEY_FONT                  = "font";
    private static final String KEY_ALIGN                 = "align";
    private static final String KEY_WALLPAPER             = "wallpaper";
    private static final String KEY_CUSTOM_COLORS_ENABLED = "customColorsEnabled";
    private static final String KEY_CUSTOM_BG_HEX         = "customBgHex";
    private static final String KEY_CUSTOM_FG_HEX         = "customFgHex";
    private static final String KEY_SHOW_CLOCK            = "showClock";
    private static final String KEY_CLOCK_12              = "clockFormat12";
    private static final String KEY_CLOCK_24              = "clockFormat24";
    private static final String KEY_SHOW_DATE             = "showDate";
    private static final String KEY_DATE_FORMAT           = "dateFormat";
    private static final String KEY_ICON_SATURATION       = "iconSaturation";
    private static final String KEY_ICON_ALPHA            = "iconAlpha";
    private static final String KEY_ZAP_ENABLED           = "zapEnabled";

    private final Context context;
    private final SharedPreferences prefs;
    private final ConfigManager configManager;
    private final PresetRegistry presets;
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

    public SettingsRepositoryImpl(Context context, ConfigManager configManager, PresetRegistry presets) {
        this.context = context.getApplicationContext();
        this.prefs = PrefKeys.prefs(this.context);
        this.configManager = configManager;
        this.presets = presets;
        this.prefs.registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public AppearanceState getAppearance() {
        PresetRegistry.Defaults def = presets.defaults();
        int themeCount = presets.getThemes().size();
        int t = Math.max(0, Math.min(themeCount - 1, prefs.getInt(KEY_THEME, def.themeIndex)));
        PresetRegistry.ThemePreset theme = presets.getTheme(t);
        int bg = theme.bgColor;
        int fg = theme.fgColor;

        boolean custom = prefs.getBoolean(KEY_CUSTOM_COLORS_ENABLED, false);
        if (custom) {
            bg = PresetRegistry.parseColor(prefs.getString(KEY_CUSTOM_BG_HEX, ""), bg);
            fg = PresetRegistry.parseColor(prefs.getString(KEY_CUSTOM_FG_HEX, ""), fg);
        }
        boolean wall = prefs.getBoolean(KEY_WALLPAPER, def.wallpaper);
        if (wall && !theme.lightSystemBars && !custom) {
            fg = 0xFFFFFFFF;
        }

        int f = prefs.getInt(KEY_FONT, def.fontScaleIndex);
        float scale = presets.getFontScale(f).scale;

        int a = prefs.getInt(KEY_ALIGN, def.alignmentIndex);
        int gravity = presets.getAlignment(a).gravity;

        return new AppearanceState(
                t,
                fg,
                bg,
                gravity,
                scale,
                wall,
                theme.lightSystemBars,
                prefs.getBoolean(KEY_SHOW_CLOCK, def.showClock),
                prefs.getString(KEY_CLOCK_12, def.clockFormat12),
                prefs.getString(KEY_CLOCK_24, def.clockFormat24),
                prefs.getBoolean(KEY_SHOW_DATE, def.showDate),
                prefs.getString(KEY_DATE_FORMAT, def.dateFormat),
                prefs.getFloat(KEY_ICON_SATURATION, def.iconSaturation),
                prefs.getFloat(KEY_ICON_ALPHA, def.iconAlpha),
                prefs.getBoolean(KEY_ZAP_ENABLED, def.zapEnabled)
        );
    }

    @Override public int   getFgColor() { return getAppearance().fgColor; }
    @Override public int   getBgColor() { return getAppearance().bgColor; }
    @Override public int   getGravity() { return getAppearance().gravity; }
    @Override public float getScale()   { return getAppearance().scale; }

    @Override public int     getThemeIndex()       { return prefs.getInt(KEY_THEME, presets.defaults().themeIndex); }
    @Override public int     getFontIndex()        { return prefs.getInt(KEY_FONT, presets.defaults().fontScaleIndex); }
    @Override public int     getAlignIndex()       { return prefs.getInt(KEY_ALIGN, presets.defaults().alignmentIndex); }
    @Override public String  getThemeLabel()       { return presets.getTheme(getThemeIndex()).label; }
    @Override public String  getFontLabel()        { return presets.getFontScale(getFontIndex()).label; }
    @Override public String  getAlignLabel()       { return presets.getAlignment(getAlignIndex()).label; }
    @Override public int     getCurrentThemeBgColor() { return presets.getTheme(getThemeIndex()).bgColor; }
    @Override public boolean isWallpaperEnabled()  { return prefs.getBoolean(KEY_WALLPAPER, presets.defaults().wallpaper); }

    @Override
    public void cycleTheme() {
        int count = presets.getThemes().size();
        prefs.edit()
                .putInt(KEY_THEME, (getThemeIndex() + 1) % count)
                .putBoolean(KEY_CUSTOM_COLORS_ENABLED, false)
                .apply();
    }

    @Override
    public void cycleFont() {
        int count = presets.getFontScales().size();
        prefs.edit().putInt(KEY_FONT, (getFontIndex() + 1) % count).apply();
    }

    @Override
    public void cycleAlign() {
        int count = presets.getAlignments().size();
        prefs.edit().putInt(KEY_ALIGN, (getAlignIndex() + 1) % count).apply();
    }

    @Override
    public void toggleWallpaper() {
        prefs.edit().putBoolean(KEY_WALLPAPER, !isWallpaperEnabled()).apply();
    }

    @Override
    public void saveTheme(int fgColor, int bgColor, int gravity, float scale) {
        int alignIdx = presets.defaults().alignmentIndex;
        List<PresetRegistry.AlignmentPreset> aligns = presets.getAlignments();
        for (int i = 0; i < aligns.size(); i++) {
            if (aligns.get(i).gravity == gravity) {
                alignIdx = i;
                break;
            }
        }
        int fontIdx = presets.defaults().fontScaleIndex;
        List<PresetRegistry.FontScalePreset> fonts = presets.getFontScales();
        for (int i = 0; i < fonts.size(); i++) {
            if (Math.abs(fonts.get(i).scale - scale) < 0.05f) {
                fontIdx = i;
                break;
            }
        }
        prefs.edit()
                .putBoolean(KEY_CUSTOM_COLORS_ENABLED, true)
                .putString(KEY_CUSTOM_FG_HEX, String.format("#%06X", (0xFFFFFF & fgColor)))
                .putString(KEY_CUSTOM_BG_HEX, String.format("#%06X", (0xFFFFFF & bgColor)))
                .putInt(KEY_ALIGN, alignIdx)
                .putInt(KEY_FONT, fontIdx)
                .apply();
    }

    @Override
    public String exportConfigJson() {
        try {
            return configManager.export(context).toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    @Override
    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
        if (listeners.isEmpty()) return;
        AppearanceState state = getAppearance();
        for (Listener l : listeners) {
            l.onSettingsChanged(key, state);
        }
    }

    public void release() {
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        listeners.clear();
    }
}
