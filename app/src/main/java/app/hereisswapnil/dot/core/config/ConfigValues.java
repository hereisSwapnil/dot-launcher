package app.hereisswapnil.dot.core.config;

import org.json.JSONArray;
import org.json.JSONObject;

/** Missing keys are optional. Supplied values must not silently coerce or erase a list. */
public final class ConfigValues {
    private ConfigValues() {}

    public static void warn(android.content.SharedPreferences.Editor editor, String message) {
        if (editor instanceof ConfigPreview) ((ConfigPreview) editor).warn(message);
    }

    public static void expect(JSONObject object, String key, Class<?>... types) {
        if (object == null || !object.has(key)) return;
        Object value = object.opt(key);
        for (Class<?> type : types) if (type.isInstance(value)) return;
        throw new IllegalArgumentException("Invalid value type for " + key);
    }

    public static JSONArray strings(JSONObject object, String key) {
        expect(object, key, JSONArray.class);
        JSONArray values = object.optJSONArray(key);
        if (values == null) return null;
        for (int i = 0; i < values.length(); i++) {
            if (!(values.opt(i) instanceof String) || values.optString(i).trim().isEmpty()) {
                throw new IllegalArgumentException("Expected a nonempty string at " + key + "[" + i + "]");
            }
        }
        return values;
    }

    public static int seconds(JSONObject object, String key) {
        Object value = object.opt(key);
        if (value instanceof Number) {
            Number number = (Number) value;
            int seconds = number.intValue();
            if (seconds >= 0 && seconds == number.doubleValue()) return seconds;
        }
        throw new IllegalArgumentException(key + " must be a nonnegative integer");
    }
}
