package app.hereisswapnil.dot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.os.Process;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import app.hereisswapnil.dot.core.config.AppKeyResolver;
import app.hereisswapnil.dot.core.config.ConfigManager;
import app.hereisswapnil.dot.core.di.AppContainer;
import app.hereisswapnil.dot.feature.home.data.datasource.ShortcutDataSource;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;
import app.hereisswapnil.dot.feature.home.domain.repository.HomeRepository;

/**
 * Layout control from a computer. Protected by android.permission.DUMP, which only the adb shell
 * and the system hold, so other apps can't send it.
 */
public class AdbReceiver extends BroadcastReceiver {
    static final String TAG = "DotLayout";

    @Override
    public void onReceive(Context c, Intent i) {
        boolean ordered = isOrderedBroadcast();
        PendingResult done = goAsync();
        new Thread(() -> {
            try {
                String action = i.getAction();
                if (action == null) return;
                if (action.endsWith(".PREVIEW_CONFIG") || action.endsWith(".EXPORT_CONFIG")) {
                    String path = i.getStringExtra("path");
                    File file = path == null ? new File(c.getExternalFilesDir(null), "config.json") : new File(path);
                    ConfigManager manager = DotApp.from(c).configManager;
                    if (action.endsWith(".PREVIEW_CONFIG")) {
                        String changes = manager.preview(c, file);
                        if (ordered) done.setResult(1, "PREVIEW " + changes, null);
                    } else {
                        boolean ok = manager.exportFile(c, file);
                        if (ordered) done.setResult(ok ? 1 : 0, ok ? "EXPORTED" : "EXPORT_FAILED", null);
                    }
                } else if (action.endsWith(".APPLY_CONFIG")) {
                    ConfigManager.ApplyResult result = applyConfig(c, i);
                    Log.i(TAG, "APPLY_CONFIG " + result);
                    if (ordered) {
                        done.setResultCode(result == ConfigManager.ApplyResult.APPLIED ? 1 : 0);
                        done.setResultData(result.name());
                    }
                } else {
                    apply(c, i);
                }
            } catch (Exception e) {
                Log.e(TAG, "failed", e);
            } finally {
                done.finish();
            }
        }).start();
    }

    private static ConfigManager.ApplyResult applyConfig(Context c, Intent i) {
        ConfigManager manager = DotApp.from(c).configManager;
        String json = i.getStringExtra("json");
        if (json != null) return manager.apply(c, json);
        String path = i.getStringExtra("path");
        File file = path != null ? new File(path)
                : new File(c.getExternalFilesDir(null), "config.json");
        return manager.applyFile(c, file);
    }

    static void apply(Context c, Intent i) {
        String action = i.getAction();
        if (action == null) return;

        AppContainer container = DotApp.from(c);
        if (action.endsWith(".LIST_SHORTCUTS")) {
            String pkg = i.getStringExtra("pkg");
            for (ShortcutInfo si : ShortcutDataSource.forApp(c, pkg, Process.myUserHandle())) {
                Log.i(TAG, "shortcut " + pkg + "::" + si.getId() + " | " + ShortcutDataSource.label(si));
            }
            return;
        }

        AppKeyResolver resolver = new AppKeyResolver(container.appRepository.getAllApps());
        HomeRepository homeRepo = container.homeRepository;

        List<String> keys = new ArrayList<>();
        String apps = i.getStringExtra("apps");
        if (apps != null) {
            for (String pkg : apps.split(",")) {
                String k = resolver.resolveAppKey(pkg.trim());
                if (k == null) Log.w(TAG, "not installed or not launchable: " + pkg);
                else if (!keys.contains(k)) keys.add(k);
            }
        }

        if (action.endsWith(".SET_DOCK")) {
            List<String> out = new ArrayList<>();
            String items = i.getStringExtra("items");
            if (items != null) {
                for (String it : items.split(",")) {
                    String[] pp = it.trim().split("::", 2);
                    if (pp.length == 1) {
                        String k = resolver.resolveAppKey(pp[0]);
                        if (k != null) out.add(k);
                        else Log.w(TAG, "no app " + pp[0]);
                        continue;
                    }
                    boolean found = false;
                    for (ShortcutInfo si : ShortcutDataSource.forApp(c, pp[0], Process.myUserHandle())) {
                        if (si.getId().equals(pp[1])) {
                            out.add(ShortcutDataSource.entry(si, c));
                            found = true;
                        }
                    }
                    if (!found) Log.w(TAG, "no shortcut " + it);
                }
            }
            homeRepo.saveDockEntries(out.subList(0, Math.min(out.size(), Configs.MAX_DOCK)));
            Log.i(TAG, "dock: " + out.size() + " items");
            return;
        }

        if (action.endsWith(".SET_HOME")) {
            homeRepo.saveFavoriteKeys(keys.subList(0, Math.min(keys.size(), Configs.MAX_FAVORITES)));
            Log.i(TAG, "home: " + keys.size() + " apps");
            return;
        }

        String name = i.getStringExtra("name");
        if (name == null || name.trim().isEmpty()) {
            Log.w(TAG, "missing --es name");
            return;
        }
        name = name.trim();
        List<IconPage> pages = homeRepo.getIconPages();
        IconPage matched = null;
        for (IconPage page : pages) {
            if (page.name.equalsIgnoreCase(name)) {
                matched = page;
                break;
            }
        }

        if (i.getBooleanExtra("delete", false)) {
            if (matched == null || pages.size() == 1) {
                Log.w(TAG, "can't delete " + name);
                return;
            }
            homeRepo.deletePage(matched.id);
            Log.i(TAG, "deleted page " + name);
            return;
        }

        String targetId;
        if (matched == null) {
            if (pages.size() == 1 && pages.get(0).appKeys.isEmpty()) {
                targetId = pages.get(0).id;
                homeRepo.renamePage(targetId, name);
            } else {
                targetId = homeRepo.createPageAfter(pages.size() - 1, name);
            }
        } else {
            targetId = matched.id;
            homeRepo.renamePage(targetId, name);
        }
        homeRepo.savePageApps(targetId, keys.subList(0, Math.min(keys.size(), Configs.MAX_ICONS_PER_PAGE)));
        Log.i(TAG, "page " + name + ": " + keys.size() + " apps");
    }
}
