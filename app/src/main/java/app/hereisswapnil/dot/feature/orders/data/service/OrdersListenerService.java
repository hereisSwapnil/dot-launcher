package app.hereisswapnil.dot.feature.orders.data.service;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import app.hereisswapnil.dot.feature.orders.data.datasource.DeliveryAppRegistry;
import app.hereisswapnil.dot.feature.orders.data.datasource.DeliveryAppSpec;
import app.hereisswapnil.dot.feature.orders.data.datasource.OrdersDataSource;
import app.hereisswapnil.dot.feature.orders.domain.model.DeliveryOrder;

/**
 * Android {@link NotificationListenerService} for live delivery tracking.
 * Uses {@link DeliveryAppRegistry} to match monitored packages and parse ETAs.
 */
public class OrdersListenerService extends NotificationListenerService {

    private static volatile OrdersDataSource dataSource;
    private DeliveryAppRegistry registry;

    /** Wire the shared {@link OrdersDataSource} from {@code AppContainer}. */
    public static void attachDataSource(OrdersDataSource ds) {
        dataSource = ds;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        registry = new DeliveryAppRegistry(this);
    }

    @Override
    public void onListenerConnected() {
        if (dataSource == null) return;
        dataSource.clear();
        StatusBarNotification[] all = getActiveNotifications();
        if (all != null) {
            for (StatusBarNotification n : all) parseAndPut(n);
        }
    }

    @Override
    public void onListenerDisconnected() {
        if (dataSource != null) dataSource.clear();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        if (dataSource == null || n == null) return;
        dataSource.remove(n.getKey());
        parseAndPut(n);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification n) {
        if (dataSource != null && n != null) dataSource.remove(n.getKey());
    }

    private void parseAndPut(StatusBarNotification n) {
        if (n == null) return;
        if (registry == null) registry = new DeliveryAppRegistry(this);
        DeliveryAppSpec spec = registry.match(n.getPackageName());
        if (spec == null) return;

        Notification no = n.getNotification();
        if (no == null) return;
        Bundle x = no.extras;
        if (x == null) return;

        String text = x.getCharSequence(Notification.EXTRA_TITLE)
                + " " + x.getCharSequence(Notification.EXTRA_TEXT)
                + " " + x.getCharSequence(Notification.EXTRA_BIG_TEXT)
                + " " + x.getCharSequence(Notification.EXTRA_SUB_TEXT);
        int max = x.getInt(Notification.EXTRA_PROGRESS_MAX);
        int cur = x.getInt(Notification.EXTRA_PROGRESS);
        boolean indet = x.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE);

        Log.i("DotOrders", n.getPackageName() + " ongoing=" + n.isOngoing() + " cat=" + no.category
                + " progress=" + cur + "/" + max + (indet ? " indet" : "")
                + " custom=" + (no.contentView != null) + " | " + text);

        if (!n.isOngoing()) return;

        int mins = spec.parseMinutes(text);
        float progress = max > 0 && !indet ? Math.min(1f, cur / (float) max) : -1f;

        dataSource.put(n.getKey(), new DeliveryOrder(n.getPackageName(), mins, progress, no.contentIntent));
    }
}
