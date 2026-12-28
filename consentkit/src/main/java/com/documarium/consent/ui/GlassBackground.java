package com.documarium.consent.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The card: the solid ground (Android draws no glass inside an app's window), the light across its
 * top, its rims and its edge. Its outline gives the phone's own shadow.
 */
final class GlassBackground extends Drawable {
    private final Ui ui;
    final int ground;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    GlassBackground(Ui ui, float tint) {
        this.ui = ui;
        this.ground = Ui.alpha(ui.ground(), tint);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float radius = ui.dpf(Look.CARD_RADIUS);
        float line = ui.dpf(1);
        box.set(bounds);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(ground);
        canvas.drawRoundRect(box, radius, radius, paint);

        // The sheen: from nearly straight down, fading out by 42 % of the card.
        double angle = Math.toRadians(Look.SHEEN_ANGLE);
        float length = bounds.height();
        float dx = (float) Math.sin(angle) * length;
        float dy = (float) -Math.cos(angle) * length;
        float x0 = bounds.exactCenterX() - dx / 2;
        float y0 = bounds.exactCenterY() - dy / 2;
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(x0, y0, x0 + dx * Look.SHEEN_END, y0 + dy * Look.SHEEN_END,
                Ui.alpha(0xFFFFFF, ui.sheen()), 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, radius, radius, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line);
        // The inner glow's line.
        box.set(bounds);
        box.inset(line * 1.5f, line * 1.5f);
        paint.setColor(ui.low());
        canvas.drawRoundRect(box, radius - line, radius - line, paint);
        // The top rim.
        canvas.save();
        canvas.clipRect(bounds.left, bounds.top, bounds.right, bounds.top + radius);
        box.set(bounds);
        box.inset(line * 1.5f, line * 1.5f);
        paint.setColor(ui.rim());
        canvas.drawRoundRect(box, radius - line, radius - line, paint);
        canvas.restore();
        // The edge.
        box.set(bounds);
        box.inset(line / 2, line / 2);
        paint.setColor(ui.edge());
        canvas.drawRoundRect(box, radius, radius, paint);
    }

    @Override
    public void getOutline(Outline outline) {
        outline.setRoundRect(getBounds(), ui.dpf(Look.CARD_RADIUS));
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter colorFilter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
