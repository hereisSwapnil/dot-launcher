package app.hereisswapnil.dot.core.action;

import java.util.HashMap;
import java.util.Map;

/**
 * Canonical action type enum with legacy alias support for user configs.
 */
public enum ActionType {
    NONE("none"),
    LOCK_SCREEN("lock_screen"),
    NOTIFICATION_SHADE("notification_shade"),
    QUICK_SETTINGS("quick_settings"),
    SCREENSHOT("screenshot"),
    RECENTS("recents"),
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
        LOOKUP.put("lock", LOCK_SCREEN);
        LOOKUP.put("screen_shot", SCREENSHOT);
        LOOKUP.put("capture", SCREENSHOT);
        LOOKUP.put("notifications", NOTIFICATION_SHADE);
        LOOKUP.put("shade", NOTIFICATION_SHADE);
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
