package com.documarium.consent.sample;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import com.facebook.FacebookSdk;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** The SDK keeps its state for the whole run, so the no, the yes and the no again are one test. */
@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 34)
public class MetaLinesTest {
    @Test
    public void aYesStartsMeta_andANoTurnsItOff() {
        Application app = RuntimeEnvironment.getApplication();
        FacebookSdk.setApplicationId("1234567890");
        FacebookSdk.setClientToken("token");
        MetaLines meta = new MetaLines(app);

        meta.apply(false);
        assertFalse(FacebookSdk.isInitialized());

        meta.apply(true);
        assertTrue(FacebookSdk.isInitialized());
        assertTrue(FacebookSdk.getAutoLogAppEventsEnabled());

        meta.apply(false);
        assertFalse(FacebookSdk.getAutoLogAppEventsEnabled());
    }
}
