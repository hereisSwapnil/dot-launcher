package app.hereisswapnil.dot.feature.home.presentation;

import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;

import java.util.List;

/**
 * Self-contained horizontal page-strip controller.
 * Page index convention: {@code -1} = Home canvas, {@code 0..N} = icon pages.
 */
public final class HorizontalPagerController {

    public interface Listener {
        void onPageChanged(int page);
        default void onDragStarted(MotionEvent ev) {}
    }

    private static final Interpolator EASE    = new DecelerateInterpolator(1.6f);
    private static final float        FLING_DP = 400f;

    private final View       homeView;
    private final List<View> pageViews;
    private final Listener   listener;
    private final int        slop;
    private final float      flingPx;

    private float   downX, downY, dragBase, drag;
    private boolean dragging;
    private boolean suppressed;
    private VelocityTracker vt;
    private int currentPage = -1;

    public HorizontalPagerController(View homeView, List<View> pageViews, Listener listener) {
        this.homeView  = homeView;
        this.pageViews = pageViews;
        this.listener  = listener;
        this.slop      = ViewConfiguration.get(homeView.getContext()).getScaledTouchSlop();
        float density  = homeView.getContext().getResources().getDisplayMetrics().density;
        this.flingPx   = FLING_DP * density;
    }

    public int     getCurrentPage() { return currentPage; }
    public boolean isDragging()     { return dragging; }

    public void setSuppressed(boolean suppressed) {
        this.suppressed = suppressed;
    }

    public void setCurrentPageIndex(int page) {
        this.currentPage = Math.max(-1, Math.min(page, Math.max(-1, pageViews.size() - 1)));
    }

    public boolean onTouchEvent(MotionEvent ev, float viewportWidth) {
        float x = ev.getRawX(), y = ev.getRawY();

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; dragging = false;
                if (vt != null) vt.recycle();
                vt = VelocityTracker.obtain();
                vt.addMovement(ev);
                float now = homeView.getTranslationX() - (-1 - currentPage) * viewportWidth;
                if (Math.abs(now) > 1f) {
                    cancelAnimations();
                    dragBase = now;
                    dragging = true;
                    layoutPages(now, viewportWidth);
                    return true;
                }
                dragBase = 0;
                return false;

            case MotionEvent.ACTION_MOVE: {
                if (vt != null) vt.addMovement(ev);
                float dx = x - downX, dy = y - downY;
                if (!dragging) {
                    if (Math.abs(dx) < slop || Math.abs(dx) < Math.abs(dy) * 1.2f) return false;
                    dragging = true;
                    downX    = x - Math.signum(dx) * slop;
                    dx       = x - downX;
                    if (listener != null) listener.onDragStarted(ev);
                }
                drag = dragBase + dx;
                boolean atStart = currentPage == -1 && drag > 0;
                boolean atEnd   = currentPage == pageViews.size() - 1 && drag < 0;
                if (atStart || atEnd) drag /= 3f;
                layoutPages(drag, viewportWidth);
                return true;
            }

            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP: {
                if (!dragging) return false;
                dragging = false;
                float vx = 0;
                if (vt != null) {
                    vt.addMovement(ev);
                    vt.computeCurrentVelocity(1000);
                    vx = vt.getXVelocity();
                }
                int target = currentPage;
                if (drag < -viewportWidth / 3f || vx < -flingPx) target++;
                else if (drag > viewportWidth / 3f || vx > flingPx) target--;
                target = Math.max(-1, Math.min(target, pageViews.size() - 1));
                goTo(target, viewportWidth, true);
                return true;
            }
        }
        return dragging;
    }

    public void goTo(int target, float width, boolean animate) {
        target = Math.max(-1, Math.min(target, pageViews.size() - 1));
        int from = currentPage;
        currentPage = target;
        if (listener != null) listener.onPageChanged(currentPage);
        if (!animate) {
            cancelAnimations();
            layoutPages(0, width);
            return;
        }

        float start = drag + (target - from) * width;
        long  ms    = (long) Math.max(120, Math.min(260, 260 * Math.abs(start) / width));
        for (int n = -1; n < pageViews.size(); n++) {
            View  v  = viewAt(n);
            float s0 = (n - target) * width + start;
            float s1 = (n - target) * width;
            if (Math.abs(s0) >= width && Math.abs(s1) >= width) {
                v.setVisibility(View.INVISIBLE);
                continue;
            }
            v.setVisibility(suppressed ? View.INVISIBLE : View.VISIBLE);
            v.setTranslationX(s0);
            v.animate().translationX(s1).setDuration(ms).setInterpolator(EASE).withLayer()
                    .withEndAction(() -> layoutPages(0, width)).start();
        }
        drag = 0;
    }

    public void reset(float width) {
        dragging = false;
        drag = 0;
        goTo(-1, width, false);
        if (!suppressed) homeView.setVisibility(View.VISIBLE);
    }

    public void layoutPages(float offset, float width) {
        for (int n = -1; n < pageViews.size(); n++) {
            View  v  = viewAt(n);
            float tx = (n - currentPage) * width + offset;
            v.setTranslationX(tx);
            v.setVisibility(suppressed || Math.abs(tx) >= width ? View.INVISIBLE : View.VISIBLE);
        }
    }

    public void cancelAnimations() {
        homeView.animate().cancel();
        for (View v : pageViews) v.animate().cancel();
    }

    public View currentView() {
        return viewAt(currentPage);
    }

    private View viewAt(int n) { return n < 0 ? homeView : pageViews.get(n); }
}
