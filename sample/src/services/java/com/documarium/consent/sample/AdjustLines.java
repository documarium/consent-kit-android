package com.documarium.consent.sample;

import android.app.Application;
import com.adjust.sdk.Adjust;
import com.adjust.sdk.AdjustConfig;

/*
 * Adjust, SDK 5.9.0.
 * Sources, read 28 December 2026:
 * https://dev.adjust.com/en/sdk/android/configuration
 * https://dev.adjust.com/en/sdk/android/features/privacy
 */
final class AdjustLines {
    private final Application app;
    private final String token;
    private boolean started;

    AdjustLines(Application app, String token) {
        this.app = app;
        this.token = token;
    }

    void apply(boolean marketing) {
        if (marketing) {
            if (!started) {
                started = true;
                Adjust.initSdk(new AdjustConfig(app, token, AdjustConfig.ENVIRONMENT_PRODUCTION));
            }
            // Also on the first start: a no from an earlier launch may be remembered.
            Adjust.enable();
            Adjust.trackMeasurementConsent(true);
        } else if (started) {
            Adjust.trackMeasurementConsent(false);
            Adjust.disable();
        }
    }
}
