package com.documarium.consent.sample;

import android.app.Application;
import com.documarium.consent.ConsentKit;
import com.documarium.consent.Purpose;

/**
 * Every service waits for a yes. Nobody has run these lines in a customer's app: check them in
 * yours, and keep the manifest entries beside this file.
 */
final class ReadyLines {
    private ReadyLines() {}

    static void install(Application app) {
        FirebaseLines firebase = new FirebaseLines(app);
        MetaLines meta = new MetaLines(app);
        AppsFlyerLines appsFlyer = new AppsFlyerLines(app, "your AppsFlyer key");
        AdjustLines adjust = new AdjustLines(app, "your Adjust token");
        // Called now with what is allowed, and again after every change.
        ConsentKit.onChange(allowed -> {
            boolean analytics = allowed.contains(Purpose.ANALYTICS);
            boolean marketing = allowed.contains(Purpose.MARKETING);
            firebase.apply(analytics, marketing);
            meta.apply(marketing);
            appsFlyer.apply(marketing);
            adjust.apply(marketing);
        });
    }
}
