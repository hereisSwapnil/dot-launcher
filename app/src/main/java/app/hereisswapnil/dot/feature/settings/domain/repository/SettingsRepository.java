package app.hereisswapnil.dot.feature.settings.domain.repository;

/**
 * Contract for reading and writing launcher appearance and preference settings.
 */
public interface SettingsRepository {

    final class AppearanceState {
        public final int     themeIndex;
        public final int     fgColor;
        public final int     bgColor;
        public final int     gravity;
        public final float   scale;
        public final boolean wallpaper;
        public final boolean lightSystemBars;
        public final boolean showClock;
        public final String  clockFormat12;
        public final String  clockFormat24;
        public final boolean showDate;
        public final String  dateFormat;
        public final float   iconSaturation;
        public final float   iconAlpha;
        public final boolean zapEnabled;

        public AppearanceState(int themeIndex,
                               int fgColor,
                               int bgColor,
                               int gravity,
                               float scale,
                               boolean wallpaper,
                               boolean lightSystemBars,
                               boolean showClock,
                               String clockFormat12,
                               String clockFormat24,
                               boolean showDate,
                               String dateFormat,
                               float iconSaturation,
                               float iconAlpha,
                               boolean zapEnabled) {
            this.themeIndex      = themeIndex;
            this.fgColor         = fgColor;
            this.bgColor         = bgColor;
            this.gravity         = gravity;
            this.scale           = scale;
            this.wallpaper       = wallpaper;
            this.lightSystemBars = lightSystemBars;
            this.showClock       = showClock;
            this.clockFormat12   = clockFormat12;
            this.clockFormat24   = clockFormat24;
            this.showDate        = showDate;
            this.dateFormat      = dateFormat;
            this.iconSaturation  = iconSaturation;
            this.iconAlpha       = iconAlpha;
            this.zapEnabled      = zapEnabled;
        }
    }

    AppearanceState getAppearance();

    int   getFgColor();
    int   getBgColor();
    int   getGravity();
    float getScale();

    int     getThemeIndex();
    int     getFontIndex();
    int     getAlignIndex();
    String  getThemeLabel();
    String  getFontLabel();
    String  getAlignLabel();
    int     getCurrentThemeBgColor();
    boolean isWallpaperEnabled();

    void cycleTheme();
    void cycleFont();
    void cycleAlign();
    void toggleWallpaper();

    void saveTheme(int fgColor, int bgColor, int gravity, float scale);

    String exportConfigJson();

    interface Listener {
        void onSettingsChanged(String key, AppearanceState state);
    }

    void addListener(Listener listener);
    void removeListener(Listener listener);
}
