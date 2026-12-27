package app.hereisswapnil.dot.feature.home.presentation.widget;

import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextClock;

import app.hereisswapnil.dot.core.ui.HomeWidget;

/**
 * Shows a live clock (time) and date row on the home canvas.
 * Configured via {@link #configure(boolean, String, String, boolean, String, boolean)}
 * instead of touching SharedPreferences directly.
 */
public class ClockWidget implements HomeWidget {
    private final Context      context;
    private final LinearLayout container;
    private final TextClock    clockView;
    private final TextClock    dateView;

    private final android.widget.TextView alarm;
    private boolean showClock     = true;
    private String  clockFormat12 = "";
    private String  clockFormat24 = "";
    private boolean showDate      = true;
    private String  dateFormat    = "";
    private boolean wallShadow    = false;

    public ClockWidget(Context context) {
        this.context = context;

        container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);

        clockView = new TextClock(context);
        clockView.setOnClickListener(v -> openClock());

        dateView = new TextClock(context);

        container.addView(clockView);
        container.addView(dateView);
        alarm = new android.widget.TextView(context);
        alarm.setOnClickListener(v -> openClock());
        container.addView(alarm);
    }

    public TextClock getClockView() { return clockView; }
    public TextClock getDateView()  { return dateView; }

    public void configure(boolean showClock,
                          String clockFormat12,
                          String clockFormat24,
                          boolean showDate,
                          String dateFormat,
                          boolean wallShadow) {
        this.showClock     = showClock;
        this.clockFormat12 = clockFormat12;
        this.clockFormat24 = clockFormat24;
        this.showDate      = showDate;
        this.dateFormat    = dateFormat;
        this.wallShadow    = wallShadow;
    }

    @Override public View    getView()    { return container; }
    @Override public void onResume() {
        boolean enabled = app.hereisswapnil.dot.core.preferences.PrefKeys.prefs(context).getBoolean("nextAlarm",false);
        var next = enabled ? context.getSystemService(android.app.AlarmManager.class).getNextAlarmClock() : null;
        alarm.setVisibility(next == null ? View.GONE : View.VISIBLE);
        if (next != null) {
            java.util.Date date = new java.util.Date(next.getTriggerTime());
            String time = android.text.format.DateFormat.getTimeFormat(context).format(date);
            alarm.setText(context.getString(app.hereisswapnil.dot.R.string.next_alarm,
                    android.text.format.DateFormat.format("EEE",date),time));
        }
    }
    @Override public void    onPause()    {}
    @Override public void    onDestroy()  {}
    @Override public boolean isVisible()  { return showClock || showDate; }

    @Override
    public void applyTheme(int fgColor, int bgColor, int gravity, float scale) {
        clockView.setVisibility(showClock ? View.VISIBLE : View.GONE);
        clockView.setFormat12Hour(clockFormat12);
        clockView.setFormat24Hour(clockFormat24);
        clockView.setTextColor(fgColor);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 56 * scale);
        clockView.setGravity(gravity);
        applyShadow(clockView);

        dateView.setVisibility(showDate ? View.VISIBLE : View.GONE);
        dateView.setFormat12Hour(dateFormat);
        dateView.setFormat24Hour(dateFormat);
        dateView.setTextColor(fgColor);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16 * scale);
        dateView.setGravity(gravity);
        applyShadow(dateView);
        alarm.setTextColor(fgColor);
        alarm.setGravity(gravity);
        alarm.setTextSize(TypedValue.COMPLEX_UNIT_SP,16 * scale);
        onResume();
    }

    private void applyShadow(TextClock view) {
        if (wallShadow) view.setShadowLayer(6, 0, 2, 0x99000000);
        else view.setShadowLayer(0, 0, 0, 0);
    }

    private void openClock() {
        Intent alarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        android.content.pm.ResolveInfo ri =
                context.getPackageManager().resolveActivity(alarms, 0);
        Intent app = ri == null ? null :
                context.getPackageManager().getLaunchIntentForPackage(
                        ri.activityInfo.packageName);
        Intent target = (app != null ? app : alarms)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { context.startActivity(target); } catch (Exception ignored) {}
    }
}
