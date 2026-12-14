package app.hereisswapnil.dot.core.platform;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import app.hereisswapnil.dot.core.action.ActionExecutor;
import app.hereisswapnil.dot.core.action.ActionType;

/**
 * Concrete implementation of {@link ActionExecutor} backed by Android platform APIs
 * and {@link LockService}.
 */
public final class ActionExecutorImpl implements ActionExecutor {

    private static final String TAG = "ActionExecutor";

    private final Context context;
    private boolean torchOn = false;

    public ActionExecutorImpl(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void execute(String actionId, HostCallbacks host) {
        ActionType type = ActionType.fromId(actionId);
        switch (type) {
            case NONE:
                break;
            case LOCK_SCREEN:
                runGlobal(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, "Dot: double-tap lock");
                break;
            case NOTIFICATION_SHADE:
                if (!runGlobal(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, null)) {
                    expandShadeReflection();
                }
                break;
            case QUICK_SETTINGS:
                runGlobal(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "Dot: double-tap lock");
                break;
            case SCREENSHOT:
                runGlobal(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, "Dot: double-tap lock");
                break;
            case RECENTS:
                runGlobal(AccessibilityService.GLOBAL_ACTION_RECENTS, "Dot: double-tap lock");
                break;
            case APP_DRAWER:
                if (host != null) host.openDrawer();
                break;
            case ZAP:
                if (host != null) host.zapBluetooth();
                break;
            case SETTINGS:
                if (host != null) host.openSettings();
                break;
            case FLASHLIGHT:
                toggleTorch();
                break;
            case CAMERA:
                safeStart(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            case OPEN_APP:
            default:
                launchPackage(actionId != null ? actionId.trim() : "");
                break;
        }
    }

    @Override
    public boolean runGlobal(int globalAction, String fallbackToast) {
        if (LockService.performGlobal(globalAction)) return true;
        if (fallbackToast != null) {
            Toast.makeText(context,
                    "Turn on \"" + fallbackToast + "\" under Installed apps",
                    Toast.LENGTH_SHORT).show();
            safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        return false;
    }

    private void toggleTorch() {
        CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        if (cm == null) return;
        try {
            String[] ids = cm.getCameraIdList();
            if (ids.length > 0) {
                torchOn = !torchOn;
                cm.setTorchMode(ids[0], torchOn);
            }
        } catch (CameraAccessException e) {
            Log.e(TAG, "Torch toggle failed", e);
        }
    }

    private void expandShadeReflection() {
        try {
            Object sb = context.getSystemService("statusbar");
            if (sb != null) sb.getClass().getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Exception ignored) {}
    }

    private void launchPackage(String pkg) {
        if (pkg.isEmpty()) return;
        try {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Log.e(TAG, "Cannot launch: " + pkg, e);
        }
    }

    private void safeStart(Intent intent) {
        try { context.startActivity(intent); } catch (Exception ignored) {}
    }
}
