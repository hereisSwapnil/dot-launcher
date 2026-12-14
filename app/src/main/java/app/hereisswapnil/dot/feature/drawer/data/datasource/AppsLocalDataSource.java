package app.hereisswapnil.dot.feature.drawer.data.datasource;

import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;

import java.util.ArrayList;
import java.util.List;

import app.hereisswapnil.dot.core.model.InstalledApp;

/** Queries the Android {@link LauncherApps} system service to list installed launchable activities. */
public class AppsLocalDataSource {
    private final Context context;

    public AppsLocalDataSource(Context context) {
        this.context = context;
    }

    /** Blocking — must be called from a background thread. */
    public List<InstalledApp> load() {
        LauncherApps la = context.getSystemService(LauncherApps.class);
        UserManager  um = context.getSystemService(UserManager.class);
        UserHandle   me = Process.myUserHandle();
        List<InstalledApp> out = new ArrayList<>();

        for (UserHandle u : la.getProfiles()) {
            long   serial = um.getSerialNumberForUser(u);
            String suffix = u.equals(me) ? "" : " (work)";

            for (LauncherActivityInfo info : la.getActivityList(null, u)) {
                android.content.ComponentName cn = info.getComponentName();
                if (cn.getPackageName().equals(context.getPackageName())) continue;

                String key = cn.flattenToString() + "#" + serial;
                out.add(new InstalledApp(key, cn, u, info.getLabel() + suffix, info));
            }
        }
        return out;
    }
}
