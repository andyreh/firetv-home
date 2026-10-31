package tv.dumbtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.TypedValue;
import android.widget.TextView;

/** A header button that shows only a circular arrow: "next picture". It takes the colors of a chip. */
final class RefreshButton extends TextView {
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tip = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();
    private final Path head = new Path();

    RefreshButton(Context c) {
        super(c);
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        setIncludeFontPadding(false);
        setContentDescription("Hintergrund wechseln");
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        tip.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) * 0.24f;
        int color = getCurrentTextColor();
        ring.setColor(color);
        tip.setColor(color);
        ring.setStrokeWidth(r * 0.30f);

        // An open circle, drawn clockwise, with an arrow head at its end.
        float start = -35f, sweep = 285f;
        arc.set(cx - r, cy - r, cx + r, cy + r);
        canvas.drawArc(arc, start, sweep, false, ring);
        double a = Math.toRadians(start + sweep);
        float ex = cx + (float) Math.cos(a) * r, ey = cy + (float) Math.sin(a) * r;
        float tx = (float) -Math.sin(a), ty = (float) Math.cos(a);   // direction of travel
        float nx = (float) Math.cos(a), ny = (float) Math.sin(a);    // outward
        float s = r * 0.62f;
        head.reset();
        head.moveTo(ex + tx * s * 1.25f, ey + ty * s * 1.25f);
        head.lineTo(ex + nx * s, ey + ny * s);
        head.lineTo(ex - nx * s, ey - ny * s);
        head.close();
        canvas.drawPath(head, tip);
    }
}
