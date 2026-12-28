package com.documarium.consent.sample;

import android.app.Application;
import com.appsflyer.AppsFlyerLib;
import com.appsflyer.share.AppsFlyerConsent;

/*
 * AppsFlyer, SDK 7.0.4 (version 6.16.1 and later keeps its own lines).
 * Sources, read 28 December 2026:
 * https://dev.appsflyer.com/hc/docs/integrate-android-sdk-7
 * https://dev.appsflyer.com/hc/docs/android-sdk-reference-appsflyerconsent
 * Not confirmed: whether version 7 remembers stop() between launches. These lines don't rely on it.
 */
final class AppsFlyerLines {
    private final Application app;
    private final String key;
    private boolean started;

    AppsFlyerLines(Application app, String key) {
        this.app = app;
        this.key = key;
    }

    void apply(boolean marketing) {
        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();
        if (marketing) {
            // Said on every launch: version 7 does not keep it between launches.
            appsFlyer.setConsentData(new AppsFlyerConsent(true, true, true, true));
            if (started) {
                appsFlyer.stop(false, app);
                appsFlyer.start();
            } else {
                started = true;
                appsFlyer.init(key, null, app);
                appsFlyer.registerSessionReadyListener(appsFlyer::start);
            }
        } else if (started) {
            appsFlyer.setConsentData(new AppsFlyerConsent(true, false, false, false));
            appsFlyer.stop(true, app);
        }
    }
}
