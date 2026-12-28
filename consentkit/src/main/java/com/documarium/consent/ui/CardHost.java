package com.documarium.consent.ui;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;

/**
 * Puts the card where the website puts it: at the foot, as wide as the website's where there is
 * room, the full width less its margins where there is not. It takes no touch outside the card.
 */
@android.annotation.SuppressLint("ViewConstructor") // Built in code only.
public final class CardHost extends FrameLayout {
    private final Ui ui;
    private final Card card;
    private final boolean middle;

    CardHost(Context context, Ui ui, Card card, boolean middle) {
        super(context);
        this.ui = ui;
        this.card = card;
        this.middle = middle;
        addView(card, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        setClipChildren(false);
        setClipToPadding(false);
    }

    public Card card() {
        return card;
    }

    /** Keeps the card clear of the phone's bars and cut-outs where the app draws beneath them. */
    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        requestLayout();
        return insets;
    }

    /**
     * How far the window's bars reach into this view. The window's own insets are read, not the
     * ones handed down: before Android 11 a view beside ours can use those up.
     */
    @SuppressWarnings("deprecation")
    private void keepClear() {
        WindowInsets insets = getRootWindowInsets();
        if (insets == null) return;
        int[] at = new int[2];
        getLocationInWindow(at);
        View root = getRootView();
        Rect bars = new Rect(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
        Rect pad = reach(bars, at[0], at[1], getWidth(), getHeight(),
                root.getWidth(), root.getHeight());
        if (pad.left == getPaddingLeft() && pad.top == getPaddingTop()
                && pad.right == getPaddingRight() && pad.bottom == getPaddingBottom()) {
            return;
        }
        // Padding asked for during a layout would be lost: just after it.
        post(() -> setPadding(pad.left, pad.top, pad.right, pad.bottom));
    }

    /** The part of each bar that lies over a view at this place in its window. */
    public static Rect reach(Rect bars, int x, int y, int width, int height, int windowWidth,
            int windowHeight) {
        return new Rect(
                Math.max(0, bars.left - x),
                Math.max(0, bars.top - y),
                Math.max(0, bars.right - (windowWidth - x - width)),
                Math.max(0, bars.bottom - (windowHeight - y - height)));
    }

    private boolean narrow(int width) {
        return width <= ui.dp(Look.NARROW);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        int inner = width - getPaddingLeft() - getPaddingRight();
        boolean narrow = narrow(inner);
        card.setNarrow(narrow);
        int cardWidth = narrow ? inner - ui.dp(Look.PHONE_SIDES) : ui.dp(Look.CARD_WIDTH);
        int max = height - getPaddingTop() - getPaddingBottom()
                - ui.dp(narrow ? Look.PHONE_MAX_HEIGHT : Look.CARD_MAX_HEIGHT);
        card.measure(MeasureSpec.makeMeasureSpec(cardWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, max), MeasureSpec.AT_MOST));
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        keepClear();
        int innerWidth = right - left - getPaddingLeft() - getPaddingRight();
        boolean narrow = narrow(innerWidth);
        int x = getPaddingLeft() + (innerWidth - card.getMeasuredWidth()) / 2;
        int y = middle
                ? (bottom - top - card.getMeasuredHeight()) / 2
                : bottom - top - getPaddingBottom() - card.getMeasuredHeight()
                        - ui.dp(narrow ? Look.PHONE_BOTTOM : Look.CARD_BOTTOM);
        card.layout(x, y, x + card.getMeasuredWidth(), y + card.getMeasuredHeight());
    }

    /** The card's fade in, as on the website; none where the phone has animations off. */
    void fadeIn(View view) {
        float scale = android.provider.Settings.Global.getFloat(getContext().getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        if (scale == 0f) return;
        view.setAlpha(Look.ENTRANCE_FROM);
        view.animate()
                .alpha(Look.ENTRANCE_TO)
                .setDuration(Math.round(Look.ENTRANCE_TIME * 1000))
                .setInterpolator(new android.view.animation.PathInterpolator(Look.ENTRANCE_EASING[0],
                        Look.ENTRANCE_EASING[1], Look.ENTRANCE_EASING[2], Look.ENTRANCE_EASING[3]));
    }
}
