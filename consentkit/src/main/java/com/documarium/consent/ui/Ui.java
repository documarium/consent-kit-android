package com.documarium.consent.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.widget.TextView;

/** Sizes, colours and type, light or dark. */
final class Ui {
    final Context context;
    final boolean dark;
    /**
     * A right-to-left language. We mirror our own screens: the platform does so only where the
     * app's manifest asks it to, and then would mirror them twice.
     */
    final boolean rtl;

    /**
     * @param ground the member's choice, {@code light} or {@code dark}; anything else follows the
     *     phone's night setting, which the app may have set itself
     */
    Ui(Context context, String ground, boolean rtl) {
        this.context = context;
        this.rtl = rtl;
        boolean night = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        this.dark = "dark".equals(ground) || (!"light".equals(ground) && night);
    }

    int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    float dpf(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }

    int ground() {
        return dark ? Look.GROUND_DARK : Look.GROUND_LIGHT;
    }

    int ink() {
        return dark ? Look.INK_DARK : Look.INK_LIGHT;
    }

    int text() {
        return dark ? Look.TEXT_DARK : Look.TEXT_LIGHT;
    }

    int invert() {
        return dark ? Look.INVERT_DARK : Look.INVERT_LIGHT;
    }

    int rim() {
        return dark ? Look.RIM_DARK : Look.RIM_LIGHT;
    }

    int edge() {
        return dark ? Look.EDGE_DARK : Look.EDGE_LIGHT;
    }

    int low() {
        return dark ? Look.LOW_DARK : Look.LOW_LIGHT;
    }

    float sheen() {
        return dark ? Look.SHEEN_DARK : Look.SHEEN_LIGHT;
    }

    int buttonFill() {
        return dark ? Look.BUTTON_FILL_DARK : Look.BUTTON_FILL_LIGHT;
    }

    float ring() {
        return dark ? Look.OUTLINE_DARK : Look.OUTLINE_LIGHT;
    }

    /** Text that starts in the card's direction, whatever its first letter is. */
    CharSequence words(CharSequence text) {
        return rtl ? new android.text.SpannableStringBuilder("\u200F").append(text) : text;
    }

    /** A colour at a strength between 0 and 1. */
    static int alpha(int colour, float strength) {
        return (colour & 0x00FFFFFF) | (Math.round(strength * 255) << 24);
    }

    /** The system font at the phone's text size; {@code em} is a share of the card's size. */
    void type(TextView view, float em, float weight) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Look.TEXT_SIZE * em);
        view.setTextColor(text());
        view.setTypeface(font(weight));
    }

    static Typeface font(float weight) {
        if (weight <= 400) return Typeface.DEFAULT;
        if (Build.VERSION.SDK_INT >= 28) {
            return Typeface.create(Typeface.DEFAULT, Math.round(weight), false);
        }
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    /** Lines {@code leading} times the text's size apart. */
    static void leading(TextView view, float leading) {
        float own = view.getPaint().getFontSpacing();
        if (own > 0) view.setLineSpacing(leading * view.getTextSize() - own, 1f);
    }

    /** Nothing but the touch ripple. */
    Drawable buttonFaceNone() {
        return new RippleDrawable(ColorStateList.valueOf(alpha(ink(), 0.16f)), null,
                new android.graphics.drawable.ColorDrawable(0xFFFFFFFF));
    }

    /** A see-through button's face: its fill, its ring, and the phone's own touch ripple. */
    Drawable buttonFace(float radiusDp) {
        GradientDrawable face = new GradientDrawable();
        face.setColor(buttonFill());
        face.setCornerRadius(dpf(radiusDp));
        face.setStroke(Math.max(1, dp(Look.BUTTON_OUTLINE_WIDTH)), alpha(ink(), ring()));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dpf(radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(alpha(ink(), 0.16f)), face, mask);
    }
}
