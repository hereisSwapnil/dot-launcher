package app.hereisswapnil.dot.feature.home.data.datasource;

import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.os.UserManager;

import java.util.Collections;
import java.util.List;

/**
 * Queries and resolves Android app shortcuts stored in the bottom dock as
 * {@code "pkg\tshortcutId\tuserSerial"}.
 */
public final class ShortcutDataSource {

    private ShortcutDataSource() {}

    public static boolean isShortcut(String entry) {
        return entry != null && entry.indexOf('\t') >= 0;
    }

    public static String entry(ShortcutInfo s, Context c) {
        long serial = c.getSystemService(UserManager.class).getSerialNumberForUser(s.getUserHandle());
        return s.getPackage() + "\t" + s.getId() + "\t" + serial;
    }

    /** All shortcuts an app offers. Blocking. */
    public static List<ShortcutInfo> forApp(Context c, String pkg, UserHandle u) {
        LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery()
                .setPackage(pkg)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
        try {
            List<ShortcutInfo> l = c.getSystemService(LauncherApps.class).getShortcuts(q, u);
            return l == null ? Collections.emptyList() : l;
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** The shortcut behind a stored entry, or null if removed. Blocking. */
    public static ShortcutInfo find(Context c, String entry) {
        if (!isShortcut(entry)) return null;
        String[] p = entry.split("\t");
        if (p.length < 3) return null;
        UserHandle u = c.getSystemService(UserManager.class).getUserForSerialNumber(Long.parseLong(p[2]));
        if (u == null) return null;
        for (ShortcutInfo s : forApp(c, p[0], u)) {
            if (s.getId().equals(p[1])) return s;
        }
        return null;
    }

    public static Drawable icon(Context c, ShortcutInfo s) {
        return c.getSystemService(LauncherApps.class)
                .getShortcutIconDrawable(s, c.getResources().getDisplayMetrics().densityDpi);
    }

    public static CharSequence label(ShortcutInfo s) {
        return s.getShortLabel() != null ? s.getShortLabel() : s.getId();
    }
}
