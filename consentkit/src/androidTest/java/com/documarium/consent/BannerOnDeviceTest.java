package com.documarium.consent;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.accessibility.AccessibilityChecks;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

/** A real tap on each button, on a simulated phone, with Android's accessibility checks on. */
@RunWith(AndroidJUnit4.class)
public final class BannerOnDeviceTest {
    private static final String KEY = "app0key1app0key1";
    private static final long DRAW_MAX_MS = 300;
    /** How long a test waits for the card. Not the speed rule, which DRAW_MAX_MS holds: a
     *  simulated phone just after its start can take seconds to show anything. */
    private static final long APPEARS_MS = 20_000;

    @BeforeClass
    public static void checkAccessibility() {
        AccessibilityChecks.enable().setRunChecksFromRootView(true);
    }

    private Context app;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(ConsentKit::reset);
        new File(app.getNoBackupFilesDir(), "consentkit.json").delete();
    }

    @After
    public void restore() throws Exception {
        shell("settings put system font_scale 1.0");
        shell("cmd uimode night no");
        InstrumentationRegistry.getInstrumentation().runOnMainSync(ConsentKit::reset);
    }

    /** Holds the app's screen sideways and waits until it is. Turning the simulated phone itself
     *  did nothing on Android 15. */
    private static void sideways(ActivityScenario<HostActivity> scenario) {
        scenario.onActivity(activity ->
                activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
        long until = SystemClock.uptimeMillis() + APPEARS_MS;
        boolean[] wide = new boolean[1];
        while (!wide[0]) {
            assertTrue("the screen never turned", SystemClock.uptimeMillis() < until);
            SystemClock.sleep(100);
            scenario.onActivity(activity -> wide[0] = activity.getResources().getConfiguration()
                    .orientation == Configuration.ORIENTATION_LANDSCAPE);
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        SystemClock.sleep(600);
    }

    private static void shell(String command) throws Exception {
        ParcelFileDescriptor out = InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .executeShellCommand(command);
        try (InputStream in = new FileInputStream(out.getFileDescriptor())) {
            byte[] buffer = new byte[256];
            while (in.read(buffer) != -1) {
                // Wait for the command to end.
            }
        }
        out.close();
    }

    private static byte[] asset(String name) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = InstrumentationRegistry.getInstrumentation().getContext()
                .getAssets().open(name)) {
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) != -1; ) bytes.write(buffer, 0, n);
        }
        return bytes.toByteArray();
    }

    /** A kept answer and no connection: nothing moves under the test. */
    private void keep(String answer) throws Exception {
        JSONObject state = new JSONObject().put("appKey", KEY).put("kit", ConsentKit.VERSION)
                .put("answer", new String(asset(answer + ".json"), StandardCharsets.UTF_8))
                .put("answerAt", System.currentTimeMillis()).put("highestConfigVersion", 7);
        try (FileOutputStream out = new FileOutputStream(
                new File(app.getNoBackupFilesDir(), "consentkit.json"))) {
            out.write(state.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Starts the kit, shows the banner and returns how long it took to be drawn. */
    private long show(ActivityScenario<HostActivity> scenario) throws Exception {
        CountDownLatch drawn = new CountDownLatch(1);
        long[] at = new long[2];
        scenario.onActivity(activity -> {
            ConsentKit.start(activity, KEY, "http://127.0.0.1:9");
            at[0] = SystemClock.uptimeMillis();
            ConsentKit.showIfNeeded(activity);
            ViewTreeObserver observer = activity.getWindow().getDecorView().getViewTreeObserver();
            observer.addOnDrawListener(() -> {
                if (drawn.getCount() == 0 || ConsentKit.screens().current() == null
                        || ConsentKit.screens().current().getWidth() == 0) {
                    return;
                }
                at[1] = SystemClock.uptimeMillis();
                drawn.countDown();
            });
        });
        assertTrue("never drawn", drawn.await(APPEARS_MS, TimeUnit.MILLISECONDS));
        return at[1] - at[0];
    }

    private static void picture(String name) throws Exception {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        SystemClock.sleep(3000); // The card's fade.
        Bitmap b = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        File dir = ApplicationProvider.<Context>getApplicationContext().getExternalFilesDir(null);
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test
    public void theFirstScreen_isDrawnInTime() throws Exception {
        long[] ms = new long[5];
        for (int i = 0; i < ms.length; i++) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(ConsentKit::reset);
            keep("answer-eu");
            try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
                ms[i] = show(s);
            }
        }
        Arrays.sort(ms);
        Log.i("ConsentKitTest", "drawn in " + Arrays.toString(ms) + " ms");
        assertTrue("median of " + Arrays.toString(ms) + " ms", ms[ms.length / 2] <= DRAW_MAX_MS);
    }

    @Test
    public void acceptAll_allows() throws Exception {
        keep("answer-eu");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            show(s);
            picture("first");
            onView(withText("Accept all")).check(matches(isCompletelyDisplayed()))
                    .perform(click());
            onView(withText("Accept all")).check(doesNotExist());
            assertTrue(ConsentKit.isAllowed(Purpose.MARKETING));
        }
    }

    /** Answers every request with one body, on the phone itself. */
    private static ServerSocket serve(byte[] body) throws IOException {
        ServerSocket server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        Thread thread = new Thread(() -> {
            while (!server.isClosed()) {
                try (Socket socket = server.accept()) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(
                            socket.getInputStream(), StandardCharsets.ISO_8859_1));
                    String first = in.readLine();
                    for (String line = first; line != null && !line.isEmpty(); ) {
                        line = in.readLine();
                    }
                    boolean ask = first != null && first.startsWith("GET /k/");
                    OutputStream out = socket.getOutputStream();
                    out.write(((ask ? "HTTP/1.1 200 OK" : "HTTP/1.1 204 No Content")
                            + "\r\nContent-Type: application/json\r\nContent-Length: "
                            + (ask ? body.length : 0) + "\r\nConnection: close\r\n\r\n")
                            .getBytes(StandardCharsets.ISO_8859_1));
                    if (ask) out.write(body);
                    out.flush();
                } catch (IOException e) {
                    // Closed: the test is over.
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
        return server;
    }

    private static void waitForCard(long ms) {
        long until = SystemClock.uptimeMillis() + ms;
        boolean[] there = new boolean[1];
        while (!there[0] && SystemClock.uptimeMillis() < until) {
            SystemClock.sleep(50);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(
                    () -> there[0] = ConsentKit.screens().current() != null);
        }
        assertTrue("no banner after " + ms + " ms", there[0]);
    }

    @Test
    public void firstLaunch_online_asks() throws Exception {
        try (ServerSocket server = serve(asset("answer-us.json"));
                ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            s.onActivity(activity -> {
                ConsentKit.start(activity, KEY, "http://127.0.0.1:" + server.getLocalPort());
                ConsentKit.showIfNeeded(activity);
            });
            waitForCard(APPEARS_MS);
            // The notice is the server's: the starting file in this app is the European question.
            onView(withText("OK")).check(matches(isCompletelyDisplayed()));
        }
    }

    @Test
    public void firstLaunch_offline_usesTheStartingFile() throws Exception {
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            s.onActivity(activity -> {
                ConsentKit.start(activity, KEY, "http://127.0.0.1:9");
                ConsentKit.showIfNeeded(activity);
            });
            waitForCard(APPEARS_MS);
            picture("first-offline");
            onView(withText("Reject all")).check(matches(isCompletelyDisplayed()));
            assertFalse(ConsentKit.isAllowed(Purpose.ANALYTICS));
        }
    }

    @Test
    public void rejectAll_allowsNothing() throws Exception {
        keep("answer-eu");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            show(s);
            onView(withText("Reject all")).perform(click());
            assertFalse(ConsentKit.isAllowed(Purpose.MARKETING));
            assertFalse(ConsentKit.isAllowed(Purpose.ANALYTICS));
        }
    }

    @Test
    public void theChoicesWindow_backReturns_saveKeepsOneSwitch() throws Exception {
        keep("answer-eu");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            show(s);
            s.onActivity(ConsentKit::openChoices);
            picture("choices");
            pressBack();
            onView(withText("Accept all")).check(matches(isCompletelyDisplayed()));
            s.onActivity(ConsentKit::openChoices);
            // The window may not be up yet: without naming it, Espresso can settle on the screen
            // behind it, which never gets the focus back.
            onView(withTagValue(is((Object) "switch-analytics"))).inRoot(isDialog())
                    .perform(click());
            onView(withTagValue(is((Object) "save"))).inRoot(isDialog()).perform(click());
            assertTrue(ConsentKit.isAllowed(Purpose.ANALYTICS));
            assertFalse(ConsentKit.isAllowed(Purpose.MARKETING));
            // Again with a choice kept, so the accessibility checks see the consent ID line.
            s.onActivity(ConsentKit::openChoices);
            onView(withTagValue(is((Object) "consent-id"))).inRoot(isDialog())
                    .perform(scrollTo(), click());
        }
    }

    @Test
    public void largestText_andDark() throws Exception {
        shell("settings put system font_scale 2.0");
        shell("cmd uimode night yes");
        keep("answer-eu");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            show(s);
            picture("first-dark-largest");
            onView(withText("Reject all")).check(matches(isCompletelyDisplayed()));
            onView(withText("Accept all")).check(matches(isCompletelyDisplayed()));
            s.onActivity(ConsentKit::openChoices);
            picture("choices-dark-largest");
        }
    }

    /** Sideways there is more card than screen: the three choices stay at its foot. */
    @Test
    public void heldSideways_theChoicesStayInView() throws Exception {
        keep("answer-eu");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            sideways(s);
            show(s);
            picture("first-sideways");
            s.onActivity(ConsentKit::openChoices);
            picture("choices-sideways");
            for (String words : new String[] {"Reject all", "Accept all"}) {
                onView(withText(words)).inRoot(isDialog()).check(matches(isCompletelyDisplayed()));
            }
            onView(withTagValue(is((Object) "save"))).inRoot(isDialog())
                    .check(matches(isCompletelyDisplayed()));
            onView(withTagValue(is((Object) "consent-id"))).inRoot(isDialog())
                    .check(doesNotExist());
            onView(withTagValue(is((Object) "policy"))).inRoot(isDialog()).perform(scrollTo());
            picture("choices-sideways-end");
        }
    }

    @Test
    public void heldSideways_atTheLargestText() throws Exception {
        shell("settings put system font_scale 2.0");
        keep("answer-eu");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            sideways(s);
            show(s);
            picture("first-sideways-largest");
            s.onActivity(ConsentKit::openChoices);
            picture("choices-sideways-largest");
            onView(withTagValue(is((Object) "save"))).inRoot(isDialog()).perform(scrollTo())
                    .check(matches(isCompletelyDisplayed()));
            picture("choices-sideways-largest-buttons");
        }
    }

    /** Before Android 11 a view beside ours can use the insets up: the card reads the window's. */
    @Test
    @SuppressWarnings("deprecation")
    public void theCard_staysClearOfTheNavigationBar_whereTheAppDrawsBeneathIt() throws Exception {
        keep("answer-eu");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            s.onActivity(activity -> {
                activity.getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                View greedy = new View(activity);
                greedy.setOnApplyWindowInsetsListener((v, i) -> i.consumeSystemWindowInsets());
                activity.setContentView(greedy);
            });
            show(s);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(600);
            s.onActivity(activity -> {
                View decor = activity.getWindow().getDecorView();
                View card = ConsentKit.screens().current().card();
                int[] at = new int[2];
                card.getLocationInWindow(at);
                int bar = decor.getRootWindowInsets().getSystemWindowInsetBottom();
                assertTrue("this phone has no navigation bar", bar > 0);
                assertTrue("card ends at " + (at[1] + card.getHeight()) + " of " + decor.getHeight()
                        + ", bar " + bar, at[1] + card.getHeight() <= decor.getHeight() - bar);
            });
        }
    }

    /** No right-to-left language is among the words yet, so an Arabic phone reads English. One
     *  app's language can be set from a test only from Android 13 on. */
    @Test
    @SdkSuppress(minSdkVersion = 33)
    public void anArabicPhoneShowsTheBanner() throws Exception {
        String own = app.getResources().getConfiguration().getLocales().toLanguageTags();
        // With nothing after it, --locales gives the app the phone's own language again.
        String locales = "cmd locale set-app-locales " + app.getPackageName() + " --locales";
        shell(locales + " ar-EG");
        try {
            long until = SystemClock.uptimeMillis() + APPEARS_MS;
            while (!"ar".equals(app.getResources().getConfiguration().getLocales().get(0)
                    .getLanguage())) {
                assertTrue("the phone never turned Arabic", SystemClock.uptimeMillis() < until);
                SystemClock.sleep(100);
            }
            keep("answer-eu");
            try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
                show(s);
                s.onActivity(activity -> assertEquals(View.LAYOUT_DIRECTION_RTL,
                        activity.getResources().getConfiguration().getLayoutDirection()));
                picture("arabic");
                onView(withText("Reject all")).check(matches(isCompletelyDisplayed()));
                onView(withText("Accept all")).check(matches(isCompletelyDisplayed()))
                        .perform(click());
                assertTrue(ConsentKit.isAllowed(Purpose.ANALYTICS));
            }
        } finally {
            shell(locales);
            long until = SystemClock.uptimeMillis() + APPEARS_MS;
            while (!own.equals(app.getResources().getConfiguration().getLocales()
                    .toLanguageTags())) {
                assertTrue("the app kept its Arabic", SystemClock.uptimeMillis() < until);
                SystemClock.sleep(100);
            }
        }
    }

    @Test
    public void theUsNotice() throws Exception {
        keep("answer-us");
        try (ActivityScenario<HostActivity> s = ActivityScenario.launch(HostActivity.class)) {
            show(s);
            picture("notice");
            onView(withText(containsString("OK"))).perform(click());
            assertTrue(ConsentKit.isAllowed(Purpose.ANALYTICS));
            s.onActivity(ConsentKit::openChoices);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            picture("choices-us");
        }
    }
}
