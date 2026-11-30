package app.hereisswapnil.dot;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * performGlobalAction (lock screen, notification shade), plus zap's auto-connect: apps can't call
 * Bluetooth connect(), so this opens Bluetooth settings, taps the paired headset row, and goes home.
 * Events arrive only from Settings and Dot, and are ignored unless a connect is pending.
 */
public class LockService extends AccessibilityService {
    static LockService inst;
    /** headset names to tap, in preference order; null when idle */
    List<String> pending;
    long deadline;

    @Override protected void onServiceConnected() {
        inst = this;
        android.util.Log.i("LockService", "onServiceConnected: inst=" + this);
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

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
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
                new android.os.Handler(getMainLooper()).postDelayed(() -> performGlobalAction(GLOBAL_ACTION_HOME), 600);
                return;
            }
        }
    }

    @Override public boolean onUnbind(Intent intent) {
        inst = null;
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        inst = null;
        super.onDestroy();
    }

    @Override public void onInterrupt() {}
}
