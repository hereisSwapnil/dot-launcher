package app.hereisswapnil.dot.feature.orders.presentation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * Faded app icon drawn inside a thin progress ring.
 *
 * <p>Ported from {@code OrderRing} in the legacy package. The only
 * API change: the colour-filter saturation value is passed in rather
 * than referencing {@code HomeActivity.FADED}, removing the coupling
 * to the presentation layer.
 *
 * <p>Layout contract: caller sets explicit width/height via LayoutParams;
 * this view draws a square arc that fills the smaller of (width, height).
 */
public final class OrderRingView extends View {

    // ── Paint objects (allocated once) ────────────────────────────────
    private final Paint trackPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint    = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box         = new RectF();

    // ── State ─────────────────────────────────────────────────────────
    private Drawable icon;
    private String   letter;   // shown when icon is null
    private float    progress; // 0..1

    // ── Default faded filter (matches legacy HomeActivity.FADED) ──────
    private static final ColorMatrixColorFilter FADED_FILTER = buildFadedFilter(0.25f);

    // ─────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────

    /**
     * @param icon     App icon drawable (may be null; letter is shown instead).
     * @param progress Delivery progress 0..1. 0 means no arc is drawn.
     * @param fgColor  Foreground colour for arc, letter, and track.
     */
    public OrderRingView(Context context, Drawable icon, float progress, int fgColor) {
        super(context);
        this.icon     = icon;
        this.progress = progress;
        // Derive letter from package name fallback — caller may override via setLetter()
        this.letter   = null;

        float strokeDp = 4 * context.getResources().getDisplayMetrics().density;

        for (Paint p : new Paint[]{trackPaint, arcPaint}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(strokeDp);
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        trackPaint.setColor((fgColor & 0x00FFFFFF) | 0x33000000);
        arcPaint.setColor(fgColor);

        letterPaint.setColor(fgColor);
        letterPaint.setTextAlign(Paint.Align.CENTER);

        if (icon != null) {
            icon.setColorFilter(FADED_FILTER);
            icon.setAlpha(200);
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Public setters (for data-binding / post-construction updates)
    // ─────────────────────────────────────────────────────────────────

    /** Override the letter shown when no icon is available. */
    public void setLetter(String letter) {
        this.letter = letter;
        invalidate();
    }

    /** Update progress and redraw. */
    public void setProgress(float progress) {
        this.progress = progress;
        invalidate();
    }

    /** Replace the icon and redraw. */
    public void setIcon(Drawable icon) {
        this.icon = icon;
        if (icon != null) {
            icon.setColorFilter(FADED_FILTER);
            icon.setAlpha(200);
        }
        invalidate();
    }

    // ─────────────────────────────────────────────────────────────────
    // Drawing
    // ─────────────────────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        float size     = Math.min(getWidth(), getHeight());
        float halfStroke = arcPaint.getStrokeWidth() / 2f;
        box.set(halfStroke, halfStroke, size - halfStroke, size - halfStroke);

        // Track (background ring)
        canvas.drawOval(box, trackPaint);

        // Progress arc
        if (progress > 0f) {
            canvas.drawArc(box, -90f, 360f * progress, false, arcPaint);
        }

        // Icon or letter
        if (icon != null) {
            int inset = Math.round(size * 0.22f);
            icon.setBounds(inset, inset, Math.round(size) - inset, Math.round(size) - inset);
            icon.draw(canvas);
        } else if (letter != null) {
            letterPaint.setTextSize(size * 0.36f);
            float textY = size / 2f
                    - (letterPaint.ascent() + letterPaint.descent()) / 2f;
            canvas.drawText(letter, size / 2f, textY, letterPaint);
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────

    private static ColorMatrixColorFilter buildFadedFilter(float saturation) {
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(saturation);
        return new ColorMatrixColorFilter(cm);
    }
}
