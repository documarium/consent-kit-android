package com.documarium.consent.sample;

import android.content.Context;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.analytics.FirebaseAnalytics.ConsentStatus;
import com.google.firebase.analytics.FirebaseAnalytics.ConsentType;
import com.google.firebase.crashlytics.FirebaseCrashlytics;
import java.util.EnumMap;
import java.util.Map;

/*
 * Firebase Analytics and Crashlytics, BoM 35.3.0.
 * Sources, read 28 December 2026:
 * https://firebase.google.com/docs/analytics/android/configure-data-collection
 * https://developers.google.com/tag-platform/security/guides/app-consent
 * https://firebase.google.com/docs/crashlytics/android/customize-crash-reports
 * The manifest entries are in AndroidManifest.xml beside this file.
 */
final class FirebaseLines {
    private final Context context;

    FirebaseLines(Context context) {
        this.context = context;
    }

    void apply(boolean analytics, boolean marketing) {
        ConsentStatus measuring = analytics ? ConsentStatus.GRANTED : ConsentStatus.DENIED;
        ConsentStatus advertising = marketing ? ConsentStatus.GRANTED : ConsentStatus.DENIED;
        Map<ConsentType, ConsentStatus> consent = new EnumMap<>(ConsentType.class);
        consent.put(ConsentType.ANALYTICS_STORAGE, measuring);
        consent.put(ConsentType.AD_STORAGE, advertising);
        consent.put(ConsentType.AD_USER_DATA, advertising);
        consent.put(ConsentType.AD_PERSONALIZATION, advertising);
        FirebaseAnalytics firebase = FirebaseAnalytics.getInstance(context);
        firebase.setConsent(consent);
        firebase.setAnalyticsCollectionEnabled(analytics);
        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(analytics);
    }
}
