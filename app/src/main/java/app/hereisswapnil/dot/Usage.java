package app.hereisswapnil.dot;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import java.util.Calendar;

/** Today's screen time, computed on demand from usage events. Nothing runs in the background. */
final class Usage {
    static boolean granted(Context c) {
        return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    /** Blocking: call off the main thread. Time in apps other than this launcher since midnight. */
    static long today(Context c) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long now = System.currentTimeMillis();
        UsageEvents ev = c.getSystemService(UsageStatsManager.class).queryEvents(cal.getTimeInMillis(), now);
        UsageEvents.Event e = new UsageEvents.Event();
        String self = c.getPackageName(), cur = null;
        long since = 0, total = 0;
        // ponytail: an app already open at midnight is counted from its next resume only.
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            int t = e.getEventType();
            long ts = e.getTimeStamp();
            if (t == UsageEvents.Event.ACTIVITY_RESUMED) {
                if (cur != null) total += ts - since;
                cur = e.getPackageName().equals(self) ? null : e.getPackageName();
                since = ts;
            } else if (t == UsageEvents.Event.SCREEN_NON_INTERACTIVE
                    || (t == UsageEvents.Event.ACTIVITY_PAUSED && e.getPackageName().equals(cur))) {
                if (cur != null) total += ts - since;
                cur = null;
            }
        }
        if (cur != null) total += now - since;
        return total;
    }

    static String fmt(long ms) {
        long m = ms / 60000;
        return m < 60 ? m + "m" : (m / 60) + "h " + (m % 60) + "m";
    }
}
