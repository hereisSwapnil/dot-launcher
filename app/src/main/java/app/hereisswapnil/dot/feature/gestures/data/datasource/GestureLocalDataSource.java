package app.hereisswapnil.dot.feature.gestures.data.datasource;

import android.content.Context;
import android.content.SharedPreferences;

import app.hereisswapnil.dot.core.preferences.PrefKeys;

/**
 * Local SharedPreferences data source for gesture-to-action bindings.
 *
 * <p>Keeps SharedPreferences access consistent with {@code HomeLocalDataSource}
 * and {@code AppsLocalDataSource}.
 */
public final class GestureLocalDataSource {

    private final SharedPreferences prefs;

    public GestureLocalDataSource(Context context) {
        this.prefs = context.getSharedPreferences(PrefKeys.PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getString(String key, String defaultValue) {
        return prefs.getString(key, defaultValue);
    }

    public void putString(String key, String value) {
        prefs.edit().putString(key, value).apply();
    }
}
