package com.documarium.consent.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.List;

/**
 * The card itself: it scrolls rather than leave the screen. Where there is more card than screen,
 * the choices stay at its foot and the words scroll behind them.
 */
@android.annotation.SuppressLint("ViewConstructor") // Built in code only.
public final class Card extends ScrollView {
    public final LinearLayout content;
    /** The parity file's elements, in the order this card drew them. */
    public final List<String> drawn = new ArrayList<>();
    private final Ui ui;
    private final boolean choices;
    private Boolean narrow;
    private Foot foot;
    /**
     * The most of the card the choices may keep for themselves. Taller than this, as at the largest
     * text on a phone held sideways, they would hide what they are about: they scroll with it.
     */
    private static final float FOOT_MOST = 0.6f;

    Card(Context context, Ui ui, boolean choices) {
        super(context);
        this.ui = ui;
        this.choices = choices;
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        float tint = choices
                ? (ui.dark ? Look.CHOICES_TINT_DARK : Look.CHOICES_TINT_LIGHT)
                : (ui.dark ? Look.TINT_DARK : Look.TINT_LIGHT);
        setBackground(new GlassBackground(ui, tint));
        setElevation(ui.dpf(Look.CARD_SHADOW_ELEVATION));
        setClipToOutline(true);
        setScrollBarStyle(SCROLLBARS_INSIDE_OVERLAY);
        // A card with more below says so without being touched.
        setScrollbarFadingEnabled(false);
        setNarrow(true);
    }

    void setNarrow(boolean value) {
        if (narrow != null && narrow == value) return;
        narrow = value;
        float[] p = value ? Look.PHONE_PADDING : Look.CARD_PADDING;
        float top = p[0];
        float bottom = p[2];
        float sides = p[1];
        if (choices) {
            top = value ? Look.PHONE_CHOICES_PADDING_TOP : Look.CHOICES_PADDING_TOP;
        } else if (value) {
            top = bottom = sides = Look.PHONE_FIRST_PADDING;
        } else {
            top = Look.FIRST_PADDING_TOP;
            bottom = Look.FIRST_PADDING_BOTTOM;
        }
        content.setPadding(ui.dp(sides), ui.dp(top), ui.dp(sides), ui.dp(bottom));
    }

    public int groundColour() {
        return ((GlassBackground) getBackground()).ground;
    }

    void add(View view, int topMarginDp, int bottomMarginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = ui.dp(topMarginDp);
        p.bottomMargin = ui.dp(bottomMarginDp);
        content.addView(view, p);
    }

    /** The row of choices, with these margins around it. */
    void addChoices(View row, int topMarginDp, int bottomMarginDp) {
        foot = new Foot(getContext());
        int air = ui.dp(Look.ROW_GAP);
        foot.setPadding(0, air, 0, air);
        foot.addView(row, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        // The air is the foot's own, so that nothing moves where the choices need not stay.
        p.topMargin = ui.dp(topMarginDp) - air;
        p.bottomMargin = ui.dp(bottomMarginDp) - air;
        content.addView(foot, p);
    }

    private boolean keepsFoot() {
        return foot != null && foot.getHeight() <= getHeight() * FOOT_MOST;
    }

    /** Holds the choices at the card's foot while their own place is below it. */
    private void placeFoot() {
        if (foot == null) return;
        int below = foot.getBottom() - (getScrollY() + getHeight());
        float move = keepsFoot() && below > 0 ? -below : 0;
        foot.setTranslationY(move);
        foot.hold(move < 0);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        placeFoot();
    }

    @Override
    protected void onScrollChanged(int x, int y, int oldX, int oldY) {
        super.onScrollChanged(x, y, oldX, oldY);
        placeFoot();
    }

    /** What is brought into view, by a screen reader or a keyboard, clears the held choices too. */
    @Override
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
        if (keepsFoot() && rect.bottom <= foot.getTop()) {
            rect = new Rect(rect.left, rect.top, rect.right, rect.bottom + foot.getHeight());
        }
        return super.computeScrollDeltaToGetChildRectOnScreen(rect);
    }

    /** The choices' place. While held, it is solid and takes the touches that land on it. */
    private final class Foot extends FrameLayout {
        private final Paint paint = new Paint();
        private boolean held;

        Foot(Context context) {
            super(context);
        }

        void hold(boolean value) {
            if (held == value) return;
            held = value;
            setWillNotDraw(!value);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!held) return;
            paint.setColor(ui.ground());
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            // A line above, and the card's edge below, which this now covers.
            paint.setColor(ui.edge());
            canvas.drawRect(0, 0, getWidth(), ui.dp(1), paint);
            canvas.drawRect(0, getHeight() - ui.dp(1), getWidth(), getHeight(), paint);
        }

        @Override
        @android.annotation.SuppressLint("ClickableViewAccessibility") // It has no click.
        public boolean onTouchEvent(MotionEvent event) {
            return held;
        }
    }
}
