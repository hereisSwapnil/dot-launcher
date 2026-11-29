package app.hereisswapnil.dot;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One launchable activity, plus the shared prefs helpers. Icons load only for the icon page. */
final class App {
    final String key, pkg, label;
    final ComponentName cn;
    final UserHandle user;
    final LauncherActivityInfo info; // only used to load icons for the icon page

    private App(String key, ComponentName cn, UserHandle user, String label, LauncherActivityInfo info) {
        this.info = info;
        this.key = key;
        this.cn = cn;
        this.pkg = cn.getPackageName();
        this.user = user;
        this.label = label;
    }

    /** Blocking: call off the main thread. */
    static List<App> load(Context c) {
        LauncherApps la = c.getSystemService(LauncherApps.class);
        UserManager um = c.getSystemService(UserManager.class);
        UserHandle me = Process.myUserHandle();
        List<App> out = new ArrayList<>();
        for (UserHandle u : la.getProfiles()) {
            long serial = um.getSerialNumberForUser(u);
            String suffix = u.equals(me) ? "" : " (work)";
            for (LauncherActivityInfo i : la.getActivityList(null, u)) {
                ComponentName cn = i.getComponentName();
                if (cn.getPackageName().equals(c.getPackageName())) continue;
                out.add(new App(cn.flattenToString() + "#" + serial, cn, u, i.getLabel() + suffix, i));
            }
        }
        return out;
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("dot", Context.MODE_PRIVATE);
    }

    static String label(SharedPreferences p, App a) {
        return p.getString("label:" + a.key, a.label);
    }

    static Set<String> set(SharedPreferences p, String k) {
        return new HashSet<>(p.getStringSet(k, Collections.emptySet()));
    }

    /** Ordered app-key list stored newline-separated: "favs", "pages", or an icon page list. */
    static List<String> keys(SharedPreferences p, String name) {
        String s = p.getString(name, "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split("\n")));
    }

    static void saveKeys(SharedPreferences p, String name, List<String> l) {
        p.edit().putString(name, String.join("\n", l)).apply();
    }

    /** Icon page ids in order. Page "0" keeps the original "icons" list. */
    static List<String> pages(SharedPreferences p) {
        List<String> l = keys(p, "pages");
        if (l.isEmpty()) l.add("0");
        return l;
    }

    static String listKey(String id) { return id.equals("0") ? "icons" : "icons:" + id; }

    static String pageName(SharedPreferences p, String id) {
        return p.getString("pagename:" + id, id.equals("0") ? "Apps" : "Page");
    }

    static void toggle(SharedPreferences p, String setKey, String value) {
        Set<String> s = set(p, setKey);
        if (!s.remove(value)) s.add(value);
        p.edit().putStringSet(setKey, s).apply();
    }
}
