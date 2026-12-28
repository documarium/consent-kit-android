package com.documarium.consent.sample;

import android.app.Application;
import com.documarium.consent.ConsentKit;

/** Start the kit once, before anything optional, then start your services when it says yes. */
public final class SampleApp extends Application {
    /** Replace with your app key from the Apps page. */
    private static final String APP_KEY = "0000000000000000";

    @Override
    public void onCreate() {
        super.onCreate();
        ConsentKit.start(this, APP_KEY);
        ReadyLines.install(this);
    }
}
