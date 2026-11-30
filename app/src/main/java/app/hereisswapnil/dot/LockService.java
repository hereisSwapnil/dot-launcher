package app.hereisswapnil.dot;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * Global accessibility service for:
 * 1. Global action triggers: lock screen, notification shade, take screenshot, go home.
 * 2. System-wide Double Back Tap detection: runs active while screen is ON (interactive),
 *    and unregisters completely when screen turns OFF (0% battery drain in pocket / asleep).
 * 3. Bluetooth zap auto-connect.
 */
public class LockService extends AccessibilityService {
    private static final String TAG = "LockService";
    static LockService inst;

    /** Headset names to tap, in preference order; null when idle */
    List<String> pending;
    long deadline;

    private BackTapDetector backTapDetector;
    private SharedPreferences prefs;
    private SharedPreferences.OnSharedPreferenceChangeListener prefsListener;
    private BroadcastReceiver screenReceiver;
    private boolean isScreenOn = true;

    @Override
    protected void onServiceConnected() {
        inst = this;
        Log.i(TAG, "onServiceConnected: inst=" + this);

        prefs = getSharedPreferences("dot", Context.MODE_PRIVATE);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            isScreenOn = pm.isInteractive();
        }

        backTapDetector = new BackTapDetector(this, this::onDoubleBackTap);

        // Listen for screen ON/OFF so sensors run ONLY while user is actively looking at/using phone.
        // When screen is OFF/locked in pocket, sensors are completely unregistered (0% battery drain).
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    isScreenOn = false;
                    updateBackTapState();
                } else if (Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action)) {
                    isScreenOn = true;
                    updateBackTapState();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, filter);

        prefsListener = (sp, key) -> {
            if ("gestureBackTap".equals(key)) {
                updateBackTapState();
            }
        };
        prefs.registerOnSharedPreferenceChangeListener(prefsListener);

        updateBackTapState();
    }

    private void updateBackTapState() {
        if (backTapDetector == null || prefs == null) return;
        String action = prefs.getString("gestureBackTap", "none");
        boolean enabled = !"none".equalsIgnoreCase(action);

        if (isScreenOn && enabled) {
            backTapDetector.start();
        } else {
            backTapDetector.stop();
        }
    }

    private void onDoubleBackTap() {
        if (prefs == null) return;
        String action = prefs.getString("gestureBackTap", "screenshot");
        Log.i(TAG, "System-wide Double Back Tap fired! Action: " + action);
        triggerAction(action);
    }

    public void triggerAction(String action) {
        if (action == null || "none".equalsIgnoreCase(action)) return;
        Log.i(TAG, "Executing global action: " + action);
        switch (action.toLowerCase().trim()) {
            case "screenshot":
            case "screen_shot":
            case "capture":
                performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT);
                break;
            case "lock":
            case "lock_screen":
                performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
                break;
            case "notification_shade":
            case "notifications":
            case "shade":
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
                break;
            case "app_drawer":
            case "drawer":
            case "apps":
            case "home":
                performGlobalAction(GLOBAL_ACTION_HOME);
                break;
            default:
                try {
                    Intent launch = getPackageManager().getLaunchIntentForPackage(action.trim());
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(launch);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to launch package: " + action, e);
                }
                break;
        }
    }

    /** Returns false if the service isn't on (caller falls back to opening settings itself). */
    static boolean connect(List<String> names) {
        LockService s = inst;
        if (s == null || names.isEmpty()) return false;
        s.pending = names;
        s.deadline = SystemClock.uptimeMillis() + 5000;
        s.startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        return true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (pending == null) return;
        if (SystemClock.uptimeMillis() > deadline) { pending = null; return; } // not found: leave settings open
        if (!"com.android.settings".contentEquals(String.valueOf(e.getPackageName()))) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        for (String name : pending) {
            for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(name)) {
                AccessibilityNodeInfo c = n;
                while (c != null && !c.isClickable()) c = c.getParent();
                if (c == null) continue;
                pending = null;
                c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                // the connect continues in the background once tapped
                new Handler(getMainLooper()).postDelayed(() -> performGlobalAction(GLOBAL_ACTION_HOME), 600);
                return;
            }
        }
    }

    @Override
    public boolean onUnbind(Intent intent) {
        cleanup();
        inst = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cleanup();
        inst = null;
        super.onDestroy();
    }

    private void cleanup() {
        if (backTapDetector != null) {
            backTapDetector.stop();
            backTapDetector = null;
        }
        if (screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {}
            screenReceiver = null;
        }
        if (prefs != null && prefsListener != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
            prefsListener = null;
        }
    }

    @Override
    public void onInterrupt() {}
}
