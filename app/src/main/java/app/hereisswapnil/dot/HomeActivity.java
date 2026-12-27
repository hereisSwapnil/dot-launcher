package app.hereisswapnil.dot;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.app.Dialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.SectionIndexer;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import app.hereisswapnil.dot.core.action.ActionExecutor;
import app.hereisswapnil.dot.core.di.AppContainer;
import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.core.platform.LockService;
import app.hereisswapnil.dot.core.platform.PermissionHelper;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.core.ui.SetupPromptDialog;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetDevice;
import app.hereisswapnil.dot.feature.audio.domain.model.HeadsetMode;
import app.hereisswapnil.dot.feature.audio.domain.repository.AudioRepository;
import app.hereisswapnil.dot.feature.audio.presentation.AudioUiState;
import app.hereisswapnil.dot.feature.audio.presentation.AudioViewModel;
import app.hereisswapnil.dot.feature.drawer.presentation.DrawerUiState;
import app.hereisswapnil.dot.feature.drawer.presentation.DrawerViewModel;
import app.hereisswapnil.dot.feature.gestures.presentation.CanvasGestureDetector;
import app.hereisswapnil.dot.feature.gestures.presentation.GestureDispatcher;
import app.hereisswapnil.dot.feature.gestures.presentation.GestureViewModel;
import app.hereisswapnil.dot.feature.home.data.datasource.ShortcutDataSource;
import app.hereisswapnil.dot.feature.home.domain.model.HomeFavorite;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;
import app.hereisswapnil.dot.feature.home.presentation.HomeUiState;
import app.hereisswapnil.dot.feature.home.presentation.ReorderDrag;
import app.hereisswapnil.dot.feature.home.presentation.HomeViewModel;
import app.hereisswapnil.dot.feature.home.presentation.HorizontalPagerController;
import app.hereisswapnil.dot.feature.home.presentation.widget.ClockWidget;
import app.hereisswapnil.dot.feature.orders.data.datasource.DeliveryAppRegistry;
import app.hereisswapnil.dot.feature.orders.presentation.OrderTrackerWidget;
import app.hereisswapnil.dot.feature.orders.presentation.OrdersViewModel;
import app.hereisswapnil.dot.feature.settings.domain.repository.SettingsRepository;
import app.hereisswapnil.dot.feature.settings.presentation.SettingsViewModel;
import app.hereisswapnil.dot.feature.wellbeing.domain.repository.WellbeingRepository;
import app.hereisswapnil.dot.feature.wellbeing.presentation.MindfulDelayManager;
import app.hereisswapnil.dot.feature.wellbeing.presentation.ScreenTimeWidget;
import app.hereisswapnil.dot.feature.wellbeing.presentation.WellbeingViewModel;

public class HomeActivity extends Activity {

    private static final int GLYPH_INSET = 19;
    private static final int DRAWER = 0, HOME = 1, ICONS = 2;
    private static final int REQ_BT = 7, REQ_ROLE_HOME = 8;
    private static final String KEY_SETUP_DISMISSED = "setupSheetDismissed";

    private final Handler h = new Handler(Looper.getMainLooper());
    private LauncherApps la;

    // ViewModels & Repositories
    private HomeViewModel      homeVm;
    private DrawerViewModel    drawerVm;
    private SettingsViewModel  settingsVm;
    private GestureViewModel   gestureVm;
    private OrdersViewModel    ordersVm;
    private WellbeingViewModel wellbeingVm;
    private AudioViewModel     audioVm;

    // Controllers & Widgets
    private final ReorderDrag reorder = new ReorderDrag();
    private boolean dragCaptured;
    private HorizontalPagerController pager;
    private CanvasGestureDetector     gestureDetector;
    private ClockWidget               clockWidget;
    private ScreenTimeWidget          screenTimeWidget;
    private OrderTrackerWidget        orderWidget;
    private MindfulDelayManager       delayManager;

    // Views
    private FrameLayout root;
    private LinearLayout home, favBox, drawer, dock, audioBox, modeBar;
    private ImageView zap;
    private TextView overlay, noResults;
    private final java.util.concurrent.ExecutorService iconLoader =
            java.util.concurrent.Executors.newFixedThreadPool(3);
    private int iconGeneration;
    private EditText search;
    private ListView list;
    private final List<View> pageViews = new ArrayList<>();

    private final Map<String, Drawable> iconCache = new HashMap<>();
    private int insetTop, insetBottom;
    private int fg, bg, hg = Gravity.START;
    private float scale = 1f;
    private boolean wall = true;
    private float iconSaturation;
    private float iconAlpha;

    private boolean drawerOpen;
    private boolean iconsOpen;
    private boolean dirty = true;
    private boolean resumed;
    private Dialog setupDialog;
    private WellbeingRepository wellbeingRepository;
    private DeliveryAppRegistry deliveryAppRegistry;

    private final Object backFromDrawer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? (OnBackInvokedCallback) this::showHome : null;
    private final Object backFromIcons = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? (OnBackInvokedCallback) this::showMainPage : null;

    private final LauncherApps.Callback appsChanged = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { drawerVm.reload(); }
        @Override public void onPackageAdded(String p, UserHandle u) { drawerVm.reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { drawerVm.reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { drawerVm.reload(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { drawerVm.reload(); }
    };

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        la = getSystemService(LauncherApps.class);

        AppContainer c = DotApp.from(this);
        homeVm      = c.createHomeViewModel();
        drawerVm    = c.createDrawerViewModel();
        settingsVm  = c.createSettingsViewModel();
        ordersVm    = c.createOrdersViewModel();
        wellbeingVm = c.createWellbeingViewModel();
        audioVm     = c.createAudioViewModel();
        wellbeingRepository = c.wellbeingRepository;
        deliveryAppRegistry = c.deliveryAppRegistry;
        gestureVm   = c.createGestureViewModel(new ActionExecutor.HostCallbacks() {
            @Override public void openDrawer()   { showDrawer(); }
            @Override public void zapBluetooth() { zap(); }
            @Override public void openPackage(String pkg) {
                Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
                if (intent == null) {
                    toast("App unavailable");
                    return;
                }
                launchPackageAction(pkg, android.os.Process.myUserHandle(), () -> {
                    try { startActivity(intent); }
                    catch (RuntimeException e) { toast("App unavailable"); }
                });
            }
            @Override public void openSettings() { startActivity(new Intent(HomeActivity.this, SettingsActivity.class)); }
        });

        buildUi();
        setContentView(root);

        pager = new HorizontalPagerController(home, pageViews, new HorizontalPagerController.Listener() {
            @Override
            public void onPageChanged(int page) {
                boolean wasOpen = iconsOpen;
                iconsOpen = page >= 0;
                if (iconsOpen && !wasOpen) {
                    registerBackCallback(backFromIcons);
                } else if (!iconsOpen && wasOpen) {
                    unregisterBackCallback(backFromIcons);
                }
            }

            @Override
            public void onDragStarted(MotionEvent ev) {
                cancelChildTouch(ev);
            }
        });

        gestureDetector = new CanvasGestureDetector(this, new GestureDispatcher(gestureVm));

        settingsVm.setObserver((changedKey, state) -> {
            dirty = true;
            if (resumed) h.post(this::restyleIfDirty);
        });
        homeVm.setObserver(this::renderHomeState);
        drawerVm.setListener(this::renderDrawerState);
        drawerVm.setOnAppsReloaded(() -> {
            iconGeneration++;
            iconCache.clear();
            homeVm.load();
        });
        ordersVm.setObserver(state -> orderWidget.update(state.orders));
        audioVm.setObserver(this::renderAudioState);

        applyStyle(settingsVm.getAppearance());
        dirty = false;

        la.registerCallback(appsChanged, h);
        audioVm.start();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {});
        }

        drawerVm.reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        restyleIfDirty();
        ordersVm.setObserver(state -> orderWidget.update(state.orders));
        runStartupPermissions();
        h.postDelayed(() -> {
            if (resumed) screenTimeWidget.onResume();
        }, 400);
        audioVm.sync();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        if (setupDialog != null) {
            setupDialog.dismiss();
            setupDialog = null;
        }
        reorder.cancel();
        delayManager.cancel();
        screenTimeWidget.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        showHome();
        resetPages();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        reorder.cancel();
        delayManager.cancel();
        showHome();
        if (iconsOpen && hasWindowFocus()) showMainPage();
        else resetPages();
    }

    @Override
    protected void onDestroy() {
        la.unregisterCallback(appsChanged);
        audioVm.stop();
        audioVm.destroy();
        ordersVm.destroy();
        screenTimeWidget.onDestroy();
        wellbeingVm.destroy();
        iconGeneration++;
        iconLoader.shutdownNow();
        drawerVm.destroy();
        settingsVm.destroy();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_ROLE_HOME) {
            homeVm.load();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        audioVm.sync();
    }

    private void runStartupPermissions() {
        if (drawerOpen || delayManager.isShowing()) return;
        maybeShowSetupDialog(PrefKeys.prefs(this));
    }

    private void maybeShowSetupDialog(SharedPreferences prefs) {
        if (prefs.getBoolean(KEY_SETUP_DISMISSED, false)) return;
        if (setupDialog != null && setupDialog.isShowing()) return;

        List<SetupPromptDialog.Item> items = PermissionHelper.collectMissingSetupItems(
                this,
                wellbeingRepository,
                deliveryAppRegistry.isEnabled(),
                REQ_ROLE_HOME,
                REQ_BT);

        if (items.isEmpty()) {
            prefs.edit().putBoolean(KEY_SETUP_DISMISSED, true).apply();
            return;
        }

        SettingsRepository.AppearanceState appearance = settingsVm.getAppearance();
        setupDialog = SetupPromptDialog.show(
                this,
                fg,
                bg,
                appearance.lightSystemBars,
                items,
                "Not now",
                null,
                () -> prefs.edit().putBoolean(KEY_SETUP_DISMISSED, true).apply());
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) dragCaptured = false;
        if (reorder.active() && !dragCaptured) {
            dragCaptured = true;
            MotionEvent cancel = MotionEvent.obtain(ev);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            pager.onTouchEvent(cancel, width());
            gestureDetector.onTouchEvent(cancel);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
        }
        if (dragCaptured) {
            if (reorder.active()) reorder.handle(ev);
            return true;
        }
        if (!drawerOpen && !delayManager.isShowing()) {
            if (pager.onTouchEvent(ev, width())) return true;
            gestureDetector.onTouchEvent(ev);
        }
        if (gestureDetector.wasConsumed() && ev.getActionMasked() == MotionEvent.ACTION_UP) {
            gestureDetector.resetConsumed();
            cancelChildTouch(ev);
            return true;
        }
        boolean superHandled = super.dispatchTouchEvent(ev);
        if (!superHandled && !drawerOpen && !delayManager.isShowing()) {
            return true;
        }
        return superHandled;
    }

    private void cancelChildTouch(MotionEvent ev) {
        MotionEvent c = MotionEvent.obtain(ev);
        c.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(c);
        c.recycle();
    }

    private void restyleIfDirty() {
        if (!dirty) return;
        dirty = false;
        applyStyle(settingsVm.getAppearance());
        drawerVm.refreshSortAndFilter();
        homeVm.load();
    }

    // ---------------------------------------------------------------- ui

    private void buildUi() {
        root = new FrameLayout(this);

        home = vbox();
        home.setLongClickable(true);
        home.setOnLongClickListener(v -> {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        });

        clockWidget      = new ClockWidget(this);
        screenTimeWidget = new ScreenTimeWidget(this, wellbeingVm);
        orderWidget      = new OrderTrackerWidget(this);

        FrameLayout top = new FrameLayout(this);
        top.addView(clockWidget.getView(), new FrameLayout.LayoutParams(-1, -2));

        zap = new ImageView(this);
        zap.setImageResource(R.drawable.zap);
        zap.setContentDescription("Connect headphones");
        int zp = dp(12);
        zap.setPadding(zp, zp, zp, zp);
        zap.setOnClickListener(v -> zap());
        FrameLayout.LayoutParams zl = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START | Gravity.TOP);
        zl.leftMargin = -zp;
        zl.topMargin = dp(12);
        top.addView(zap, zl);

        home.addView(top);
        home.addView(screenTimeWidget.getView());
        audioBox = vbox();
        home.addView(audioBox);
        home.addView(orderWidget.getView());
        home.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        favBox = vbox();
        home.addView(favBox);
        home.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        modeBar = new LinearLayout(this);
        modeBar.setPadding(0, 0, 0, dp(12));
        home.addView(modeBar, -1, -2);
        dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.bottomMargin = -dp(18);
        home.addView(dock, dlp);

        drawer = vbox();
        search = new EditText(this);
        search.setSingleLine();
        search.setHint("Search");
        search.setBackground(null);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                drawerVm.onQueryChanged(s != null ? s.toString() : "");
            }
        });
        search.setOnEditorActionListener((v, a, e) -> {
            if (drawerOpen && DrawerSubmit.accepts(v.getText().toString(), list.getCount(), a, e != null,
                    e == null ? 0 : e.getKeyCode(), e == null ? 0 : e.getAction(),
                    e == null ? 0 : e.getRepeatCount())) {
                launch((InstalledApp) list.getItemAtPosition(0), null);
            }
            return true;
        });
        list = new ListView(this);
        list.setDivider(null);
        list.setFastScrollEnabled(true);
        list.setOnItemClickListener((p, v, pos, id) -> launch((InstalledApp) p.getItemAtPosition(pos), v));
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            menu(v, (InstalledApp) p.getItemAtPosition(pos), DRAWER);
            return true;
        });
        drawer.addView(search);
        noResults = new TextView(this);
        noResults.setText(R.string.no_apps);
        noResults.setPadding(0, dp(20), 0, dp(20));
        noResults.setOnClickListener(v -> search.setText(""));
        noResults.setVisibility(View.GONE);
        drawer.addView(noResults);
        drawer.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
        drawer.setVisibility(View.GONE);

        overlay = new TextView(this);
        overlay.setGravity(Gravity.CENTER);
        delayManager = new MindfulDelayManager(overlay);

        root.addView(home, -1, -1);
        root.addView(drawer, -1, -1);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            int p = dp(28);
            home.setPadding(p, i.top + p, p, i.bottom + p);
            insetTop = i.top;
            insetBottom = i.bottom;
            for (View pv : pageViews) padPage(pv);
            drawer.setPadding(p, i.top + dp(8), p, i.bottom);
            return in;
        });
    }

    private void applyStyle(SettingsRepository.AppearanceState s) {
        bg             = s.bgColor;
        fg             = s.fgColor;
        hg             = s.gravity;
        scale          = s.scale;
        wall           = s.wallpaper;
        iconSaturation = s.iconSaturation;
        iconAlpha      = s.iconAlpha;

        Window w = getWindow();
        if (wall) {
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            w.setFormat(PixelFormat.TRANSLUCENT);
            w.setBackgroundDrawable(new ColorDrawable(0));
            drawer.setBackgroundColor((bg & 0x00FFFFFF) | 0xE6000000);
        } else {
            w.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            w.setFormat(PixelFormat.OPAQUE);
            w.setBackgroundDrawable(new ColorDrawable(bg));
            drawer.setBackgroundColor(bg);
        }
        overlay.setBackgroundColor(bg);

        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        WindowInsetsController ic = w.getInsetsController();
        if (ic != null) ic.setSystemBarsAppearance(s.lightSystemBars ? light : 0, light);

        clockWidget.configure(s.showClock, s.clockFormat12, s.clockFormat24, s.showDate, s.dateFormat, wall);
        clockWidget.applyTheme(fg, bg, hg, scale);

        screenTimeWidget.setWallShadow(wall);
        screenTimeWidget.applyTheme(fg, bg, hg, scale);

        orderWidget.setWallShadow(wall);
        orderWidget.applyTheme(fg, bg, hg, scale);

        FrameLayout.LayoutParams zl = (FrameLayout.LayoutParams) zap.getLayoutParams();
        if (zl != null) {
            int zp = dp(12);
            if (hg == Gravity.START) {
                zl.gravity = Gravity.END | Gravity.TOP;
                zl.rightMargin = -zp;
                zl.leftMargin = 0;
            } else {
                zl.gravity = Gravity.START | Gravity.TOP;
                zl.leftMargin = -zp;
                zl.rightMargin = 0;
            }
            zl.topMargin = dp(12);
            zap.setLayoutParams(zl);
        }
        zap.setVisibility(s.zapEnabled ? View.VISIBLE : View.GONE);
        zap.setColorFilter(new PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN));

        renderAudioState(audioVm.getState());
        style(search, 22);
        style(noResults, 18);
        noResults.setGravity(hg);
        style(overlay, 28);
        search.setHintTextColor((fg & 0x00FFFFFF) | 0x80000000);
        search.setGravity(hg | Gravity.CENTER_VERTICAL);
    }

    private void style(TextView v, float sp) {
        v.setTextColor(fg);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * scale);
        if (wall && v != search && v != overlay) v.setShadowLayer(6, 0, 2, 0x99000000);
        else v.setShadowLayer(0, 0, 0, 0);
    }

    private TextView row(String text, float sp, int padV) {
        TextView tv = new TextView(this);
        tv.setPadding(0, dp(padV), 0, dp(padV));
        tv.setGravity(hg);
        tv.setText(text);
        style(tv, sp);
        return tv;
    }

    private LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- home & drawer rendering

    private void renderHomeState(HomeUiState state) {
        reorder.cancel();
        renderFavs(state.favorites);
        renderIcons(state.pages);
        renderDock(state.dockEntries);
    }

    private void renderFavs(List<HomeFavorite> favs) {
        favBox.removeAllViews();
        List<String> keys = new ArrayList<>();
        for (HomeFavorite fav : favs) keys.add(fav.key);
        for (HomeFavorite fav : favs) {
            InstalledApp a = drawerVm.getByKey(fav.key);
            if (a == null) continue;
            TextView tv = row(drawerVm.label(a), 28, 8);
            tv.setOnClickListener(v -> launch(a, v));
            reorder.bind(tv, a.key, () -> menu(tv, a, HOME),
                    target -> homeVm.saveFavorites(ReorderDrag.moved(keys, a.key, target)));
            favBox.addView(tv);
        }
    }

    private void renderDock(List<String> entries) {
        dock.removeAllViews();
        int box = dp(56);
        for (int n = 0; n < entries.size(); n++) {
            String e = entries.get(n);
            InstalledApp app = ShortcutDataSource.isShortcut(e) ? null : drawerVm.getByKey(e);
            if (!ShortcutDataSource.isShortcut(e) && app == null) continue;
            ImageView iv = new ImageView(this);
            iv.setColorFilter(new PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN));
            iv.setImageAlpha(220);
            int generation = iconGeneration;
            iconLoader.execute(() -> {
                Drawable icon;
                ShortcutInfo si = null;
                if (app != null) icon = app.info.getBadgedIcon(0);
                else {
                    si = ShortcutDataSource.find(this, e);
                    icon = si == null ? null : ShortcutDataSource.icon(this, si);
                }
                ShortcutInfo found = si;
                runOnUiThread(() -> {
                    if (generation != iconGeneration || iv.getParent() == null) return;
                    if (icon == null) {
                        iv.setVisibility(View.GONE);
                        return;
                    }
                    Drawable g = glyph(icon);
                    if (!(icon instanceof AdaptiveIconDrawable)) {
                        iv.setPadding(dp(14), dp(14), dp(14), dp(14));
                    }
                    iv.setImageDrawable(g);
                    iv.setContentDescription(found != null ? ShortcutDataSource.label(found) : drawerVm.label(app));
                });
            });
            iv.setOnClickListener(v -> openDock(e, v));
            int idx = n;
            iv.setOnLongClickListener(v -> {
                dockMenu(v, e, idx);
                return true;
            });
            if (n > 0) dock.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            dock.addView(iv, new LinearLayout.LayoutParams(box, box));
        }
        dock.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        int nKids = dock.getChildCount();
        if (nKids > 0) {
            ((LinearLayout.LayoutParams) dock.getChildAt(0).getLayoutParams()).leftMargin = -dp(GLYPH_INSET);
            if (nKids > 1) {
                ((LinearLayout.LayoutParams) dock.getChildAt(nKids - 1).getLayoutParams()).rightMargin = -dp(GLYPH_INSET);
            }
        }
        dock.setVisibility(dock.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private static Drawable glyph(Drawable d) {
        if (!(d instanceof AdaptiveIconDrawable)) return d;
        AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
        Drawable m = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ? a.getMonochrome() : null;
        return m != null ? m : a.getForeground();
    }

    private void openDock(String e, View from) {
        if (!ShortcutDataSource.isShortcut(e)) {
            InstalledApp a = drawerVm.getByKey(e);
            if (a != null) launch(a, from);
            return;
        }
        String[] p = e.split("\t");
        try {
            UserHandle user = getSystemService(UserManager.class).getUserForSerialNumber(Long.parseLong(p[2]));
            if (user == null) throw new IllegalArgumentException("Missing profile");
            launchPackageAction(p[0], user, () -> openShortcut(p, user, from));
        } catch (RuntimeException ex) {
            toast("Shortcut unavailable");
        }
    }

    private void openShortcut(String[] p, UserHandle user, View from) {
        try {
            Rect r = new Rect();
            from.getGlobalVisibleRect(r);
            Bundle opts = ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle();
            la.startShortcut(p[0], p[1], r, opts, user);
        } catch (Exception ex) {
            toast("Shortcut unavailable. Dot must be the default home app.");
        }
    }

    private void dockMenu(View anchor, String e, int idx) {
        PopupMenu m = new PopupMenu(this, anchor);
        if (idx > 0) m.getMenu().add(0, 1, 0, "Move left");
        m.getMenu().add(0, 2, 0, "Remove from bottom bar");
        m.setOnMenuItemClickListener(i -> {
            List<String> d = new ArrayList<>(homeVm.getState().dockEntries);
            d.remove(e);
            if (i.getItemId() == 1) d.add(Math.max(0, idx - 1), e);
            homeVm.saveDockEntries(d);
            return true;
        });
        m.show();
    }

    private void chooseDock(InstalledApp a) {
        new Thread(() -> {
            List<ShortcutInfo> sc = ShortcutDataSource.forApp(this, a.pkg, a.user);
            List<String> entries = new ArrayList<>();
            List<String> names = new ArrayList<>();
            entries.add(a.key);
            names.add("Open " + drawerVm.label(a));
            for (ShortcutInfo si : sc) {
                entries.add(ShortcutDataSource.entry(si, this));
                names.add(ShortcutDataSource.label(si).toString());
            }
            runOnUiThread(() -> {
                List<String> d = new ArrayList<>(homeVm.getState().dockEntries);
                String[] items = new String[names.size()];
                for (int i = 0; i < items.length; i++) {
                    items[i] = (d.contains(entries.get(i)) ? "✓ " : "") + names.get(i);
                }
                new AlertDialog.Builder(this)
                        .setTitle("Bottom bar: " + drawerVm.label(a))
                        .setItems(items, (dlg, w) -> {
                            String entry = entries.get(w);
                            if (!d.remove(entry)) {
                                if (d.size() >= Configs.MAX_DOCK) {
                                    toast("That page holds " + Configs.MAX_DOCK + " apps");
                                    return;
                                }
                                d.add(entry);
                            }
                            homeVm.saveDockEntries(d);
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        }).start();
    }

    private void renderIcons(List<IconPage> pages) {
        for (View v : pageViews) root.removeView(v);
        pager.cancelAnimations();
        pageViews.clear();

        int size = dp(52);
        int cellW = (getResources().getDisplayMetrics().widthPixels - dp(24)) / Configs.ICON_COLUMNS;
        for (int n = 0; n < pages.size(); n++) {
            IconPage p = pages.get(n);
            LinearLayout pv = vbox();
            pv.setGravity(hg);
            pv.setLongClickable(true);
            pv.setOnLongClickListener(v -> {
                startActivity(new Intent(this, SettingsActivity.class));
                return true;
            });
            padPage(pv);

            TextView title = new TextView(this);
            title.setSingleLine();
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setPadding(dp(16), 0, dp(16), dp(28));
            title.setText(p.name);
            title.setOnClickListener(this::pageMenu);
            style(title, 56);
            title.setGravity(hg);
            pv.addView(title, -1, -2);
            pv.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));

            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(Configs.ICON_COLUMNS);
            for (String k : p.appKeys) {
                InstalledApp a = drawerVm.getByKey(k);
                if (a == null) continue;
                LinearLayout cell = vbox();
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(0, dp(10), 0, dp(10));

                ImageView iv = new ImageView(this);
                ColorMatrix cm = new ColorMatrix();
                cm.setSaturation(iconSaturation);
                iv.setColorFilter(new ColorMatrixColorFilter(cm));
                int alpha = Math.round(iconAlpha * 255);
                iv.setImageAlpha(Math.max(0, Math.min(255, alpha)));

                Drawable d = iconCache.get(k);
                if (d != null) {
                    iv.setImageDrawable(d);
                } else {
                    int generation = iconGeneration;
                    iconLoader.execute(() -> {
                        Drawable icon = a.info.getBadgedIcon(0);
                        runOnUiThread(() -> {
                            if (generation != iconGeneration || !pageViews.contains(pv)) return;
                            iconCache.put(k, icon);
                            iv.setImageDrawable(icon);
                        });
                    });
                }
                cell.addView(iv, new LinearLayout.LayoutParams(size, size));

                TextView tv = new TextView(this);
                tv.setText(drawerVm.label(a));
                tv.setSingleLine();
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(dp(4), dp(6), dp(4), 0);
                style(tv, 12);
                cell.addView(tv, -1, -2);

                cell.setOnClickListener(v -> launch(a, v));
                reorder.bind(cell, a.key, () -> menu(cell, a, ICONS),
                        target -> homeVm.savePageApps(p.id, ReorderDrag.moved(p.appKeys, a.key, target)));

                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                grid.addView(cell, lp);
            }
            pv.addView(grid, -2, -2);
            if (grid.getChildCount() == 0) {
                TextView hint = new TextView(this);
                hint.setText("Swipe up, long-press an app,\nthen \"More → Icon pages…\"\n\nTap the title to rename or add pages");
                hint.setPadding(dp(16), 0, dp(16), 0);
                style(hint, 16);
                hint.setGravity(hg);
                pv.addView(hint, -1, -2);
            }
            pageViews.add(pv);
            root.addView(pv, 1 + n, new FrameLayout.LayoutParams(-1, -1));
        }
        pager.goTo(pager.getCurrentPage(), width(), false);
    }

    private void padPage(View pv) {
        pv.setPadding(dp(12), insetTop + dp(28), dp(12), insetBottom + dp(60));
    }

    private IconPage currentIconPage() {
        List<IconPage> pages = homeVm.getState().pages;
        if (pages.isEmpty()) return null;
        int idx = Math.max(0, Math.min(pager.getCurrentPage(), pages.size() - 1));
        return pages.get(idx);
    }

    private void pageMenu(View anchor) {
        List<IconPage> ps = homeVm.getState().pages;
        IconPage cur = currentIconPage();
        if (cur == null) return;
        int curIdx = Math.max(0, pager.getCurrentPage());

        PopupMenu m = new PopupMenu(this, anchor);
        m.getMenu().add(0, 1, 0, "Rename page");
        m.getMenu().add(0, 2, 0, "Add page after this");
        if (curIdx > 0) m.getMenu().add(0, 3, 0, "Move page left");
        if (ps.size() > 1) m.getMenu().add(0, 4, 0, "Delete page");
        m.setOnMenuItemClickListener(i -> {
            switch (i.getItemId()) {
                case 1:
                    askName("Rename page", cur.name, n -> homeVm.renamePage(cur.id, n));
                    break;
                case 2:
                    askName("New page", "", n -> {
                        homeVm.createPageAfter(curIdx, n);
                        pager.goTo(curIdx + 1, width(), true);
                    });
                    break;
                case 3:
                    pager.setCurrentPageIndex(curIdx - 1);
                    homeVm.movePageLeft(curIdx);
                    break;
                case 4:
                    new AlertDialog.Builder(this)
                            .setTitle("Delete \"" + cur.name + "\"?")
                            .setMessage("Its icons are removed from the page. The apps stay installed.")
                            .setPositiveButton("Delete", (d, w) -> {
                                pager.setCurrentPageIndex(Math.max(0, curIdx - 1));
                                homeVm.deletePage(cur.id);
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    break;
            }
            return true;
        });
        m.show();
    }

    private void askName(String title, String current, Consumer<String> done) {
        EditText et = new EditText(this);
        et.setSingleLine();
        et.setHint("e.g. Food, Pay, Social");
        et.setText(current);
        et.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String n = et.getText().toString().trim();
                    done.accept(n.isEmpty() ? "Page" : n);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void choosePages(InstalledApp a) {
        List<IconPage> ps = homeVm.getState().pages;
        String[] names = new String[ps.size()];
        boolean[] on = new boolean[ps.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = ps.get(i).name;
            on[i] = ps.get(i).appKeys.contains(a.key);
        }
        new AlertDialog.Builder(this)
                .setTitle("Icon pages for " + drawerVm.label(a))
                .setMultiChoiceItems(names, on, (d, i, c) -> on[i] = c)
                .setPositiveButton("Save", (d, w) -> {
                    for (int i = 0; i < names.length; i++) {
                        IconPage p = ps.get(i);
                        List<String> l = new ArrayList<>(p.appKeys);
                        if (on[i] == l.contains(a.key)) continue;
                        if (!l.remove(a.key)) {
                            if (l.size() >= Configs.MAX_ICONS_PER_PAGE) {
                                toast("That page holds " + Configs.MAX_ICONS_PER_PAGE + " apps");
                                continue;
                            }
                            l.add(a.key);
                        }
                        homeVm.savePageApps(p.id, l);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renderDrawerState(DrawerUiState state) {
        noResults.setVisibility(!state.query.trim().isEmpty() && state.apps.isEmpty() ? View.VISIBLE : View.GONE);
        list.setAdapter(new Adapter(state.apps));
    }

    private class Adapter extends BaseAdapter implements SectionIndexer {
        final List<InstalledApp> items;
        final List<String> secs = new ArrayList<>();
        final List<Integer> secStart = new ArrayList<>();
        final int[] posSec;

        Adapter(List<InstalledApp> items) {
            this.items = items;
            posSec = new int[items.size()];
            for (int i = 0; i < items.size(); i++) {
                String l = drawerVm.label(items.get(i));
                char ch = l.isEmpty() ? '#' : Character.toUpperCase(l.charAt(0));
                String s = Character.isLetter(ch) ? String.valueOf(ch) : "#";
                if (secs.isEmpty() || !secs.get(secs.size() - 1).equals(s)) {
                    secs.add(s);
                    secStart.add(i);
                }
                posSec[i] = secs.size() - 1;
            }
        }

        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int p) { return items.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int p, View cv, ViewGroup parent) {
            TextView tv = cv instanceof TextView ? (TextView) cv : row("", 22, 10);
            tv.setText(drawerVm.label(items.get(p)));
            tv.setTypeface(null, p == 0 && !search.getText().toString().trim().isEmpty()
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            return tv;
        }

        @Override public Object[] getSections() { return secs.toArray(); }

        @Override
        public int getPositionForSection(int s) {
            return secs.isEmpty() ? 0 : secStart.get(Math.min(s, secs.size() - 1));
        }

        @Override
        public int getSectionForPosition(int p) {
            return posSec.length == 0 ? 0 : posSec[Math.min(p, posSec.length - 1)];
        }
    }

    // ---------------------------------------------------------------- navigation

    private void showDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        pager.setSuppressed(true);
        drawerVm.setVisible(true);
        search.setText("");
        list.setSelection(0);
        drawer.animate().cancel();
        drawer.setTranslationY(dp(8));
        drawer.setAlpha(0f);
        drawer.setVisibility(View.VISIBLE);
        drawer.animate().alpha(1f).translationY(0).setDuration(150).start();
        pager.currentView().setVisibility(View.INVISIBLE);
        search.requestFocus();
        search.post(() -> {
            if (!drawerOpen || !resumed || delayManager.isShowing()) return;
            WindowInsetsController ic = getWindow().getInsetsController();
            if (ic != null) ic.show(WindowInsets.Type.ime());
        });
        registerBackCallback(backFromDrawer);
    }

    private void showHome() {
        if (!drawerOpen) return;
        drawerOpen = false;
        pager.setSuppressed(false);
        drawerVm.setVisible(false);
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) ic.hide(WindowInsets.Type.ime());
        search.setText("");
        drawer.animate().cancel();
        drawer.clearFocus();
        drawer.setVisibility(View.GONE);
        pager.currentView().setVisibility(View.VISIBLE);
        unregisterBackCallback(backFromDrawer);
    }

    @Override
    @SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (drawerOpen) showHome();
        else if (iconsOpen) showMainPage();
    }

    private void registerBackCallback(Object callback) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && callback != null) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, (OnBackInvokedCallback) callback);
        }
    }

    private void unregisterBackCallback(Object callback) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && callback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback) callback);
        }
    }

    private void showMainPage() {
        pager.goTo(-1, width(), true);
    }

    private void resetPages() {
        pager.reset(width());
    }

    private float width() {
        return root.getWidth() > 0 ? root.getWidth() : getResources().getDisplayMetrics().widthPixels;
    }

    // ---------------------------------------------------------------- launching & menus

    private void launch(InstalledApp a, View from) {
        if (wellbeingVm.shouldDelayLaunch(a.key)) delay(drawerVm.label(a), () -> doLaunch(a, null));
        else doLaunch(a, from);
    }

    private void launchPackageAction(String pkg, UserHandle user, Runnable action) {
        long serial = getSystemService(UserManager.class).getSerialNumberForUser(user);
        for (String key : wellbeingRepository.getDelayedAppKeys()) {
            if (key.startsWith(pkg + "/") && key.endsWith("#" + serial)) {
                InstalledApp app = drawerVm.getByKey(key);
                delay(app == null ? pkg : drawerVm.label(app), action);
                return;
            }
        }
        action.run();
    }

    private void delay(String label, Runnable action) {
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) ic.hide(WindowInsets.Type.ime());
        delayManager.start(wellbeingVm.getDelaySeconds(), wellbeingVm.isStrictDelay(),
                label, () -> { if (resumed) action.run(); });
    }

    private void doLaunch(InstalledApp a, View from) {
        try {
            Rect r = null;
            Bundle opts = null;
            if (from != null) {
                r = new Rect();
                from.getGlobalVisibleRect(r);
                opts = ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle();
            }
            la.startMainActivity(a.cn, a.user, r, opts);
        } catch (Exception e) {
            toast("Can't open " + drawerVm.label(a));
        }
    }

    private void menu(View anchor, InstalledApp a, int where) {
        PopupMenu m = new PopupMenu(this, anchor);
        Menu mm = m.getMenu();
        IconPage cur = currentIconPage();
        List<HomeFavorite> favModels = homeVm.getState().favorites;
        List<String> favKeys = new ArrayList<>(favModels.size());
        for (HomeFavorite f : favModels) favKeys.add(f.key);

        List<String> ic = cur != null ? new ArrayList<>(cur.appKeys) : new ArrayList<>();
        boolean fav = favKeys.contains(a.key);
        boolean delayed = wellbeingVm.shouldDelayLaunch(a.key);

        List<String> order = where == HOME ? favKeys : ic;
        int position = order.indexOf(a.key);
        if (where != DRAWER && position >= 0 && order.size() > 1) {
            Menu move = mm.addSubMenu("Move");
            if (position > 0) move.add(0, 1, 0, where == HOME ? "Move up" : "Move earlier");
            if (position + 1 < order.size()) move.add(0, 11, 0, where == HOME ? "Move down" : "Move later");
        }
        if (where != ICONS) mm.add(0, 2, 0, fav ? "Remove from home" : "Add to home");
        if (where == ICONS) mm.add(0, 9, 0, "Remove from page");
        mm.add(0, 3, 0, "Rename");
        mm.add(0, 5, 0, delayed ? "Remove mindful delay" : "Add mindful delay");
        Menu more = mm.addSubMenu("More");
        more.add(0, 8, 0, "Icon pages…");
        more.add(0, 10, 0, "Bottom bar…");
        if (where == DRAWER) more.add(0, 4, 0, "Hide");
        more.add(0, 6, 0, "App info");
        more.add(0, 7, 0, "Uninstall");

        m.setOnMenuItemClickListener(i -> {
            switch (i.getItemId()) {
                case 1:
                case 11:
                    int next = position + (i.getItemId() == 1 ? -1 : 1);
                    if (where == ICONS && cur != null) {
                        homeVm.savePageApps(cur.id, ReorderDrag.moved(ic, a.key, ic.get(next)));
                    } else {
                        homeVm.reorderFavorite(a.key, next);
                    }
                    break;
                case 2:
                    if (fav) {
                        homeVm.removeFavorite(a.key);
                    } else if (favKeys.size() >= Configs.MAX_FAVORITES) {
                        toast("That page holds " + Configs.MAX_FAVORITES + " apps");
                    } else {
                        homeVm.addFavorite(a.key);
                    }
                    break;
                case 8:
                    choosePages(a);
                    return true;
                case 10:
                    chooseDock(a);
                    return true;
                case 9:
                    if (cur != null) {
                        ic.remove(a.key);
                        homeVm.savePageApps(cur.id, ic);
                    }
                    break;
                case 3:
                    rename(a);
                    return true;
                case 4:
                    drawerVm.toggleHidden(a.key);
                    break;
                case 5:
                    wellbeingVm.toggleDelayedApp(a.key);
                    break;
                case 6:
                    la.startAppDetailsActivity(a.cn, a.user, null, null);
                    return true;
                case 7:
                    safeStart(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg)));
                    return true;
            }
            return true;
        });
        m.show();
    }

    private void rename(InstalledApp a) {
        EditText et = new EditText(this);
        et.setSingleLine();
        et.setText(drawerVm.label(a));
        et.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this)
                .setTitle("Rename " + a.label)
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    drawerVm.rename(a.key, et.getText().toString().trim());
                    homeVm.load();
                })
                .setNeutralButton("Reset", (d, w) -> {
                    drawerVm.rename(a.key, null);
                    homeVm.load();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------------------------------------------------------------- audio & zap

    private void renderAudioState(AudioUiState state) {
        if (audioBox == null || modeBar == null) return;
        audioBox.removeAllViews();
        audioBox.setGravity(hg);
        for (HeadsetDevice d : state.devices) {
            String level;
            if (d.hasPerBudBattery() || d.batteryCase != HeadsetDevice.BATTERY_UNKNOWN) {
                level = " · L " + (d.batteryLeft != HeadsetDevice.BATTERY_UNKNOWN ? d.batteryLeft + "%" : "–")
                        + "  R " + (d.batteryRight != HeadsetDevice.BATTERY_UNKNOWN ? d.batteryRight + "%" : "–")
                        + (d.batteryCase != HeadsetDevice.BATTERY_UNKNOWN ? "  Case " + d.batteryCase + "%" : "");
            } else if (d.batteryCombined != HeadsetDevice.BATTERY_UNKNOWN) {
                level = " · " + d.batteryCombined + "%";
            } else {
                level = "";
            }
            TextView tv = new TextView(this);
            tv.setText(d.name + level);
            style(tv, 16);
            tv.setGravity(hg);
            tv.setOnClickListener(v -> openAudio(d.companionApp));
            audioBox.addView(tv);
        }
        renderModes(state.controllableDevice);
    }

    private void renderModes(HeadsetDevice active) {
        modeBar.removeAllViews();
        modeBar.setGravity(hg | Gravity.CENTER_VERTICAL);
        List<HeadsetMode> modes = active != null ? active.supportedModes : java.util.Collections.emptyList();
        modeBar.setVisibility(active == null || modes.isEmpty() ? View.GONE : View.VISIBLE);
        if (active == null || modes.isEmpty()) return;
        int count = modes.size();
        for (int m = 0; m < count; m++) {
            HeadsetMode mode = modes.get(m);
            TextView tv = new TextView(this);
            tv.setText(mode.label);
            style(tv, 18);
            tv.setAlpha(mode.equals(active.activeMode) ? 1f : 0.35f);
            tv.setPadding(m == 0 ? 0 : dp(14), dp(10), m == count - 1 ? 0 : dp(14), dp(10));
            tv.setOnClickListener(v -> audioVm.setMode(mode));
            modeBar.addView(tv);
        }
    }

    private void openAudio(String companionPkg) {
        Intent i = companionPkg == null ? null : getPackageManager().getLaunchIntentForPackage(companionPkg);
        safeStart(i != null ? i : new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    private void zap() {
        AudioRepository.ZapResult res = audioVm.zap();
        switch (res) {
            case NO_PERMISSION:
                requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 7);
                break;
            case BLUETOOTH_DISABLED:
                safeStart(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
                break;
            case NO_TARGETS_CONFIGURED:
                toast("No target Bluetooth device configured");
                break;
            case NO_PAIRED_MATCH:
                toast("No target Bluetooth device paired");
                break;
            case ACCESSIBILITY_REQUIRED:
                toast("Turn on \"Dot: double-tap lock\" to connect automatically");
                safeStart(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                break;
            case STARTED:
            case ALREADY_CONNECTED:
            case UNAVAILABLE:
                break;
        }
    }

    private void safeStart(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            toast("Nothing to open");
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
