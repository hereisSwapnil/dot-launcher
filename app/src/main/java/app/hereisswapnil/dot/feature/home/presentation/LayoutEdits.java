package app.hereisswapnil.dot.feature.home.presentation;

import android.content.SharedPreferences;
import app.hereisswapnil.dot.Configs;
import app.hereisswapnil.dot.feature.home.data.datasource.HomeLocalDataSource;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;
import java.util.*;

/** Validate the complete edit before publishing one preference transaction. */
public final class LayoutEdits {
    private final Map<String,String> before = new LinkedHashMap<>();
    private final Map<String,String> after = new LinkedHashMap<>();

    public LayoutEdits change(String key, List<String> old, List<String> next) {
        if (!old.equals(next)) {
            before.put(key, String.join("\n",old));
            after.put(key, String.join("\n",next));
        }
        return this;
    }

    public static LayoutEdits membership(List<IconPage> pages, String key, boolean[] selected) {
        LayoutEdits edit = new LayoutEdits();
        for (int i=0; i<pages.size(); i++) {
            IconPage page = pages.get(i);
            if (selected[i] == page.appKeys.contains(key)) continue;
            List<String> next = new ArrayList<>(page.appKeys);
            if (selected[i]) {
                if (next.size() >= Configs.MAX_ICONS_PER_PAGE) throw new IllegalArgumentException(page.name + " is full");
                next.add(key);
            } else next.remove(key);
            edit.change(page.prefKey(), page.appKeys, next);
        }
        return edit;
    }

    public boolean matches(SharedPreferences prefs, boolean undo) {
        if (after.isEmpty()) return false;
        for (Map.Entry<String,String> entry : (undo ? after : before).entrySet()) {
            String fallback = entry.getKey().equals(HomeLocalDataSource.KEY_PAGES) ? "0" : "";
            if (!entry.getValue().equals(prefs.getString(entry.getKey(), fallback))) return false;
        }
        return true;
    }

    public boolean apply(SharedPreferences prefs, boolean undo) {
        if (!matches(prefs, undo)) return false;
        SharedPreferences.Editor e = prefs.edit();
        (undo ? before : after).forEach(e::putString);
        e.apply();
        return true;
    }
}
