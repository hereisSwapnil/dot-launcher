package app.hereisswapnil.dot.core.model;

import android.content.ComponentName;
import android.content.pm.LauncherActivityInfo;
import android.os.Process;
import android.os.UserHandle;

/**
 * Immutable representation of a single launchable activity.
 *
 * <p>Named {@code InstalledApp} to avoid confusion with {@code android.app.Application}.
 * Pragmatically holds Android {@link ComponentName} / {@link UserHandle} because
 * Dot is a launcher.
 */
public final class InstalledApp {
    public final String key;
    public final String pkg;
    public final String label;
    public final ComponentName cn;
    public final UserHandle user;
    /** Only populated when the icon-page grid or dock needs to render it. */
    public final LauncherActivityInfo info;

    public InstalledApp(String key, ComponentName cn, UserHandle user,
                        String label, LauncherActivityInfo info) {
        this.key   = key;
        this.cn    = cn;
        this.pkg   = cn.getPackageName();
        this.user  = user;
        this.label = label;
        this.info  = info;
    }

    /** True when this activity belongs to the primary/personal user profile. */
    public boolean isPrimaryProfile() {
        return key.endsWith("#0") || Process.myUserHandle().equals(user);
    }

    /** Returns {@code customLabel} if non-null, otherwise the system label. */
    public String effectiveLabel(String customLabel) {
        return customLabel != null ? customLabel : label;
    }
}
