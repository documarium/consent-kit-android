package com.documarium.consent;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;
import com.documarium.consent.core.Engine;
import com.documarium.consent.core.Parity;
import com.documarium.consent.ui.Look;
import java.util.Collections;
import java.util.Set;

/**
 * The privacy choices banner in your app.
 *
 * <pre>
 * ConsentKit.start(this, "your app key");          // once, in Application.onCreate
 * ConsentKit.showIfNeeded(activity);                // when your first screen is up
 * if (ConsentKit.isAllowed(Purpose.ANALYTICS)) ... // before anything optional starts
 * ConsentKit.onChange(allowed -&gt; ...);             // and after every change
 * ConsentKit.openChoices(activity);                 // from a "Privacy choices" row in settings
 * </pre>
 *
 * Nothing optional is allowed until a person says yes, except where the law asks only for a notice
 * for that purpose (all of them in the United States, some in Switzerland and Canada): there it is
 * allowed until a person says no. Whenever the kit cannot tell, the answer is no.
 *
 * <p>The kit works in your app's main process only. In another process of the same app it stores,
 * asks and sends nothing, and every answer is no.
 */
public final class ConsentKit {
    /** This release of the kit. */
    public static final String VERSION = "0.1.1";

    static final String BASE = "https://consent.documarium.com";

    /** Told what is allowed now, and again after every change. */
    public interface Listener {
        void changed(Set<Purpose> allowed);
    }

    /** What {@link #onChange} returns. */
    public interface Subscription {
        /** The listener is not called again. */
        void remove();
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Engine engine;
    private static Screens screens;
    private static boolean warned;
    /** Started in a process other than the app's main one, where the kit does nothing. */
    private static volatile boolean elsewhere;
    /** For tests: the name this process is taken to have. */
    static String processForTests;
    private static final java.util.List<Engine.Listener> PENDING = new java.util.ArrayList<>();

    private ConsentKit() {}

    /** The listeners added before the start, as a copy: one may remove itself when first called. */
    private static java.util.List<Engine.Listener> takePending() {
        java.util.List<Engine.Listener> waiting = new java.util.ArrayList<>(PENDING);
        PENDING.clear();
        return waiting;
    }

    /** Starts the kit with the app key from your Apps page. Calling it again does nothing. */
    public static void start(Context context, String appKey) {
        start(context, appKey, BASE);
    }

    static void start(Context context, String appKey, String base) {
        final Context app = context.getApplicationContext();
        onMain(() -> {
            if (engine != null || elsewhere) return;
            // Two processes would each keep their own copy of the choice and write it over the
            // other's, and a withdrawal could be undone.
            if (!inMainProcess(app)) {
                elsewhere = true;
                Log.w(AndroidHost.TAG, "Not the app's main process: the kit does nothing here "
                        + "and every answer is no.");
                for (Engine.Listener l : takePending()) l.changed(Collections.emptySet());
                return;
            }
            if (!Engine.isAppKey(appKey)) {
                Log.e(AndroidHost.TAG, "That is not an app key. Copy it from your Apps page.");
                return;
            }
            AndroidHost host = new AndroidHost(app, base);
            String parity = host.asset("consentkit_parity.json");
            String words = host.asset("consentkit_words.json");
            if (parity == null || words == null) {
                Log.e(AndroidHost.TAG, "The kit's own files are missing from the app.");
                return;
            }
            Engine e = new Engine(host, new Parity(parity), words, appKey, VERSION,
                    Look.PARITY_HASH, "android");
            screens = new Screens(app, e);
            engine = e;
            e.start();
            for (Engine.Listener l : takePending()) e.onChange(l);
        });
    }

    /** Shows the banner over this screen if a question is due, else nothing. */
    public static void showIfNeeded(Activity activity) {
        onMain(() -> {
            if (!started()) return;
            screens.on(activity);
            engine.showIfNeeded(screens);
        });
    }

    /** Whether this purpose may run now. Safe to call from any thread. */
    public static boolean isAllowed(Purpose purpose) {
        Engine e = engine;
        if (e == null) {
            if (!warned && !elsewhere) {
                warned = true;
                Log.w(AndroidHost.TAG, "isAllowed was called before start: the answer is no.");
            }
            return false;
        }
        return e.isAllowed(purpose);
    }

    /**
     * Calls the listener on the main thread now and after every change. The kit keeps the listener
     * until it is removed: a screen removes its own in {@code onDestroy}.
     */
    public static Subscription onChange(Listener listener) {
        final boolean[] gone = new boolean[1]; // Read and written on the main thread only.
        final Engine.Listener wrapped = allowed -> {
            if (!gone[0]) listener.changed(allowed);
        };
        onMain(() -> {
            if (gone[0]) return;
            if (engine != null) engine.onChange(wrapped);
            else if (elsewhere) wrapped.changed(Collections.emptySet());
            else PENDING.add(wrapped);
        });
        return () -> onMain(() -> {
            gone[0] = true;
            PENDING.remove(wrapped);
            if (engine != null) engine.removeListener(wrapped);
        });
    }

    /** Opens the choices window, for a "Privacy choices" row in your settings. */
    public static void openChoices(Activity activity) {
        onMain(() -> {
            if (!started()) return;
            screens.on(activity);
            engine.openChoices(screens);
        });
    }

    private static boolean inMainProcess(Context app) {
        String mine = processForTests;
        if (mine == null) mine = processName(app);
        return mine == null || mine.equals(app.getApplicationInfo().processName);
    }

    private static String processName(Context app) {
        if (Build.VERSION.SDK_INT >= 28) return Application.getProcessName();
        ActivityManager manager = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        java.util.List<ActivityManager.RunningAppProcessInfo> all =
                manager.getRunningAppProcesses();
        if (all != null) {
            for (ActivityManager.RunningAppProcessInfo one : all) {
                if (one.pid == Process.myPid()) return one.processName;
            }
        }
        return null;
    }

    private static boolean started() {
        if (engine != null) return true;
        if (elsewhere) return false;
        Log.w(AndroidHost.TAG, "Call ConsentKit.start first.");
        return false;
    }

    private static void onMain(Runnable run) {
        if (Looper.myLooper() == Looper.getMainLooper()) run.run();
        else MAIN.post(run);
    }

    /** For tests in this package: forgets the running kit. */
    static void reset() {
        if (screens != null) screens.stop();
        screens = null;
        engine = null;
        warned = false;
        elsewhere = false;
        processForTests = null;
        PENDING.clear();
    }

    static Engine engine() {
        return engine;
    }

    static Screens screens() {
        return screens;
    }
}
