package app.hereisswapnil.dot.feature.orders.domain.model;

import android.app.PendingIntent;

/** Immutable snapshot of a live delivery notification. */
public final class DeliveryOrder {
    public final String        pkg;
    /** Minutes remaining, or -1 if not parseable from the notification text. */
    public final int           mins;
    /** Progress 0..1 from the notification progress bar, or -1 if not available. */
    public final float         progress;
    /** PendingIntent from the notification — fires the app's tracking deep link. */
    public final PendingIntent open;

    public final long updated;

    public DeliveryOrder(String pkg, int mins, float progress, PendingIntent open, long updated) {
        this.updated = updated;
        this.pkg      = pkg;
        this.mins     = mins;
        this.progress = progress;
        this.open     = open;
    }
}
