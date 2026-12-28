package app.hereisswapnil.dot;

import android.app.Activity;
import android.view.View;
import android.view.Gravity;
import android.graphics.drawable.GradientDrawable;
import app.hereisswapnil.dot.core.ui.DotSheet;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.WallpaperManager;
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

import app.hereisswapnil.dot.core.action.ActionType;
import app.hereisswapnil.dot.core.config.PreferenceSnapshot;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.feature.home.data.LayoutProfiles;
import app.hereisswapnil.dot.core.config.PresetRegistry;
import app.hereisswapnil.dot.core.di.AppContainer;
import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.core.platform.DeviceLock;
import app.hereisswapnil.dot.core.platform.PermissionHelper;
import app.hereisswapnil.dot.core.ui.SetupPromptDialog;
import app.hereisswapnil.dot.feature.drawer.domain.repository.AppRepository;
import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;
import app.hereisswapnil.dot.feature.gestures.domain.repository.GestureRepository;
import app.hereisswapnil.dot.feature.orders.data.datasource.DeliveryAppRegistry;
import app.hereisswapnil.dot.feature.orders.data.datasource.OrdersDataSource;
import app.hereisswapnil.dot.feature.settings.domain.repository.SettingsRepository;
import app.hereisswapnil.dot.feature.settings.presentation.SettingsViewModel;
import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;

public class SettingsActivity extends Activity {

    private SettingsViewModel   settingsVm;
    private AppRepository       appRepository;
    private GestureRepository   gestureRepository;
    private WellbeingRepository wellbeingRepository;
    private DeliveryAppRegistry deliveryAppRegistry;
    private OrdersDataSource    ordersDataSource;
    private PresetRegistry      presets;
    private LinearLayout        box;
    private int fg,bg;
    private Dialog              setupDialog;
    private boolean             reopenSetupOnResume;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        AppContainer c = DotApp.from(this);
        settingsVm          = c.createSettingsViewModel();
        appRepository       = c.appRepository;
        gestureRepository   = c.gestureRepository;
        wellbeingRepository = c.wellbeingRepository;
        deliveryAppRegistry = c.deliveryAppRegistry;
        ordersDataSource    = c.ordersDataSource;
        presets             = c.presetRegistry;

        ScrollView sv = new ScrollView(this);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        sv.addView(box);
        sv.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            box.setPadding(dp(20), dp(16), dp(20), dp(16));
            return in;
        });
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        List<SetupPromptDialog.Item> missing = render();
        if (reopenSetupOnResume) {
            if (!missing.isEmpty()) showSetupPrompt(missing);
            else reopenSetupOnResume = false;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (setupDialog != null) {
            setupDialog.dismiss();
            setupDialog = null;
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 43 && res == RESULT_OK && data != null && data.getData() != null)
            reviewImport(data.getData());
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
    }

    @Override
    protected void onDestroy() {
        settingsVm.destroy();
        super.onDestroy();
    }

    List<SetupPromptDialog.Item> render() {
        box.removeAllViews();
        var appearance = settingsVm.getAppearance();
        fg = appearance.fgColor;
        bg = appearance.bgColor;
        box.getRootView().setBackgroundColor(bg);
        ((ScrollView)box.getParent()).setBackgroundColor(bg);
        int flags = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (getWindow().getInsetsController() != null)
            getWindow().getInsetsController().setSystemBarsAppearance(appearance.lightSystemBars ? flags : 0,flags);
        TextView title = new TextView(this);
        title.setText(R.string.overview_settings);
        title.setTextColor(fg);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setPadding(0, dp(8), 0, dp(16));
        box.addView(title);

        List<SetupPromptDialog.Item> missing = PermissionHelper.collectMissingSetupItems(
                this, wellbeingRepository, deliveryAppRegistry.isEnabled(), 1, 2);
        if (!missing.isEmpty()) {
            String sub = missing.size() == 1
                    ? "1 capability needs access · tap to set up"
                    : missing.size() + " capabilities need access · tap to set up";
            row("Enable permissions", sub, () -> showSetupPrompt(missing));
        }

        boolean isHome = PermissionHelper.isHomeRoleHeld(this);
        row("Default home app", isHome ? "Dot is your home app" : "Tap to make Dot your home app", () -> {
            if (isHome) start(Settings.ACTION_HOME_SETTINGS);
            else PermissionHelper.requestHomeRole(this, 1);
        });

        android.content.SharedPreferences prefs = PrefKeys.prefs(this);
        section("Layouts");
        choices("Saved layout", LayoutProfiles.NAMES, LayoutProfiles.active(prefs), i -> {
            LayoutProfiles.schedule(prefs,false);
            LayoutProfiles.switchTo(prefs,i);
        });
        toggle("Daily schedule",LayoutProfiles.scheduled(prefs),() -> {
            LayoutProfiles.schedule(prefs,!LayoutProfiles.scheduled(prefs));
            LayoutProfiles.refresh(prefs);
            render();
        });
        caption("Personal 00:00   ·   Work 09:00   ·   Evening 18:00");
        row("Import configuration", "Review a JSON file before applying", () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain"});
            startActivityForResult(pick,43);
        });
        if (PreferenceSnapshot.available(this)) {
            row("Restore previous setup", "Settings before the last config import", () ->
                    new AlertDialog.Builder(this).setTitle("Restore settings?")
                            .setMessage("Replaces current preferences and saved layouts. Wallpaper images stay unchanged.")
                            .setNegativeButton("Cancel",null).setPositiveButton("Restore",(dialog,w) ->
                            new Thread(() -> {
                                boolean restored = DotApp.from(this).configManager.restore(this);
                                runOnUiThread(() -> {
                                    if (isDestroyed()) return;
                                    Toast.makeText(this, restored ? "Settings restored" : "Restore failed",Toast.LENGTH_SHORT).show();
                                    render();
                                });
                            }).start()).show());
        }
        section("Appearance");
        var repo = DotApp.from(this).settingsRepository;
        choices("Theme",presets.getThemes().stream().map(t -> t.label).toArray(String[]::new),
                prefs.getBoolean("customColorsEnabled",false) ? -1 : repo.getThemeIndex(),
                i -> prefs.edit().putInt("theme",i).putBoolean("customColorsEnabled",false).apply());
        choices("Text size",presets.getFontScales().stream().map(t -> t.label).toArray(String[]::new),
                repo.getFontIndex(),i -> prefs.edit().putInt("font",i).apply());
        choices("Alignment",presets.getAlignments().stream().map(t -> t.label).toArray(String[]::new),
                repo.getAlignIndex(),i -> prefs.edit().putInt("align",i).apply());
        float[] sat = {0,.3f,1}, alpha = {.9f,.78f,1};
        int active = -1;
        for (int i=0;i<sat.length;i++) if (appearance.iconSaturation == sat[i] && appearance.iconAlpha == alpha[i]) active=i;
        choices("App icons",new String[]{"Mono","Muted","Colour"},active,
                i -> prefs.edit().putFloat("iconSaturation",sat[i]).putFloat("iconAlpha",alpha[i]).apply());
        toggle("Use wallpaper",settingsVm.isWallpaperEnabled(),() -> {settingsVm.toggleWallpaper();render();});
        row("Match system wallpaper to Dot", "Sets the home and lock screen wallpaper to Dot's colour", this::matchWallpaper);

        section("Clock and date");
        flag("Clock","showClock",appearance.showClock);
        if (appearance.showClock)
            toggle("AM/PM in 12-hour time",appearance.clockFormat12.contains("a"),() -> {
                prefs.edit().putString("clockFormat12",appearance.clockFormat12.contains("a") ? "h:mm" : "h:mm a").apply();
                render();
            });
        flag("Date","showDate",appearance.showDate);
        flag("Next alarm","nextAlarm",prefs.getBoolean("nextAlarm",false));
        section("Navigation");
        String buttonKey = app.hereisswapnil.dot.feature.audio.data.config.AudioConfigSection.SHOW_BUTTON;
        boolean showButton = prefs.getBoolean(buttonKey,true) && appearance.zapEnabled;
        toggle("Headphone button",showButton,() -> {
            var editor = prefs.edit().putBoolean(buttonKey,!showButton);
            if (!showButton) editor.putBoolean("zapEnabled",true);
            editor.apply();
            render();
        });
        row("Gestures", "Assign actions and try gestures", this::gestures);
        row("Hidden apps", appRepository.getHiddenKeys().size() + " hidden", () ->
                pickHiddenApps("Hidden apps", a -> a.key));
        section("Wellbeing");
        boolean usageGranted = wellbeingRepository.isUsagePermissionGranted();
        boolean stPref = wellbeingRepository.isScreenTimeEnabled();
        boolean stOn = stPref && usageGranted;
        toggle("Screen time on home", stOn, () -> {
            if (!usageGranted) {
                wellbeingRepository.setScreenTimeEnabled(true);
                start(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            } else {
                wellbeingRepository.setScreenTimeEnabled(!stPref);
                render();
            }
        });

        int d = wellbeingRepository.getDelaySeconds();
        List<Integer> delays = presets.getDelayPresets();
        choices("Default delay",delays.stream().map(n -> n+" s").toArray(String[]::new),
                delays.indexOf(d),i -> wellbeingRepository.setDelaySeconds(delays.get(i)));
        flag("Strict countdown","strictDelay",wellbeingRepository.isStrictDelay());
        section("Integrations");
        row("Accessibility",PermissionHelper.isAccessibilityEnabled(this) ? "Enabled · optional system actions" : "Optional for system actions",
                () -> start(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        row("Double-tap lock", PermissionHelper.isDeviceLockEnabled(this) ? "Enabled" : "Needs device-admin access",
                () -> PermissionHelper.safeStart(this, DeviceLock.activationIntent(this)));
        boolean notifGranted = PermissionHelper.isNotificationAccessGranted(this);
        boolean deliveryPref = deliveryAppRegistry.isEnabled();
        boolean deliveryOn = deliveryPref && notifGranted;
        toggle("Delivery tracking", deliveryOn, () -> {
            if (!notifGranted) {
                deliveryAppRegistry.setEnabled(true);
                start(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            } else {
                boolean next = !deliveryPref;
                deliveryAppRegistry.setEnabled(next);
                if (!next) ordersDataSource.clear();
                render();
            }
        });

        return missing;
    }

    private void reviewImport(android.net.Uri file) {
        new Thread(() -> {
            var manager = DotApp.from(this).configManager;
            try (var input = getContentResolver().openInputStream(file);
                 var output = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                for (int n; (n=input.read(buffer)) != -1;) {
                    if (output.size()+n > 1024*1024) throw new java.io.IOException("Config too large");
                    output.write(buffer,0,n);
                }
                String text = output.toString("UTF-8");
                var original = PrefKeys.prefs(this).getAll();
                String summary = manager.preview(this,text);
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    new AlertDialog.Builder(this).setTitle("Review configuration")
                            .setMessage(summary.replace(", ","\n"))
                            .setNegativeButton("Cancel",null)
                            .setPositiveButton("Apply",(d,w) -> new Thread(() -> {
                                String result = "Settings changed. Please review again.";
                                synchronized (manager) {
                                    if (original.equals(PrefKeys.prefs(this).getAll()))
                                        result = manager.apply(this,text).name().replace('_',' ');
                                }
                                String message = result;
                                runOnUiThread(() -> {
                                    if (isDestroyed()) return;
                                    Toast.makeText(this,message,Toast.LENGTH_LONG).show();
                                    render();
                                });
                            }).start()).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,"Cannot preview this file. Check the JSON and file size.",Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void section(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(fg);
        t.setTextSize(21);
        t.setTypeface(null,android.graphics.Typeface.BOLD);
        t.setPadding(0,dp(20),0,dp(4));
        t.setAccessibilityHeading(true);
        box.addView(t);
    }

    private GradientDrawable rounded(int color,int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(radius));
        shape.setColor(color);
        return shape;
    }

    private void caption(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(DotSheet.mix(bg,fg,.78f));
        t.setTextSize(14);
        t.setPadding(0,dp(7),0,dp(7));
        box.addView(t);
    }

    private void choices(String label,String[] labels,int selected,java.util.function.IntConsumer choose) {
        caption(label);
        LinearLayout group = new LinearLayout(this);
        group.setGravity(Gravity.CENTER_VERTICAL);
        group.setPadding(dp(3),dp(3),dp(3),dp(3));
        group.setBackground(rounded(DotSheet.mix(bg,fg,.09f),16));
        for (int i=0;i<labels.length;i++) {
            int index=i;
            TextView item = new TextView(this);
            item.setText(labels[i]);
            item.setTextSize(14);
            item.setMinHeight(dp(48));
            item.setPadding(dp(3),dp(4),dp(3),dp(4));
            item.setGravity(Gravity.CENTER);
            item.setSelected(i==selected);
            item.setTextColor(i==selected ? bg : fg);
            if (i==selected) item.setBackground(rounded(fg,13));
            item.setOnClickListener(v -> { choose.accept(index); render(); });
            group.addView(item,new LinearLayout.LayoutParams(0,-1,1));
        }
        box.addView(group,-1,-2);
    }

    private void flag(String title,String key,boolean value) {
        toggle(title,value,() -> {
            PrefKeys.prefs(this).edit().putBoolean(key,!value).apply();
            render();
        });
    }

    private void toggle(String label,boolean value,Runnable click) {
        android.widget.Switch control = new android.widget.Switch(this);
        control.setText(label);
        control.setTextSize(17);
        control.setTextColor(fg);
        control.setMinHeight(dp(55));
        control.setSwitchPadding(dp(10));
        control.setChecked(value);
        control.setThumbTintList(android.content.res.ColorStateList.valueOf(value ? fg : DotSheet.mix(bg,fg,.5f)));
        control.setTrackTintList(android.content.res.ColorStateList.valueOf(DotSheet.mix(bg,fg,value ? .48f : .20f)));
        control.setOnClickListener(v -> click.run());
        box.addView(control,-1,-2);
    }

    private String readable(String id) { return "zap".equals(id) ? "Connect headphones" : id.toLowerCase(java.util.Locale.ROOT).replace('_',' '); }

    private void gestures() {
        List<GestureType> types = java.util.Arrays.asList(GestureType.DOUBLE_TAP,GestureType.SWIPE_DOWN,
                GestureType.TWO_FINGER_DOWN,GestureType.TWO_FINGER_UP,GestureType.PINCH_IN);
        String[] labels = new String[types.size()];
        for (int i=0; i<types.size(); i++) {
            GestureType t = types.get(i);
            labels[i] = readable(t.name()) + "  ·  " + readable(gestureRepository.getActionId(t));
        }
        DotSheet sheet = new DotSheet(this,"Gestures");
        for (int i=0;i<types.size();i++) {
            GestureType type = types.get(i);
            sheet.action(labels[i],() -> {
                DotSheet picker = new DotSheet(this,readable(type.name()));
                for (ActionType action : ActionType.values()) {
                    if (action == ActionType.OPEN_APP) continue;
                    boolean selected = action.id.equals(gestureRepository.getActionId(type));
                    picker.action((selected ? "✓  " : "") + readable(action.id),() -> {
                        gestureRepository.setActionId(type,action.id);
                        gestures();
                    });
                }
                picker.setOnCancelListener(d -> gestures());
                picker.show();
            });
        }
        sheet.action("Reset gestures…",() -> {
            DotSheet reset = new DotSheet(this,"Reset these gestures?");
            reset.primary("Reset",() -> {
                for (GestureType t : types) gestureRepository.setActionId(t,DotApp.from(this).gestureCatalog.byType(t).defaultAction);
                reset.dismiss();
                gestures();
            });
            reset.show();
        });
        sheet.primary("Try gestures",() -> { sheet.dismiss(); practice(); });
        sheet.show();
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void practice() {
        TextView pad = new TextView(this);
        pad.setGravity(android.view.Gravity.CENTER);
        pad.setMinHeight(dp(260));
        pad.setText(R.string.practice);
        var detector = new app.hereisswapnil.dot.feature.gestures.presentation.CanvasGestureDetector(this,
                t -> pad.setText(getString(R.string.gesture_result,readable(t.name()),readable(gestureRepository.getActionId(t)))));
        pad.setOnTouchListener((v,event) -> { detector.onTouchEvent(event); return true; });
        DotSheet sheet = new DotSheet(this,"Try gestures");
        pad.setTextColor(fg);
        sheet.add(pad);
        sheet.show();
    }

    private void showSetupPrompt(List<SetupPromptDialog.Item> missing) {
        if (setupDialog != null && setupDialog.isShowing()) return;
        SettingsRepository.AppearanceState s = settingsVm.getAppearance();
        setupDialog = SetupPromptDialog.show(
                this,
                s.fgColor,
                s.bgColor,
                s.lightSystemBars,
                missing,
                "Close",
                () -> reopenSetupOnResume = true,
                () -> reopenSetupOnResume = false);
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
            ids.sort(java.util.Comparator.comparing(id -> !chosen.contains(id)));
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !hasWindowFocus()) return;
                DotSheet sheet = new DotSheet(this,title,false);
                var search = sheet.field("", "Find an app");
                var list = new android.widget.ListView(this);
                list.setDivider(null);
                List<String> visible = new ArrayList<>(ids);
                var adapter = new android.widget.BaseAdapter() {
                    public int getCount() { return visible.size(); }
                    public String getItem(int index) { return visible.get(index); }
                    public long getItemId(int index) { return index; }
                    public View getView(int index, View recycled, android.view.ViewGroup parent) {
                        var check = recycled == null ? sheet.checkRow() : (android.widget.CheckBox) recycled;
                        String id = getItem(index);
                        check.setOnCheckedChangeListener(null);
                        check.setText(rows.get(id));
                        check.setChecked(chosen.contains(id));
                        check.setOnCheckedChangeListener((v,on) -> {
                            if (on) chosen.add(id);
                            else chosen.remove(id);
                        });
                        return check;
                    }
                };
                list.setAdapter(adapter);
                sheet.add(list);
                var params = (LinearLayout.LayoutParams)list.getLayoutParams();
                params.height = dp(400);
                params.weight = 1;
                var empty = sheet.text("No matching apps",16);
                empty.setGravity(Gravity.CENTER);
                empty.setMinHeight(dp(80));
                sheet.add(empty);
                list.setEmptyView(empty);
                search.addTextChangedListener(new android.text.TextWatcher() {
                    public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
                    public void afterTextChanged(android.text.Editable s) {}
                    public void onTextChanged(CharSequence s,int start,int before,int count) {
                        String query = s.toString().trim().toLowerCase(java.util.Locale.ROOT);
                        visible.clear();
                        for (String id : ids)
                            if (rows.get(id).toLowerCase(java.util.Locale.ROOT).contains(query)) visible.add(id);
                        adapter.notifyDataSetChanged();
                        list.setSelection(0);
                    }
                });
                sheet.primary("Save",() -> {
                    Set<String> current = appRepository.getHiddenKeys();
                    for (String id : ids)
                        if (chosen.contains(id) != current.contains(id)) appRepository.toggleHidden(id);
                    sheet.dismiss();
                    render();
                });
                sheet.show();
            });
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
        t.setTextColor(fg);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(fg);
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
