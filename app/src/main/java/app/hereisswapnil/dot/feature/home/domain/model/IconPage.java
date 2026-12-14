package app.hereisswapnil.dot.feature.home.domain.model;

import java.util.Collections;
import java.util.List;

/**
 * Immutable domain model for a single home-screen icon page.
 *
 * <p>Moved from {@code feature/pager/domain/model/} into {@code feature/home/domain/model/}
 * because pages are a home-screen concept, not a standalone feature. The pager
 * widget ({@link app.hereisswapnil.dot.feature.home.presentation.HorizontalPagerController})
 * renders them inside the home presentation layer.
 *
 * <p>SharedPreferences storage format:
 * <ul>
 *   <li>Page IDs list: key {@code "pages"}, newline-delimited
 *   <li>Default page:  key {@code "icons"}  (id = "0")
 *   <li>Other pages:   key {@code "icons:<id>"}
 * </ul>
 */
public final class IconPage {

    /** Stable identifier. The default/home page always has id {@code "0"}. */
    public final String id;

    /** Display name shown in settings (may be empty for the default page). */
    public final String name;

    /** Ordered list of app-keys / shortcut-keys on this page. */
    public final List<String> appKeys;

    public IconPage(String id, String name, List<String> appKeys) {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("id must not be empty");
        this.id      = id;
        this.name    = name != null ? name : "";
        this.appKeys = appKeys != null ? Collections.unmodifiableList(appKeys) : Collections.emptyList();
    }

    /** True when this is the primary (default) home page. */
    public boolean isDefault() { return "0".equals(id); }

    /** SharedPreferences key for this page's icon list. */
    public String prefKey() { return isDefault() ? "icons" : "icons:" + id; }

    @Override
    public String toString() {
        return "IconPage{id='" + id + "', name='" + name + "', items=" + appKeys.size() + "}";
    }
}
