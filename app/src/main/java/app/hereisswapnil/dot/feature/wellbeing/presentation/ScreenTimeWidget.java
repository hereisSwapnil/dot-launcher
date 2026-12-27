package app.hereisswapnil.dot.feature.wellbeing.presentation;

import android.content.Context;
import static app.hereisswapnil.dot.feature.wellbeing.data.datasource.UsageStatsDataSource.format;
import android.content.Intent;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

import app.hereisswapnil.dot.core.ui.HomeWidget;

/**
 * Home canvas widget showing today's cumulative screen time.
 * Observes {@link WellbeingViewModel} rather than touching data sources directly.
 */
public class ScreenTimeWidget implements HomeWidget, WellbeingViewModel.Observer {

    private final Context            context;
    private final WellbeingViewModel viewModel;
    private final TextView           view;

    private boolean visible = true;
    private boolean wallShadow = false;

    public ScreenTimeWidget(Context context, WellbeingViewModel viewModel) {
        this.context   = context;
        this.viewModel = viewModel;
        this.view      = new TextView(context);
        view.setOnClickListener(v -> {
            if (viewModel.isPermissionGranted()) {
                showUsage();
            } else {
                try {
                    context.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception ignored) {}
            }
        });
    }

    private void showUsage() {
        view.setEnabled(false);
        new Thread(() -> {
            String summary;
            try {
                var source = new app.hereisswapnil.dot.feature.wellbeing.data.datasource.UsageStatsDataSource(context);
                StringBuilder text = new StringBuilder();
                for (int i=0; i<7; i++) {
                    var day = source.day(i);
                    long total = day.values().stream().mapToLong(Long::longValue).sum();
                    String date = i == 0 ? "Today" : java.time.LocalDate.now().minusDays(i).format(
                            java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM"));
                    text.append(date).append("   ·   ").append(format(total)).append("\n");
                    if (i == 0) {
                        day.entrySet().stream().sorted(java.util.Map.Entry.<String,Long>comparingByValue().reversed())
                                .limit(5).forEach(entry -> {
                                    String name = entry.getKey();
                                    try {
                                        var pm = context.getPackageManager();
                                        name = pm.getApplicationLabel(pm.getApplicationInfo(name,0)).toString();
                                    } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
                                    text.append("  ").append(name).append("   ").append(format(entry.getValue())).append("\n");
                                });
                        text.append("\n");
                    }
                }
                summary = text.toString();
            } catch (RuntimeException e) { summary = "Usage data unavailable"; }
            String message = summary;
            view.post(() -> {
                view.setEnabled(true);
                if (view.isAttachedToWindow() && view.hasWindowFocus()) {
                    var sheet = new app.hereisswapnil.dot.core.ui.DotSheet(context,"Screen time");
                    sheet.note(message);
                    sheet.show();
                }
            });
        }).start();
    }

    @Override public View    getView()   { return view; }
    @Override public void    onPause()   { viewModel.setObserver(null); }
    @Override public void    onDestroy() { viewModel.setObserver(null); }

    @Override
    public void onResume() {
        viewModel.setObserver(this);
        viewModel.refreshIfStale();
    }

    public void setWallShadow(boolean wallShadow) {
        this.wallShadow = wallShadow;
    }

    @Override
    public void applyTheme(int fgColor, int bgColor, int gravity, float scale) {
        view.setTextColor(fgColor);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16 * scale);
        view.setGravity(gravity);
        if (wallShadow) view.setShadowLayer(6, 0, 2, 0x99000000);
        else view.setShadowLayer(0, 0, 0, 0);
    }

    @Override
    public boolean isVisible() { return visible; }

    @Override
    public void onStateChanged(WellbeingViewModel.WellbeingUiState state) {
        this.visible = state.enabled;
        view.setVisibility(state.enabled ? View.VISIBLE : View.GONE);
        if (state.enabled) {
            view.setText(state.formattedScreenTime);
        }
    }
}
