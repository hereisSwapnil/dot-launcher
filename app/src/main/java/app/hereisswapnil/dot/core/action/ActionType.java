package app.hereisswapnil.dot.core.action;

import java.util.HashMap;
import java.util.Map;

/**
 * Canonical action type enum.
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
