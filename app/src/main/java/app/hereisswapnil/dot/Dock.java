package app.hereisswapnil.dot;

import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.os.UserManager;

import java.util.Collections;
import java.util.List;

/**
 * Bottom-bar entries. An entry is either an app key (contains '#') or an app shortcut stored as
 * "pkg\tshortcutId\tuserSerial". Shortcuts only work while Dot is the default launcher.
 */
final class Dock {
    static boolean isShortcut(String e) { return e.indexOf('\t') >= 0; }

    static String entry(ShortcutInfo s, Context c) {
        long serial = c.getSystemService(UserManager.class).getSerialNumberForUser(s.getUserHandle());
        return s.getPackage() + "\t" + s.getId() + "\t" + serial;
    }

    /** All shortcuts an app offers (the long-press menu of One UI Home). Blocking. */
    static List<ShortcutInfo> forApp(Context c, String pkg, UserHandle u) {
        LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery()
                .setPackage(pkg)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
        try {
            List<ShortcutInfo> l = c.getSystemService(LauncherApps.class).getShortcuts(q, u);
            return l == null ? Collections.emptyList() : l;
        } catch (Exception e) { // not the default launcher
            return Collections.emptyList();
        }
    }

    /** The shortcut behind a stored entry, or null if the app removed it. Blocking. */
    static ShortcutInfo find(Context c, String e) {
        String[] p = e.split("\t");
        UserHandle u = c.getSystemService(UserManager.class).getUserForSerialNumber(Long.parseLong(p[2]));
        if (u == null) return null;
        for (ShortcutInfo s : forApp(c, p[0], u)) if (s.getId().equals(p[1])) return s;
        return null;
    }

    static Drawable icon(Context c, ShortcutInfo s) {
        return c.getSystemService(LauncherApps.class)
                .getShortcutIconDrawable(s, c.getResources().getDisplayMetrics().densityDpi);
    }

    static CharSequence label(ShortcutInfo s) {
        return s.getShortLabel() != null ? s.getShortLabel() : s.getId();
    }
}
