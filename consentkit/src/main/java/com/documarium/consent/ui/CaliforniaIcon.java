package com.documarium.consent.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * California's privacy choices icon, drawn from the parity file's shape. The paths are written out
 * here; a test fails when the file's paths are not these.
 */
final class CaliforniaIcon extends Drawable {
    static final String BLUE = "M7 0.75h10.5L13.5 13.25H7A6.25 6.25 0 0 1 7 0.75z";
    static final String TICK = "M5.2 7.1l1.9 1.9 3.4-3.7";
    static final String CROSS = "M19.6 4.8l4.4 4.4M24 4.8l-4.4 4.4";

    private final Ui ui;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    CaliforniaIcon(Ui ui) {
        this.ui = ui;
        setBounds(0, 0, getIntrinsicWidth(), getIntrinsicHeight());
    }

    @Override
    public int getIntrinsicWidth() {
        return ui.dp(Look.ICON_WIDTH);
    }

    @Override
    public int getIntrinsicHeight() {
        return ui.dp(Look.ICON_HEIGHT);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        canvas.save();
        canvas.translate(b.left, b.top);
        canvas.scale(b.width() / Look.ICON_WIDTH, b.height() / Look.ICON_HEIGHT);
        float stroke = Look.ICON_RECT_STROKE_WIDTH;
        RectF pill = new RectF(Look.ICON_RECT_X, Look.ICON_RECT_Y,
                Look.ICON_RECT_X + Look.ICON_RECT_WIDTH, Look.ICON_RECT_Y + Look.ICON_RECT_HEIGHT);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Look.ICON_PAPER);
        canvas.drawRoundRect(pill, Look.ICON_RECT_RX, Look.ICON_RECT_RX, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(Look.ICON_BLUE);
        canvas.drawRoundRect(pill, Look.ICON_RECT_RX, Look.ICON_RECT_RX, paint);

        Path half = new Path();
        half.moveTo(7, 0.75f);
        half.lineTo(17.5f, 0.75f);
        half.lineTo(13.5f, 13.25f);
        half.lineTo(7, 13.25f);
        half.arcTo(new RectF(0.75f, 0.75f, 13.25f, 13.25f), 90, 180);
        half.close();
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(half, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Look.ICON_PAPER);
        Path tick = new Path();
        tick.moveTo(5.2f, 7.1f);
        tick.lineTo(7.1f, 9f);
        tick.lineTo(10.5f, 5.3f);
        canvas.drawPath(tick, paint);
        paint.setColor(Look.ICON_BLUE);
        canvas.drawLine(19.6f, 4.8f, 24f, 9.2f, paint);
        canvas.drawLine(24f, 4.8f, 19.6f, 9.2f, paint);
        canvas.restore();
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
