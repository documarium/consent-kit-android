package com.documarium.consent.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * A row of choices: side by side while every label fits one line, else stacked at one height in the
 * order written. Three first try the first across the top with the other two below.
 */
@android.annotation.SuppressLint("ViewConstructor") // Built in code only.
final class ButtonRow extends ViewGroup {
    private final Ui ui;
    private int columns = 1;
    private boolean firstWide;

    ButtonRow(Context context, Ui ui) {
        super(context);
        this.ui = ui;
    }

    private boolean fits(int width, int cells) {
        int gap = ui.dp(Look.ROW_GAP);
        int cell = (width - gap * (cells - 1)) / cells;
        // In two columns the first of three has a line to itself, as on the website.
        boolean firstAlone = cells == 2 && getChildCount() == 3;
        for (int i = 0; i < getChildCount(); i++) {
            TextView b = (TextView) getChildAt(i);
            float text = b.getPaint().measureText(b.getText().toString());
            int extra = b.getCompoundPaddingLeft() + b.getCompoundPaddingRight();
            if (text > (firstAlone && i == 0 ? width : cell) - extra - 1) return false;
        }
        return true;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int n = getChildCount();
        columns = n;
        firstWide = false;
        if (n > 1 && !fits(width, n)) {
            if (n == 3 && fits(width, 2)) {
                columns = 2;
                firstWide = true;
            } else {
                columns = 1;
            }
        }
        int gap = ui.dp(Look.ROW_GAP);
        int cell = (width - gap * (columns - 1)) / Math.max(1, columns);
        int tallest = 0;
        for (int i = 0; i < n; i++) {
            int w = firstWide && i == 0 ? width : cell;
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            tallest = Math.max(tallest, getChildAt(i).getMeasuredHeight());
        }
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            child.measure(MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(tallest, MeasureSpec.EXACTLY));
        }
        int rows = n == 0 ? 0 : firstWide ? 1 + (n - 1 + columns - 1) / columns
                : (n + columns - 1) / columns;
        setMeasuredDimension(width, rows * tallest + Math.max(0, rows - 1) * gap);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int gap = ui.dp(Look.ROW_GAP);
        boolean rtl = ui.rtl;
        int width = right - left;
        int x = 0;
        int y = 0;
        int column = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int w = child.getMeasuredWidth();
            int at = rtl ? width - x - w : x;
            child.layout(at, y, at + w, y + child.getMeasuredHeight());
            column++;
            x += w + gap;
            if (column >= columns || (firstWide && i == 0)) {
                column = 0;
                x = 0;
                y += child.getMeasuredHeight() + gap;
            }
        }
    }
}
