package com.documarium.consent.sample;

import android.app.Application;
import android.util.Log;
import com.facebook.FacebookException;
import com.facebook.FacebookSdk;

/*
 * Meta's SDK for Android, 19.1.0.
 * Sources, read 28 December 2026:
 * https://developers.facebook.com/documentation/app-events/getting-started-app-events-android
 * https://developers.facebook.com/docs/app-events/gdpr-compliance
 * Meta's SDK starts itself before your own code does, and asks Meta's servers for settings while it
 * does, even with automatic start switched off. So the manifest beside this file takes its starter
 * out, and it is started here, after a yes.
 */
final class MetaLines {
    private final Application app;

    MetaLines(Application app) {
        this.app = app;
    }

    @SuppressWarnings("deprecation") // With the starter taken out, this is how it starts.
    void apply(boolean marketing) {
        if (!marketing) {
            // Turning these off is safe whether or not the SDK has started.
            flags(false);
            return;
        }
        try {
            // Started first: turning app events on before the SDK has started crashes the app.
            if (!FacebookSdk.isInitialized()) FacebookSdk.sdkInitialize(app);
            flags(true);
            FacebookSdk.fullyInitialize();
        } catch (FacebookException e) {
            Log.e("Meta", "Meta did not start: add your app ID and client token.", e);
        }
    }

    private static void flags(boolean on) {
        FacebookSdk.setAutoInitEnabled(on);
        FacebookSdk.setAutoLogAppEventsEnabled(on);
        FacebookSdk.setAdvertiserIDCollectionEnabled(on);
    }
}
