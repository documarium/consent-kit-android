package com.documarium.consent.sample;

import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.Process;
import com.documarium.consent.ConsentKit;
import com.documarium.consent.Purpose;

/**
 * Every service waits for a yes. Nobody has run these lines in a customer's app: check them in
 * yours, and keep the manifest entries beside this file.
 */
final class ReadyLines {
    private ReadyLines() {}

    static void install(Application app) {
        // Elsewhere the kit answers no, Firebase is not set up and calling it crashes the app, and
        // a no written there could switch a service off for the whole app.
        if (!inMainProcess(app)) return;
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

    private static boolean inMainProcess(Application app) {
        String own = app.getApplicationInfo().processName;
        if (Build.VERSION.SDK_INT >= 28) return own.equals(Application.getProcessName());
        ActivityManager manager = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        java.util.List<ActivityManager.RunningAppProcessInfo> all =
                manager.getRunningAppProcesses();
        if (all != null) {
            for (ActivityManager.RunningAppProcessInfo one : all) {
                if (one.pid == Process.myPid()) return own.equals(one.processName);
            }
        }
        return true;
    }
}
