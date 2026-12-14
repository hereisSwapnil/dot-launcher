package app.hereisswapnil.dot;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.app.role.RoleManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.di.AppContainer;
import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.core.platform.LockService;
import app.hereisswapnil.dot.feature.drawer.domain.repository.AppRepository;
import app.hereisswapnil.dot.feature.settings.presentation.SettingsViewModel;
import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;

public class SettingsActivity extends Activity {

    private SettingsViewModel   settingsVm;
    private AppRepository       appRepository;
    private WellbeingRepository wellbeingRepository;
    private PresetRegistry      presets;
    private LinearLayout        box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        AppContainer c = DotApp.from(this);
        settingsVm          = c.createSettingsViewModel();
        appRepository       = c.appRepository;
        wellbeingRepository = c.wellbeingRepository;
        presets             = c.presetRegistry;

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

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onDestroy() {
        settingsVm.destroy();
        super.onDestroy();
    }

    void render() {
        box.removeAllViews();
        TextView title = new TextView(this);
        title.setText("Dot settings");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setPadding(0, dp(8), 0, dp(16));
        box.addView(title);

        RoleManager rm = getSystemService(RoleManager.class);
        boolean isHome = rm != null && rm.isRoleHeld(RoleManager.ROLE_HOME);
        row("Default home app", isHome ? "Dot is your home app" : "Tap to make Dot your home app", () -> {
            if (isHome) start(Settings.ACTION_HOME_SETTINGS);
            else if (rm != null) startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
        });

        row("Theme", settingsVm.getThemeLabel(), () -> {
            settingsVm.cycleTheme();
            render();
        });
        row("Text size", settingsVm.getFontLabel(), () -> {
            settingsVm.cycleFont();
            render();
        });
        row("Alignment", settingsVm.getAlignLabel(), () -> {
            settingsVm.cycleAlign();
            render();
        });

        boolean wall = settingsVm.isWallpaperEnabled();
        row("Background", wall ? "Wallpaper" : "Solid colour", () -> {
            settingsVm.toggleWallpaper();
            render();
        });
        row("Match system wallpaper to Dot", "Sets the home and lock screen wallpaper to Dot's colour", this::matchWallpaper);

        boolean st = wellbeingRepository.isScreenTimeEnabled();
        boolean usage = wellbeingRepository.isUsagePermissionGranted();
        row("Screen time on home", (st ? "On" : "Off") + (st && !usage ? " · needs Usage access, tap to grant" : ""), () -> {
            if (st && !usage) start(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            else {
                wellbeingRepository.setScreenTimeEnabled(!st);
                render();
            }
        });

        int d = wellbeingRepository.getDelaySeconds();
        List<Integer> delays = presets.getDelayPresets();
        row("Mindful delay length", d + " seconds · set per app by long-pressing it", () -> {
            if (delays.isEmpty()) return;
            int i = 0;
            while (i < delays.size() && delays.get(i) != d) i++;
            wellbeingRepository.setDelaySeconds(delays.get((i + 1) % delays.size()));
            render();
        });

        row("Double-tap to lock", LockService.isRunning() ? "On"
                : "Off · tap, then Installed apps → Dot: double-tap lock", () -> start(Settings.ACTION_ACCESSIBILITY_SETTINGS));

        row("Hidden apps", appRepository.getHiddenKeys().size() + " hidden", () ->
                pickHiddenApps("Hidden apps", a -> a.key));
    }

    private void pickHiddenApps(String title, Function<InstalledApp, String> idFn) {
        new Thread(() -> {
            List<InstalledApp> apps = appRepository.getAllApps();
            Collator c = Collator.getInstance();
            apps.sort((x, y) -> c.compare(appRepository.getEffectiveLabel(x), appRepository.getEffectiveLabel(y)));
            Map<String, String> rows = new LinkedHashMap<>();
            for (InstalledApp a : apps) {
                rows.putIfAbsent(idFn.apply(a), appRepository.getEffectiveLabel(a));
            }
            List<String> ids = new ArrayList<>(rows.keySet());
            Set<String> chosen = appRepository.getHiddenKeys();
            boolean[] checked = new boolean[ids.size()];
            for (int i = 0; i < checked.length; i++) checked[i] = chosen.contains(ids.get(i));
            runOnUiThread(() -> new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMultiChoiceItems(rows.values().toArray(new String[0]), checked,
                            (dlg, i, on) -> { if (on) chosen.add(ids.get(i)); else chosen.remove(ids.get(i)); })
                    .setPositiveButton("Save", (dlg, w) -> {
                        Set<String> current = appRepository.getHiddenKeys();
                        for (String id : ids) {
                            if (chosen.contains(id) != current.contains(id)) {
                                appRepository.toggleHidden(id);
                            }
                        }
                        render();
                    })
                    .setNegativeButton("Cancel", null)
                    .show());
        }).start();
    }

    private void matchWallpaper() {
        int color = settingsVm.getCurrentThemeBgColor();
        new AlertDialog.Builder(this)
                .setTitle("Replace home and lock screen wallpaper?")
                .setMessage("Both wallpapers will be replaced with Dot's solid colour.")
                .setPositiveButton("Replace", (d, w) -> new Thread(() -> {
                    Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                    b.eraseColor(color);
                    boolean ok;
                    try {
                        WallpaperManager.getInstance(this).setBitmap(b, null, true,
                                WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                        ok = true;
                    } catch (Exception e) {
                        ok = false;
                    }
                    boolean done = ok;
                    runOnUiThread(() -> Toast.makeText(this,
                            done ? "Home and lock screen wallpaper updated" : "Couldn't set wallpaper",
                            Toast.LENGTH_SHORT).show());
                }).start())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void start(String action) {
        try {
            startActivity(new Intent(action));
        } catch (Exception ignored) {}
    }

    private void row(String title, String value, Runnable onClick) {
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

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
