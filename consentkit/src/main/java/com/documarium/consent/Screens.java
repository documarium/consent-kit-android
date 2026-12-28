package com.documarium.consent;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.CompoundButton;
import com.documarium.consent.core.Choices;
import com.documarium.consent.core.Engine;
import com.documarium.consent.core.Model;
import com.documarium.consent.ui.BannerView;
import com.documarium.consent.ui.CardHost;
import com.documarium.consent.ui.Look;
import com.documarium.consent.ui.Press;
import com.documarium.consent.ui.WindowView;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

/**
 * Where our screens stand: the banner over the foot of whichever screen is in front, without
 * stopping the app behind it, and the choices in a window of their own that Back closes.
 */
final class Screens implements Engine.Presenter, Press, Application.ActivityLifecycleCallbacks {
    /** Above the app's own raised views. */
    private static final float OVER_DP = 1000f;

    private final Application app;
    private final Engine engine;
    private WeakReference<Activity> front = new WeakReference<>(null);
    /** The app's screens that are started, and whether the app had left the front. */
    private int started;
    private boolean away = true;
    /** For tests: how often the app came to the front. */
    int cameToFront;

    private Model.Banner banner;
    private CardHost bannerView;
    private Model.Window window;
    private Choices windowGranted;
    private Dialog dialog;
    private CardHost windowView;
    /** The switches as they stood when the screen under the window was rebuilt. */
    private final Map<String, Boolean> switches = new HashMap<>();

    Screens(Context context, Engine engine) {
        this.app = (Application) context;
        this.engine = engine;
        app.registerActivityLifecycleCallbacks(this);
    }

    void on(Activity activity) {
        front = new WeakReference<>(activity);
    }

    void stop() {
        app.unregisterActivityLifecycleCallbacks(this);
        closeWindow();
        removeBanner();
    }

    private static boolean usable(Activity a) {
        return a != null && !a.isFinishing() && !a.isDestroyed();
    }

    // ------------------------------------------------------------------ Engine.Presenter

    @Override
    public boolean isShowing() {
        return banner != null || window != null;
    }

    @Override
    public boolean show(Model.Banner next) {
        if (!usable(front.get())) return false;
        removeBanner();
        banner = next;
        attachBanner(front.get());
        return true;
    }

    @Override
    public void show(Model.Window next) {
        Activity activity = front.get();
        if (!usable(activity)) return;
        if (window == null) {
            window = next;
            windowGranted = engine.granted();
            switches.clear();
        } else if (dialog != null && dialog.getOwnerActivity() == activity) {
            return;
        } else if (windowView != null) {
            // Asked for from another screen: the window moves there.
            keepSwitches(windowView);
        }
        dismissDialog();
        openWindow(activity);
    }

    // ------------------------------------------------------------------ the banner

    private void attachBanner(Activity activity) {
        final Model.Banner m = banner;
        final ViewGroup content = activity.findViewById(android.R.id.content);
        if (m == null || content == null) return;
        if (bannerView != null && bannerView.getParent() == content) return;
        detachBanner();
        final CardHost view = BannerView.create(activity, m, this);
        bannerView = view;
        view.setElevation(OVER_DP * activity.getResources().getDisplayMetrics().density);
        // An app that sets its content again takes ours out with it: we put it back.
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {}

            @Override
            public void onViewDetachedFromWindow(View v) {
                content.post(() -> {
                    if (bannerView == view && view.getParent() == null && usable(activity)) {
                        add(content, view);
                    }
                });
            }
        });
        // After the app has set its own content, which would otherwise take ours away with it.
        content.post(() -> {
            if (bannerView != view || view.getParent() != null) return;
            add(content, view);
            announce(view.card(), m.label);
            focus(view);
        });
    }

    private static void add(ViewGroup content, View view) {
        content.addView(view, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        view.requestApplyInsets();
    }

    /**
     * A screen reader moves to the card's title, once, as the card appears, and can leave the card
     * as it likes. Lint warns against moving its focus; here a question has just appeared over the
     * screen, and the move is what was asked for.
     */
    @SuppressLint("AccessibilityFocus")
    private static void focus(View card) {
        card.post(() -> {
            View title = card.findViewWithTag(BannerView.HEADING);
            if (title == null) return;
            title.performAccessibilityAction(
                    AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
        });
    }

    private void detachBanner() {
        View view = bannerView;
        if (view == null) return;
        bannerView = null; // First, so that taking it out does not put it back.
        if (view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
    }

    private void removeBanner() {
        banner = null;
        detachBanner();
    }

    // ------------------------------------------------------------------ the choices window

    private void openWindow(Activity activity) {
        final Dialog d = new Dialog(activity, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setOwnerActivity(activity);
        CardHost view = WindowView.create(activity, window, windowGranted, this);
        for (Map.Entry<String, Boolean> e : switches.entrySet()) {
            View s = view.findViewWithTag(e.getKey());
            if (s instanceof CompoundButton) ((CompoundButton) s).setChecked(e.getValue());
        }
        d.setContentView(view);
        d.setCancelable(true);
        d.setCanceledOnTouchOutside(false);
        d.setOnCancelListener(x -> close());
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Look.BACKDROP));
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.getDecorView().setPadding(0, 0, 0, 0);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        dialog = d;
        windowView = view;
        // A new window: a screen reader starts at its first element, the title.
        d.setTitle(window.title);
        d.show();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private void dismissDialog() {
        Dialog d = dialog;
        dialog = null;
        windowView = null;
        if (d == null) return;
        d.setOnCancelListener(null);
        try {
            d.dismiss();
        } catch (IllegalArgumentException e) {
            // Its screen is already gone.
        }
    }

    private void closeWindow() {
        window = null;
        switches.clear();
        dismissDialog();
    }

    /** Says that the banner appeared, without taking the screen reader's place away from it. */
    @SuppressWarnings("deprecation")
    private static void announce(View card, String title) {
        if (Build.VERSION.SDK_INT >= 28) card.setAccessibilityPaneTitle(title);
        else card.announceForAccessibility(title);
    }

    // ------------------------------------------------------------------ Press

    @Override
    public void choose(Model.Drawn drawn, String action, Choices custom, String press) {
        closeWindow();
        removeBanner();
        engine.choose(drawn, action, custom, press);
    }

    @Override
    public void openChoices(boolean marketingFirst) {
        engine.openChoices(this, marketingFirst);
    }

    @Override
    public void close() {
        closeWindow();
    }

    @Override
    public void openLink(String url) {
        Activity a = front.get();
        if (!usable(a)) return;
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Log.w(AndroidHost.TAG, "No app on this phone opens web pages.");
        }
    }

    /** For tests: the view that is up, the window's first. */
    CardHost current() {
        return windowView != null ? windowView : bannerView;
    }

    // ------------------------------------------------------------------ the app's screens

    @Override
    public void onActivityResumed(Activity activity) {
        on(activity);
        if (banner != null) attachBanner(activity);
        if (window != null && (dialog == null || dialog.getOwnerActivity() != activity)) {
            if (windowView != null) keepSwitches(windowView);
            dismissDialog();
            openWindow(activity);
        }
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
        if (bannerView != null && bannerView.getContext() == activity) detachBanner();
        if (dialog != null && dialog.getOwnerActivity() == activity) {
            if (windowView != null) keepSwitches(windowView);
            dismissDialog();
        }
        if (front.get() == activity) front = new WeakReference<>(null);
    }

    private void keepSwitches(View v) {
        if (v instanceof CompoundButton && v.getTag() instanceof String) {
            switches.put((String) v.getTag(), ((CompoundButton) v).isChecked());
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) keepSwitches(g.getChildAt(i));
        }
    }

    @Override
    public void onActivityCreated(Activity activity, Bundle saved) {}

    @Override
    public void onActivityStarted(Activity activity) {
        // The app came to the front: not a step from one of its screens to another, nor a turn
        // of the phone.
        if (started++ == 0 && away) {
            cameToFront++;
            engine.foreground();
        }
    }

    @Override
    public void onActivityPaused(Activity activity) {}

    @Override
    public void onActivityStopped(Activity activity) {
        started = Math.max(0, started - 1);
        if (started == 0) away = !activity.isChangingConfigurations();
    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, Bundle out) {}
}
