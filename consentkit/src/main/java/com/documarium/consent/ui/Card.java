package com.documarium.consent.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.List;

/** The card itself: it scrolls rather than leave the screen. */
@android.annotation.SuppressLint("ViewConstructor") // Built in code only.
public final class Card extends ScrollView {
    public final LinearLayout content;
    /** The parity file's elements, in the order this card drew them. */
    public final List<String> drawn = new ArrayList<>();
    private final Ui ui;
    private final boolean choices;
    private Boolean narrow;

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
}
