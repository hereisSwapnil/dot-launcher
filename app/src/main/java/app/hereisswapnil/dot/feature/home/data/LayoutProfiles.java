package app.hereisswapnil.dot.feature.home.data;

import android.content.SharedPreferences;
import app.hereisswapnil.dot.core.config.PreferenceSnapshot;
import java.util.Map;

/** Keep each layout's edits when switching. System settings and permissions stay shared. */
public final class LayoutProfiles {
    public static final String[] NAMES = {"Personal", "Work", "Evening"};
    private static final String ACTIVE = "layout.active";
    private static final String SCHEDULE = "layout.schedule";
    private LayoutProfiles() {}

    static boolean included(String key) {
        return key.equals("pages") || key.equals("favs") || key.equals("dock") ||
                key.equals("icons") || key.startsWith("icons:") || key.startsWith("pagename:") ||
                key.equals("delayed") || key.equals("delaySec") || key.equals("strictDelay") ||
                key.startsWith("seconds:") || key.startsWith("confirm:");
    }

    public static int active(SharedPreferences p) { return p.getInt(ACTIVE,0); }
    public static boolean scheduled(SharedPreferences p) { return p.getBoolean(SCHEDULE,false); }
    public static void schedule(SharedPreferences p, boolean on) {
        p.edit().putBoolean(SCHEDULE,on).apply();
    }

    public static void switchTo(SharedPreferences p, int target) {
        int from = active(p);
        if (from == target) return;
        String old = "layout." + from + ".", next = "layout." + target + ".";
        Map<String,?> all = p.getAll();
        SharedPreferences.Editor e = p.edit();
        boolean exists = all.containsKey(next + "saved");
        for (String k : all.keySet()) if (k.startsWith(old)) e.remove(k);
        all.forEach((k,v) -> {
            if (included(k)) {
                PreferenceSnapshot.write(e, old + k, v);
                if (exists) e.remove(k);
            }
        });
        if (exists) all.forEach((k,v) -> {
            if (k.startsWith(next) && included(k.substring(next.length())))
                PreferenceSnapshot.write(e, k.substring(next.length()), v);
        });
        e.putBoolean(old + "saved",true).putInt(ACTIVE,target).apply();
    }

    static int atHour(int hour) { return hour < 9 ? 0 : hour < 18 ? 1 : 2; }
    public static void refresh(SharedPreferences p) {
        if (scheduled(p)) switchTo(p, atHour(java.time.LocalTime.now().getHour()));
    }
}
