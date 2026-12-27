package app.hereisswapnil.dot.feature.home.presentation;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import java.util.List;

import app.hereisswapnil.dot.R;

/** A carousel of live launcher views. Slot zero is always Home. */
// Constructed with the running pager's views, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
public final class PageOverview extends FrameLayout {
    public interface Host {
        void select(int page);
        void move(int from, int to);
        void tool(int action, int page);
        String name(int page);
        boolean canUndo();
    }

    private final Host host;
    private final View home;
    private final List<View> pages;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF card = new RectF();
    private final LinearLayout tools;
    private final ImageButton rename, delete, undo;
    private final int fg, bg, slop;
    private int selected, target;
    private float zoom, offset, drag, startX, startY, liftAmount;
    private boolean held, moved, exiting, tracking, initialHold;
    private long started;
    private ValueAnimator animation;

    public PageOverview(View home, List<View> pages, int page, int fg, int bg,
                        int top, int bottom, Host host) {
        super(home.getContext());
        this.home = home;
        this.pages = pages;
        this.host = host;
        this.fg = fg;
        this.bg = bg;
        selected = page + 1;
        slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        setWillNotDraw(false);
        setClickable(true);
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        tools = new LinearLayout(getContext());
        tools.setAlpha(0);
        tools.setGravity(Gravity.CENTER);
        tools.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        LayoutParams bar = new LayoutParams(-1, dp(52), Gravity.BOTTOM);
        bar.bottomMargin = bottom + dp(9);
        addView(tools,bar);
        tool(R.drawable.overview_settings,R.string.overview_settings);
        undo = tool(R.drawable.overview_undo,R.string.undo_edit);
        tool(R.drawable.overview_add,R.string.new_page);
        rename = tool(R.drawable.overview_rename,R.string.rename_page);
        delete = tool(R.drawable.overview_delete,R.string.delete_page);
        tool(R.drawable.overview_done,R.string.overview_done);
        setPadding(0,top,0,0);
        refresh();
        animateTo(1,null);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private ImageButton tool(int drawable, int label) {
        ImageButton button = new ImageButton(getContext());
        button.setImageResource(drawable);
        button.setColorFilter(fg);
        button.setContentDescription(getContext().getString(label));
        button.setOnClickListener(v -> {
            if (exiting || held) return;
            if (label == R.string.overview_done) finish();
            else host.tool(label,selected - 1);
        });
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((fg & 0xffffff) | 0x30000000),null,null));
        tools.addView(button,new LinearLayout.LayoutParams(dp(50),dp(50)));
        return button;
    }

    public void refresh() {
        if (selected > pages.size() || target > pages.size()) {
            held = tracking = false;
            target = selected = Math.min(selected,pages.size());
            drag = offset = liftAmount = 0;
        }
        rename.setVisibility(selected == 0 ? GONE : VISIBLE);
        delete.setVisibility(selected > 0 && pages.size() > 1 ? VISIBLE : GONE);
        undo.setVisibility(host.canUndo() ? VISIBLE : GONE);
        setContentDescription(host.name(selected - 1));
        invalidate();
    }

    private float scale() {
        float usable = getHeight() - getPaddingTop() - ((LayoutParams) tools.getLayoutParams()).bottomMargin - dp(106);
        return Math.max(.3f, Math.min(.73f,usable / Math.max(1,getHeight())));
    }

    private float step() { return getWidth() * scale() + dp(14); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        float size = 1 - zoom * (1 - scale());
        float cy = h / 2f + zoom * ((getPaddingTop() + tools.getTop() - dp(34)) / 2f - h / 2f);
        float stride = size * w + dp(14) * zoom;
        float dotsY = tools.getTop() - dp(17);
        float gap = Math.min(dp(14), (w - dp(40f)) / (float) Math.max(1,pages.size()));
        for (int i = 0; i <= pages.size(); i++) {
            paint.setColor(fg);
            paint.setAlpha((int)(zoom * (i == (held ? target : selected) ? 230 : 65)));
            canvas.drawCircle(w/2f + (i-pages.size()/2f)*gap, dotsY, dp(2.6f),paint);
        }
        for (int i=0; i<=pages.size(); i++) {
            if (i == selected) continue;
            float slot = i;
            if (held && drag != 0) {
                int next = destination(selected,pages.size(),drag,0);
                float progress = Math.min(1f,Math.abs(drag)/(step()*.31f));
                slot += (ReorderDrag.slotFor(i,selected,next)-i)*progress;
            }
            drawCard(canvas,i,w/2f+(slot-selected)*stride + offset,cy,size,false);
        }
        drawCard(canvas,selected,w/2f + offset + drag,cy,size * (1f + liftAmount*.035f),true);
    }

    private void drawCard(Canvas c, int slot, float x, float y, float scale, boolean center) {
        int w = getWidth(), h = getHeight();
        if (Math.abs(x-w/2f) > w*(1+scale)/2) return;
        View page = slot == 0 ? home : pages.get(slot-1);
        card.set(x-w*scale/2,y-h*scale/2,x+w*scale/2,y+h*scale/2);
        float radius = dp(22)*zoom;
        clip.reset();
        clip.addRoundRect(card,radius,radius,Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        paint.setColor(bg);
        paint.setAlpha((int)(zoom*242));
        c.drawRect(card,paint);
        paint.setColor(fg);
        paint.setAlpha((int)(zoom*(center ? 13 : 7)));
        c.drawRect(card,paint);
        c.translate(card.left,card.top);
        c.scale(scale,scale);
        page.draw(c);
        c.restore();
        paint.setColor(fg);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(held && center ? dp(2) : Math.max(1,dp(1)));
        paint.setAlpha((int)(zoom*(center ? held ? 215 : 88 : 38)));
        c.drawPath(clip,paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void animateTo(float end, Runnable done) {
        if (animation != null) animation.cancel();
        float initial = zoom, shift = offset, lift = drag, raised = liftAmount;
        animation = ValueAnimator.ofFloat(0,1);
        animation.setDuration(initial == end ? 175 : 235);
        animation.setInterpolator(new DecelerateInterpolator(1.7f));
        animation.addUpdateListener(a -> {
            float t = (float)a.getAnimatedValue();
            zoom = initial + (end-initial)*t;
            offset = shift*(1-t);
            drag = lift*(1-t);
            liftAmount = held ? 1 : raised*(1-t);
            tools.setAlpha(zoom);
            invalidate();
            if (t == 1 && done != null) done.run();
        });
        animation.start();
    }

    public void finish() {
        if (exiting) return;
        exiting = true;
        removeCallbacks(lift);
        held = false;
        animateTo(0,() -> host.select(selected-1));
    }

    public void dispose() {
        removeCallbacks(lift);
        if (animation != null) animation.cancel();
    }

    private final Runnable lift = this::liftPage;
    private void liftPage() {
        if (!tracking || moved || selected == 0 || pages.size() < 2) return;
        held = true;
        liftAmount = 1;
        target = selected;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        invalidate();
    }

    public void continueHold(float x,float y) {
        startX = x;
        startY = y;
        tracking = initialHold = true;
        moved = false;
        held = selected != 0 && pages.size() > 1;
        liftAmount = held ? 1 : 0;
        target = selected;
        started = android.os.SystemClock.uptimeMillis();
    }

    static int destination(int selected, int count, float distance, float threshold) {
        if (selected <= 0 || Math.abs(distance) < threshold) return selected;
        return Math.max(1,Math.min(count,selected + (distance > 0 ? 1 : -1)));
    }

    private void browse(int slot) {
        int next = Math.max(0,Math.min(pages.size(),slot));
        offset += (next-selected)*step();
        selected = next;
        refresh();
        animateTo(1,null);
    }

    @Override public boolean performClick() {
        super.performClick();
        finish();
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (exiting) return true;
        float dx = e.getX()-startX;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animation.cancel();
                zoom = 1;
                tools.setAlpha(1);
                tracking = true;
                initialHold = held = moved = false;
                liftAmount = drag = offset = 0;
                invalidate();
                startX = e.getX();
                startY = e.getY();
                started = e.getEventTime();
                if (Math.abs(startX-getWidth()/2f) < step()/2)
                    postDelayed(lift,ViewConfiguration.getLongPressTimeout());
                break;
            case MotionEvent.ACTION_MOVE:
                if (!tracking) break;
                if (Math.abs(dx)>slop || Math.abs(e.getY()-startY)>slop) moved = true;
                if (!moved) break;
                animation.cancel();
                zoom = 1;
                tools.setAlpha(1);
                if (held) {
                    int next = destination(selected,pages.size(),dx,step()*.31f);
                    if (next != target) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    target = next;
                    drag = Math.max(-step(),Math.min(step(),dx));
                } else {
                    offset = dx;
                    if ((selected==0 && dx>0) || (selected==pages.size() && dx<0)) offset *= .22f;
                }
                invalidate();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                removeCallbacks(lift);
                if (!tracking) break;
                tracking = false;
                boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
                boolean heldPage = held;
                held = false;
                if (up && heldPage && target != selected) {
                    int from = selected;
                    // Rebase the strip on its new index without teleporting the held card.
                    offset = (target-from)*step();
                    drag -= offset;
                    selected = target;
                    host.move(from-1,selected-1);
                    refresh();
                    animateTo(1,null);
                } else if (!up || heldPage || (initialHold && !moved)) {
                    animateTo(1,null);
                } else if (!moved) {
                    if (Math.abs(startX-getWidth()/2f) < step()/2) performClick();
                    else browse(selected + (startX < getWidth()/2f ? -1 : 1));
                } else {
                    float threshold = e.getEventTime()-started < 280 ? dp(32) : step()*.22f;
                    browse(selected + (Math.abs(dx)<threshold ? 0 : dx<0 ? 1 : -1));
                }
                break;
        }
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setScrollable(true);
        if (selected > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        if (selected < pages.size()) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        if (selected > 1) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.move_before,getContext().getString(R.string.page_left)));
        if (selected > 0 && selected < pages.size()) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.move_after,getContext().getString(R.string.page_right)));
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) browse(selected+1);
        else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) browse(selected-1);
        else if (action == R.id.move_before || action == R.id.move_after) {
            int next = selected + (action == R.id.move_before ? -1 : 1);
            if (selected == 0 || next < 1 || next > pages.size()) return false;
            host.move(selected-1,next-1);
            selected = next;
            refresh();
        } else return super.performAccessibilityAction(action,args);
        return true;
    }
}
