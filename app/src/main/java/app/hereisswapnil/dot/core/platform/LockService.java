package app.hereisswapnil.dot.core.platform;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * Global accessibility service for:
 * 1. Global action triggers (lock screen, notification shade, screenshot, recents, quick settings).
 * 2. Bluetooth zap auto-connect.
 */
public class LockService extends AccessibilityService {
    private static final String TAG = "LockService";
    public static volatile LockService inst;

    List<String> pending;
    long deadline;

    public static boolean isRunning() {
        return inst != null;
    }

    public static boolean performGlobal(int globalAction) {
        LockService s = inst;
        return s != null && s.performGlobalAction(globalAction);
    }

    @Override
    protected void onServiceConnected() {
        inst = this;
        Log.i(TAG, "onServiceConnected: inst=" + this);
    }

    /** Returns false if the service isn't on (caller falls back to opening settings itself). */
    public static boolean connect(List<String> names) {
        LockService s = inst;
        if (s == null || names.isEmpty()) return false;
        s.pending = names;
        s.deadline = SystemClock.uptimeMillis() + 5000;
        s.startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        return true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (pending == null) return;
        if (SystemClock.uptimeMillis() > deadline) { pending = null; return; }
        if (!"com.android.settings".contentEquals(String.valueOf(e.getPackageName()))) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        for (String name : pending) {
            for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(name)) {
                if (!name.equals(String.valueOf(n.getText()))) continue;
                AccessibilityNodeInfo c = n;
                while (c != null && !c.isClickable()) c = c.getParent();
                if (c == null) continue;
                pending = null;
                c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                new Handler(getMainLooper()).postDelayed(() -> performGlobalAction(GLOBAL_ACTION_HOME), 600);
                return;
            }
        }
    }

    @Override
    public boolean onUnbind(Intent intent) {
        inst = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        inst = null;
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {}
}
