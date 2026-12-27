package app.hereisswapnil.dot.core.config;

import android.content.Context;
import android.os.Process;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.feature.drawer.data.datasource.AppsLocalDataSource;

/**
 * Resolves human-friendly config identifiers (package names, {@code pkg#clone},
 * {@code pkg#work}, component names, or full app keys) to canonical app keys,
 * and maps canonical keys back to exportable identifiers.
 */
public final class AppKeyResolver {

    private final List<InstalledApp> apps;
    private final Map<String, String> keyByPkg = new HashMap<>();
    private final Map<String, InstalledApp> appByKey = new HashMap<>();
    private final Map<String, String> pkgByKey = new HashMap<>();

    public AppKeyResolver(Context context) {
        this(new AppsLocalDataSource(context).load());
    }

    public AppKeyResolver(List<InstalledApp> apps) {
        this.apps = apps;
        for (InstalledApp a : apps) {
            keyByPkg.putIfAbsent(a.pkg, a.key);
            appByKey.put(a.key, a);
            pkgByKey.put(a.key, a.pkg);
        }
    }

    public List<InstalledApp> getApps() {
        return apps;
    }

    /**
     * Resolve a config identifier to a canonical installed app key, or null if not found.
     * Supports full keys, profile-qualified identifiers ({@code #0}, {@code #clone},
     * {@code #work}, {@code #95}), plain package names, and component names.
     */
    public String resolveAppKey(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) return null;
        String id = identifier.trim();

        if (appByKey.containsKey(id)) return id;

        if (id.contains("#")) {
            String[] parts = id.split("#", 2);
            String targetPkg = parts[0].trim();
            String qualifier = parts[1].toLowerCase(java.util.Locale.ROOT).trim();

            for (InstalledApp a : apps) {
                if (a.pkg.equalsIgnoreCase(targetPkg) || a.cn.flattenToString().equalsIgnoreCase(targetPkg)) {
                    String serial = a.key.contains("#") ? a.key.substring(a.key.lastIndexOf('#') + 1) : "0";
                    boolean isPrimary = "0".equals(serial) || a.user.equals(Process.myUserHandle());

                    if (isPrimary && ("0".equals(qualifier) || "main".equals(qualifier) || "personal".equals(qualifier))) {
                        return a.key;
                    }
                    if (!isPrimary) {
                        if (qualifier.equals(serial)
                                || "clone".equals(qualifier)
                                || "dual".equals(qualifier)
                                || "dual_app".equals(qualifier)
                                || "work".equals(qualifier)) {
                            return a.key;
                        }
                    }
                }
            }
        }

        for (InstalledApp a : apps) {
            if (a.pkg.equalsIgnoreCase(id) && a.isPrimaryProfile()) {
                return a.key;
            }
        }

        if (keyByPkg.containsKey(id)) return keyByPkg.get(id);

        if (id.contains("/")) {
            String pkg = id.substring(0, id.indexOf('/'));
            for (InstalledApp a : apps) {
                if (a.pkg.equalsIgnoreCase(pkg) && a.isPrimaryProfile()) {
                    return a.key;
                }
            }
            if (keyByPkg.containsKey(pkg)) return keyByPkg.get(pkg);
        }

        return null;
    }

    /** Convert a canonical app key back to a clean package name for config export. */
    public String toExportIdentifier(String key) {
        String pkg = pkgByKey.get(key);
        if (pkg != null) return pkg;
        return key.contains("/") ? key.substring(0, key.indexOf('/')) : key;
    }
}
