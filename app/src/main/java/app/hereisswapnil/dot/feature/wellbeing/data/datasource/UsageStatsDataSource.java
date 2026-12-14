package app.hereisswapnil.dot.feature.wellbeing.data.datasource;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import java.util.Calendar;

/**
 * Queries {@link UsageStatsManager} to compute today's screen time.
 * Blocking — always call from a background thread.
 */
public class UsageStatsDataSource {
    private final Context context;

    public UsageStatsDataSource(Context context) {
        this.context = context;
    }

    public boolean isGranted() {
        return context.getSystemService(AppOpsManager.class)
                .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(), context.getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    /**
     * Returns per-package foreground milliseconds for the last {@code hours} hours.
     * Excludes this launcher's own package. Returns an empty map if permission denied.
     */
    public java.util.Map<String, Long> queryUsageMs(int hours) {
        java.util.Map<String, Long> result = new java.util.HashMap<>();
        if (!isGranted()) return result;
        long now  = System.currentTimeMillis();
        long from = now - (long) hours * 3_600_000L;
        String self = context.getPackageName();
        UsageEvents events = context.getSystemService(UsageStatsManager.class)
                .queryEvents(from, now);
        UsageEvents.Event e = new UsageEvents.Event();
        java.util.Map<String, Long> lastResume = new java.util.HashMap<>();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            String pkg  = e.getPackageName();
            long   ts   = e.getTimeStamp();
            int    type = e.getEventType();
            if (self.equals(pkg)) continue;
            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastResume.put(pkg, ts);
            } else if (type == UsageEvents.Event.ACTIVITY_PAUSED) {
                Long start = lastResume.remove(pkg);
                if (start != null) {
                    result.merge(pkg, ts - start, Long::sum);
                }
            }
        }
        // Add still-running apps
        for (java.util.Map.Entry<String, Long> en : lastResume.entrySet()) {
            result.merge(en.getKey(), now - en.getValue(), Long::sum);
        }
        return result;
    }

    /** Returns total foreground milliseconds since midnight, excluding this launcher. */
    public long todayMs() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        long now = System.currentTimeMillis();
        UsageEvents events = context.getSystemService(UsageStatsManager.class)
                .queryEvents(cal.getTimeInMillis(), now);

        UsageEvents.Event e    = new UsageEvents.Event();
        String            self = context.getPackageName();
        String            cur  = null;
        long              since = 0, total = 0;

        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            int  type = e.getEventType();
            long ts   = e.getTimeStamp();

            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                if (cur != null) total += ts - since;
                cur   = e.getPackageName().equals(self) ? null : e.getPackageName();
                since = ts;
            } else if (type == UsageEvents.Event.SCREEN_NON_INTERACTIVE
                    || (type == UsageEvents.Event.ACTIVITY_PAUSED
                        && e.getPackageName().equals(cur))) {
                if (cur != null) total += ts - since;
                cur = null;
            }
        }
        if (cur != null) total += now - since;
        return total;
    }

    public static String format(long ms) {
        long m = ms / 60_000;
        return m < 60 ? m + "m" : (m / 60) + "h " + (m % 60) + "m";
    }
}
