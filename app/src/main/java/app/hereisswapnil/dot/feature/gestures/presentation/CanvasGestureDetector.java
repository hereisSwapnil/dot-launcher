package app.hereisswapnil.dot.feature.gestures.presentation;

import android.content.Context;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

import app.hereisswapnil.dot.feature.gestures.domain.model.GestureType;

/**
 * Classifies raw touch events on the launcher canvas into {@link GestureType} signals.
 * Horizontal moves are reserved for the pager.
 */
public class CanvasGestureDetector {

    public interface Callback {
        void onGesture(GestureType gesture);
    }

    private final Callback callback;
    private final GestureDetector tapDetector;
    private final ScaleGestureDetector scaleDetector;
    private final int minFlingPx;

    private boolean consumed;

    public CanvasGestureDetector(Context context, Callback callback) {
        this.callback   = callback;
        this.minFlingPx = Math.round(80 * context.getResources().getDisplayMetrics().density);

        tapDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override
            public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null || consumed) return false;
                float dx = b.getX() - a.getX();
                float dy = b.getY() - a.getY();
                if (Math.abs(dx) > Math.abs(dy)) return false;
                if (Math.abs(dy) < minFlingPx || Math.abs(vy) < Math.abs(vx)) return false;
                if (dy < 0) fire(GestureType.SWIPE_UP);
                return true;
            }

        });
        tapDetector.setIsLongpressEnabled(false);

        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        if (!consumed && d.getScaleFactor() < 0.85f) {
                            fire(GestureType.PINCH_IN);
                            return true;
                        }
                        return false;
                    }
                });
    }

    public boolean onTouchEvent(MotionEvent ev) {
        scaleDetector.onTouchEvent(ev);
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) consumed = false;

        tapDetector.onTouchEvent(ev);
        return consumed;
    }

    public boolean wasConsumed() { return consumed; }

    public void resetConsumed() { consumed = false; }

    private void fire(GestureType g) {
        consumed = true;
        callback.onGesture(g);
    }
}
