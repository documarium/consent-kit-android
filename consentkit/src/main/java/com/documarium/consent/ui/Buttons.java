package com.documarium.consent.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.Button;

/** The one kind of choice button: Reject all and Accept all are the same size and weight. */
final class Buttons {
    private Buttons() {}

    static Button choice(Context context, Ui ui, String label, String action) {
        Button b = new Button(context);
        ui.type(b, 1f, Look.BUTTON_WEIGHT);
        b.setText(ui.words(label));
        b.setAllCaps(false);
        b.setTag(action);
        b.setStateListAnimator(null);
        b.setBackground(ui.buttonFace(Look.BUTTON_RADIUS));
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setMinHeight(ui.dp(Look.BUTTON_HEIGHT));
        b.setMinimumHeight(ui.dp(Look.BUTTON_HEIGHT));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(ui.dp(Look.BUTTON_PADDING[3]), ui.dp(Look.BUTTON_PADDING[0]),
                ui.dp(Look.BUTTON_PADDING[1]), ui.dp(Look.BUTTON_PADDING[2]));
        return b;
    }
}
