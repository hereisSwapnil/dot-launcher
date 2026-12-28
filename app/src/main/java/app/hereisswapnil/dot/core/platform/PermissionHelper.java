package app.hereisswapnil.dot.core.platform;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

import app.hereisswapnil.dot.core.ui.SetupPromptDialog;
import app.hereisswapnil.dot.feature.orders.data.service.OrdersListenerService;
import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;

/**
 * Shared helpers for checking and requesting runtime permissions, Default Home role,
 * and special Android access screens.
 */
public final class PermissionHelper {

    private PermissionHelper() {}

    public static boolean isHomeRoleHeld(Context context) {
        RoleManager rm = context.getSystemService(RoleManager.class);
        return rm != null && rm.isRoleHeld(RoleManager.ROLE_HOME);
    }

    public static boolean requestHomeRole(Activity activity, int requestCode) {
        RoleManager rm = activity.getSystemService(RoleManager.class);
        if (rm == null || rm.isRoleHeld(RoleManager.ROLE_HOME)) return false;
        try {
            activity.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), requestCode);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean hasBluetoothPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isAccessibilityEnabled(Context context) {
        if (LockService.isRunning()) return true;
        return containsEnabledComponent(
                context,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                new ComponentName(context, LockService.class));
    }

    public static boolean isDeviceLockEnabled(Context context) {
        return DeviceLock.isEnabled(context);
    }

    public static boolean isNotificationAccessGranted(Context context) {
        return containsEnabledComponent(
                context,
                "enabled_notification_listeners",
                new ComponentName(context, OrdersListenerService.class));
    }

    public static void openAppDetailsSettings(Context context) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.getPackageName(), null));
        safeStart(context, i);
    }

    public static void safeStart(Context context, String action) {
        safeStart(context, new Intent(action));
    }

    public static void safeStart(Context context, Intent intent) {
        try {
            if (!(context instanceof Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            context.startActivity(intent);
        } catch (Exception ignored) {}
    }

    /**
     * Collects setup prompt items for any missing launcher permissions or special accesses.
     */
    public static List<SetupPromptDialog.Item> collectMissingSetupItems(Activity activity,
                                                                        WellbeingRepository wellbeingRepo,
                                                                        boolean deliveryEnabled,
                                                                        int reqRoleHome,
                                                                        int reqBt) {
        List<SetupPromptDialog.Item> items = new ArrayList<>();

        if (!isHomeRoleHeld(activity)) {
            items.add(new SetupPromptDialog.Item(
                    "Default home app",
                    "Required for dock shortcuts & home button",
                    "Set",
                    () -> requestHomeRole(activity, reqRoleHome)));
        }
        if (!hasBluetoothPermission(activity)) {
            items.add(new SetupPromptDialog.Item(
                    "Bluetooth",
                    "Show headset battery & ANC controls",
                    "Allow",
                    () -> activity.requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, reqBt)));
        }
        if (wellbeingRepo.isScreenTimeEnabled() && !wellbeingRepo.isUsagePermissionGranted()) {
            items.add(new SetupPromptDialog.Item(
                    "Screen time",
                    "Display today's usage on the home screen",
                    "Enable",
                    () -> safeStart(activity, Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        }
        if (!isDeviceLockEnabled(activity)) {
            items.add(new SetupPromptDialog.Item(
                    "Double-tap lock",
                    "Lock the screen without enabling Accessibility",
                    "Enable",
                    () -> safeStart(activity, DeviceLock.activationIntent(activity))));
        }
        if (deliveryEnabled && !isNotificationAccessGranted(activity)) {
            items.add(new SetupPromptDialog.Item(
                    "Delivery tracking",
                    "Live ETA countdown rings for active orders",
                    "Enable",
                    () -> safeStart(activity, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        }

        return items;
    }

    private static boolean containsEnabledComponent(Context context, String settingKey, ComponentName target) {
        String flat = Settings.Secure.getString(context.getContentResolver(), settingKey);
        if (flat == null || flat.isEmpty()) return false;
        for (String entry : flat.split(":")) {
            ComponentName cn = ComponentName.unflattenFromString(entry.trim());
            if (target.equals(cn)) return true;
        }
        return false;
    }
}
