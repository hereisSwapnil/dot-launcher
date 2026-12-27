package app.hereisswapnil.dot.core.config;

import android.content.SharedPreferences;
import android.content.Context;

import org.json.JSONObject;

/**
 * Contract for a feature-owned slice of the launcher config.
 *
 * <p>Each feature that participates in config import/export provides one
 * implementation of this interface. {@link ConfigManager} discovers them
 * and calls them in order — it never imports feature-specific types.
 *
 * <p>Implementation example (in {@code home/data/config/}):
 * <pre>
 *   public final class FavoritesConfigSection implements ConfigSection {
 *       &#64;Override public String sectionKey() { return "home"; }
 *       &#64;Override public void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx) { ... }
 *       &#64;Override public JSONObject export(Context ctx) { ... }
 *   }
 * </pre>
 */
public interface ConfigSection {

    /**
     * Short human-readable label for logs and diagnostics.
     * Examples: {@code "appearance"}, {@code "home"}, {@code "gestures"}.
     */
    String sectionKey();

    /**
     * Parse the relevant keys from {@code root} and write them to {@code ed}.
     *
     * <p>The editor is shared: do NOT call {@code apply()} or {@code commit()}.
     * {@link ConfigManager} commits once after all sections have run.
     *
     * @param root JSON config root (top-level object)
     * @param ed   shared editor — write-only, do not commit
     * @param ctx  application context
     */
    void apply(JSONObject root, SharedPreferences.Editor ed, Context ctx);

    /** Perform external effects only after every section has succeeded and settings are saved. */
    default void afterCommit(Context ctx) throws Exception {}

    /**
     * Export this section's current state as a JSON object.
     * Return an empty {@code JSONObject} if nothing should be exported.
     *
     * @param ctx application context
     */
    JSONObject export(Context ctx);
}
