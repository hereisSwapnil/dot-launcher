package app.hereisswapnil.dot.feature.wellbeing.presentation;

import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import app.hereisswapnil.dot.R;

/** A separate modal window keeps touch, keys and accessibility off the launcher underneath. */
public final class MindfulDelayManager {
    private final TextView overlay;
    private final Dialog dialog;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable countdown;

    public MindfulDelayManager(TextView overlay) {
        this.overlay = overlay;
        dialog = new Dialog(overlay.getContext(), android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen);
        dialog.setContentView(overlay);
        dialog.setOnCancelListener(ignored -> cancel());
    }

    public void start(int delaySec, boolean strict, String label, Runnable launch) {
        if (isShowing()) return;
        dialog.setCancelable(!strict);
        overlay.setOnClickListener(strict ? null : v -> cancel());
        overlay.setClickable(!strict);
        dialog.show();
        countdown = new Runnable() {
            int left = delaySec;
            @Override public void run() {
                if (countdown != this || !isShowing()) return;
                if (left <= 0) {
                    cancel();
                    launch.run();
                    return;
                }
                overlay.setText(overlay.getResources().getString(
                        strict ? R.string.opening_countdown : R.string.opening_cancel, label, left--));
                handler.postDelayed(this, 1000);
            }
        };
        countdown.run();
    }

    public void cancel() {
        if (countdown != null) handler.removeCallbacks(countdown);
        countdown = null;
        dialog.dismiss();
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }
}
