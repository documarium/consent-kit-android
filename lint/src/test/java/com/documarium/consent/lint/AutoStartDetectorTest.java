package com.documarium.consent.lint;

import static com.android.tools.lint.checks.infrastructure.TestFiles.manifest;
import static com.android.tools.lint.checks.infrastructure.TestLintTask.lint;

import org.junit.Test;

public final class AutoStartDetectorTest {
    private static final String HEAD =
            "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
                    + "    package=\"com.example.app\">\n"
                    + "  <application>\n";
    private static final String FOOT = "  </application>\n</manifest>\n";

    private static final String SERVICES =
            "<receiver android:name=\"com.google.android.gms.measurement.AppMeasurementReceiver\"/>\n"
            + "<service android:name=\"com.google.firebase.components.ComponentDiscoveryService\">\n"
            + "  <meta-data android:name=\"com.google.firebase.components:"
            + "com.google.firebase.crashlytics.CrashlyticsRegistrar\"\n"
            + "      android:value=\"com.google.firebase.components.ComponentRegistrar\"/>\n"
            + "</service>\n"
            + "<receiver android:name=\"com.facebook.CurrentAccessTokenExpirationBroadcastReceiver\"/>\n"
            + "<provider android:name=\"io.sentry.android.core.SentryInitProvider\"\n"
            + "    android:authorities=\"b\"/>\n";

    /** Meta's own starter, which the app has to take out. */
    private static final String META_STARTER =
            "<provider android:name=\"com.facebook.internal.FacebookInitProvider\"\n"
            + "    android:authorities=\"a\"/>\n";

    private static String off(String name) {
        return "<meta-data android:name=\"" + name + "\" android:value=\"false\"/>\n";
    }

    private static com.android.tools.lint.checks.infrastructure.TestLintResult run(String body) {
        return lint()
                .allowMissingSdk()
                .files(manifest(HEAD + body + FOOT))
                .issues(AutoStartDetector.ISSUE)
                .run();
    }

    @Test
    public void aServiceThatStartsByItselfIsFatal() {
        run(SERVICES + META_STARTER).expectContains("7 errors, 0 warnings")
                .expectContains("Add this inside <application> in your manifest")
                .expectContains("io.sentry.auto-init")
                .expectContains("firebase_analytics_collection_enabled");
    }

    @Test
    public void metasStarterIsFatal_evenWithEveryFlagOff() {
        run(SERVICES + META_STARTER + everythingOff())
                .expectContains("1 errors, 0 warnings")
                .expectContains("tools:node=\"remove\"");
    }

    @Test
    public void switchedOffIsClean() {
        run(SERVICES + everythingOff()).expectClean();
    }

    private static String everythingOff() {
        return off("firebase_analytics_collection_enabled")
                + off("firebase_crashlytics_collection_enabled")
                + off("com.facebook.sdk.AutoInitEnabled")
                + off("com.facebook.sdk.AutoLogAppEventsEnabled")
                + off("com.facebook.sdk.AdvertiserIDCollectionEnabled")
                + off("io.sentry.auto-init");
    }

    @Test
    public void anAppWithoutThemIsClean() {
        run("").expectClean();
    }
}
