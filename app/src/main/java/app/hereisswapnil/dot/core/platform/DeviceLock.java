package app.hereisswapnil.dot.core.platform;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** Locks the device without enabling Dot's Accessibility Service. */
public final class DeviceLock {

    private DeviceLock() {}

    public static ComponentName adminComponent(Context context) {
        return new ComponentName(context, DotDeviceAdminReceiver.class);
    }

    public static boolean isEnabled(Context context) {
        DevicePolicyManager manager = context.getSystemService(DevicePolicyManager.class);
        return manager != null && manager.isAdminActive(adminComponent(context));
    }

    /**
     * Locks immediately when the user has enabled Dot's device-admin capability.
     *
     * @return true when the lock request was submitted, false when setup is still needed
     */
    public static boolean lock(Context context) {
        DevicePolicyManager manager = context.getSystemService(DevicePolicyManager.class);
        if (manager == null || !manager.isAdminActive(adminComponent(context))) return false;
        try {
            manager.lockNow();
            return true;
        } catch (SecurityException ignored) {
            // The user may revoke device-admin access between the active check and lockNow().
            return false;
        }
    }

    public static Intent activationIntent(Context context) {
        return new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent(context))
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "Dot uses this only to lock the screen when you double-tap.");
    }
}
