package app.hereisswapnil.dot.feature.navigation;

import android.app.Notification;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** In-memory snapshot of Google Maps guidance from Dot's shared notification listener. */
public final class RunGuidance {
    public static final String MAPS_PACKAGE = "com.google.android.apps.maps";

    public enum Maneuver { GUIDANCE, STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, U_TURN }

    public record Cue(String distance, String instruction, String detail, Maneuver maneuver) {}
    public record Route(Cue cue, Icon maneuverIcon, long posted) {}

    private static final Map<String, Route> routes = new HashMap<>();
    private static final Set<Runnable> observers = new HashSet<>();

    private RunGuidance() {}

    public static Route current() {
        Route latest = null;
        for (Route route : routes.values()) {
            if (latest == null || route.posted() > latest.posted()) latest = route;
        }
        return latest;
    }

    public static void observe(Runnable observer) {
        observers.add(observer);
        observer.run();
    }

    public static void unobserve(Runnable observer) {
        observers.remove(observer);
    }

    public static void update(StatusBarNotification entry) {
        if (!MAPS_PACKAGE.equals(entry.getPackageName())
                || !android.os.Process.myUserHandle().equals(entry.getUser())) return;
        Route route = parse(entry);
        if (route == null) {
            remove(entry);
            return;
        }
        routes.put(entry.getKey(), route);
        notifyObservers();
    }

    public static void remove(StatusBarNotification entry) {
        if (routes.remove(entry.getKey()) != null) notifyObservers();
    }

    public static void clear() {
        if (routes.isEmpty()) return;
        routes.clear();
        notifyObservers();
    }

    private static void notifyObservers() {
        for (Runnable observer : observers) observer.run();
    }

    private static Route parse(StatusBarNotification entry) {
        Notification notification = entry.getNotification();
        if (notification == null || !entry.isOngoing()) return null;
        if (!Notification.CATEGORY_NAVIGATION.equals(notification.category)) return null;
        Bundle extras = notification.extras;
        if (extras == null) return null;
        Cue cue = RunCueParser.parse(text(extras, Notification.EXTRA_TITLE),
                text(extras, Notification.EXTRA_TEXT), text(extras, Notification.EXTRA_BIG_TEXT),
                text(extras, Notification.EXTRA_SUB_TEXT));
        if (cue == null) return null;
        return new Route(cue, notification.getLargeIcon(), entry.getPostTime());
    }

    private static String text(Bundle extras, String key) {
        CharSequence value = extras.getCharSequence(key);
        return value == null ? "" : value.toString().trim();
    }
}
