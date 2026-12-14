package app.hereisswapnil.dot.feature.home.domain.model;

/**
 * Immutable domain model for a single home-screen favourite.
 *
 * <p>A favourite is any item that can be placed on the home canvas —
 * either an installed app (key contains {@code '#'}) or a shortcut
 * string (key contains {@code '\t'}).
 *
 * <p>Key format mirrors the legacy {@code App} class so that existing
 * SharedPreferences data is consumed without migration.
 *
 * <ul>
 *   <li>App key:      {@code "com.example/.MainActivity#0"}
 *   <li>Shortcut key: {@code "label\tintent_uri"}
 * </ul>
 */
public final class HomeFavorite {

    /** Opaque key that identifies this item. Never null or empty. */
    public final String key;

    /** Zero-based position on the home screen. */
    public final int position;

    public HomeFavorite(String key, int position) {
        if (key == null || key.isEmpty()) throw new IllegalArgumentException("key must not be empty");
        if (position < 0)                throw new IllegalArgumentException("position must be >= 0");
        this.key      = key;
        this.position = position;
    }

    // ── Convenience predicates ────────────────────────────────────────

    /** True when this favourite is a shortcut rather than an installed app. */
    public boolean isShortcut() {
        return key.contains("\t");
    }

    /** True when this favourite is an installed app. */
    public boolean isApp() {
        return key.contains("#");
    }

    /** Returns just the package name portion of an app key, or empty string for shortcuts. */
    public String packageName() {
        if (!isApp()) return "";
        // Format: "com.pkg/.Activity#serial"
        int slash = key.indexOf('/');
        return slash > 0 ? key.substring(0, slash) : key;
    }

    // ── Object overrides ──────────────────────────────────────────────

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HomeFavorite)) return false;
        HomeFavorite that = (HomeFavorite) o;
        return position == that.position && key.equals(that.key);
    }

    @Override
    public int hashCode() {
        return 31 * key.hashCode() + position;
    }

    @Override
    public String toString() {
        return "HomeFavorite{pos=" + position + ", key='" + key + "'}";
    }
}
