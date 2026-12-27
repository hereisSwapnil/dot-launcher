package app.hereisswapnil.dot.feature.orders.data.service;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;


import app.hereisswapnil.dot.feature.navigation.RunGuidance;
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
        RunGuidance.clear();
        if (dataSource != null) dataSource.clear();
        StatusBarNotification[] all = getActiveNotifications();
        if (all != null) {
            for (StatusBarNotification n : all) {
                RunGuidance.update(n);
                if (dataSource != null) parseAndPut(n);
            }
        }
    }

    @Override
    public void onListenerDisconnected() {
        RunGuidance.clear();
        if (dataSource != null) dataSource.clear();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        if (n == null) return;
        RunGuidance.update(n);
        if (dataSource == null) return;
        dataSource.remove(n.getKey());
        parseAndPut(n);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification n) {
        if (n == null) return;
        RunGuidance.remove(n);
        if (dataSource != null) dataSource.remove(n.getKey());
    }

    private void parseAndPut(StatusBarNotification n) {
        if (n == null) return;
        if (registry == null) registry = new DeliveryAppRegistry(this);
        DeliveryAppSpec spec = registry.match(n.getPackageName());
        if (spec == null) return;

        Notification no = n.getNotification();
        if (no == null || !n.isOngoing()) return;
        Bundle x = no.extras;
        if (x == null) return;

        String text = x.getCharSequence(Notification.EXTRA_TITLE)
                + " " + x.getCharSequence(Notification.EXTRA_TEXT)
                + " " + x.getCharSequence(Notification.EXTRA_BIG_TEXT)
                + " " + x.getCharSequence(Notification.EXTRA_SUB_TEXT);
        int max = x.getInt(Notification.EXTRA_PROGRESS_MAX);
        int cur = x.getInt(Notification.EXTRA_PROGRESS);
        boolean indet = x.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE);

        int mins = spec.parseMinutes(text);
        float progress = max > 0 && !indet ? Math.min(1f, cur / (float) max) : -1f;

        dataSource.put(n.getKey(), new DeliveryOrder(n.getPackageName(), mins, progress, no.contentIntent, n.getPostTime()));
    }
}
