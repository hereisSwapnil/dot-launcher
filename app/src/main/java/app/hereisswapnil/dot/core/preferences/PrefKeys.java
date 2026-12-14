package app.hereisswapnil.dot.core.preferences;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Global SharedPreferences constants and accessor.
 *
 * <p>Feature-specific preference keys live inside each feature's own
 * {@code data/} layer so core does not change when features evolve.
 */
public final class PrefKeys {
    private PrefKeys() {}

    /** Name of the single SharedPreferences file used by Dot Launcher. */
    public static final String PREFS_NAME = "dot";

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
