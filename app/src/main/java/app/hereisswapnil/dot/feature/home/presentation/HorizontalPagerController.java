package app.hereisswapnil.dot.feature.home.presentation;

import android.animation.ValueAnimator;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;

import java.util.List;

/**
 * Self-contained horizontal page-strip controller.
 * Page index convention: {@code -2} = Run, {@code -1} = Home, {@code 0..N} = icon pages.
 */
public final class HorizontalPagerController {

    public interface Listener {
        void onPageChanged(int page);
        default void onDragStarted(MotionEvent ev) {}
    }

    public static final int RUN_PAGE = -2;

    private static final float FLING_DP = 400f;

    private final Interpolator ease = new DecelerateInterpolator(1.6f);
    private ValueAnimator settle;

    private final View       runView;
    private final View       homeView;
    private final List<View> pageViews;
    private final Listener   listener;
    private final int        slop;
    private final float      flingPx;

    private float   downX, downY, dragBase, offset;
    private boolean dragging;
    private boolean suppressed;
    private VelocityTracker vt;
    private int currentPage = -1;

    public HorizontalPagerController(View runView, View homeView, List<View> pageViews, Listener listener) {
        this.runView   = runView;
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
        this.currentPage = Math.max(RUN_PAGE, Math.min(page, pageViews.size() - 1));
    }

    public boolean onTouchEvent(MotionEvent ev, float viewportWidth) {
        float x = ev.getRawX(), y = ev.getRawY();

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; dragging = false;
                releaseTracker();
                vt = VelocityTracker.obtain();
                vt.addMovement(ev);
                // Take over the strip exactly where the previous animation stopped.
                cancelAnimations();
                dragBase = offset;
                dragging = dragBase != 0f;
                return dragging;

            case MotionEvent.ACTION_MOVE: {
                if (vt == null) return false;
                vt.addMovement(ev);
                float dx = x - downX, dy = y - downY;
                if (!dragging) {
                    if (Math.abs(dx) < slop || Math.abs(dx) < Math.abs(dy) * 1.2f) return false;
                    dragging = true;
                    downX   += Math.signum(dx) * slop;
                    dx       = x - downX;
                    if (listener != null) listener.onDragStarted(ev);
                }
                // Restore the unscaled distance when interrupting an edge bounce,
                // otherwise the first MOVE applies resistance a second time.
                boolean bouncing = (currentPage == RUN_PAGE && dragBase > 0)
                        || (currentPage == pageViews.size() - 1 && dragBase < 0);
                float drag = (bouncing ? 3f * dragBase : dragBase) + dx;
                boolean atStart = currentPage == RUN_PAGE && drag > 0;
                boolean atEnd   = currentPage == pageViews.size() - 1 && drag < 0;
                if (atStart || atEnd) drag /= 3f;
                layoutPages(drag, viewportWidth);
                return true;
            }

            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP: {
                boolean cancelled = ev.getActionMasked() == MotionEvent.ACTION_CANCEL;
                float vx = 0;
                if (dragging && !cancelled && vt != null) {
                    vt.addMovement(ev);
                    vt.computeCurrentVelocity(1000);
                    vx = vt.getXVelocity();
                }
                releaseTracker();
                if (!dragging) return false;
                // Only the new gesture counts towards changing pages. A tap during a
                // settle must not undo the preceding swipe.
                int target = releaseTarget(currentPage, pageViews.size(), cancelled,
                        offset, dragBase, viewportWidth, vx, flingPx);
                goTo(target, viewportWidth, true);
                return true;
            }
        }
        return dragging;
    }

    static int releaseTarget(int page, int pageCount, boolean cancelled, float offset,
                             float dragBase, float width, float velocity, float flingThreshold) {
        if (cancelled) return page;
        float distance = offset - dragBase;
        int target = page;
        if (Math.abs(velocity) > flingThreshold) target += velocity < 0 ? 1 : -1;
        else if (Math.abs(distance) > width / 3f) target += distance < 0 ? 1 : -1;
        return Math.max(RUN_PAGE, Math.min(target, pageCount - 1));
    }

    private void releaseTracker() {
        if (vt != null) vt.recycle();
        vt = null;
    }

    public void goTo(int target, float width, boolean animate) {
        cancelAnimations();
        releaseTracker();
        dragging = false;
        dragBase = 0;
        target = Math.max(RUN_PAGE, Math.min(target, pageViews.size() - 1));
        float start = offset + (target - currentPage) * width;
        currentPage = target;
        if (listener != null) listener.onPageChanged(currentPage);
        if (!animate || width <= 0 || start == 0f) {
            layoutPages(0, width);
            return;
        }

        // One animation keeps every page in sync, including off-screen pages.
        // Cancelling it leaves a single, current offset for the next gesture.
        layoutPages(start, width);
        long ms = (long) Math.max(120, Math.min(260, 260 * Math.abs(start) / width));
        settle = ValueAnimator.ofFloat(start, 0f);
        settle.setDuration(ms);
        settle.setInterpolator(ease);
        settle.addUpdateListener(a -> layoutPages((float) a.getAnimatedValue(), width));
        settle.start();
    }

    public void reset(float width) {
        goTo(-1, width, false);
        if (!suppressed) homeView.setVisibility(View.VISIBLE);
    }

    public void layoutPages(float offset, float width) {
        this.offset = offset;
        for (int n = RUN_PAGE; n < pageViews.size(); n++) {
            View  v  = viewAt(n);
            float tx = (n - currentPage) * width + offset;
            v.setTranslationX(tx);
            v.setVisibility(suppressed || Math.abs(tx) >= width ? View.INVISIBLE : View.VISIBLE);
        }
    }

    public void cancelAnimations() {
        if (settle != null) settle.cancel();
        settle = null;
    }

    public View currentView() {
        return viewAt(currentPage);
    }

    private View viewAt(int n) {
        if (n == RUN_PAGE) return runView;
        return n == -1 ? homeView : pageViews.get(n);
    }
}
