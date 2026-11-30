package app.hereisswapnil.dot;

import android.app.Notification;
import android.app.PendingIntent;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Live delivery orders, read from the ongoing tracking notification each app already posts.
 * Callbacks run on the main thread, same as HomeActivity, so the map needs no locking.
 */
public class Orders extends NotificationListenerService {
    static final List<String> PACKAGES = Configs.DEFAULT_DELIVERY_PACKAGES;
    static final Pattern MINS = Pattern.compile("(\\d+)\\s*(?:-\\s*\\d+\\s*)?min", Pattern.CASE_INSENSITIVE);

    static final class Order {
        final String pkg;
        /** minutes left, or -1 if the text has none */
        final int mins;
        /** 0..1 when the app reports progress, else -1 */
        final float progress;
        final PendingIntent open;
        Order(String pkg, int mins, float progress, PendingIntent open) {
            this.pkg = pkg; this.mins = mins; this.progress = progress; this.open = open;
        }
    }

    /** notification key -> order */
    static final Map<String, Order> live = new LinkedHashMap<>();
    static Runnable changed;

    @Override public void onListenerConnected() {
        live.clear();
        StatusBarNotification[] all = getActiveNotifications();
        if (all != null) for (StatusBarNotification n : all) put(n);
        post();
    }

    @Override public void onListenerDisconnected() {
        live.clear();
        post();
    }

    @Override public void onNotificationPosted(StatusBarNotification n) {
        live.remove(n.getKey()); // an update can drop the ongoing flag once delivered
        put(n);
        post();
    }

    @Override public void onNotificationRemoved(StatusBarNotification n) {
        if (live.remove(n.getKey()) != null) post();
    }

    void put(StatusBarNotification n) {
        android.content.SharedPreferences p = App.prefs(this);
        if (!p.getBoolean("deliveryEnabled", true)) return;
        java.util.Set<String> custom = p.getStringSet("orderPackages", null);
        java.util.Collection<String> allowed = (custom != null && !custom.isEmpty()) ? custom : PACKAGES;
        if (!allowed.contains(n.getPackageName())) return;
        Notification no = n.getNotification();
        Bundle x = no.extras;
        String text = x.getCharSequence(Notification.EXTRA_TITLE) + " " + x.getCharSequence(Notification.EXTRA_TEXT)
                + " " + x.getCharSequence(Notification.EXTRA_BIG_TEXT) + " " + x.getCharSequence(Notification.EXTRA_SUB_TEXT);
        int max = x.getInt(Notification.EXTRA_PROGRESS_MAX), cur = x.getInt(Notification.EXTRA_PROGRESS);
        boolean indet = x.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE);
        // ponytail: logged so real notifications can tune the parsing: adb logcat -s DotOrders
        Log.i("DotOrders", n.getPackageName() + " ongoing=" + n.isOngoing() + " cat=" + no.category
                + " progress=" + cur + "/" + max + (indet ? " indet" : "") + " custom=" + (no.contentView != null) + " | " + text);
        if (!n.isOngoing()) return; // promos and "rate your order" are not ongoing
        Matcher m = MINS.matcher(text);
        int mins = m.find() ? Integer.parseInt(m.group(1)) : -1;
        float progress = max > 0 && !indet ? Math.min(1f, cur / (float) max) : -1;
        live.put(n.getKey(), new Order(n.getPackageName(), mins, progress, no.contentIntent));
    }

    static void post() { if (changed != null) changed.run(); }
}
