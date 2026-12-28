package com.documarium.consent.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.widget.CompoundButton;

/** A purpose's name and its switch, one thing to touch and to hear. */
@android.annotation.SuppressLint("ViewConstructor") // Built in code only.
public final class PurposeSwitch extends CompoundButton {
    private final Ui ui;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();

    PurposeSwitch(Context context, Ui ui, String title) {
        super(context);
        this.ui = ui;
        ui.type(this, 1f, Look.LABEL_WEIGHT);
        setText(ui.words(title));
        setButtonDrawable(null);
        setBackground(ui.buttonFaceNone());
        setClickable(true);
        setFocusable(true);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinHeight(ui.dp(Look.LABEL_HEIGHT));
        setMinimumHeight(ui.dp(Look.LABEL_HEIGHT));
        int room = ui.dp(Look.SWITCH_WIDTH + Look.LABEL_GAP);
        setPadding(ui.rtl ? room : 0, 0, ui.rtl ? 0 : room, 0);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return "android.widget.Switch";
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean rtl = ui.rtl;
        float width = ui.dpf(Look.SWITCH_WIDTH);
        float height = ui.dpf(Look.SWITCH_HEIGHT);
        float left = rtl ? 0 : getWidth() - width;
        float top = (getHeight() - height) / 2f;
        float radius = ui.dpf(Look.SWITCH_RADIUS);
        track.set(left, top, left + width, top + height);
        boolean on = isChecked();
        if (on) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ui.text());
            canvas.drawRoundRect(track, radius, radius, paint);
        } else {
            float line = ui.dpf(Look.SWITCH_OUTLINE_WIDTH);
            track.inset(line / 2, line / 2);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(line);
            paint.setColor(Ui.alpha(ui.ink(), Look.SWITCH_OUTLINE_ALPHA));
            canvas.drawRoundRect(track, radius, radius, paint);
        }
        float knob = ui.dpf(Look.KNOB_SIZE);
        float from = ui.dpf(on ? Look.KNOB_ON : Look.KNOB_INSET);
        float x = rtl ? left + width - from - knob / 2 : left + from + knob / 2;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on
                ? Ui.alpha(ui.invert(), Look.KNOB_ON_OPACITY)
                : Ui.alpha(ui.text(), Look.KNOB_OFF_OPACITY));
        canvas.drawCircle(x, top + ui.dpf(Look.KNOB_INSET) + knob / 2, knob / 2, paint);
    }
}
