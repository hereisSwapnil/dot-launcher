package app.hereisswapnil.dot;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.graphics.Bitmap;
import android.widget.Toast;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public class SettingsActivity extends Activity {
    static final String[] THEMES = {"Dark", "Light", "Black (AMOLED)"};
    static final String[] SIZES = {"Small", "Medium", "Large"};
    static final String[] ALIGN = {"Left", "Center", "Right"};
    static final int[] DELAYS = Configs.DELAY_PRESETS;

    SharedPreferences p;
    LinearLayout box;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        p = App.prefs(this);
        ScrollView sv = new ScrollView(this);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        sv.addView(box);
        sv.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars());
            box.setPadding(dp(20), i.top + dp(16), dp(20), i.bottom + dp(16));
            return in;
        });
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    void render() {
        box.removeAllViews();
        TextView title = new TextView(this);
        title.setText("Dot settings");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setPadding(0, dp(8), 0, dp(16));
        box.addView(title);
        RoleManager rm = getSystemService(RoleManager.class);
        boolean isHome = rm.isRoleHeld(RoleManager.ROLE_HOME);
        row("Default home app", isHome ? "Dot is your home app" : "Tap to make Dot your home app", () -> {
            if (isHome) start(Settings.ACTION_HOME_SETTINGS);
            else startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
        });
        row("Theme", THEMES[p.getInt("theme", 0)], () -> cycle("theme", 0, 3));
        row("Text size", SIZES[p.getInt("font", 1)], () -> cycle("font", 1, 3));
        row("Alignment", ALIGN[p.getInt("align", 0)], () -> cycle("align", 0, 3));
        boolean wall = p.getBoolean("wallpaper", true);
        row("Background", wall ? "Wallpaper" : "Solid colour", () -> flip("wallpaper", true));
        row("Match system wallpaper to Dot", "Sets the home and lock screen wallpaper to Dot's colour", this::matchWallpaper);

        boolean st = p.getBoolean("screentime", true), usage = Usage.granted(this);
        row("Screen time on home", (st ? "On" : "Off") + (st && !usage ? " · needs Usage access, tap to grant" : ""), () -> {
            if (st && !usage) start(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            else flip("screentime", true);
        });

        int d = p.getInt("delaySec", 5);
        row("Mindful delay length", d + " seconds · set per app by long-pressing it", () -> {
            int i = 0;
            while (i < DELAYS.length && DELAYS[i] != d) i++;
            p.edit().putInt("delaySec", DELAYS[(i + 1) % DELAYS.length]).apply();
            render();
        });

        row("Double-tap to lock", LockService.inst != null ? "On"
                : "Off · tap, then Installed apps → Dot: double-tap lock", () -> start(Settings.ACTION_ACCESSIBILITY_SETTINGS));

        row("Hidden apps", App.set(p, "hidden").size() + " hidden", () ->
                pick("Hidden apps", "hidden", a -> a.key));
    }

    /** Multi-select over all apps, storing id(app) in the string set prefKey. */
    void pick(String title, String prefKey, Function<App, String> id) {
        new Thread(() -> {
            List<App> apps = App.load(this);
            Collator c = Collator.getInstance();
            apps.sort((x, y) -> c.compare(App.label(p, x), App.label(p, y)));
            Map<String, String> rows = new LinkedHashMap<>(); // id -> label, dedupes per-package ids
            for (App a : apps) rows.putIfAbsent(id.apply(a), App.label(p, a));
            List<String> ids = new ArrayList<>(rows.keySet());
            Set<String> chosen = App.set(p, prefKey);
            boolean[] checked = new boolean[ids.size()];
            for (int i = 0; i < checked.length; i++) checked[i] = chosen.contains(ids.get(i));
            runOnUiThread(() -> new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMultiChoiceItems(rows.values().toArray(new String[0]), checked,
                            (dlg, i, on) -> { if (on) chosen.add(ids.get(i)); else chosen.remove(ids.get(i)); })
                    .setPositiveButton("Save", (dlg, w) -> { p.edit().putStringSet(prefKey, chosen).apply(); render(); })
                    .setNegativeButton("Cancel", null)
                    .show());
        }).start();
    }

    void cycle(String key, int def, int n) {
        p.edit().putInt(key, (p.getInt(key, def) + 1) % n).apply();
        render();
    }

    void flip(String key, boolean def) {
        p.edit().putBoolean(key, !p.getBoolean(key, def)).apply();
        render();
    }

    void matchWallpaper() {
        int color = HomeActivity.COLORS[p.getInt("theme", 0)][0];
        new AlertDialog.Builder(this)
                .setTitle("Replace home and lock screen wallpaper?")
                .setMessage("Both wallpapers will be replaced with Dot's solid colour.")
                .setPositiveButton("Replace", (d, w) -> new Thread(() -> {
                    Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                    b.eraseColor(color);
                    boolean ok;
                    try {
                        WallpaperManager.getInstance(this).setBitmap(b, null, true, WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                        ok = true;
                    } catch (Exception e) {
                        ok = false;
                    }
                    boolean done = ok;
                    runOnUiThread(() -> Toast.makeText(this, done ? "Home and lock screen wallpaper updated" : "Couldn't set wallpaper", Toast.LENGTH_SHORT).show());
                }).start())
                .setNegativeButton("Cancel", null)
                .show();
    }

    void start(String action) {
        try {
            startActivity(new Intent(action));
        } catch (Exception ignored) {}
    }

    void row(String title, String value, Runnable onClick) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, dp(14), 0, dp(14));
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        r.setBackgroundResource(tv.resourceId);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        v.setAlpha(0.7f);
        r.addView(t);
        r.addView(v);
        r.setOnClickListener(x -> onClick.run());
        box.addView(r);
    }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
