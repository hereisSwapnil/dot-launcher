package app.hereisswapnil.dot;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityOptions;
import app.hereisswapnil.dot.core.ui.DotSheet;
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
import android.widget.SectionIndexer;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.hereisswapnil.dot.core.action.ActionExecutor;
import app.hereisswapnil.dot.core.di.AppContainer;
import app.hereisswapnil.dot.core.model.InstalledApp;
import app.hereisswapnil.dot.core.platform.LockService;
import app.hereisswapnil.dot.core.platform.PermissionHelper;
import app.hereisswapnil.dot.core.preferences.PrefKeys;
import app.hereisswapnil.dot.core.ui.SetupPromptDialog;
import app.hereisswapnil.dot.feature.audio.data.config.AudioConfigSection;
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
import app.hereisswapnil.dot.feature.home.presentation.LayoutEdits;
import app.hereisswapnil.dot.feature.home.presentation.PageEdgeDrag;
import app.hereisswapnil.dot.feature.home.presentation.PageOverview;

import app.hereisswapnil.dot.feature.home.presentation.HomeViewModel;
import app.hereisswapnil.dot.feature.home.presentation.HorizontalPagerController;
import app.hereisswapnil.dot.feature.navigation.RunGuidance;
import app.hereisswapnil.dot.feature.navigation.RunPage;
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
    private boolean sidePageOpen;
    private RunPage runPage;
    private static boolean returnToRun;
    private final Runnable refreshRunPage = () -> runPage.refresh();
    private int lastPage = -1;
    private TextView positionHint;
    private boolean dirty = true;
    private boolean resumed;
    private Dialog setupDialog;
    private WellbeingRepository wellbeingRepository;
    private DeliveryAppRegistry deliveryAppRegistry;

    private final Object backFromDrawer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? (OnBackInvokedCallback) this::showHome : null;
    private final Object backFromSidePage = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? (OnBackInvokedCallback) this::showMainPage : null;

    private final LauncherApps.Callback appsChanged = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { drawerVm.reload(); }
        @Override public void onPackageAdded(String p, UserHandle u) { drawerVm.reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { drawerVm.reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { drawerVm.reload(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { drawerVm.reload(); }
    };

    private final Runnable refreshLayout = new Runnable() {
        @Override public void run() {
            if (!resumed) return;
            if (overview == null && panel == null && !reorder.active() && !drawerOpen && !delayManager.isShowing()) {
                app.hereisswapnil.dot.feature.home.data.LayoutProfiles.refresh(PrefKeys.prefs(HomeActivity.this));
                clockWidget.onResume();
            }
            h.postDelayed(this,60_000L - System.currentTimeMillis() % 60_000L);
        }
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
        root.addOnLayoutChangeListener((v,l,t,r,bottom,ol,ot,or,ob) -> {
            if (or > ol && r-l != or-ol) v.post(() -> {
                if (!isDestroyed()) renderHomeState(homeVm.getState());
            });
        });

        pager = new HorizontalPagerController(runPage, home, pageViews, new HorizontalPagerController.Listener() {
            @Override
            public void onPageChanged(int page) {
                if (page == HorizontalPagerController.RUN_PAGE || lastPage == HorizontalPagerController.RUN_PAGE) {
                    WindowInsetsController bars = getWindow().getInsetsController();
                    int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    if (bars != null) bars.setSystemBarsAppearance(
                            page != HorizontalPagerController.RUN_PAGE
                                    && settingsVm.getAppearance().lightSystemBars ? light : 0, light);
                }
                boolean wasOpen = sidePageOpen;
                sidePageOpen = page != -1;
                if (page != lastPage) {
                    lastPage = page;
                    if (positionHint != null) root.removeView(positionHint);
                    if (overview == null && page >= 0 && resumed && !drawerOpen && pageViews.size() > 1) {
                        TextView hint = new TextView(HomeActivity.this);
                        positionHint = hint;
                        hint.setText(getString(R.string.page_position,page + 1,pageViews.size()));
                        hint.setTextColor(fg);
                        hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
                        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                        lp.bottomMargin = insetBottom + dp(16);
                        root.addView(hint,lp);
                        h.postDelayed(() -> root.removeView(hint),1000);
                    }
                }
                if (sidePageOpen && !wasOpen) {
                    registerBackCallback(backFromSidePage);
                } else if (!sidePageOpen && wasOpen) {
                    unregisterBackCallback(backFromSidePage);
                }
            }

            @Override
            public void onDragStarted(MotionEvent ev) {
                cancelChildTouch(ev);
            }
        });

        reorder.setEdge(new PageEdgeDrag(root, pager, homeVm, this::moveAcross));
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
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> { if (reorder.active()) reorder.cancel(); });
        }

        drawerVm.reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        refreshLayout.run();
        restyleIfDirty();
        RunGuidance.observe(refreshRunPage);
        if (returnToRun) {
            returnToRun = false;
            pager.goTo(HorizontalPagerController.RUN_PAGE, width(), false);
        }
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
        RunGuidance.unobserve(refreshRunPage);
        h.removeCallbacks(refreshLayout);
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
        dismissOverview(-1);
        closePanel();
        reorder.cancel();
        delayManager.cancel();
        showHome();
        if (sidePageOpen && hasWindowFocus()) showMainPage();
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
        if (pendingSearch != null) h.removeCallbacks(pendingSearch);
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
        if ((code == 7 || code == 8) && audioVm.isPermissionGranted()) {
            if (code == 8) chooseHeadphones();
            else zap();
        }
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
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pressX = ev.getX();
            pressY = ev.getY();
            continuedHold = cancelOriginal = false;
        }
        if (overview != null && continuedHold) {
            if (cancelOriginal) {
                cancelOriginal = false;
                cancelChildTouch(ev);
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                gestureDetector.onTouchEvent(cancel);
                cancel.recycle();
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) continuedHold = false;
            return overview.onTouchEvent(ev);
        }
        if (overview != null || panel != null) return super.dispatchTouchEvent(ev);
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
            if (pager.getCurrentPage() != HorizontalPagerController.RUN_PAGE) {
                gestureDetector.onTouchEvent(ev);
            }
        }
        if (pager.getCurrentPage() != HorizontalPagerController.RUN_PAGE && gestureDetector.wasConsumed() && ev.getActionMasked() == MotionEvent.ACTION_UP) {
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

        runPage = new RunPage(this, this::showMainPage, this::openRunMaps, this::openFloatingMapSettings);
        runPage.setVisibility(View.INVISIBLE);
        home = vbox();
        home.setLongClickable(true);
        home.setOnLongClickListener(this::holdPage);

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
        zap.setOnLongClickListener(v -> { chooseHeadphones(); return true; });
        FrameLayout.LayoutParams zl = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START | Gravity.TOP);
        zl.leftMargin = -zp;
        zl.topMargin = dp(12);
        top.addView(zap, zl);

        home.addView(top);
        home.addView(screenTimeWidget.getView());
        audioBox = vbox();
        home.addView(audioBox);
        home.addView(orderWidget.getView());
        favBox = vbox();
        android.widget.ScrollView favoriteScroll = new android.widget.ScrollView(this);
        favoriteScroll.addView(favBox,-1,-2);
        FrameLayout center = new FrameLayout(this);
        center.addView(favoriteScroll,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER_VERTICAL));
        home.addView(center,new LinearLayout.LayoutParams(-1,0,1f));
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
        shortcutRows = vbox();

        noResults = new TextView(this);
        noResults.setText(R.string.no_apps);
        noResults.setPadding(0, dp(20), 0, dp(20));
        noResults.setOnClickListener(v -> search.setText(""));
        noResults.setVisibility(View.GONE);
        drawer.addView(noResults);
        drawer.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
        drawer.addView(shortcutRows);
        drawer.setVisibility(View.GONE);

        overlay = new TextView(this);
        overlay.setGravity(Gravity.CENTER);
        delayManager = new MindfulDelayManager(overlay);

        root.addView(home, -1, -1);
        root.addView(runPage, -1, -1);
        root.addView(drawer, -1, -1);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            int p = dp(28);
            home.setPadding(p, i.top + p, p, i.bottom + p);
            insetTop = i.top;
            insetBottom = i.bottom;
            for (View pv : pageViews) padPage(pv);
            runPage.setInsets(insetTop, insetBottom);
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
        if (ic != null) ic.setSystemBarsAppearance(s.lightSystemBars
                && pager.getCurrentPage() != HorizontalPagerController.RUN_PAGE ? light : 0, light);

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
        zap.setVisibility(s.zapEnabled && PrefKeys.prefs(this).getBoolean(AudioConfigSection.SHOW_BUTTON,true) ? View.VISIBLE : View.GONE);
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
            tv.setSingleLine();
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setMinimumHeight(dp(48));
            tv.setOnClickListener(v -> launch(a, v));
            reorder.bind(tv, a.key, () -> menu(tv, a, HOME),
                    target -> saveEdit(new LayoutEdits().change("favs", keys, ReorderDrag.moved(keys, a.key, target))));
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
            reorder.bind(iv, e, () -> dockMenu(iv, e, idx),
                    target -> saveEdit(new LayoutEdits().change("dock", entries,
                            ReorderDrag.moved(entries, e, target))));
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
        DotSheet sheet = new DotSheet(this,String.valueOf(anchor.getContentDescription()));
        List<String> order = homeVm.getState().dockEntries;
        if (idx > 0) sheet.tile(R.drawable.action_left,"Left",() ->
                saveEdit(new LayoutEdits().change("dock",order,ReorderDrag.moved(order,e,order.get(idx-1)))));
        if (idx+1 < order.size()) sheet.tile(R.drawable.action_right,"Right",() ->
                saveEdit(new LayoutEdits().change("dock",order,ReorderDrag.moved(order,e,order.get(idx+1)))));
        sheet.tile(R.drawable.action_remove,"Remove",() -> {
            List<String> next = new ArrayList<>(order);
            next.remove(e);
            saveEdit(new LayoutEdits().change("dock",order,next));
        });
        if (canUndo()) sheet.tile(R.drawable.overview_undo,"Undo",this::undoEdit);
        sheet.show();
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
                if (!resumed || isDestroyed()) return;
                List<String> old = homeVm.getState().dockEntries;
                List<String> next = new ArrayList<>(old);
                DotSheet sheet = new DotSheet(this,"Dock");
                sheet.note("Choose up to " + Configs.MAX_DOCK + " apps or shortcuts");
                for (int i=0;i<entries.size();i++) {
                    String key = entries.get(i);
                    sheet.check(names.get(i),old.contains(key)).setOnCheckedChangeListener((button,on) -> {
                        if (!on) next.remove(key);
                        else if (next.size() < Configs.MAX_DOCK) next.add(key);
                        else { button.setChecked(false); toast("Remove a dock item first"); }
                    });
                }
                sheet.primary("Save",() -> {
                    saveEdit(new LayoutEdits().change("dock",old,next));
                    sheet.dismiss();
                });
                sheet.show();
            });
        }).start();
    }

    private void renderIcons(List<IconPage> pages) {
        closePanel();
        for (View v : pageViews) root.removeView(v);
        pager.cancelAnimations();
        pageViews.clear();

        int size = dp(52);
        int available = Math.max(dp(60), (int)width() - dp(24));
        float textScale = scale * getResources().getConfiguration().fontScale;
        int columns = Math.max(1, Math.min(Configs.ICON_COLUMNS, available / dp(Math.max(76, 66 * textScale))));
        int cellW = available / columns;
        for (int n = 0; n < pages.size(); n++) {
            IconPage p = pages.get(n);
            LinearLayout pv = vbox();
            pv.setGravity(hg);
            pv.setLongClickable(true);
            pv.setOnLongClickListener(this::holdPage);
            padPage(pv);

            TextView title = new TextView(this);
            title.setSingleLine();
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setPadding(dp(16), 0, dp(16), dp(28));
            title.setText(p.name);
            title.setContentDescription(getString(R.string.switch_page,p.name));
            title.setOnLongClickListener(this::holdPage);
            title.setOnClickListener(v -> {
                if (panel != null) closePanel();
                else openOverview(false);
            });
            style(title, Math.min(46f, 54f / textScale));
            title.setGravity(hg);
            pv.addView(title, -1, -2);
            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            scroll.setFillViewport(true);
            LinearLayout content = vbox();
            content.setGravity(hg | Gravity.BOTTOM);
            content.setOnLongClickListener(this::holdPage);
            scroll.addView(content, -1, -2);
            pv.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(columns);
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
                            if (overview != null) overview.invalidate();
                        });
                    });
                }
                cell.addView(iv, new LinearLayout.LayoutParams(size, size));

                TextView tv = new TextView(this);
                tv.setText(drawerVm.label(a));
                tv.setMaxLines(2);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(dp(4), dp(6), dp(4), 0);
                style(tv, 12);
                cell.addView(tv, -1, -2);

                cell.setOnClickListener(v -> launch(a, v));
                reorder.bind(cell, a.key, () -> menu(cell, a, ICONS),
                        target -> saveEdit(new LayoutEdits().change(p.prefKey(), p.appKeys, ReorderDrag.moved(p.appKeys, a.key, target))));

                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                grid.addView(cell, lp);
            }
            content.addView(grid, -2, -2);
            if (grid.getChildCount() == 0) {
                TextView hint = new TextView(this);
                hint.setText("Swipe up, long-press an app,\nthen \"Pages\"\n\nHold empty space to manage pages");
                hint.setPadding(dp(16), 0, dp(16), 0);
                style(hint, 16);
                hint.setGravity(hg);
                content.addView(hint, -1, -2);
            }
            pageViews.add(pv);
            root.addView(pv, 1 + n, new FrameLayout.LayoutParams(-1, -1));
        }
        pager.goTo(pager.getCurrentPage(), width(), false);
        if (overview != null) overview.refresh();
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

    private PageOverview overview;
    private float pressX, pressY;
    private boolean continuedHold, cancelOriginal;
    private final Object backOverview = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? (OnBackInvokedCallback) () -> { if (overview != null) overview.finish(); } : null;

    private boolean holdPage(View ignored) {
        openOverview(true);
        return true;
    }

    private void openOverview(boolean holding) {
        if (overview != null || drawerOpen || reorder.active()) return;
        closePanel();
        if (positionHint != null) root.removeView(positionHint);
        pager.setSuppressed(true);
        pager.goTo(pager.getCurrentPage(),width(),false);
        overview = new PageOverview(home,pageViews,pager.getCurrentPage(),fg,bg,insetTop,insetBottom,
                new PageOverview.Host() {
            @Override public String name(int index) {
                return index < 0 ? getString(R.string.overview_home) : homeVm.getState().pages.get(index).name;
            }
            @Override public boolean canUndo() { return HomeActivity.this.canUndo(); }
            @Override public void select(int index) {
                dismissOverview(index);
            }
            @Override public void move(int from, int to) {
                List<String> ids = new ArrayList<>();
                for (IconPage p : homeVm.getState().pages) ids.add(p.id);
                if (from < 0 || to < 0 || from >= ids.size() || to >= ids.size()) return;
                saveEdit(new LayoutEdits().change("pages",ids,
                        ReorderDrag.moved(ids,ids.get(from),ids.get(to))));
                pager.goTo(to,width(),false);
            }
            @Override public void tool(int action, int index) {
                if (action == R.string.undo_edit) {
                    String current = index >= 0 ? homeVm.getState().pages.get(index).id : null;
                    undoEdit();
                    int dest = -1;
                    List<IconPage> pages = homeVm.getState().pages;
                    for (int i=0; i<pages.size(); i++) if (pages.get(i).id.equals(current)) dest=i;
                    dismissOverview(dest);
                    return;
                }
                dismissOverview(index);
                if (action == R.string.overview_settings) {
                    startActivity(new Intent(HomeActivity.this,SettingsActivity.class));
                    return;
                }
                if (pageViews.isEmpty()) return;
                if (index < 0) pager.goTo(pageViews.size()-1,width(),false);
                panel = new PagePanel(pager.getCurrentPage(),null);
                if (action == R.string.delete_page) panel.confirmDelete();
                else panel.editName(action == R.string.new_page);
            }
        });
        root.addView(overview,-1,-1);
        registerBackCallback(backOverview);
        continuedHold = cancelOriginal = holding;
        if (holding) overview.continueHold(pressX,pressY);
    }

    private void dismissOverview(int index) {
        if (overview == null) return;
        unregisterBackCallback(backOverview);
        overview.dispose();
        root.removeView(overview);
        continuedHold = cancelOriginal = false;
        pager.setSuppressed(false);
        pager.goTo(index,width(),false);
        overview = null;
    }

    private PagePanel panel;

    private void closePanel() {
        if (panel == null) return;
        PagePanel old = panel;
        panel = null;
        if (old.body.hasFocus()) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) controller.hide(WindowInsets.Type.ime());
        }
        old.page.removeView(old.scroll);
        old.grid.setVisibility(View.VISIBLE);
        old.title.setText(old.current.name);
        old.title.setContentDescription(getString(R.string.switch_page, old.current.name));
    }

    private void openPanel(InstalledApp moving) {
        int index = pager.getCurrentPage();
        if (index < 0 || index >= pageViews.size()) return;
        closePanel();
        if (positionHint != null) root.removeView(positionHint);
        panel = new PagePanel(index, moving);
        panel.overview();
    }

    /** Reuse the page's own canvas. The title closes the panel from every editing step. */
    private final class PagePanel {
        final List<IconPage> pages = homeVm.getState().pages;
        final int index;
        final IconPage current;
        final InstalledApp moving;
        final LinearLayout page;
        final TextView title;
        final View grid;
        final LinearLayout body = vbox();
        final android.widget.ScrollView scroll = new android.widget.ScrollView(HomeActivity.this);

        PagePanel(int index, InstalledApp moving) {
            this.index = index;
            this.moving = moving;
            current = pages.get(index);
            page = (LinearLayout) pageViews.get(index);
            title = (TextView) page.getChildAt(0);
            grid = page.getChildAt(1);
            title.setContentDescription(getString(R.string.close_pages));
            grid.setVisibility(View.GONE);
            body.setPadding(dp(16),0,dp(16),dp(8));
            scroll.addView(body,-1,-2);
            page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
            scroll.setAlpha(0f);
            scroll.setTranslationY(dp(6));
            scroll.animate().alpha(1f).translationY(0).setDuration(135).start();
        }

        void reset(String heading) {
            title.setText(heading);
            body.removeAllViews();
            scroll.scrollTo(0,0);
        }

        void divider() {
            View line = new View(HomeActivity.this);
            line.setBackgroundColor(fg);
            line.setAlpha(.16f);
            body.addView(line,-1,Math.max(1,dp(.5f)));
        }

        void action(int label, Runnable task) {
            TextView item = row(getString(label),17,12);
            item.setGravity(hg | Gravity.CENTER_VERTICAL);
            item.setMinHeight(dp(50));
            item.setAlpha(.82f);
            item.setOnClickListener(v -> task.run());
            body.addView(item,-1,-2);
        }

        void overview() {
            reset(moving == null ? getString(R.string.pages) : getString(R.string.move_to_page, drawerVm.label(moving)));
            for (int n=0; n<pages.size(); n++) {
                int target = n;
                IconPage dest = pages.get(n);
                boolean here = n == index;
                boolean duplicate = moving != null && dest.appKeys.contains(moving.key);
                boolean full = dest.appKeys.size() >= Configs.MAX_ICONS_PER_PAGE;
                boolean enabled = moving == null || (!duplicate && !full && !here);
                LinearLayout line = new LinearLayout(HomeActivity.this);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setMinimumHeight(dp(72));
                line.setPadding(0,dp(10),0,dp(10));
                LinearLayout sample = new LinearLayout(HomeActivity.this);
                int limit = width() < dp(360) || scale > 1.15f ? 2 : 3;
                for (String key : dest.appKeys) {
                    Drawable icon = iconCache.get(key);
                    if (icon == null || icon.getConstantState() == null) continue;
                    ImageView preview = new ImageView(HomeActivity.this);
                    preview.setImageDrawable(icon.getConstantState().newDrawable(getResources()).mutate());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(26),dp(26));
                    lp.setMarginEnd(dp(6));
                    sample.addView(preview,lp);
                    if (sample.getChildCount() == limit) break;
                }
                LinearLayout labels = vbox();
                TextView name = row(dest.name,21,0);
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
                String count = getResources().getQuantityString(R.plurals.page_apps,dest.appKeys.size(),dest.appKeys.size());
                String detail = here ? getString(R.string.current_page,count)
                        : duplicate ? getString(R.string.already_here)
                        : full && moving != null ? getString(R.string.page_full) : count;
                TextView subtitle = row(detail,14,0);
                subtitle.setAlpha(.66f);
                labels.addView(name,-1,-2);
                labels.addView(subtitle,-1,-2);
                boolean right = hg == Gravity.END;
                if (right) line.addView(sample);
                line.addView(labels,new LinearLayout.LayoutParams(0,-2,1f));
                if (!right) line.addView(sample);
                line.setEnabled(enabled);
                line.setAlpha(enabled ? 1f : .48f);
                line.setContentDescription(dest.name + ", " + detail);
                if (enabled) line.setOnClickListener(v -> {
                    closePanel();
                    if (moving != null) moveAcross(moving.key,index,target);
                    else if (!here) pager.goTo(target,width(),true);
                });
                body.addView(line,-1,-2);
            }
            divider();
            action(R.string.new_page,() -> editName(true));
            action(R.string.close_pages,HomeActivity.this::closePanel);
        }

        void confirmDelete() {
            reset(getString(R.string.delete_page_question));
            body.addView(row(getString(R.string.delete_page_detail,current.name),18,12));
            divider();
            action(android.R.string.cancel,HomeActivity.this::closePanel);
            action(R.string.delete_page,() -> {
                closePanel();
                pager.setCurrentPageIndex(Math.max(0,index-1));
                homeVm.deletePage(current.id);
            });
        }

        void editName(boolean create) {
            reset(getString(create ? R.string.new_page : R.string.rename_page));
            EditText input = new EditText(HomeActivity.this);
            input.setSingleLine();
            input.setHint(R.string.page_name);
            input.setHintTextColor((fg & 0xffffff) | 0x99000000);
            input.setGravity(hg | Gravity.CENTER_VERTICAL);
            input.setBackground(null);
            input.setMinHeight(dp(56));
            style(input,22);
            if (!create) { input.setText(current.name); input.selectAll(); }
            body.addView(input,-1,-2);
            divider();
            Runnable save = () -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) return;
                closePanel();
                if (create) {
                    homeVm.createPageAfter(index,name);
                    if (moving == null) pager.goTo(index+1,width(),true);
                    else moveAcross(moving.key,index,index+1);
                } else homeVm.renamePage(current.id,name);
            };
            action(R.string.save_page,save);
            action(android.R.string.cancel,HomeActivity.this::closePanel);
            input.setImeOptions(EditorInfo.IME_ACTION_DONE);
            input.setOnEditorActionListener((v,id,event) -> {
                if (id == EditorInfo.IME_ACTION_DONE && panel == this) save.run();
                return true;
            });
            input.requestFocus();
            input.post(() -> {
                if (panel == this && input.hasFocus() && input.getWindowInsetsController() != null)
                    input.getWindowInsetsController().show(WindowInsets.Type.ime());
            });
        }
    }

    private LayoutEdits pendingUndo;
    private int editedProfile;

    private boolean canUndo() {
        return pendingUndo != null && editedProfile == app.hereisswapnil.dot.feature.home.data.LayoutProfiles.active(PrefKeys.prefs(this))
                && pendingUndo.matches(PrefKeys.prefs(this),true);
    }

    private void undoEdit() {
        closePanel();
        if (canUndo() && pendingUndo.apply(PrefKeys.prefs(this),true)) homeVm.load();
        pendingUndo = null;
    }

    private void saveEdit(LayoutEdits edit) {
        if (!edit.apply(PrefKeys.prefs(this), false)) return;
        pendingUndo = edit;
        editedProfile = app.hereisswapnil.dot.feature.home.data.LayoutProfiles.active(PrefKeys.prefs(this));
        homeVm.load();
    }

    private String pageLabel(IconPage p) {
        return p.name + "  ·  " + p.appKeys.size() + "/" + Configs.MAX_ICONS_PER_PAGE;
    }

    private void moveAcross(String key, int from, int to) {
        List<IconPage> pages = homeVm.getState().pages;
        IconPage dest = pages.get(to);
        if (from == to || dest.appKeys.contains(key) || dest.appKeys.size() >= Configs.MAX_ICONS_PER_PAGE) {
            toast("Choose another page with free space");
            pager.goTo(from,width(),false);
            return;
        }
        boolean[] selected = new boolean[pages.size()];
        for (int i=0; i<pages.size(); i++) selected[i] = pages.get(i).appKeys.contains(key);
        selected[from] = false;
        selected[to] = true;
        saveEdit(LayoutEdits.membership(pages,key,selected));
        pager.goTo(to,width(),false);
    }

    private void choosePages(InstalledApp a) {
        List<IconPage> ps = homeVm.getState().pages;
        String[] names = new String[ps.size()];
        boolean[] on = new boolean[ps.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = pageLabel(ps.get(i));
            on[i] = ps.get(i).appKeys.contains(a.key);
        }
        DotSheet sheet = new DotSheet(this,drawerVm.label(a));
        sheet.note("Show on these pages");
        for (int i=0;i<ps.size();i++) {
            int index = i;
            var item = sheet.check(names[i],on[i]);
            if (!on[i] && ps.get(i).appKeys.size() >= Configs.MAX_ICONS_PER_PAGE) {
                item.setEnabled(false);
                item.setAlpha(.45f);
            }
            item.setOnCheckedChangeListener((v,checked) -> on[index] = checked);
        }
        sheet.primary("Save",() -> {
            try { saveEdit(LayoutEdits.membership(ps,a.key,on)); sheet.dismiss(); }
            catch (IllegalArgumentException error) { toast(error.getMessage()); }
        });
        sheet.show();
    }

    private LinearLayout shortcutRows;
    private int shortcutRequest;
    private Runnable pendingSearch;
    private void renderDrawerState(DrawerUiState state) {
        int token = ++shortcutRequest;
        if (pendingSearch != null) h.removeCallbacks(pendingSearch);
        shortcutRows.removeAllViews();
        if (state.isVisible && state.query.trim().length() >= 2 && !state.apps.isEmpty()) {
            InstalledApp app = state.apps.get(0);
            pendingSearch = () -> iconLoader.execute(() -> {
                List<ShortcutInfo> actions = ShortcutDataSource.forApp(this,app.pkg,app.user);
                runOnUiThread(() -> {
                    if (token != shortcutRequest || !drawerOpen || isDestroyed()) return;
                    for (ShortcutInfo action : actions) {
                        if (!action.isEnabled()) continue;
                        TextView line = row(drawerVm.label(app) + "  ›  " + ShortcutDataSource.label(action),16,9);
                        line.setSingleLine();
                        line.setEllipsize(TextUtils.TruncateAt.END);
                        line.setMinimumHeight(dp(48));
                        line.setOnClickListener(v -> openDock(ShortcutDataSource.entry(action,this), v));
                        shortcutRows.addView(line);
                        if (shortcutRows.getChildCount() == 2) break;
                    }
                });
            });
            h.postDelayed(pendingSearch,180);
        }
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

    private void openFloatingMapSettings() {
        Intent settings = new Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS",
                Uri.fromParts("package", RunGuidance.MAPS_PACKAGE, null));
        returnToRun = true;
        try {
            startActivity(settings);
        } catch (android.content.ActivityNotFoundException unavailable) {
            returnToRun = false;
            toast("Picture-in-picture settings are unavailable");
        }
    }

    private void openRunMaps() {
        if (!PermissionHelper.isNotificationAccessGranted(this)) {
            returnToRun = true;
            PermissionHelper.safeStart(this, android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            return;
        }
        returnToRun = true;
        Intent maps = getPackageManager().getLaunchIntentForPackage(RunGuidance.MAPS_PACKAGE);
        if (maps != null) {
            try {
                startActivity(maps);
                return;
            } catch (android.content.ActivityNotFoundException ignored) {
                // The app may have been disabled since the intent was resolved.
            }
        }
        returnToRun = false;
        toast("Google Maps is unavailable");
    }

    private void showDrawer() {
        if (drawerOpen) return;
        closePanel();
        if (positionHint != null) root.removeView(positionHint);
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
        if (resumed) {
            pager.currentView().setAlpha(0f);
            pager.currentView().animate().alpha(1f).setDuration(110).start();
        }
        pager.currentView().setVisibility(View.VISIBLE);
        unregisterBackCallback(backFromDrawer);
    }

    @Override
    @SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (overview != null) { overview.finish(); return; }
        if (reorder.active()) reorder.cancel();
        else if (drawerOpen) showHome();
        else if (sidePageOpen) showMainPage();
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
        if (overview != null) { overview.finish(); return; }
        if (panel != null) { closePanel(); return; }
        if (reorder.active()) { reorder.cancel(); return; }
        pager.goTo(-1, width(), true);
    }

    private void resetPages() {
        dismissOverview(-1);
        closePanel();
        pager.reset(width());
    }

    private float width() {
        return root.getWidth() > 0 ? root.getWidth() : getResources().getDisplayMetrics().widthPixels;
    }

    // ---------------------------------------------------------------- launching & menus

    private void launch(InstalledApp a, View from) {
        if (wellbeingVm.shouldDelayLaunch(a.key)) delay(a.key, drawerVm.label(a), () -> doLaunch(a, null));
        else doLaunch(a, from);
    }

    private void launchPackageAction(String pkg, UserHandle user, Runnable action) {
        long serial = getSystemService(UserManager.class).getSerialNumberForUser(user);
        for (String key : wellbeingRepository.getDelayedAppKeys()) {
            if (key.startsWith(pkg + "/") && key.endsWith("#" + serial)) {
                InstalledApp app = drawerVm.getByKey(key);
                delay(key, app == null ? pkg : drawerVm.label(app), action);
                return;
            }
        }
        action.run();
    }

    private void delay(String key, String label, Runnable action) {
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) ic.hide(WindowInsets.Type.ime());
        SharedPreferences prefs = PrefKeys.prefs(this);
        delayManager.start(prefs.getInt("seconds:" + key, wellbeingVm.getDelaySeconds()),
                wellbeingVm.isStrictDelay(), prefs.getBoolean("confirm:" + key,false),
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
        DotSheet sheet = new DotSheet(this,drawerVm.label(a));
        IconPage cur = currentIconPage();
        List<HomeFavorite> favModels = homeVm.getState().favorites;
        List<String> favKeys = new ArrayList<>(favModels.size());
        for (HomeFavorite f : favModels) favKeys.add(f.key);

        List<String> ic = cur != null ? new ArrayList<>(cur.appKeys) : new ArrayList<>();
        boolean fav = favKeys.contains(a.key);
        boolean delayed = wellbeingVm.shouldDelayLaunch(a.key);

        List<String> order = where == HOME ? favKeys : ic;
        int position = order.indexOf(a.key);
        if (where == ICONS && cur != null) {
            sheet.tile(R.drawable.action_move,"Move",() -> openPanel(a));
        } else {
            sheet.tile(fav ? R.drawable.action_remove : R.drawable.action_home,
                    fav ? "Unpin" : "Pin",() -> {
                List<String> next = new ArrayList<>(favKeys);
                if (!next.remove(a.key)) {
                    if (next.size() >= Configs.MAX_FAVORITES) { toast("Home is full"); return; }
                    next.add(a.key);
                }
                saveEdit(new LayoutEdits().change("favs",favKeys,next));
            });
        }
        sheet.tile(R.drawable.action_pages,"Pages",() -> choosePages(a));
        sheet.tile(R.drawable.action_dock,"Dock",() -> chooseDock(a));
        sheet.tile(R.drawable.action_clock,"Delay",() -> editDelay(a,delayed));
        sheet.tile(R.drawable.overview_rename,"Rename",() -> rename(a));
        sheet.tile(R.drawable.action_info,"App info",() -> la.startAppDetailsActivity(a.cn,a.user,null,null));
        if (where == DRAWER) sheet.tile(R.drawable.action_hide,"Hide",() -> drawerVm.toggleHidden(a.key));
        if (where == ICONS && cur != null) sheet.tile(R.drawable.action_remove,"Remove",() -> {
            ic.remove(a.key);
            saveEdit(new LayoutEdits().change(cur.prefKey(),cur.appKeys,ic));
        });
        if (where != DRAWER && position >= 0) {
            String key = where == ICONS && cur != null ? cur.prefKey() : "favs";
            if (position > 0) sheet.tile(R.drawable.action_left,"Earlier",
                    () -> saveEdit(new LayoutEdits().change(key,order,ReorderDrag.moved(order,a.key,order.get(position-1)))));
            if (position+1 < order.size()) sheet.tile(R.drawable.action_right,"Later",
                    () -> saveEdit(new LayoutEdits().change(key,order,ReorderDrag.moved(order,a.key,order.get(position+1)))));
        }
        if (canUndo()) sheet.tile(R.drawable.overview_undo,"Undo",this::undoEdit);
        sheet.action("Uninstall…",() -> safeStart(new Intent(Intent.ACTION_DELETE,Uri.parse("package:" + a.pkg))));
        sheet.show();
    }

    private void editDelay(InstalledApp app, boolean enabled) {
        SharedPreferences prefs = PrefKeys.prefs(this);
        String seconds = "seconds:" + app.key, confirm = "confirm:" + app.key;
        DotSheet sheet = new DotSheet(this,drawerVm.label(app));
        sheet.note("Delay in seconds");
        EditText input = sheet.field(prefs.contains(seconds) ? String.valueOf(prefs.getInt(seconds,0)) : "",
                "Default · " + wellbeingVm.getDelaySeconds() + " seconds");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        var ask = sheet.check(getString(R.string.ask_before_open),prefs.getBoolean(confirm,false));
        if (enabled) sheet.action("Remove delay",() -> {
            prefs.edit().remove(seconds).remove(confirm).apply();
            wellbeingVm.toggleDelayedApp(app.key);
        });
        sheet.primary("Save delay",() -> {
            SharedPreferences.Editor ed = prefs.edit().putBoolean(confirm,ask.isChecked());
            String raw = input.getText().toString().trim();
            if (raw.isEmpty()) ed.remove(seconds);
            else {
                try {
                    int n = Integer.parseInt(raw);
                    if (n < 0) throw new NumberFormatException();
                    ed.putInt(seconds,n);
                } catch (NumberFormatException e) { input.setError("Enter whole seconds"); return; }
            }
            ed.apply();
            if (!enabled) wellbeingVm.toggleDelayedApp(app.key);
            sheet.dismiss();
        });
        sheet.show();
    }

    private void rename(InstalledApp a) {
        DotSheet sheet = new DotSheet(this,"Rename " + a.label);
        EditText input = sheet.field(drawerVm.label(a),a.label);
        sheet.action("Restore original name",() -> {
            drawerVm.rename(a.key,null);
            homeVm.load();
        });
        sheet.primary("Save",() -> {
            String name = input.getText().toString().trim();
            drawerVm.rename(a.key,name.isEmpty() ? null : name);
            homeVm.load();
            sheet.dismiss();
        });
        sheet.show();
    }

    // ---------------------------------------------------------------- audio & zap

    private void renderAudioState(AudioUiState state) {
        if (audioBox == null || modeBar == null) return;
        audioBox.removeAllViews();
        audioBox.setGravity(hg);
        for (HeadsetDevice d : state.devices) {
            String level = d.batteryLabel();
            TextView tv = new TextView(this);
            tv.setText(level.isEmpty() ? d.name : d.name + " · " + level);
            style(tv, 16);
            tv.setGravity(hg);
            tv.setOnClickListener(v -> openAudio(d.companionApp));
            audioBox.addView(tv);
        }
        zap.setContentDescription(state.isConnected ? "Connected to " + state.deviceName : "Connect headphones");
        if (state.isConnected && !zap.isActivated()) pulseHeadphones();
        zap.setActivated(state.isConnected);
        zap.setAlpha(state.isConnected ? 1f : .72f);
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

    private void pulseHeadphones() {
        if (!zap.isShown()) return;
        zap.animate().cancel();
        zap.animate().scaleX(.86f).scaleY(.86f).setDuration(100).withEndAction(() ->
                zap.animate().scaleX(1f).scaleY(1f).setDuration(180).start()).start();
    }

    private void chooseHeadphones() {
        if (!audioVm.isPermissionGranted()) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},8);
            return;
        }
        DotSheet sheet = new DotSheet(this,"Headphones");
        List<HeadsetDevice> devices = audioVm.pairedAudio();
        if (devices.isEmpty()) sheet.note("Turn on Bluetooth or pair headphones in Settings.");
        else sheet.note("Choose a device to connect and remember.");
        for (HeadsetDevice device : devices) {
            String label = device.name;
            if (device.isConnected) {
                label += "  ·  Connected";
                for (HeadsetDevice active : audioVm.getState().devices) {
                    if (device.address.equals(active.address) && !active.batteryLabel().isEmpty())
                        label += "  ·  " + active.batteryLabel();
                }
            }
            var row = sheet.action(label,() -> handleHeadphones(audioVm.connect(device.address)));
            if (device.isConnected) row.setEnabled(false);
        }
        sheet.action("Bluetooth settings",() -> safeStart(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        sheet.show();
    }

    private void zap() {
        handleHeadphones(audioVm.zap());
    }

    private void handleHeadphones(AudioRepository.ZapResult result) {
        switch (result) {
            case NO_PERMISSION:
                requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},7);
                break;
            case BLUETOOTH_DISABLED:
                safeStart(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
                break;
            case NO_TARGETS_CONFIGURED:
            case NO_PAIRED_MATCH:
                chooseHeadphones();
                break;
            case ACCESSIBILITY_REQUIRED:
                safeStart(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                break;
            case STARTED:
                pulseHeadphones();
                break;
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
