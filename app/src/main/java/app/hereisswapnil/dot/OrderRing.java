package app.hereisswapnil.dot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Faded app icon inside a thin progress ring. */
final class OrderRing extends View {
    final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF box = new RectF();
    final Paint letterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    Drawable icon;
    String letter;
    float progress;

    /** letter is drawn instead of the icon when the app isn't installed. */
    OrderRing(Context c, Drawable icon, String letter, float progress, int fg) {
        super(c);
        this.icon = icon;
        this.letter = letter;
        letterPaint.setColor(fg);
        letterPaint.setTextAlign(Paint.Align.CENTER);
        this.progress = progress;
        float w = 4 * c.getResources().getDisplayMetrics().density;
        for (Paint p : new Paint[]{track, arc}) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND); }
        track.setColor((fg & 0x00FFFFFF) | 0x33000000);
        arc.setColor(fg);
        if (icon != null) { icon.setColorFilter(HomeActivity.FADED); icon.setAlpha(200); }
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()), half = arc.getStrokeWidth() / 2;
        box.set(half, half, s - half, s - half);
        c.drawOval(box, track);
        if (progress > 0) c.drawArc(box, -90, 360 * progress, false, arc);
        if (icon != null) {
            int in = Math.round(s * 0.22f);
            icon.setBounds(in, in, Math.round(s) - in, Math.round(s) - in);
            icon.draw(c);
        } else if (letter != null) {
            letterPaint.setTextSize(s * 0.36f);
            c.drawText(letter, s / 2, s / 2 - (letterPaint.ascent() + letterPaint.descent()) / 2, letterPaint);
        }
    }
}
