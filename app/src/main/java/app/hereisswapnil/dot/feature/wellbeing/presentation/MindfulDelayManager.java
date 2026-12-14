package app.hereisswapnil.dot.feature.wellbeing.presentation;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import app.hereisswapnil.dot.core.model.InstalledApp;

/**
 * Manages the full-screen mindful-delay countdown overlay.
 *
 * <p>When the user taps a "delayed" app the overlay appears, counts down,
 * then launches the app. If strict mode is on the overlay is not cancellable.
 */
public class MindfulDelayManager {

    public interface LaunchCallback {
        void launch(InstalledApp app);
    }

    private final TextView       overlay;
    private final Handler        handler = new Handler(Looper.getMainLooper());
    private final LaunchCallback launchCallback;

    private Runnable countdown;

    public MindfulDelayManager(TextView overlay, LaunchCallback launchCallback) {
        this.overlay        = overlay;
        this.launchCallback = launchCallback;
    }

    public void start(InstalledApp app, int delaySec, boolean strict, String label) {
        cancel();
        overlay.setVisibility(View.VISIBLE);
        overlay.setClickable(!strict);
        if (!strict) overlay.setOnClickListener(v -> cancel());

        final int[] left = {delaySec};
        countdown = new Runnable() {
            @Override public void run() {
                if (left[0] == 0) {
                    cancel();
                    launchCallback.launch(app);
                    return;
                }
                overlay.setText("Opening " + label + "\n\n" + left[0] + (strict ? "" : "\n\ntap to cancel"));
                left[0]--;
                handler.postDelayed(this, 1_000);
            }
        };
        handler.post(countdown);
    }

    public void cancel() {
        if (countdown != null) handler.removeCallbacks(countdown);
        countdown = null;
        overlay.setVisibility(View.GONE);
    }

    public boolean isShowing() {
        return overlay.getVisibility() == View.VISIBLE;
    }
}
