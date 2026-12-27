package app.hereisswapnil.dot.core.action;

/**
 * Port (interface) for executing a launcher action by its canonical id.
 *
 * <p>Lives in {@code core/action} so domain use-cases can depend on it
 * without importing Android platform types. The concrete implementation
 * ({@code ActionExecutorImpl}) lives in {@code core/platform} alongside
 * {@code LockService} and other Android components.
 *
 * <p>Canonical action ids: {@code none}, {@code lock_screen},
 * {@code notification_shade}, {@code quick_settings}, {@code screenshot},
 * {@code recents}, {@code app_drawer}, {@code zap}, {@code settings},
 * {@code flashlight}, {@code camera}, or any package name.
 */
public interface ActionExecutor {

    /**
     * Callbacks for actions that require the host Activity's context.
     * Implemented by the Activity/Fragment, not by platform code.
     */
    interface HostCallbacks {
        void openDrawer();
        void zapBluetooth();
        void openSettings();
        void openPackage(String packageName);
    }

    /**
     * Execute the action identified by {@code actionId}.
     *
     * @param actionId canonical action id (see class-level javadoc)
     * @param host     Activity callbacks; may be null for system-only actions
     */
    void execute(String actionId, HostCallbacks host);

    /**
     * Trigger an accessibility global action directly.
     * Returns true if the accessibility service handled it.
     *
     * @param globalAction one of {@code AccessibilityService.GLOBAL_ACTION_*}
     * @param fallbackToast user-visible message shown when the service is off;
     *                      null = no toast
     */
    boolean runGlobal(int globalAction, String fallbackToast);
}
