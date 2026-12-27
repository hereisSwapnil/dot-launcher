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
        long now = System.currentTimeMillis();
        return usage(now - hours * 3_600_000L, now);
    }

    public java.util.Map<String,Long> day(int daysAgo) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR,-daysAgo);
        c.set(Calendar.HOUR_OF_DAY,0);
        c.set(Calendar.MINUTE,0);
        c.set(Calendar.SECOND,0);
        c.set(Calendar.MILLISECOND,0);
        long start = c.getTimeInMillis();
        c.add(Calendar.DAY_OF_YEAR,1);
        return usage(start,Math.min(System.currentTimeMillis(),c.getTimeInMillis()));
    }

    /** Credit a single foreground app, clipping sessions across midnight. */
    private java.util.Map<String,Long> usage(long from, long until) {
        java.util.Map<String,Long> totals = new java.util.HashMap<>();
        if (!isGranted()) return totals;
        UsageEvents events = context.getSystemService(UsageStatsManager.class)
                .queryEvents(from - 86_400_000L,until);
        if (events == null) return totals;
        UsageEvents.Event e = new UsageEvents.Event();
        String active = null;
        long since = from;
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            int type = e.getEventType();
            boolean resume = type == UsageEvents.Event.ACTIVITY_RESUMED;
            if (!resume && type != UsageEvents.Event.SCREEN_NON_INTERACTIVE
                    && type != UsageEvents.Event.DEVICE_SHUTDOWN
                    && !(type == UsageEvents.Event.ACTIVITY_PAUSED && e.getPackageName().equals(active))) continue;
            long ts = Math.max(e.getTimeStamp(),from);
            if (active != null && ts > since) totals.merge(active,ts-since,Long::sum);
            active = resume && !context.getPackageName().equals(e.getPackageName()) ? e.getPackageName() : null;
            since = ts;
        }
        if (active != null && until > since) totals.merge(active,until-since,Long::sum);
        return totals;
    }

    public long todayMs() {
        return day(0).values().stream().mapToLong(Long::longValue).sum();
    }

    public static String format(long ms) {
        long m = ms / 60_000;
        return m < 60 ? m + "m" : (m / 60) + "h " + (m % 60) + "m";
    }
}
