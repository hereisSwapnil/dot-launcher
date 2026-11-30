package app.hereisswapnil.dot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Layout control from a computer. Protected by android.permission.DUMP, which only the adb shell
 * and the system hold, so other apps can't send it.
 *
 *   adb shell am broadcast -n app.hereisswapnil.dot/.AdbReceiver -a app.hereisswapnil.dot.SET_PAGE \
 *       --es name Food --es apps in.swiggy.android,com.application.zomato
 *   ... -a app.hereisswapnil.dot.SET_PAGE --es name Food --ez delete true
 *   ... -a app.hereisswapnil.dot.SET_HOME --es apps com.whatsapp,com.fampay.in
 *
 * SET_PAGE creates the page if no page has that name, otherwise replaces its apps.
 */
public class AdbReceiver extends BroadcastReceiver {
    static final String TAG = "DotLayout";

    @Override public void onReceive(Context c, Intent i) {
        PendingResult done = goAsync();
        new Thread(() -> {
            try {
                apply(c, i);
            } catch (Exception e) {
                Log.e(TAG, "failed", e);
            } finally {
                done.finish();
            }
        }).start();
    }

    static void apply(Context c, Intent i) {
        String action = i.getAction();
        if (action == null) return;

        if (action.endsWith(".APPLY_CONFIG")) {
            String json = i.getStringExtra("json");
            if (json != null && !json.trim().isEmpty()) {
                boolean ok = ConfigManager.apply(c, json);
                Log.i(TAG, "APPLY_CONFIG (inline json): " + (ok ? "success" : "failed"));
                return;
            }
            String path = i.getStringExtra("path");
            java.io.File file = path != null ? new java.io.File(path)
                    : new java.io.File(c.getExternalFilesDir(null), "config.json");
            boolean ok = ConfigManager.applyFile(c, file);
            Log.i(TAG, "APPLY_CONFIG (" + file.getAbsolutePath() + "): " + (ok ? "success" : "failed"));
            return;
        }

        if (action.endsWith(".EXPORT_CONFIG")) {
            String path = i.getStringExtra("path");
            java.io.File file = path != null ? new java.io.File(path)
                    : new java.io.File(c.getExternalFilesDir(null), "config.json");
            boolean ok = ConfigManager.exportFile(c, file);
            Log.i(TAG, "EXPORT_CONFIG (" + file.getAbsolutePath() + "): " + (ok ? "success" : "failed"));
            return;
        }

        SharedPreferences p = App.prefs(c);
        Map<String, String> keyByPkg = new HashMap<>();
        for (App a : App.load(c)) keyByPkg.putIfAbsent(a.pkg, a.key); // personal profile is listed first
        List<String> keys = new ArrayList<>();
        String apps = i.getStringExtra("apps");
        if (apps != null) for (String pkg : apps.split(",")) {
            String k = keyByPkg.get(pkg.trim());
            if (k == null) Log.w(TAG, "not installed or not launchable: " + pkg);
            else if (!keys.contains(k)) keys.add(k);
        }

        if (action.endsWith(".LIST_SHORTCUTS")) {
            String pkg = i.getStringExtra("pkg");
            for (android.content.pm.ShortcutInfo si : Dock.forApp(c, pkg, android.os.Process.myUserHandle()))
                Log.i(TAG, "shortcut " + pkg + "::" + si.getId() + " | " + Dock.label(si));
            return;
        }

        if (action.endsWith(".SET_DOCK")) {
            // --es items "pkg,pkg::shortcutId" (app, or one of its shortcuts)
            List<String> out = new ArrayList<>();
            String items = i.getStringExtra("items");
            if (items != null) for (String it : items.split(",")) {
                String[] pp = it.trim().split("::", 2);
                if (pp.length == 1) {
                    String k = keyByPkg.get(pp[0]);
                    if (k != null) out.add(k); else Log.w(TAG, "no app " + pp[0]);
                    continue;
                }
                boolean found = false;
                for (android.content.pm.ShortcutInfo si : Dock.forApp(c, pp[0], android.os.Process.myUserHandle()))
                    if (si.getId().equals(pp[1])) { out.add(Dock.entry(si, c)); found = true; }
                if (!found) Log.w(TAG, "no shortcut " + it);
            }
            App.saveKeys(p, "dock", out.subList(0, Math.min(out.size(), HomeActivity.MAX_DOCK)));
            Log.i(TAG, "dock: " + out.size() + " items");
            return;
        }

        if (action.endsWith(".SET_PODBAR_CODE")) {
            // --es code 123456  (PodBar's pairing code, so zap can ask the Macs to release Buds)
            p.edit().putString("podbarCode", i.getStringExtra("code")).apply();
            Log.i(TAG, "podbar code set");
            return;
        }

        if (action.endsWith(".SET_HOME")) {
            App.saveKeys(p, "favs", keys.subList(0, Math.min(keys.size(), HomeActivity.MAX_FAVS)));
            Log.i(TAG, "home: " + keys.size() + " apps");
            return;
        }

        String name = i.getStringExtra("name");
        if (name == null || name.trim().isEmpty()) { Log.w(TAG, "missing --es name"); return; }
        name = name.trim();
        List<String> pages = App.pages(p);
        String id = null;
        for (String pid : pages) if (App.pageName(p, pid).equalsIgnoreCase(name)) id = pid;

        if (i.getBooleanExtra("delete", false)) {
            if (id == null || pages.size() == 1) { Log.w(TAG, "can't delete " + name); return; }
            pages.remove(id);
            p.edit().putString("pages", String.join("\n", pages))
                    .remove(App.listKey(id)).remove("pagename:" + id).apply();
            Log.i(TAG, "deleted page " + name);
            return;
        }

        if (id == null) {
            // Reuse the untouched default page instead of leaving an empty "Apps" page around.
            if (pages.size() == 1 && App.keys(p, App.listKey(pages.get(0))).isEmpty()) id = pages.get(0);
            else { id = Long.toString(System.currentTimeMillis(), 36); pages.add(id); }
        }
        p.edit().putString("pages", String.join("\n", pages))
                .putString("pagename:" + id, name)
                .putString(App.listKey(id), String.join("\n", keys.subList(0, Math.min(keys.size(), HomeActivity.MAX_ICONS))))
                .apply();
        Log.i(TAG, "page " + name + ": " + keys.size() + " apps");
    }
}
