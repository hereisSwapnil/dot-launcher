package app.hereisswapnil.dot.feature.home.presentation;

import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;
import app.hereisswapnil.dot.feature.home.domain.model.IconPage;
import java.util.List;

/** Dwell at an edge to preview another page. No preferences change until release. */
public final class PageEdgeDrag implements ReorderDrag.Edge {
    public interface Move { void move(String key, int source, int destination); }
    private final FrameLayout root;
    private final HorizontalPagerController pager;
    private final HomeViewModel model;
    private final Move move;
    private final TextView hint;
    private int source = -1, direction;
    private String key;
    private final Runnable advance = this::advance;

    public PageEdgeDrag(FrameLayout root, HorizontalPagerController pager, HomeViewModel model, Move move) {
        this.root = root;
        this.pager = pager;
        this.model = model;
        this.move = move;
        hint = new TextView(root.getContext());
        hint.setTextColor(0xffffffff);
        hint.setBackgroundColor(0xee303030);
        int pad = Math.round(12 * root.getResources().getDisplayMetrics().density);
        hint.setPadding(pad,pad,pad,pad);
    }

    public boolean hover(String key, float x, float y) {
        if (source < 0) source = pager.getCurrentPage();
        this.key = key;
        int[] pos = new int[2];
        root.getLocationOnScreen(pos);
        float local = x - pos[0], edge = root.getWidth() * .09f;
        int next = local < edge ? -1 : local > root.getWidth() - edge ? 1 : 0;
        if (next != direction) {
            root.removeCallbacks(advance);
            direction = next;
            if (next != 0) root.postDelayed(advance, 450);
        }
        return pager.getCurrentPage() != source;
    }

    private void advance() {
        int next = pager.getCurrentPage() + direction;
        List<IconPage> pages = model.getState().pages;
        if (source < 0 || next < 0 || next >= pages.size()) return;
        IconPage page = pages.get(next);
        pager.goTo(next, root.getWidth(), true);
        root.removeView(hint);
        if (next == source) return;
        String label = page.appKeys.contains(key) ? "Already on " + page.name
                : page.appKeys.size() >= app.hereisswapnil.dot.Configs.MAX_ICONS_PER_PAGE
                ? page.name + " is full" : "Release to move to " + page.name;
        hint.setText(label);
        root.addView(hint, new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
    }

    public void finish(boolean commit) {
        if (source < 0) return;
        root.removeCallbacks(advance);
        root.removeView(hint);
        int start = source, end = pager.getCurrentPage();
        source = -1;
        direction = 0;
        if (start == end) return;
        if (commit) move.move(key, start, end);
        else pager.goTo(start, root.getWidth(), false);
    }
}
