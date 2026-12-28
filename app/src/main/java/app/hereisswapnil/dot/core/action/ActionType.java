package app.hereisswapnil.dot.core.action;

import java.util.HashMap;
import java.util.Map;

/**
 * Canonical action type enum with legacy alias support for user configs.
 */
public enum ActionType {
    NONE("none"),
    APP_DRAWER("app_drawer"),
    ZAP("zap"),
    SETTINGS("settings"),
    FLASHLIGHT("flashlight"),
    CAMERA("camera"),
    QR_SCANNER("qr_scanner"),
    OPEN_APP("app");

    public final String id;

    private static final Map<String, ActionType> LOOKUP = new HashMap<>();

    static {
        for (ActionType t : values()) {
            LOOKUP.put(t.id, t);
        }
        // Removed accessibility-backed actions remain harmless when loading an old config.
        LOOKUP.put("lock_screen", NONE);
        LOOKUP.put("lock", NONE);
        LOOKUP.put("notification_shade", NONE);
        LOOKUP.put("notifications", NONE);
        LOOKUP.put("shade", NONE);
        LOOKUP.put("quick_settings", NONE);
        LOOKUP.put("screenshot", NONE);
        LOOKUP.put("screen_shot", NONE);
        LOOKUP.put("capture", NONE);
        LOOKUP.put("recents", NONE);
        LOOKUP.put("drawer", APP_DRAWER);
        LOOKUP.put("apps", APP_DRAWER);
        LOOKUP.put("bluetooth", ZAP);
    }

    ActionType(String id) {
        this.id = id;
    }

    public static ActionType fromId(String id) {
        if (id == null || id.trim().isEmpty()) return NONE;
        ActionType t = LOOKUP.get(id.trim().toLowerCase(java.util.Locale.ROOT));
        return t != null ? t : OPEN_APP;
    }
}
