package app.hereisswapnil.dot.feature.home.presentation;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Long press lifts a tile. A stationary release still opens the native app menu. */
public final class ReorderDrag {
    private View pressed, lifted;
    private ViewGroup group;
    private float downX, downY;
    private int from, to, slop;
    private boolean moving;
    private Runnable menu;
    private Consumer<String> drop;

    // The touch listener only observes. Returning false preserves native click and accessibility handling.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    public void bind(View item, String key, Runnable openMenu, Consumer<String> onDrop) {
        item.setTag(key);
        item.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                pressed = v;
                downX = event.getRawX();
                downY = event.getRawY();
                slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
            } else if (event.getActionMasked() != MotionEvent.ACTION_MOVE) {
                pressed = null;
            }
            return false;
        });
        item.setOnLongClickListener(v -> {
            // Keyboard and accessibility long-clicks have no touch release to wait for.
            if (pressed != v) {
                openMenu.run();
                return true;
            }
            group = (ViewGroup) v.getParent();
            lifted = v;
            from = to = group.indexOfChild(v);
            menu = openMenu;
            drop = onDrop;
            v.setTranslationZ(8 * v.getResources().getDisplayMetrics().density);
            v.animate().scaleX(1.06f).scaleY(1.06f).alpha(.85f).setDuration(110).start();
            return true;
        });
    }

    public boolean active() { return lifted != null; }

    public void handle(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() != 1
                || !lifted.isAttachedToWindow()) {
            cancel();
            return;
        }
        float dx = event.getRawX() - downX;
        float dy = event.getRawY() - downY;
        if (!moving && dx * dx + dy * dy > slop * slop) moving = true;
        if (moving) {
            View last = group.getChildAt(group.getChildCount() - 1);
            float x = Math.max(0, Math.min(group.getWidth() - lifted.getWidth(), lifted.getLeft() + dx));
            float y = Math.max(0, Math.min(last.getTop(), lifted.getTop() + dy));
            lifted.setTranslationX(x - lifted.getLeft());
            lifted.setTranslationY(y - lifted.getTop());
            int target = nearest(x, y);
            if (target != to) {
                to = target;
                for (int i = 0; i < group.getChildCount(); i++) {
                    if (i == from) continue;
                    View child = group.getChildAt(i);
                    View slot = group.getChildAt(slotFor(i, from, to));
                    child.animate().translationX(slot.getLeft() - child.getLeft())
                            .translationY(slot.getTop() - child.getTop()).setDuration(135).start();
                }
            }
        }
        if (action == MotionEvent.ACTION_UP) {
            Runnable show = moving ? null : menu;
            Consumer<String> save = to != from ? drop : null;
            String target = (String) group.getChildAt(to).getTag();
            cancel();
            if (show != null) show.run();
            else if (save != null) save.accept(target);
        }
    }

    private int nearest(float x, float y) {
        int best = to;
        float distance = Float.MAX_VALUE;
        for (int i = 0; i < group.getChildCount(); i++) {
            View v = group.getChildAt(i);
            float dx = x - v.getLeft(), dy = y - v.getTop();
            float d = dx * dx + dy * dy;
            if (d < distance) {
                best = i;
                distance = d;
            }
        }
        return best;
    }

    static int slotFor(int index, int from, int to) {
        if (index == from) return to;
        if (index > from && index <= to) return index - 1;
        if (index < from && index >= to) return index + 1;
        return index;
    }

    // Use stable app keys because unavailable work apps can leave gaps in the saved list.
    public static List<String> moved(List<String> keys, String source, String target) {
        List<String> result = new ArrayList<>(keys);
        int index = keys.indexOf(target);
        if (index >= 0 && result.remove(source)) result.add(index, source);
        return result;
    }

    public void cancel() {
        pressed = null;
        if (!active()) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View v = group.getChildAt(i);
            v.animate().cancel();
            v.setTranslationX(0);
            v.setTranslationY(0);
        }
        lifted.setTranslationZ(0);
        lifted.setScaleX(1);
        lifted.setScaleY(1);
        lifted.setAlpha(1);
        moving = false;
        lifted = null;
        group = null;
        menu = null;
        drop = null;
    }
}
