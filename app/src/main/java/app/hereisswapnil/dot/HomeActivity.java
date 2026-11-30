package app.hereisswapnil.dot;

import android.util.Log;
import android.app.Activity;
import android.app.ActivityOptions;
import android.bluetooth.BluetoothDevice;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Insets;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.VelocityTracker;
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
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class HomeActivity extends Activity {
    static final int[][] COLORS = Configs.THEME_COLORS;
    static final float[] SCALE = Configs.SCALES;
    /** Washed-out icon colours so the icon pages stay calm. */
    static final ColorMatrixColorFilter FADED;
    static {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(Configs.DEFAULT_ICON_SATURATION);
        FADED = new ColorMatrixColorFilter(m);
    }
    static final int MAX_DOCK = Configs.MAX_DOCK;
    /** Empty space between a 56dp dock cell and the glyph drawn in it. */
    static final int GLYPH_INSET = 19;
    Audio audio;
    Peers peers;
    ImageView zap;
    BackTapDetector backTapDetector;
    LinearLayout audioBox, modeBar, orderBox;
    final Runnable ordersChanged = this::renderOrders;
    /** address -> open control channel, only for headsets with a known protocol. */
    final Map<String, Headset> controls = new HashMap<>();
    static final android.view.animation.Interpolator EASE = new android.view.animation.DecelerateInterpolator(1.6f);
    int slop;
    LinearLayout dock;
    static final int MAX_FAVS = Configs.MAX_FAVORITES, MAX_ICONS = Configs.MAX_ICONS_PER_PAGE, ICON_COLS = Configs.ICON_COLUMNS;
    static final int DRAWER = 0, HOME = 1, ICONS = 2; // where a long-press menu was opened

    final Handler h = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    LauncherApps la;
    List<App> all = new ArrayList<>();
    final Map<String, App> byKey = new HashMap<>();

    FrameLayout root;
    LinearLayout home, favBox, drawer;
    /** One view per icon page, laid out side by side to the right of home. */
    final List<LinearLayout> pageViews = new ArrayList<>();
    int insetTop, insetBottom;
    // pager drag state
    float downX, downY, dragBase, drag;
    boolean dragging;
    VelocityTracker vt;
    TextClock clock, date;
    TextView stats, overlay;
    final Map<String, Drawable> iconCache = new HashMap<>();
    boolean iconsOpen;
    int page; // which icon page is shown while iconsOpen
    final OnBackInvokedCallback backFromIcons = this::showMainPage;
    EditText search;
    ListView list;
    android.view.GestureDetector gd;

    int fg, bg, hg = Gravity.START;
    float scale;
    boolean wall, drawerOpen;
    Runnable countdown;
    final OnBackInvokedCallback back = this::showHome;
    boolean dirty = true, flung, doubleTapped;
    long statsAt;
    boolean resumed;
    final SharedPreferences.OnSharedPreferenceChangeListener prefsChanged = (sp, k) -> {
        dirty = true;
        if ("gestureBackTap".equals(k)) {
            syncBackTap();
        }
        if (resumed) h.post(this::restyleIfDirty);
    };

    void syncBackTap() {
        if (backTapDetector != null) {
            // LockService handles double back tap system-wide across all apps when active
            if (LockService.inst != null) {
                backTapDetector.stop();
                return;
            }
            String bt = prefs.getString("gestureBackTap", "none");
            if (resumed && !"none".equalsIgnoreCase(bt)) backTapDetector.start();
            else backTapDetector.stop();
        }
    }

    void restyleIfDirty() {
        if (!dirty) return;
        dirty = false;
        applyStyle();
        refresh();
    }

    final LauncherApps.Callback appsChanged = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { reload(); }
        @Override public void onPackageAdded(String p, UserHandle u) { reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { reload(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reload(); }
    };

    // ---------------------------------------------------------------- lifecycle

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = App.prefs(this);
        la = getSystemService(LauncherApps.class);
        slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        buildUi();
        setContentView(root);
        applyStyle();
        la.registerCallback(appsChanged, h);
        audio = new Audio(this, () -> h.post(this::renderAudio));
        audio.start();
        peers = new Peers(this);
        Orders.changed = ordersChanged;
        gd =new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (a == null) return false;
                float dx = e.getX() - a.getX(), dy = e.getY() - a.getY();
                if (Math.max(Math.abs(dx), Math.abs(dy)) >= dp(80)) flung = true;
                if (dragging || Math.abs(dx) > Math.abs(dy)) return false; // the pager owns sideways moves
                if (Math.abs(dy) < dp(80) || Math.abs(vy) < Math.abs(vx)) return false;
                if (dy < 0) {
                    triggerGestureAction(prefs.getString("gestureSwipeUp", "app_drawer"));
                } else {
                    triggerGestureAction(prefs.getString("gestureSwipeDown", "notification_shade"));
                }
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                doubleTapped = true;
                Log.i("HomeActivity", "onDoubleTap fired on screen");
                triggerGestureAction(prefs.getString("gestureDoubleTap", "lock_screen"));
                return true;
            }
        });
        gd.setIsLongpressEnabled(false);
        backTapDetector = new BackTapDetector(this, this::onBackTap);
        // Swallow Back on the main page. Drawer/icon-page callbacks register later and take precedence.
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {});
        prefs.registerOnSharedPreferenceChangeListener(prefsChanged);
        reload();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        // Returning home must be instant: restyle/re-sort only after a settings or app change.
        restyleIfDirty();
        Orders.changed = ordersChanged;
        renderOrders();
        if (!audio.allowed() && !prefs.getBoolean("btAsked", false)) {
            prefs.edit().putBoolean("btAsked", true).apply();
            requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, 7);
        }
        peers.start();
        h.postDelayed(this::updateStats, 400); // after the return animation, not during it
        audio.sync(); // reconcile with what is really connected (cheap: two binder calls)
        syncBackTap();
    }

    @Override protected void onPause() {
        super.onPause();
        resumed = false;
        cancelDelay();
        peers.stop();
        if (backTapDetector != null) backTapDetector.stop();
    }

    @Override protected void onStop() {
        super.onStop();
        showHome(); // come back to the home page, not a half-typed search
        resetPages();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        cancelDelay();
        showHome();
        if (iconsOpen && hasWindowFocus()) showMainPage(); else resetPages();
    }

    @Override protected void onDestroy() {
        la.unregisterCallback(appsChanged);
        audio.stop();
        if (backTapDetector != null) backTapDetector.stop();
        if (Orders.changed == ordersChanged) Orders.changed = null; // an older instance must not unhook the new one
        for (Headset c : controls.values()) c.stop();
        prefs.unregisterOnSharedPreferenceChangeListener(prefsChanged);
        super.onDestroy();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!drawerOpen && overlay.getVisibility() != View.VISIBLE) {
            if (pagerTouch(ev)) return true;
            gd.onTouchEvent(ev);
        }
        if ((flung || doubleTapped) && ev.getActionMasked() == MotionEvent.ACTION_UP) {
            // A swipe or double-tap must not also count as a tap on an app label.
            flung = false;
            doubleTapped = false;
            MotionEvent c = MotionEvent.obtain(ev);
            c.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(c);
            c.recycle();
            return true;
        }
        boolean superHandled = super.dispatchTouchEvent(ev);
        // Consume unhandled touches on the empty home screen so that WindowManager
        // dispatches subsequent ACTION_UP and double-tap gestures to us.
        if (!superHandled && !drawerOpen && overlay.getVisibility() != View.VISIBLE) {
            return true;
        }
        return superHandled;
    }

    // ---------------------------------------------------------------- ui

    void buildUi() {
        root = new FrameLayout(this);

        home = vbox();
        home.setLongClickable(true);
        home.setOnLongClickListener(v -> { startActivity(new Intent(this, SettingsActivity.class)); return true; });
        clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("H:mm");
        clock.setOnClickListener(v -> openClock());
        date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        stats = new TextView(this);
        stats.setOnClickListener(v -> {
            if (!Usage.granted(this)) safeStart(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        });
        favBox = vbox();
        // Top row: zap (connect headphones) in the left corner, clock on its aligned side.
        FrameLayout top = new FrameLayout(this);
        top.addView(clock, new FrameLayout.LayoutParams(-1, -2));
        zap = new ImageView(this);
        zap.setImageResource(R.drawable.zap);
        zap.setContentDescription("Connect headphones");
        int zp = dp(12);
        zap.setPadding(zp, zp, zp, zp);
        zap.setOnClickListener(v -> zap());
        FrameLayout.LayoutParams zl = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START | Gravity.TOP);
        zl.leftMargin = -zp; // glyph edge on the text margin
        zl.topMargin = dp(12);
        top.addView(zap, zl);
        home.addView(top);
        home.addView(date);
        home.addView(stats);
        audioBox = vbox();
        home.addView(audioBox);
        orderBox = new LinearLayout(this);
        orderBox.setGravity(Gravity.CENTER_VERTICAL);
        home.addView(orderBox);
        home.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        home.addView(favBox);
        home.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));
        modeBar = new LinearLayout(this);
        modeBar.setPadding(0, 0, 0, dp(12));
        home.addView(modeBar, -1, -2);
        dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.bottomMargin = -dp(18); // the glyph sits mid-cell; pull it down to the corner like lock-screen shortcuts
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
            public void afterTextChanged(Editable s) { filter(); }
        });
        search.setOnEditorActionListener((v, a, e) -> {
            if (list.getCount() > 0) launch((App) list.getItemAtPosition(0), null);
            return true;
        });
        list = new ListView(this);
        list.setDivider(null);
        list.setFastScrollEnabled(true);
        list.setOnItemClickListener((p, v, pos, id) -> launch((App) p.getItemAtPosition(pos), v));
        list.setOnItemLongClickListener((p, v, pos, id) -> { menu(v, (App) p.getItemAtPosition(pos), DRAWER); return true; });
        drawer.addView(search);
        drawer.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
        drawer.setVisibility(View.GONE);

        overlay = new TextView(this);
        overlay.setGravity(Gravity.CENTER);
        overlay.setVisibility(View.GONE);
        overlay.setOnClickListener(v -> cancelDelay());

        root.addView(home, -1, -1);
        root.addView(drawer, -1, -1);
        root.addView(overlay, -1, -1);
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

    void applyStyle() {
        int t = prefs.getInt("theme", 0);
        bg = COLORS[t][0];
        fg = COLORS[t][1];
        if (prefs.getBoolean("customColorsEnabled", false)) {
            try {
                bg = (int) Long.parseLong(prefs.getString("customBgHex", "121212").replace("#", ""), 16) | 0xFF000000;
                fg = (int) Long.parseLong(prefs.getString("customFgHex", "EEEEEE").replace("#", ""), 16) | 0xFF000000;
            } catch (Exception ignored) {}
        }
        scale = SCALE[prefs.getInt("font", 1)];
        wall = prefs.getBoolean("wallpaper", true);
        Window w = getWindow();
        if (wall) {
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            w.setFormat(PixelFormat.TRANSLUCENT);
            w.setBackgroundDrawable(new ColorDrawable(0));
            if (t != 1 && !prefs.getBoolean("customColorsEnabled", false)) fg = 0xFFFFFFFF;
            drawer.setBackgroundColor((bg & 0x00FFFFFF) | 0xE6000000);
        } else {
            // Not a wallpaper target, so the return-to-home fade has no wallpaper to reveal.
            w.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            w.setFormat(PixelFormat.OPAQUE);
            w.setBackgroundDrawable(new ColorDrawable(bg));
            drawer.setBackgroundColor(bg);
        }
        overlay.setBackgroundColor(bg);
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        w.getInsetsController().setSystemBarsAppearance(t == 1 ? light : 0, light);
        hg = new int[]{Gravity.START, Gravity.CENTER_HORIZONTAL, Gravity.END}[prefs.getInt("align", 0)];

        clock.setFormat12Hour(prefs.getString("clockFormat12", "h:mm"));
        clock.setFormat24Hour(prefs.getString("clockFormat24", "H:mm"));
        clock.setVisibility(prefs.getBoolean("showClock", true) ? View.VISIBLE : View.GONE);
        style(clock, 56);
        String df = prefs.getString("dateFormat", "EEEE, d MMMM");
        date.setFormat12Hour(df);
        date.setFormat24Hour(df);
        date.setVisibility(prefs.getBoolean("showDate", true) ? View.VISIBLE : View.GONE);
        style(date, 16);
        style(stats, 16);
        for (TextView v : new TextView[]{clock, date, stats}) v.setGravity(hg);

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

        zap.setVisibility(prefs.getBoolean("zapEnabled", true) ? View.VISIBLE : View.GONE);
        zap.setColorFilter(new PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN));
        renderAudio();
        renderOrders();
        style(search, 22);
        style(overlay, 28);
        search.setHintTextColor((fg & 0x00FFFFFF) | 0x80000000);
        search.setGravity(hg | Gravity.CENTER_VERTICAL);
    }

    void style(TextView v, float sp) {
        v.setTextColor(fg);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * scale);
        if (wall && v != search && v != overlay) v.setShadowLayer(6, 0, 2, 0x99000000);
        else v.setShadowLayer(0, 0, 0, 0);
    }

    TextView row(String text, float sp, int padV) {
        TextView tv = new TextView(this);
        tv.setPadding(0, dp(padV), 0, dp(padV));
        tv.setGravity(hg);
        tv.setText(text);
        style(tv, sp);
        return tv;
    }

    LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    // ---------------------------------------------------------------- data

    void reload() {
        new Thread(() -> {
            List<App> apps = App.load(this);
            runOnUiThread(() -> {
                all = apps;
                iconCache.clear(); // an updated app may have a new icon
                byKey.clear();
                for (App a : apps) byKey.put(a.key, a);
                refresh();
            });
        }).start();
    }

    String label(App a) { return App.label(prefs, a); }

    void refresh() {
        Collator c = Collator.getInstance();
        all.sort((x, y) -> c.compare(label(x), label(y)));
        renderFavs();
        renderIcons();
        renderDock();
        filter();
    }

    /** Bottom bar: first item in the left corner, last in the right, like the lock screen. */
    void renderDock() {
        dock.removeAllViews();
        List<String> d = keys("dock");
        int box = dp(56);
        for (int n = 0; n < d.size(); n++) {
            String e = d.get(n);
            App app = Dock.isShortcut(e) ? null : byKey.get(e);
            if (!Dock.isShortcut(e) && app == null) continue;
            ImageView iv = new ImageView(this);
            iv.setColorFilter(new PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN)); // glyph in text colour
            iv.setImageAlpha(220);
            new Thread(() -> {
                Drawable icon;
                ShortcutInfo si = null;
                if (app != null) icon = app.info.getBadgedIcon(0);
                else {
                    si = Dock.find(this, e);
                    icon = si == null ? null : Dock.icon(this, si);
                }
                ShortcutInfo found = si;
                runOnUiThread(() -> {
                    if (icon == null) { iv.setVisibility(View.GONE); return; } // app dropped the shortcut
                    Drawable g = glyph(icon);
                    if (!(icon instanceof AdaptiveIconDrawable)) iv.setPadding(dp(14), dp(14), dp(14), dp(14));
                    iv.setImageDrawable(g);
                    iv.setContentDescription(found != null ? Dock.label(found) : label(app));
                });
            }).start();
            iv.setOnClickListener(v -> openDock(e, v));
            int idx = n;
            iv.setOnLongClickListener(v -> { dockMenu(v, e, idx); return true; });
            if (n > 0) dock.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            dock.addView(iv, new LinearLayout.LayoutParams(box, box));
        }
        // Fixed corners like the lock screen (ignores the text alignment); outer glyph edges meet the text margins.
        dock.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        int nKids = dock.getChildCount();
        if (nKids > 0) {
            ((LinearLayout.LayoutParams) dock.getChildAt(0).getLayoutParams()).leftMargin = -dp(GLYPH_INSET);
            if (nKids > 1) ((LinearLayout.LayoutParams) dock.getChildAt(nKids - 1).getLayoutParams()).rightMargin = -dp(GLYPH_INSET);
        }
        dock.setVisibility(dock.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    /** Just the symbol, no tile: the themed-icon layer if the app ships one, else the foreground. */
    static Drawable glyph(Drawable d) {
        if (!(d instanceof AdaptiveIconDrawable)) return d;
        AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
        Drawable m = a.getMonochrome();
        return m != null ? m : a.getForeground();
    }

    void openDock(String e, View from) {
        if (!Dock.isShortcut(e)) {
            App a = byKey.get(e);
            if (a != null) launch(a, from);
            return;
        }
        String[] p = e.split("\t");
        try {
            Rect r = new Rect();
            from.getGlobalVisibleRect(r);
            Bundle opts = ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle();
            la.startShortcut(p[0], p[1], r, opts,
                    getSystemService(android.os.UserManager.class).getUserForSerialNumber(Long.parseLong(p[2])));
        } catch (Exception ex) {
            toast("Shortcut unavailable. Dot must be the default home app.");
        }
    }

    void dockMenu(View anchor, String e, int idx) {
        PopupMenu m = new PopupMenu(this, anchor);
        if (idx > 0) m.getMenu().add(0, 1, 0, "Move left");
        m.getMenu().add(0, 2, 0, "Remove from bottom bar");
        m.setOnMenuItemClickListener(i -> {
            List<String> d = keys("dock");
            d.remove(e);
            if (i.getItemId() == 1) d.add(Math.max(0, idx - 1), e);
            saveKeys("dock", d);
            refresh();
            return true;
        });
        m.show();
    }

    /** Offer the app itself plus every shortcut it publishes (e.g. "Scan QR", "Search"). */
    void chooseDock(App a) {
        new Thread(() -> {
            List<ShortcutInfo> sc = Dock.forApp(this, a.pkg, a.user);
            List<String> entries = new ArrayList<>();
            List<String> names = new ArrayList<>();
            entries.add(a.key);
            names.add("Open " + label(a));
            for (ShortcutInfo si : sc) {
                entries.add(Dock.entry(si, this));
                names.add(Dock.label(si).toString());
            }
            runOnUiThread(() -> {
                List<String> d = keys("dock");
                String[] items = new String[names.size()];
                for (int i = 0; i < items.length; i++) items[i] = (d.contains(entries.get(i)) ? "✓ " : "") + names.get(i);
                new AlertDialog.Builder(this)
                        .setTitle("Bottom bar: " + label(a))
                        .setItems(items, (dlg, w) -> {
                            if (toggleIn("dock", d, entries.get(w), MAX_DOCK)) refresh();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        }).start();
    }

    /** Ordered app-key list: "favs" (text home) or "icons" (icon page). */
    List<String> keys(String name) { return App.keys(prefs, name); }

    void saveKeys(String name, List<String> f) { App.saveKeys(prefs, name, f); }

    List<String> favs() { return keys("favs"); }

    /** Icon page ids in order. Page "0" keeps the original "icons" list so nothing is lost. */
    List<String> pages() { return App.pages(prefs); }

    String listKey(String id) { return App.listKey(id); }

    String pageName(String id) { return App.pageName(prefs, id); }

    String curPage() { return pages().get(Math.min(page, pages().size() - 1)); }

    void pageMenu(View anchor) {
        List<String> ps = pages();
        String id = curPage();
        PopupMenu m = new PopupMenu(this, anchor);
        m.getMenu().add(0, 1, 0, "Rename page");
        m.getMenu().add(0, 2, 0, "Add page after this");
        if (page > 0) m.getMenu().add(0, 3, 0, "Move page left");
        if (ps.size() > 1) m.getMenu().add(0, 4, 0, "Delete page");
        m.setOnMenuItemClickListener(i -> {
            switch (i.getItemId()) {
                case 1: askName("Rename page", pageName(id), n -> { prefs.edit().putString("pagename:" + id, n).apply(); renderIcons(); }); break;
                case 2: askName("New page", "", n -> {
                    String nid = Long.toString(System.currentTimeMillis(), 36);
                    ps.add(page + 1, nid);
                    prefs.edit().putString("pagename:" + nid, n).putString("pages", String.join("\n", ps)).apply();
                    renderIcons();
                    goTo(page + 1, true);
                }); break;
                case 3:
                    ps.remove(page);
                    ps.add(page - 1, id);
                    saveKeys("pages", ps);
                    page--;
                    renderIcons();
                    break;
                case 4:
                    new AlertDialog.Builder(this)
                            .setTitle("Delete \"" + pageName(id) + "\"?")
                            .setMessage("Its icons are removed from the page. The apps stay installed.")
                            .setPositiveButton("Delete", (d, w) -> {
                                ps.remove(id);
                                prefs.edit().putString("pages", String.join("\n", ps))
                                        .remove(listKey(id)).remove("pagename:" + id).apply();
                                page = Math.max(0, page - 1);
                                renderIcons();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    break;
            }
            return true;
        });
        m.show();
    }

    void askName(String title, String current, java.util.function.Consumer<String> done) {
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

    /** Pick which icon pages an app is on. */
    void choosePages(App a) {
        List<String> ps = pages();
        String[] names = new String[ps.size()];
        boolean[] on = new boolean[ps.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = pageName(ps.get(i));
            on[i] = keys(listKey(ps.get(i))).contains(a.key);
        }
        new AlertDialog.Builder(this)
                .setTitle("Icon pages for " + label(a))
                .setMultiChoiceItems(names, on, (d, i, c) -> on[i] = c)
                .setPositiveButton("Save", (d, w) -> {
                    for (int i = 0; i < names.length; i++) {
                        List<String> l = keys(listKey(ps.get(i)));
                        if (on[i] == l.contains(a.key)) continue;
                        toggleIn(listKey(ps.get(i)), l, a.key, MAX_ICONS);
                    }
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    void renderIcons() {
        for (View v : pageViews) root.removeView(v);
        pageViews.clear();
        List<String> ps = pages();
        page = Math.min(page, ps.size() - 1);
        int size = dp(52), cellW = (getResources().getDisplayMetrics().widthPixels - dp(24)) / ICON_COLS;
        for (int n = 0; n < ps.size(); n++) {
            String id = ps.get(n);
            LinearLayout pv = vbox();
            pv.setGravity(hg);
            pv.setLongClickable(true);
            pv.setOnLongClickListener(v -> { startActivity(new Intent(this, SettingsActivity.class)); return true; });
            padPage(pv);
            // Same layout as home: big page name where the clock is. Tap it to edit pages.
            TextView title = new TextView(this);
            title.setSingleLine();
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setPadding(dp(16), 0, dp(16), dp(28));
            title.setText(pageName(id));
            title.setOnClickListener(this::pageMenu);
            style(title, 56);
            title.setGravity(hg);
            pv.addView(title, -1, -2);
            pv.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f)); // icons sit at the bottom, in thumb reach
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(ICON_COLS);
            for (String k : keys(listKey(id))) {
                App a = byKey.get(k);
                if (a == null) continue;
                LinearLayout cell = vbox();
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(0, dp(10), 0, dp(10));
                ImageView iv = new ImageView(this);
                float sat = prefs.getFloat("iconSaturation", 0.3f);
                ColorMatrix cm = new ColorMatrix();
                cm.setSaturation(sat);
                iv.setColorFilter(new ColorMatrixColorFilter(cm));
                int alpha = Math.round(prefs.getFloat("iconAlpha", 0.78f) * 255);
                iv.setImageAlpha(Math.max(0, Math.min(255, alpha)));
                Drawable d = iconCache.get(k);
                if (d != null) iv.setImageDrawable(d);
                else new Thread(() -> {
                    Drawable icon = a.info.getBadgedIcon(0);
                    runOnUiThread(() -> { iconCache.put(k, icon); iv.setImageDrawable(icon); });
                }).start();
                cell.addView(iv, new LinearLayout.LayoutParams(size, size));
                TextView tv = new TextView(this);
                tv.setText(label(a));
                tv.setSingleLine();
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(dp(4), dp(6), dp(4), 0);
                style(tv, 12);
                cell.addView(tv, -1, -2);
                cell.setOnClickListener(v -> launch(a, v));
                cell.setOnLongClickListener(v -> { menu(v, a, ICONS); return true; });
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cellW;
                grid.addView(cell, lp);
            }
            pv.addView(grid, -2, -2);
            if (grid.getChildCount() == 0) {
                TextView hint = new TextView(this);
                hint.setText("Swipe up, long-press an app,\nthen \"Icon pages…\"\n\nTap the title to rename or add pages");
                hint.setPadding(dp(16), 0, dp(16), 0);
                style(hint, 16);
                hint.setGravity(hg);
                pv.addView(hint, -1, -2);
            }
            pageViews.add(pv);
            root.addView(pv, 1 + n, new FrameLayout.LayoutParams(-1, -1));
        }
        layoutPages(0);
    }

    void padPage(View pv) { pv.setPadding(dp(12), insetTop + dp(28), dp(12), insetBottom + dp(60)); }

    void renderFavs() {
        favBox.removeAllViews();
        for (String k : favs()) {
            App a = byKey.get(k);
            if (a == null) continue;
            TextView tv = row(label(a), 28, 8);
            tv.setOnClickListener(v -> launch(a, v));
            tv.setOnLongClickListener(v -> { menu(v, a, HOME); return true; });
            favBox.addView(tv);
        }
    }

    void filter() {
        String q = search.getText().toString().trim().toLowerCase();
        Set<String> hidden = App.set(prefs, "hidden");
        List<App> out = new ArrayList<>();
        for (App a : all) {
            if (hidden.contains(a.key)) continue;
            if (q.isEmpty() || label(a).toLowerCase().contains(q)) out.add(a);
        }
        list.setAdapter(new Adapter(out));
    }

    class Adapter extends BaseAdapter implements SectionIndexer {
        final List<App> items;
        final List<String> secs = new ArrayList<>();
        final List<Integer> secStart = new ArrayList<>();
        final int[] posSec;

        Adapter(List<App> items) {
            this.items = items;
            posSec = new int[items.size()];
            for (int i = 0; i < items.size(); i++) {
                String l = label(items.get(i));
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

        @Override public View getView(int p, View cv, ViewGroup parent) {
            TextView tv = cv instanceof TextView ? (TextView) cv : row("", 22, 10);
            tv.setText(label(items.get(p)));
            return tv;
        }

        @Override public Object[] getSections() { return secs.toArray(); }

        @Override public int getPositionForSection(int s) {
            return secs.isEmpty() ? 0 : secStart.get(Math.min(s, secs.size() - 1));
        }

        @Override public int getSectionForPosition(int p) {
            return posSec.length == 0 ? 0 : posSec[Math.min(p, posSec.length - 1)];
        }
    }

    // ---------------------------------------------------------------- pages

    void showDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        search.setText("");
        list.setSelection(0);
        drawer.setAlpha(0f);
        drawer.setVisibility(View.VISIBLE);
        drawer.animate().alpha(1f).setDuration(120).start();
        curView().setVisibility(View.INVISIBLE);
        search.requestFocus();
        search.post(() -> getWindow().getInsetsController().show(WindowInsets.Type.ime()));
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, back);
    }

    void showHome() {
        if (!drawerOpen) return;
        drawerOpen = false;
        getWindow().getInsetsController().hide(WindowInsets.Type.ime());
        search.setText("");
        drawer.setVisibility(View.GONE);
        curView().setVisibility(View.VISIBLE);
        getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(back);
    }

    /** Position on the strip: -1 is home, 0.. are icon pages. */
    int pos() { return iconsOpen ? page : -1; }

    float width() { return root.getWidth() > 0 ? root.getWidth() : getResources().getDisplayMetrics().widthPixels; }

    /** Place home and every page around the current position, shifted by the finger. */
    void layoutPages(float off) {
        float w = width();
        int cur = pos();
        for (int n = -1; n < pageViews.size(); n++) {
            View v = n < 0 ? home : pageViews.get(n);
            float tx = (n - cur) * w + off;
            v.setTranslationX(tx);
            v.setVisibility(drawerOpen || Math.abs(tx) >= w ? View.INVISIBLE : View.VISIBLE);
        }
    }

    View curView() { return iconsOpen ? pageViews.get(page) : home; }

    /** Settle on a page. From the finger's offset it eases the rest of the way in. */
    void goTo(int target, boolean animate) {
        target = Math.max(-1, Math.min(target, pageViews.size() - 1));
        boolean wasOpen = iconsOpen;
        int from = pos();
        iconsOpen = target >= 0;
        if (iconsOpen) page = target;
        if (iconsOpen && !wasOpen)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backFromIcons);
        if (!iconsOpen && wasOpen) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backFromIcons);
        float w = width();
        if (!animate) { cancelPageAnims(); layoutPages(0); return; }
        // Re-express the current finger offset relative to the new position, then animate it to 0.
        float start = drag + (target - from) * w;
        long ms = (long) Math.max(120, Math.min(260, 260 * Math.abs(start) / w));
        for (int n = -1; n < pageViews.size(); n++) {
            View v = n < 0 ? home : pageViews.get(n);
            float s0 = (n - target) * w + start, s1 = (n - target) * w;
            if (Math.abs(s0) >= w && Math.abs(s1) >= w) { v.setVisibility(View.INVISIBLE); continue; }
            v.setVisibility(drawerOpen ? View.INVISIBLE : View.VISIBLE);
            v.setTranslationX(s0);
            v.animate().translationX(s1).setDuration(ms).setInterpolator(EASE).withLayer()
                    .withEndAction(() -> layoutPages(0)).start();
        }
        drag = 0;
    }

    void cancelPageAnims() {
        home.animate().cancel();
        for (View v : pageViews) v.animate().cancel();
    }

    /** Sideways drags move the pages with the finger and never reach the icons underneath as taps. */
    boolean pagerTouch(MotionEvent ev) {
        float x = ev.getRawX(), y = ev.getRawY(), w = width();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                dragging = false;
                if (vt != null) vt.recycle();
                vt = VelocityTracker.obtain();
                vt.addMovement(ev);
                // Catch a page mid-settle where it is instead of jumping.
                float now = home.getTranslationX() - (-1 - pos()) * w;
                if (Math.abs(now) > 1) { cancelPageAnims(); dragBase = now; dragging = true; layoutPages(now); return true; }
                dragBase = 0;
                return false;
            case MotionEvent.ACTION_MOVE: {
                if (vt != null) vt.addMovement(ev);
                float dx = x - downX, dy = y - downY;
                if (!dragging) {
                    if (Math.abs(dx) < slop || Math.abs(dx) < Math.abs(dy) * 1.2f) return false;
                    dragging = true;
                    downX = x - Math.signum(dx) * slop; // no jump at the moment the drag starts
                    dx = x - downX;
                    MotionEvent c = MotionEvent.obtain(ev);
                    c.setAction(MotionEvent.ACTION_CANCEL); // icons/labels under the finger forget the press
                    super.dispatchTouchEvent(c);
                    c.recycle();
                }
                drag = dragBase + dx;
                boolean atStart = pos() == -1 && drag > 0, atEnd = pos() == pageViews.size() - 1 && drag < 0;
                if (atStart || atEnd) drag /= 3; // rubber band at the ends
                layoutPages(drag);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (!dragging) return false;
                dragging = false;
                float vx = 0;
                if (vt != null) { vt.addMovement(ev); vt.computeCurrentVelocity(1000); vx = vt.getXVelocity(); }
                int target = pos();
                float fast = dp(400);
                if (drag < -w / 3 || vx < -fast) target++;
                else if (drag > w / 3 || vx > fast) target--;
                goTo(target, true);
                return true;
            }
        }
        return dragging;
    }

    void showMainPage() { goTo(-1, true); }

    void resetPages() {
        dragging = false;
        drag = 0;
        goTo(-1, false);
        if (!drawerOpen) home.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------- launching

    void launch(App a, View from) {
        if (App.set(prefs, "delayed").contains(a.key)) startDelay(a);
        else doLaunch(a, from);
    }

    void doLaunch(App a, View from) {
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
            toast("Can't open " + label(a));
        }
    }

    void startDelay(App a) {
        getWindow().getInsetsController().hide(WindowInsets.Type.ime());
        final int[] left = {prefs.getInt("delaySec", 5)};
        overlay.setVisibility(View.VISIBLE);
        boolean strict = prefs.getBoolean("strictDelay", false);
        overlay.setClickable(!strict);
        countdown = new Runnable() {
            @Override public void run() {
                if (left[0] == 0) {
                    cancelDelay();
                    doLaunch(a, null);
                    return;
                }
                overlay.setText("Opening " + label(a) + "\n\n" + left[0] + (strict ? "" : "\n\ntap to cancel"));
                left[0]--;
                h.postDelayed(this, 1000);
            }
        };
        h.post(countdown);
    }

    void cancelDelay() {
        if (countdown != null) h.removeCallbacks(countdown);
        countdown = null;
        overlay.setVisibility(View.GONE);
    }

    // ---------------------------------------------------------------- long-press menu

    void menu(View anchor, App a, int where) {
        PopupMenu m = new PopupMenu(this, anchor);
        Menu mm = m.getMenu();
        String curList = listKey(curPage());
        List<String> f = favs(), ic = keys(curList);
        boolean fav = f.contains(a.key);
        boolean delayed = App.set(prefs, "delayed").contains(a.key);
        if (where == HOME && f.indexOf(a.key) > 0) mm.add(0, 1, 0, "Move up");
        if (where == ICONS && ic.indexOf(a.key) > 0) mm.add(0, 1, 0, "Move left");
        if (where != ICONS) mm.add(0, 2, 0, fav ? "Remove from home" : "Add to home");
        if (where == ICONS) mm.add(0, 9, 0, "Remove from this page");
        mm.add(0, 8, 0, "Icon pages…");
        mm.add(0, 10, 0, "Bottom bar…");
        mm.add(0, 3, 0, "Rename");
        if (where == DRAWER) mm.add(0, 4, 0, "Hide");
        mm.add(0, 5, 0, delayed ? "Remove mindful delay" : "Add mindful delay");
        mm.add(0, 6, 0, "App info");
        mm.add(0, 7, 0, "Uninstall");
        m.setOnMenuItemClickListener(i -> {
            switch (i.getItemId()) {
                case 1: {
                    String name = where == ICONS ? curList : "favs";
                    List<String> l = where == ICONS ? ic : f;
                    int idx = l.indexOf(a.key);
                    l.remove(idx);
                    l.add(idx - 1, a.key);
                    saveKeys(name, l);
                    break;
                }
                case 2:
                    if (!toggleIn("favs", f, a.key, MAX_FAVS)) return true;
                    break;
                case 8: choosePages(a); return true;
                case 10: chooseDock(a); return true;
                case 9:
                    ic.remove(a.key);
                    saveKeys(curList, ic);
                    break;
                case 3: rename(a); return true;
                case 4: App.toggle(prefs, "hidden", a.key); break;
                case 5: App.toggle(prefs, "delayed", a.key); break;
                case 6: la.startAppDetailsActivity(a.cn, a.user, null, null); return true;
                case 7: safeStart(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg))); return true;
            }
            refresh();
            return true;
        });
        m.show();
    }

    /** Add or remove key from an ordered list, capped at max. False if full. */
    boolean toggleIn(String name, List<String> l, String key, int max) {
        if (!l.remove(key)) {
            if (l.size() >= max) { toast("That page holds " + max + " apps"); return false; }
            l.add(key);
        }
        saveKeys(name, l);
        return true;
    }

    void rename(App a) {
        EditText et = new EditText(this);
        et.setSingleLine();
        et.setText(label(a));
        et.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this)
                .setTitle("Rename " + a.label)
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String s = et.getText().toString().trim();
                    if (s.isEmpty()) prefs.edit().remove("label:" + a.key).apply();
                    else prefs.edit().putString("label:" + a.key, s).apply();
                    refresh();
                })
                .setNeutralButton("Reset", (d, w) -> { prefs.edit().remove("label:" + a.key).apply(); refresh(); })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------------------------------------------------------------- home widgets

    /** One quiet line per connected audio device, under the date. */
    void renderAudio() {
        if (audioBox == null || audio == null) return;
        // open/close control channels to follow what is connected
        for (Iterator<Map.Entry<String, Headset>> it = controls.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Headset> e = it.next();
            if (!audio.devices.containsKey(e.getKey())) { e.getValue().stop(); it.remove(); }
        }
        for (Map.Entry<String, BluetoothDevice> e : audio.devices.entrySet()) {
            if (controls.containsKey(e.getKey())) continue;
            Headset hs = Headset.of(e.getValue(), audio.name(e.getValue()), h, () -> renderAudio());
            android.util.Log.i("DotHeadset", "device '" + audio.name(e.getValue()) + "' controllable=" + (hs != null));
            if (hs != null) { controls.put(e.getKey(), hs); hs.start(); }
        }
        audioBox.removeAllViews();
        audioBox.setGravity(hg);
        Headset active = null;
        for (Map.Entry<String, BluetoothDevice> e : audio.devices.entrySet()) {
            Integer b = audio.battery.get(e.getKey());
            String name = audio.name(e.getValue());
            Headset hs = controls.get(e.getKey());
            if (hs != null && hs.ready) active = hs;
            if (Headset.known(name) && !e.getKey().equals(prefs.getString("lastHeadset", "")))
                prefs.edit().putString("lastHeadset", e.getKey()).apply();
            String level;
            if (hs != null && (hs.left != null || hs.right != null)) {
                level = " · L " + (hs.left != null ? hs.left + "%" : "–") + "  R " + (hs.right != null ? hs.right + "%" : "–")
                        + (hs.caseLevel != null ? "  Case " + hs.caseLevel + "%" : "");
            } else level = b != null ? " · " + b + "%" : "";
            TextView tv = new TextView(this);
            tv.setText(name + level);
            style(tv, 16);
            tv.setGravity(hg);
            tv.setOnClickListener(v -> openAudio(name));
            audioBox.addView(tv);
        }
        renderModes(active);
    }

    OrderRing ring(Orders.Order o, int size) {
        android.content.pm.PackageManager pm = getPackageManager();
        Drawable icon;
        String letter;
        try {
            icon = pm.getApplicationIcon(o.pkg).mutate();
            letter = null;
        } catch (Exception e) {
            icon = null;
            letter = o.pkg.substring(o.pkg.lastIndexOf('.') + 1, o.pkg.lastIndexOf('.') + 2).toUpperCase();
        }
        OrderRing r = new OrderRing(this, icon, letter, o.progress, fg);
        r.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return r;
    }

    /** Fires the notification's own tap action (the app's tracking deep link); falls back to opening the app. */
    void openOrder(Orders.Order o) {
        try {
            ActivityOptions ao = ActivityOptions.makeBasic();
            if (android.os.Build.VERSION.SDK_INT >= 34)
                ao.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            o.open.send(this, 0, null, null, null, null, ao.toBundle());
        } catch (Exception e) {
            Intent i = getPackageManager().getLaunchIntentForPackage(o.pkg);
            if (i != null) safeStart(i);
        }
    }

    /** One order: big ring + minutes. Several: a row of small rings with minutes, soonest first. */
    void renderOrders() {
        if (orderBox == null) return;
        orderBox.removeAllViews();
        orderBox.setOrientation(LinearLayout.VERTICAL);
        orderBox.setGravity(hg);
        List<Orders.Order> orders = new ArrayList<>(Orders.live.values());
        orderBox.setPadding(0, orders.isEmpty() ? 0 : dp(20), 0, 0);
        if (orders.isEmpty()) return;
        orders.sort((x, y) -> Integer.compare(x.mins < 0 ? 999 : x.mins, y.mins < 0 ? 999 : y.mins));
        if (orders.size() == 1) {
            Orders.Order o = orders.get(0);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(hg | Gravity.CENTER_VERTICAL);
            row.setOnClickListener(v -> openOrder(o));
            row.addView(ring(o, 72));
            if (o.mins >= 0) {
                TextView mins = new TextView(this);
                mins.setText(o.mins + " min");
                style(mins, 28);
                mins.setPadding(dp(16), 0, 0, 0);
                row.addView(mins);
            }
            orderBox.addView(row);
            return;
        }
        LinearLayout row = new LinearLayout(this);
        row.setGravity(hg);
        for (int n = 0; n < orders.size(); n++) {
            Orders.Order o = orders.get(n);
            LinearLayout col = vbox();
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(ring(o, 56));
            TextView mins = new TextView(this);
            mins.setText(o.mins >= 0 ? o.mins + "m" : " ");
            style(mins, 15);
            mins.setGravity(Gravity.CENTER);
            mins.setPadding(0, dp(6), 0, 0);
            mins.setAlpha(n == 0 ? 1f : 0.7f);
            col.addView(mins);
            col.setOnClickListener(v -> openOrder(o));
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
            if (n > 0) cl.leftMargin = dp(18);
            row.addView(col, cl);
        }
        orderBox.addView(row);
    }

    /**
     * Wake every paired Buds Core / JBL that isn't connected by opening its control channel.
     * Apps can't call Android's connect(); paging the headset makes it bring up audio itself.
     */
    void zap() {
        if (!prefs.getBoolean("zapEnabled", true)) return;
        android.bluetooth.BluetoothAdapter ad = getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        if (ad == null) return;
        if (!audio.allowed()) { requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, 7); return; }
        if (!ad.isEnabled()) { safeStart(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)); return; }
        if (!audio.devices.isEmpty()) return; // already connected: nothing to do, no toast
        String last = prefs.getString("lastHeadset", "");
        boolean preferLast = prefs.getBoolean("zapPreferLast", true);
        String targetsStr = prefs.getString("zapTargets", "");
        List<String> targets = new ArrayList<>();
        if (!targetsStr.isEmpty()) {
            for (String t : targetsStr.split(",")) if (!t.trim().isEmpty()) targets.add(t.trim().toLowerCase());
        }
        List<String> names = new ArrayList<>();
        int asked = 0;
        String code = prefs.getString("podbarCode", null);
        for (BluetoothDevice d : ad.getBondedDevices()) {
            String name = audio.name(d);
            String addr = d.getAddress();
            boolean match = false;
            for (String t : targets) {
                if (addr.equalsIgnoreCase(t) || (name != null && name.toLowerCase().contains(t))) {
                    match = true;
                    break;
                }
            }
            if (!match) continue;
            if (preferLast && addr.equals(last)) names.add(0, name); else names.add(name);
            // Buds Core hold one phone/computer at a time: ask PodBar on the Macs to drop them first.
            if (code != null && name != null && name.contains("Buds Core")) asked += peers.release(d.getAddress(), code);
        }
        if (names.isEmpty()) { toast(targets.isEmpty() ? "No target Bluetooth device configured" : "No target Bluetooth device paired"); return; }
        // Apps can't call connect(): the accessibility service taps the headset in Bluetooth settings and comes back.
        Runnable go = () -> {
            if (!LockService.connect(names)) {
                toast("Turn on \"Dot: double-tap lock\" to connect automatically");
                safeStart(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
            }
        };
        if (asked > 0) h.postDelayed(go, 1000); else go.run(); // give the Mac a moment to let go
    }

    /** Off  ANC  Ambient, live mode in full colour, the rest dimmed. Only while a headset is controllable. */
    void renderModes(Headset hs) {
        modeBar.removeAllViews();
        modeBar.setGravity(hg | Gravity.CENTER_VERTICAL);
        modeBar.setVisibility(hs == null ? View.GONE : View.VISIBLE);
        if (hs == null) return;
        int count = hs.modeCount();
        for (int m = 0; m < count; m++) {
            TextView tv = new TextView(this);
            tv.setText(Headset.NAMES[m]);
            style(tv, 18);
            tv.setAlpha(hs.mode == m ? 1f : 0.35f);
            tv.setPadding(m == 0 ? 0 : dp(14), dp(10), m == count - 1 ? 0 : dp(14), dp(10));
            int mm = m;
            tv.setOnClickListener(v -> hs.set(mm));
            modeBar.addView(tv);
        }
    }

    /** The maker's app if installed, else Bluetooth settings (Samsung opens Buds controls from there). */
    void openAudio(String name) {
        String n = name.toLowerCase();
        String pkg = n.contains("jbl") ? "jbl.stc.com" : null;
        Intent i = pkg == null ? null : getPackageManager().getLaunchIntentForPackage(pkg);
        safeStart(i != null ? i : new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        audio.sync();
    }

    void updateStats() {
        if (!prefs.getBoolean("screentime", true)) { stats.setVisibility(View.GONE); return; }
        stats.setVisibility(View.VISIBLE);
        if (!Usage.granted(this)) { stats.setText("Tap to show screen time"); return; }
        long now = System.currentTimeMillis();
        if (now - statsAt < 60_000) return; // ponytail: minute-old screen time is fine
        statsAt = now;
        new Thread(() -> {
            String s = Usage.fmt(Usage.today(this)) + " screen time today";
            runOnUiThread(() -> stats.setText(s));
        }).start();
    }

    // ---------------------------------------------------------------- gestures

    void onBackTap() {
        runOnUiThread(() -> {
            String action = prefs.getString("gestureBackTap", "lock_screen");
            triggerGestureAction(action);
        });
    }

    void triggerGestureAction(String action) {
        if (action == null || "none".equalsIgnoreCase(action)) return;
        Log.i("HomeActivity", "triggerGestureAction: " + action + ", LockService.inst=" + LockService.inst);
        switch (action.toLowerCase().trim()) {
            case "screenshot":
            case "screen_shot":
            case "capture":
                takeScreenshot();
                break;
            case "lock":
            case "lock_screen":
                lock();
                break;
            case "notification_shade":
            case "notifications":
            case "shade":
                expandShade();
                break;
            case "zap":
            case "bluetooth":
                zap();
                break;
            case "app_drawer":
            case "drawer":
            case "apps":
                showDrawer();
                break;
            default:
                try {
                    Intent launch = getPackageManager().getLaunchIntentForPackage(action.trim());
                    if (launch != null) safeStart(launch);
                } catch (Exception ignored) {}
                break;
        }
    }

    void takeScreenshot() {
        if (LockService.inst != null) {
            LockService.inst.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT);
        } else {
            toast("Turn on \"Dot: double-tap lock\" under Installed apps");
            safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    void lock() {
        if (LockService.inst != null) {
            LockService.inst.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
        } else {
            toast("Turn on \"Dot: double-tap lock\" under Installed apps");
            safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    void expandShade() {
        if (LockService.inst != null) {
            LockService.inst.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS);
            return;
        }
        try {
            Object sb = getSystemService("statusbar");
            sb.getClass().getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Exception ignored) {}
    }

    void openClock() {
        Intent alarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        ResolveInfo ri = getPackageManager().resolveActivity(alarms, 0);
        Intent app = ri == null ? null : getPackageManager().getLaunchIntentForPackage(ri.activityInfo.packageName);
        safeStart(app != null ? app : alarms);
    }

    void safeStart(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            toast("Nothing to open");
        }
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
