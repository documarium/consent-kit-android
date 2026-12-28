package com.documarium.consent.lint;

import com.android.tools.lint.detector.api.Category;
import com.android.tools.lint.detector.api.Context;
import com.android.tools.lint.detector.api.Detector;
import com.android.tools.lint.detector.api.Implementation;
import com.android.tools.lint.detector.api.Issue;
import com.android.tools.lint.detector.api.Location;
import com.android.tools.lint.detector.api.Project;
import com.android.tools.lint.detector.api.Scope;
import com.android.tools.lint.detector.api.Severity;
import com.android.tools.lint.detector.api.XmlScanner;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Stops a release build while the merged manifest lets a service start by itself, before anyone
 * could have said yes.
 */
public final class AutoStartDetector extends Detector implements XmlScanner {
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";

    public static final Issue ISSUE = Issue.create(
            "ConsentKitAutoStart",
            "A service starts before anyone agreed",
            "Firebase, Crashlytics, Meta and Sentry start by themselves unless the manifest stops "
                    + "them, so they would collect before your banner was answered. Switch their "
                    + "automatic start off, and take Meta's starting provider out, then start each "
                    + "one yourself when ConsentKit.isAllowed says yes.",
            Category.COMPLIANCE,
            10,
            Severity.FATAL,
            new Implementation(AutoStartDetector.class, Scope.MANIFEST_SCOPE));

    /**
     * Looked at while the app module is analysed, not when results are merged: a finding made here
     * is part of the analysis Gradle caches, so removing a line later is noticed.
     */
    @Override
    public void afterCheckRootProject(Context context) {
        Project main = context.getProject();
        if (main.isLibrary()) return;
        Document manifest = main.getMergedManifest();
        if (manifest == null) return;

        List<String> components = new ArrayList<>();
        Map<String, String> data = new HashMap<>();
        for (String tag : new String[] {"provider", "receiver", "service"}) {
            NodeList list = manifest.getElementsByTagName(tag);
            for (int i = 0; i < list.getLength(); i++) {
                components.add(name((Element) list.item(i)));
            }
        }
        NodeList list = manifest.getElementsByTagName("meta-data");
        for (int i = 0; i < list.getLength(); i++) {
            Element e = (Element) list.item(i);
            data.put(name(e), e.getAttributeNS(ANDROID, "value"));
        }

        List<File> files = main.getManifestFiles();
        Location location = Location.create(files.isEmpty() ? main.getDir() : files.get(0));

        boolean analytics = components.contains(
                        "com.google.android.gms.measurement.AppMeasurementReceiver")
                || data.containsKey("com.google.firebase.components:"
                        + "com.google.firebase.analytics.connector.internal."
                        + "AnalyticsConnectorRegistrar");
        if (analytics && !"true".equals(data.get("firebase_analytics_collection_deactivated"))) {
            require(context, location, data, "Firebase Analytics",
                    "firebase_analytics_collection_enabled");
        }
        if (data.containsKey("com.google.firebase.components:"
                + "com.google.firebase.crashlytics.CrashlyticsRegistrar")) {
            require(context, location, data, "Crashlytics",
                    "firebase_crashlytics_collection_enabled");
        }
        // Meta's SDK starts itself from a provider, and reaches Meta while it does, whatever the
        // flags say: the provider has to be taken out.
        boolean provider = components.contains("com.facebook.internal.FacebookInitProvider");
        if (provider) {
            context.report(ISSUE, location, "Meta starts by itself. Add this inside <application> "
                    + "in your manifest: <provider "
                    + "android:name=\"com.facebook.internal.FacebookInitProvider\" "
                    + "android:authorities=\"${applicationId}.FacebookInitProvider\" "
                    + "tools:node=\"remove\" />, and start the SDK yourself after a yes.");
        }
        if (provider || components.contains(
                "com.facebook.CurrentAccessTokenExpirationBroadcastReceiver")) {
            require(context, location, data, "Meta", "com.facebook.sdk.AutoInitEnabled");
            require(context, location, data, "Meta", "com.facebook.sdk.AutoLogAppEventsEnabled");
            require(context, location, data, "Meta",
                    "com.facebook.sdk.AdvertiserIDCollectionEnabled");
        }
        if (components.contains("io.sentry.android.core.SentryInitProvider")) {
            require(context, location, data, "Sentry", "io.sentry.auto-init");
        }
    }

    private static String name(Element e) {
        return e.getAttributeNS(ANDROID, "name");
    }

    private static void require(Context context, Location location, Map<String, String> data,
            String service, String key) {
        if ("false".equals(data.get(key))) return;
        context.report(ISSUE, location, service + " starts by itself. Add this inside "
                + "<application> in your manifest: <meta-data android:name=\"" + key
                + "\" android:value=\"false\" />");
    }
}
