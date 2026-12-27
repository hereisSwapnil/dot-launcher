package app.hereisswapnil.dot.feature.navigation;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.hereisswapnil.dot.core.platform.PermissionHelper;

import static app.hereisswapnil.dot.feature.navigation.RunGuidance.Maneuver;

public final class RunPage extends ScrollView {
    private static final int MUTED = 0xffaeaeae;
    private static final RunGuidance.Cue[] DEMO = {
            new RunGuidance.Cue("120 m", "Turn left onto Park Lane", "6 min · 480 m", Maneuver.LEFT),
            new RunGuidance.Cue("75 m", "Continue straight", "4 min · 350 m", Maneuver.STRAIGHT),
            new RunGuidance.Cue("30 m", "Turn right at the path", "2 min · 180 m", Maneuver.RIGHT)
    };

    private final Runnable openFloatingMapSettings;
    private final TextView status, distance, instruction, detail, maps, secondary;
    private final ManeuverView symbol;
    private int demoStep = -1;

    public RunPage(Context context, Runnable goHome, Runnable openMaps, Runnable openFloatingMapSettings) {
        super(context);
        this.openFloatingMapSettings = openFloatingMapSettings;
        setBackgroundColor(Color.BLACK);
        setFillViewport(true);
        setVerticalScrollBarEnabled(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        addView(column, new FrameLayout.LayoutParams(-1, -2));

        FrameLayout header = new FrameLayout(context);
        TextView home = text("‹  Home", 15, Color.WHITE);
        home.setPadding(dp(12), 0, dp(12), 0);
        home.setBackground(buttonBackground(Color.BLACK, Color.BLACK, 12));
        home.setOnClickListener(v -> goHome.run());
        header.addView(home, new FrameLayout.LayoutParams(-2, dp(48), Gravity.START));
        TextView title = text("Run navigation", 16, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setAccessibilityHeading(true);
        header.addView(title, new FrameLayout.LayoutParams(-2, dp(48), Gravity.END));
        column.addView(header, -1, dp(48));

        column.addView(new View(context), new LinearLayout.LayoutParams(1, dp(12), 1f));
        symbol = new ManeuverView(context);
        column.addView(symbol, dp(148), dp(148));
        status = text("", 12, MUTED);
        status.setLetterSpacing(.12f);
        add(column, status, 22);
        distance = text("", 54, Color.WHITE);
        distance.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        add(column, distance, 4);
        instruction = text("", 25, Color.WHITE);
        instruction.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(column, instruction, 8);
        detail = text("", 15, MUTED);
        add(column, detail, 10);
        column.addView(new View(context), new LinearLayout.LayoutParams(1, dp(24), 1f));

        maps = button("Open Google Maps", true);
        maps.setOnClickListener(v -> openMaps.run());
        add(column, maps, 0);
        secondary = button("", false);
        add(column, secondary, 10);
        refresh();
    }

    public void setInsets(int top, int bottom) {
        setPadding(dp(24), top + dp(12), dp(24), bottom + dp(12));
    }

    public void refresh() {
        RunGuidance.Route route = RunGuidance.current();
        if (route != null) demoStep = -1;
        RunGuidance.Cue cue = route != null ? route.cue() : demoStep >= 0 ? DEMO[demoStep] : null;
        boolean allowed = PermissionHelper.isNotificationAccessGranted(getContext());

        status.setText(route != null ? "LIVE • GOOGLE MAPS" : demoStep >= 0 ? "DEMO • SAMPLE ROUTE" : "");
        status.setVisibility(cue == null ? GONE : VISIBLE);
        distance.setText(cue == null ? "" : cue.distance());
        distance.setVisibility(distance.length() == 0 ? GONE : VISIBLE);
        String nextInstruction = cue == null ? "Ready to run" : cue.instruction();
        boolean stepChanged = !nextInstruction.contentEquals(instruction.getText());
        instruction.setText(nextInstruction);
        detail.setText(cue == null
                ? allowed ? "Start walking navigation in Google Maps, then return to Dot."
                          : "Allow notification access so Dot can show your next turn from Google Maps."
                : cue.detail());
        detail.setVisibility(detail.length() == 0 ? GONE : VISIBLE);
        symbol.setCue(cue == null ? Maneuver.GUIDANCE : cue.maneuver(),
                route == null || route.maneuverIcon() == null ? null : route.maneuverIcon().loadDrawable(getContext()), stepChanged);
        maps.setText(!allowed ? "Allow notification access"
                : route != null ? "Back to Google Maps" : "Open Google Maps");

        if (route != null) {
            secondary.setText("Floating map settings");
            secondary.setOnClickListener(v -> openFloatingMapSettings.run());
        } else if (demoStep >= 0) {
            secondary.setText(demoStep == DEMO.length - 1 ? "Finish demo" : "Next demo turn");
            secondary.setOnClickListener(v -> {
                demoStep = demoStep == DEMO.length - 1 ? -1 : demoStep + 1;
                refresh();
            });
        } else {
            secondary.setText("Try demo");
            secondary.setOnClickListener(v -> {
                demoStep = 0;
                refresh();
            });
        }
    }

    private TextView text(String value, float size, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView button(String value, boolean primary) {
        TextView view = text(value, 16, primary ? Color.BLACK : Color.WHITE);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setMinHeight(dp(52));
        view.setBackground(buttonBackground(primary ? Color.WHITE : Color.BLACK,
                primary ? Color.WHITE : 0xff505050, 16));
        return view;
    }

    private Drawable buttonBackground(int fill, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setStroke(dp(1), stroke);
        shape.setCornerRadius(dp(radius));
        return new RippleDrawable(ColorStateList.valueOf(0x44888888), shape, null);
    }

    private void add(LinearLayout column, View view, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(gap);
        column.addView(view, params);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class ManeuverView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private Maneuver maneuver = Maneuver.GUIDANCE;
        private Drawable icon;

        ManeuverView(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setCue(Maneuver next, Drawable drawable, boolean stepChanged) {
            if ((stepChanged || maneuver != next) && isShown() && ValueAnimator.areAnimatorsEnabled()) {
                animate().cancel();
                setAlpha(.25f);
                setScaleX(.87f);
                setScaleY(.87f);
                animate().alpha(1).scaleX(1).scaleY(1).setDuration(240).start();
            }
            maneuver = next;
            icon = drawable;
            if (icon != null) icon.mutate().setTint(Color.WHITE);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float scale = getWidth() / 148f;
            canvas.save();
            canvas.scale(scale, scale);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xff414141);
            paint.setStrokeWidth(1);
            canvas.drawCircle(74, 74, 66, paint);
            if (icon != null) {
                icon.setBounds(33, 33, 115, 115);
                icon.draw(canvas);
            } else {
                canvas.translate(74, 74);
                drawCue(canvas);
            }
            canvas.restore();
        }

        private void drawCue(Canvas canvas) {
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(5);
            path.reset();
            if (maneuver == Maneuver.GUIDANCE) {
                path.moveTo(0, -27);
                path.lineTo(19, 22);
                path.lineTo(0, 13);
                path.lineTo(-19, 22);
                path.close();
            } else if (maneuver == Maneuver.LEFT || maneuver == Maneuver.RIGHT) {
                if (maneuver == Maneuver.LEFT) canvas.scale(-1, 1);
                path.moveTo(-13, 26);
                path.lineTo(-13, 0);
                path.quadTo(-13, -11, -3, -11);
                path.lineTo(24, -11);
                path.moveTo(11, -24);
                path.lineTo(24, -11);
                path.lineTo(11, 2);
            } else if (maneuver == Maneuver.U_TURN) {
                path.moveTo(-16, 26);
                path.lineTo(-16, -9);
                path.cubicTo(-16, -32, 16, -32, 16, -9);
                path.lineTo(16, 15);
                path.moveTo(5, 4);
                path.lineTo(16, 15);
                path.lineTo(27, 4);
            } else {
                if (maneuver == Maneuver.SLIGHT_LEFT) canvas.rotate(-35);
                if (maneuver == Maneuver.SLIGHT_RIGHT) canvas.rotate(35);
                path.moveTo(0, 26);
                path.lineTo(0, -25);
                path.moveTo(-14, -11);
                path.lineTo(0, -25);
                path.lineTo(14, -11);
            }
            canvas.drawPath(path, paint);
        }
    }
}
