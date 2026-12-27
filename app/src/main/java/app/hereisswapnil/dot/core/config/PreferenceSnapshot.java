package app.hereisswapnil.dot.core.config;

import android.content.Context;
import android.content.SharedPreferences;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import java.util.Map;
import java.util.Set;

/** Private, same-device rollback. No wallpaper or system permission side effects. */
public final class PreferenceSnapshot {
    private static SharedPreferences backup(Context c) {
        return c.getSharedPreferences("before_import", Context.MODE_PRIVATE);
    }

    @SuppressWarnings("unchecked")
    public static void write(SharedPreferences.Editor e, String key, Object value) {
        if (value == null) e.remove(key);
        else if (value instanceof String) e.putString(key, (String) value);
        else if (value instanceof Boolean) e.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) e.putInt(key, (Integer) value);
        else if (value instanceof Long) e.putLong(key, (Long) value);
        else if (value instanceof Float) e.putFloat(key, (Float) value);
        else if (value instanceof Set) e.putStringSet(key, (Set<String>) value);
        else throw new IllegalArgumentException("Unsupported preference");
    }

    static boolean save(Context c) {
        SharedPreferences.Editor e = backup(c).edit().clear();
        PrefKeys.prefs(c).getAll().forEach((k,v) -> write(e,k,v));
        return e.putBoolean("_snapshot_ready", true).commit();
    }

    public static boolean available(Context c) {
        return backup(c).getBoolean("_snapshot_ready", false);
    }

    static boolean restore(Context c) {
        if (!available(c)) return false;
        SharedPreferences.Editor e = PrefKeys.prefs(c).edit().clear();
        for (Map.Entry<String,?> item : backup(c).getAll().entrySet()) {
            if (!item.getKey().equals("_snapshot_ready")) write(e,item.getKey(),item.getValue());
        }
        return e.commit();
    }
}
