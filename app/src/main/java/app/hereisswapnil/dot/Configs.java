package app.hereisswapnil.dot;

import java.util.Arrays;
import java.util.List;

/**
 * Centralized presets and default configurations for Dot Launcher.
 * Add or modify preset themes, clock formats, date formats, and defaults here.
 */
public final class Configs {

    // ---------------------------------------------------------------- Themes & Colors
    public static final int THEME_DARK = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_BLACK = 2;

    public static final int COLOR_DARK_BG = 0xFF121212;
    public static final int COLOR_DARK_FG = 0xFFEEEEEE;

    public static final int COLOR_LIGHT_BG = 0xFFFAFAFA;
    public static final int COLOR_LIGHT_FG = 0xFF111111;

    public static final int COLOR_BLACK_BG = 0xFF000000;
    public static final int COLOR_BLACK_FG = 0xFFDDDDDD;

    public static final int[][] THEME_COLORS = {
            {COLOR_DARK_BG, COLOR_DARK_FG},
            {COLOR_LIGHT_BG, COLOR_LIGHT_FG},
            {COLOR_BLACK_BG, COLOR_BLACK_FG}
    };

    // ---------------------------------------------------------------- Typography & Sizing
    public static final float SCALE_SMALL = 0.85f;
    public static final float SCALE_MEDIUM = 1.0f;
    public static final float SCALE_LARGE = 1.2f;
    public static final float[] SCALES = {SCALE_SMALL, SCALE_MEDIUM, SCALE_LARGE};

    public static final int ALIGN_LEFT = 0;
    public static final int ALIGN_CENTER = 1;
    public static final int ALIGN_RIGHT = 2;

    // ---------------------------------------------------------------- Clock & Date Presets
    public static final String CLOCK_12H = "h:mm";
    public static final String CLOCK_12H_AMPM = "h:mm a";
    public static final String CLOCK_24H = "H:mm";
    public static final String CLOCK_24H_PAD = "HH:mm";

    public static final String DATE_FULL = "EEEE, d MMMM";     // e.g. Tuesday, 14 October
    public static final String DATE_SHORT = "EEE, d MMM";       // e.g. Tue, 14 Oct
    public static final String DATE_NUMERIC = "d/MM/yyyy";      // e.g. 14/10/2026
    public static final String DATE_ISO = "yyyy-MM-dd";         // e.g. 2026-10-14

    // ---------------------------------------------------------------- Mindful Delay Presets (seconds)
    public static final int DELAY_OFF = 0;
    public static final int DELAY_SHORT = 3;
    public static final int DELAY_MEDIUM = 5;
    public static final int DELAY_LONG = 10;
    public static final int[] DELAY_PRESETS = {DELAY_SHORT, DELAY_MEDIUM, DELAY_LONG};

    // ---------------------------------------------------------------- Layout Limits
    public static final int MAX_FAVORITES = 7;
    public static final int MAX_DOCK = 4;
    public static final int MAX_ICONS_PER_PAGE = 24;
    public static final int ICON_COLUMNS = 4;

    // ---------------------------------------------------------------- Icon Styling Defaults
    public static final float DEFAULT_ICON_SATURATION = 0.3f;
    public static final float DEFAULT_ICON_ALPHA = 0.78f;

    // ---------------------------------------------------------------- Delivery Tracking Default Whitelist
    public static final List<String> DEFAULT_DELIVERY_PACKAGES = Arrays.asList(
            "com.application.zomato",
            "com.grofers.customerapp",
            "com.blinkit.bistro",
            "in.swiggy.android",
            "in.swiggy.android.toing",
            "com.swishapp",
            "com.bigbasket.mobileapp",
            "com.ownly.customer",
            "com.zeptoconsumerapp"
    );

    // ---------------------------------------------------------------- Preset Resolvers
    public static int parseTheme(String name, int fallback) {
        if (name == null) return fallback;
        String s = name.trim().toLowerCase();
        if (s.equals("light")) return THEME_LIGHT;
        if (s.equals("black") || s.equals("amoled")) return THEME_BLACK;
        if (s.equals("dark")) return THEME_DARK;
        return fallback;
    }

    public static int parseFontScale(String name, int fallback) {
        if (name == null) return fallback;
        String s = name.trim().toLowerCase();
        if (s.equals("small")) return 0;
        if (s.equals("large")) return 2;
        if (s.equals("medium")) return 1;
        return fallback;
    }

    public static int parseAlignment(String name, int fallback) {
        if (name == null) return fallback;
        String s = name.trim().toLowerCase();
        if (s.contains("center")) return ALIGN_CENTER;
        if (s.contains("right")) return ALIGN_RIGHT;
        if (s.contains("left")) return ALIGN_LEFT;
        return fallback;
    }

    public static String resolveClockFormat(String mode) {
        if (mode == null) return CLOCK_12H;
        String s = mode.trim().toLowerCase();
        if (s.equals("24h") || s.equals("24") || s.equals("military")) return CLOCK_24H;
        if (s.equals("ampm") || s.equals("12h_ampm")) return CLOCK_12H_AMPM;
        if (s.equals("12h") || s.equals("12")) return CLOCK_12H;
        if (s.length() > 2) return mode; // custom format string e.g. "h:mm:ss"
        return CLOCK_12H;
    }

    public static String resolveDateFormat(String mode) {
        if (mode == null) return DATE_FULL;
        String s = mode.trim().toLowerCase();
        if (s.equals("short")) return DATE_SHORT;
        if (s.equals("numeric")) return DATE_NUMERIC;
        if (s.equals("iso")) return DATE_ISO;
        if (s.equals("full")) return DATE_FULL;
        if (s.length() > 4) return mode; // custom format string e.g. "d MMM yyyy"
        return DATE_FULL;
    }
}
