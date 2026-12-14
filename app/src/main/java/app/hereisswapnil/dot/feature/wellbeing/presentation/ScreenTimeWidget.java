package app.hereisswapnil.dot.feature.wellbeing.presentation;

import android.content.Context;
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
            if (!viewModel.isPermissionGranted()) {
                try {
                    context.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception ignored) {}
            }
        });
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
