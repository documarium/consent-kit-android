package com.documarium.consent.sample;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.documarium.consent.ConsentKit;
import com.documarium.consent.Purpose;
import java.util.Set;

/** Your first screen, with the banner over it and a "Privacy choices" row for later. */
public final class MainActivity extends Activity {
    private TextView allowed;
    private ConsentKit.Subscription changes;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setGravity(Gravity.CENTER_HORIZONTAL);
        screen.setFitsSystemWindows(true);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        screen.setPadding(pad, pad, pad, pad);

        allowed = new TextView(this);
        screen.addView(allowed);

        // In your app, this row belongs in your settings screen.
        Button choices = new Button(this);
        choices.setText(R.string.privacy_choices);
        choices.setOnClickListener(v -> ConsentKit.openChoices(this));
        screen.addView(choices);
        setContentView(screen);

        changes = ConsentKit.onChange(this::show);
        ConsentKit.showIfNeeded(this);
    }

    @Override
    protected void onDestroy() {
        changes.remove();
        super.onDestroy();
    }

    private void show(Set<Purpose> purposes) {
        String names = purposes.isEmpty() ? getString(R.string.nothing) : purposes.toString();
        allowed.setText(getString(R.string.allowed, names));
    }
}
