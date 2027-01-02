package com.documarium.consent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.os.Looper;
import android.text.Spanned;
import android.text.style.ClickableSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.documarium.consent.core.Model;
import com.documarium.consent.ui.BannerView;
import com.documarium.consent.ui.Card;
import com.documarium.consent.ui.CardHost;
import com.documarium.consent.ui.Look;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

/** The screens as Android lays them out: what is drawn, how large, and what a press does. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Real text measuring: the rows depend on it.
public final class ScreenTest {
    private static final String KEY = "app0key1app0key1";

    private static ViewGroup content(Activity a) {
        return a.findViewById(android.R.id.content);
    }

    @Test
    public void inAnotherProcess_theKitKeepsSendsAndAllowsNothing() {
        ConsentKit.processForTests = "com.example.app:other";
        List<java.util.Set<Purpose>> told = new ArrayList<>();
        ConsentKit.onChange(told::add);
        ConsentKit.start(RuntimeEnvironment.getApplication(), KEY, "http://127.0.0.1:9");
        ConsentKit.onChange(told::add);
        idle();
        assertNull(ConsentKit.engine());
        assertFalse(ConsentKit.isAllowed(Purpose.ANALYTICS));
        assertEquals(2, told.size());
        assertTrue(told.get(0).isEmpty() && told.get(1).isEmpty());
        assertFalse(new File(RuntimeEnvironment.getApplication().getNoBackupFilesDir(),
                "consentkit.json").exists());
    }

    @Test
    public void aRemovedListener_isNotCalledAgain() throws Exception {
        start("answer-eu");
        List<java.util.Set<Purpose>> told = new ArrayList<>();
        ConsentKit.Subscription s = ConsentKit.onChange(told::add);
        assertEquals(1, told.size());
        s.remove();
        button(ConsentKit.screens().current(), "accept_all").performClick();
        idle();
        assertTrue(ConsentKit.isAllowed(Purpose.ANALYTICS));
        assertEquals(1, told.size());
    }

    @Test
    public void theBanner_staysWhenTheAppSetsItsContentAgain() throws Exception {
        Activity a = start("answer-eu");
        a.setContentView(new FrameLayout(a));
        idle();
        CardHost banner = ConsentKit.screens().current();
        assertNotNull(banner);
        assertTrue(banner.getParent() == content(a));
    }

    @Test
    public void theChoicesWindow_followsToTheScreenThatIsInFront() throws Exception {
        Activity a = start("answer-eu");
        ConsentKit.openChoices(a);
        idle();
        Dialog first = ShadowDialog.getLatestDialog();
        Activity b = Robolectric.buildActivity(Activity.class).create().get();
        ConsentKit.openChoices(b);
        idle();
        Dialog second = ShadowDialog.getLatestDialog();
        assertFalse(first.isShowing());
        assertTrue(second.isShowing());
        assertTrue(second.getOwnerActivity() == b);
    }

    @Test
    public void aTurnOfThePhone_andAStepToAnotherScreen_areNotAReturnToTheApp() throws Exception {
        ConsentKit.start(RuntimeEnvironment.getApplication(), KEY, "http://127.0.0.1:9");
        org.robolectric.android.controller.ActivityController<Activity> one =
                Robolectric.buildActivity(Activity.class).setup();
        assertEquals(1, ConsentKit.screens().cameToFront);
        one.recreate();
        org.robolectric.android.controller.ActivityController<Activity> two =
                Robolectric.buildActivity(Activity.class).setup();
        one.pause().stop();
        assertEquals(1, ConsentKit.screens().cameToFront);
        two.pause().stop();
        one.restart().start().resume();
        assertEquals(2, ConsentKit.screens().cameToFront);
    }

    @Test
    public void aScreenReader_startsAtTheCardsTitle() throws Exception {
        org.robolectric.shadows.ShadowAccessibilityManager reader = Shadows.shadowOf(
                (android.view.accessibility.AccessibilityManager)
                        RuntimeEnvironment.getApplication().getSystemService("accessibility"));
        reader.setEnabled(true);
        reader.setTouchExplorationEnabled(true);
        start("answer-eu");
        View title = ConsentKit.screens().current().findViewWithTag(BannerView.HEADING);
        assertTrue(title.isAccessibilityFocused());
    }

    @Test
    public void theWindowsBars_areKeptClearOnlyWhereTheyLieOverTheCard() {
        android.graphics.Rect bars = new android.graphics.Rect(0, 60, 0, 120);
        // Over the whole window: both bars. Already inside them: none.
        assertEquals(bars, CardHost.reach(bars, 0, 0, 800, 1600, 800, 1600));
        assertEquals(new android.graphics.Rect(), CardHost.reach(bars, 0, 60, 800, 1420,
                800, 1600));
    }

    private static void touch(View root, float x, float y) {
        long now = android.os.SystemClock.uptimeMillis();
        for (int action : new int[] {android.view.MotionEvent.ACTION_DOWN,
                android.view.MotionEvent.ACTION_UP}) {
            android.view.MotionEvent e =
                    android.view.MotionEvent.obtain(now, now, action, x, y, 0);
            root.dispatchTouchEvent(e);
            e.recycle();
        }
        idle();
    }

    @Test
    public void aTouchBesideTheCard_reachesTheApp_andOneOnItDoesNot() throws Exception {
        Activity a = start("answer-eu");
        int[] taps = new int[1];
        View app = new View(a);
        app.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) taps[0]++;
            return true;
        });
        a.setContentView(app);
        idle();
        layout(content(a));
        View card = ConsentKit.screens().current().card();
        touch(content(a), 5, 5);
        assertEquals(1, taps[0]);
        touch(content(a), card.getLeft() + 2, card.getTop() + 2);
        assertEquals(1, taps[0]);
    }

    @Test
    public void wordsWithoutALink_takeNoTouch_andTheConsentIdIsTallEnough() throws Exception {
        Activity a = start("answer-eu");
        // A choice first, so that the window has its consent ID line.
        ConsentKit.openChoices(a);
        idle();
        ConsentKit.screens().current().findViewWithTag("save").performClick();
        idle();
        ConsentKit.openChoices(a);
        idle();
        CardHost window = ConsentKit.screens().current();
        TextView id = window.findViewWithTag("consent-id");
        assertTrue(id.getMinHeight() >= 48 * id.getResources().getDisplayMetrics().density);
        for (TextView t : all(window, TextView.class)) {
            if (t instanceof Button || t instanceof CompoundButton
                    || "policy".equals(t.getTag()) || "consent-id".equals(t.getTag())) {
                continue;
            }
            boolean linked = t.getText() instanceof Spanned && ((Spanned) t.getText())
                    .getSpans(0, t.length(), ClickableSpan.class).length > 0;
            assertEquals(t.getText().toString(), linked, t.isClickable());
        }
    }

    // Android 8 gives a new window a first focus even under a finger; later versions do not.
    @Test
    @org.robolectric.annotation.Config(sdk = 26)
    public void theChoicesWindow_opensAtItsTitle_alsoOnceThereIsAConsentId() throws Exception {
        Activity a = start("answer-eu");
        ConsentKit.openChoices(a);
        idle();
        ConsentKit.screens().current().findViewWithTag("save").performClick();
        idle();
        ConsentKit.openChoices(a);
        idle();
        CardHost window = ConsentKit.screens().current();
        assertNotNull(window.findViewWithTag("consent-id"));
        assertTrue(window.findViewWithTag("title").isFocused());
    }

    @After
    public void forget() {
        ConsentKit.reset();
    }

    /** A kit running with a kept answer and no connection, so nothing moves under the test. */
    private static Activity start(String answer) throws Exception {
        return startWith(new String(Files.readAllBytes(
                Paths.get("src/test/resources/" + answer + ".json")), StandardCharsets.UTF_8));
    }

    private static Activity startWith(String text) throws Exception {
        JSONObject state = new JSONObject().put("appKey", KEY).put("kit", ConsentKit.VERSION)
                .put("answer", text).put("answerAt", System.currentTimeMillis())
                .put("highestConfigVersion", 7);
        File dir = RuntimeEnvironment.getApplication().getNoBackupFilesDir();
        dir.mkdirs();
        Files.write(new File(dir, "consentkit.json").toPath(),
                state.toString().getBytes(StandardCharsets.UTF_8));
        ConsentKit.start(RuntimeEnvironment.getApplication(), KEY, "http://127.0.0.1:9");
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        ConsentKit.showIfNeeded(a);
        idle();
        return a;
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void layout(View root) {
        float d = root.getResources().getDisplayMetrics().density;
        int w = Math.round(root.getResources().getConfiguration().screenWidthDp * d);
        int h = Math.round(root.getResources().getConfiguration().screenHeightDp * d);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
    }

    private static <T> List<T> all(View root, Class<T> type) {
        List<T> out = new ArrayList<>();
        walk(root, type, out);
        return out;
    }

    private static <T> void walk(View v, Class<T> type, List<T> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (type.isInstance(v)) out.add(type.cast(v));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), type, out);
        }
    }

    private static CardHost banner() {
        CardHost host = ConsentKit.screens().current();
        assertNotNull("nothing is up", host);
        layout(host);
        return host;
    }

    private static float dp(View v, int px) {
        return px / v.getResources().getDisplayMetrics().density;
    }

    /** The two choices are one size and one look: neither is made easier than the other. */
    private static void assertFairButtons(View root) {
        List<Button> buttons = new ArrayList<>();
        for (Button b : all(root, Button.class)) {
            if (b instanceof CompoundButton || "close".equals(b.getTag())) continue;
            buttons.add(b);
        }
        assertTrue(buttons.size() >= 2);
        Button reject = null;
        Button accept = null;
        for (Button b : buttons) {
            assertTrue("a small target: " + b.getText(), dp(b, b.getHeight()) >= 48 - 0.5f);
            assertTrue("a cut label: " + b.getText(),
                    b.getLayout() != null && b.getLayout().getHeight() <= b.getHeight());
            if ("reject_all".equals(b.getTag())) reject = b;
            if ("accept_all".equals(b.getTag())) accept = b;
        }
        if (reject != null || accept != null) {
            assertNotNull(reject);
            assertNotNull(accept);
            assertEquals(reject.getWidth(), accept.getWidth());
            assertEquals(reject.getHeight(), accept.getHeight());
            assertEquals(reject.getTextSize(), accept.getTextSize(), 0f);
            assertEquals(reject.getTypeface(), accept.getTypeface());
            assertEquals(reject.getCurrentTextColor(), accept.getCurrentTextColor());
            assertEquals(reject.getBackground().getClass(), accept.getBackground().getClass());
        }
    }

    private static void assertNoMaker(View root) {
        for (TextView t : all(root, TextView.class)) {
            String words = t.getText().toString().toLowerCase(java.util.Locale.ROOT);
            assertFalse(words, words.contains("documarium"));
            assertFalse(words, words.contains("cookie"));
        }
    }

    private static TextView words(View root) {
        return (TextView) root.findViewWithTag("words");
    }

    private static void press(View root, String containing) {
        TextView t = words(root);
        Spanned s = (Spanned) t.getText();
        for (ClickableSpan span : s.getSpans(0, s.length(), ClickableSpan.class)) {
            if (s.subSequence(s.getSpanStart(span), s.getSpanEnd(span)).toString()
                    .replace('\u00a0', ' ').contains(containing)) {
                span.onClick(t);
                idle();
                return;
            }
        }
        throw new AssertionError("no link " + containing + " in " + s);
    }

    private static Button button(View root, String tag) {
        for (Button b : all(root, Button.class)) {
            if (tag.equals(b.getTag())) return b;
        }
        throw new AssertionError("no button " + tag);
    }

    @Test
    public void theFirstScreen() throws Exception {
        Activity a = start("answer-eu");
        CardHost host = banner();
        View card = host.card();
        assertEquals("first", card.getTag());
        assertEquals(java.util.Arrays.asList(
                "title, for a screen reader only#title", "the question#text.more | text",
                "how many companies would receive data#text.receives",
                "the withdrawal sentence, the settings link inside it#text.withdraw",
                "the policy link, a sentence#policy", "button#rejectAll", "button#acceptAll"),
                host.card().drawn);
        String said = words(card).getText().toString().replace('\u00a0', ' ');
        assertTrue(said, said.contains("Two companies would receive personal data."));
        assertFairButtons(card);
        assertNoMaker(card);
        // The full width less the margins on a phone, at the foot.
        assertEquals(390 - Look.PHONE_SIDES, dp(card, card.getWidth()), 0.6f);
        assertEquals(Look.PHONE_BOTTOM, dp(card, host.getHeight() - card.getBottom()), 0.6f);
        // It takes no touch outside itself.
        assertFalse(host.isClickable());
        assertNotNull(host.findViewWithTag(BannerView.HEADING));
        assertEquals(View.LAYOUT_DIRECTION_LTR, card.getLayoutDirection());
    }

    @Test
    public void theFirstScreen_neverSplitsThePolicyLink() throws Exception {
        start("answer-eu");
        TextView t = words(banner().card());
        int narrowed = 0;
        for (int width = t.getWidth(); width >= 300; width -= 7) {
            t.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            Spanned s = (Spanned) t.getText();
            ClickableSpan[] spans = s.getSpans(0, s.length(), ClickableSpan.class);
            ClickableSpan policy = spans[0];
            for (ClickableSpan span : spans) {
                if (s.getSpanStart(span) > s.getSpanStart(policy)) policy = span;
            }
            int from = s.getSpanStart(policy);
            int to = s.getSpanEnd(policy);
            assertEquals("Read privacy policy",
                    s.subSequence(from, to).toString().replace('\u00a0', ' '));
            assertEquals("split at " + width,
                    t.getLayout().getLineForOffset(from), t.getLayout().getLineForOffset(to - 1));
            narrowed++;
        }
        assertTrue(narrowed > 20);
    }

    @Test
    @Config(qualifiers = "w800dp-h1200dp-xhdpi")
    public void onAWideScreen_theCardIsTheWebsitesWidth() throws Exception {
        start("answer-eu");
        CardHost host = banner();
        assertEquals(Look.CARD_WIDTH, dp(host, host.card().getWidth()), 0.6f);
        assertFairButtons(host.card());
    }

    @Test
    public void atTheLargestTextSize_theButtonsStackAndNothingIsCut() throws Exception {
        RuntimeEnvironment.setFontScale(2.0f);
        start("answer-eu");
        CardHost host = banner();
        assertFairButtons(host.card());
        assertTrue(host.card().getBottom() <= host.getHeight());
        assertTrue(host.card().getTop() >= 0);
        Button reject = button(host.card(), "reject_all");
        Button accept = button(host.card(), "accept_all");
        if (reject.getTop() == accept.getTop()) {
            assertEquals(1, reject.getLineCount());
            assertEquals(1, accept.getLineCount());
        } else {
            assertTrue("Reject all first, above", reject.getBottom() <= accept.getTop());
        }
    }

    @Test
    @Config(qualifiers = "de-w320dp-h640dp-xhdpi")
    public void onASmallPhoneWithLargeText_theyStack() throws Exception {
        RuntimeEnvironment.setFontScale(2.0f);
        start("answer-eu");
        CardHost host = banner();
        Button reject = button(host.card(), "reject_all");
        Button accept = button(host.card(), "accept_all");
        assertTrue("Reject all first, above", reject.getBottom() <= accept.getTop());
        assertEquals(reject.getWidth(), accept.getWidth());
        assertFairButtons(host.card());
    }

    /**
     * None of today's 40 languages reads right to left, so the mirroring is held on a screen built
     * by hand. The app here does not declare right-to-left support, the harder case.
     */
    @Test
    public void rightToLeft_isMirroredByTheKitItself() throws Exception {
        Model.Banner m = new Model.Banner();
        m.drawn = new Model.Drawn();
        m.drawn.config = com.documarium.consent.core.Config.fromJson(new JSONObject(new String(
                Files.readAllBytes(Paths.get("src/test/resources/answer-eu.json")),
                StandardCharsets.UTF_8)).getJSONObject("config"));
        m.kind = "first";
        m.rightToLeft = true;
        m.label = "\u05e2";
        m.lead = "\u05e9\u05dc\u05d5\u05dd ";
        m.settings = "\u05d0\u05d1";
        m.end = ".";
        m.stop = ".";
        m.elements = java.util.Arrays.asList("button#rejectAll", "button#acceptAll");
        m.buttons.add(new Model.Action("reject_all", "\u05dc\u05d0"));
        m.buttons.add(new Model.Action("accept_all", "\u05db\u05df"));
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        CardHost host = BannerView.create(a, m, null);
        layout(host);
        Button reject = button(host.card(), "reject_all");
        Button accept = button(host.card(), "accept_all");
        assertTrue("Reject all first, at the right", reject.getLeft() > accept.getLeft());
        TextView words = words(host.card());
        assertEquals(android.text.Layout.DIR_RIGHT_TO_LEFT,
                words.getLayout().getParagraphDirection(0));
        assertFairButtons(host.card());
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-xhdpi")
    public void heldSideways_theChoicesStayInView() throws Exception {
        start("answer-eu");
        press(banner().card(), "Privacy choices");
        Card card = banner().card();
        assertTrue("more card than screen", card.content.getHeight() > card.getHeight());
        assertButtonsInView(card);
        View foot = (View) button(card, "save").getParent().getParent();
        assertTrue(foot.getTranslationY() < 0);
        // It takes the touch that lands on it: nothing behind it is pressed.
        assertTrue(foot.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 1, 1, 0)));

        card.scrollTo(0, card.content.getHeight() - card.getHeight());
        assertEquals("in its own place again", 0f, foot.getTranslationY(), 0f);
        assertFalse(foot.onTouchEvent(
                MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 1, 1, 0)));
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-xhdpi")
    public void heldSideways_whatIsBroughtIntoViewClearsTheChoices() throws Exception {
        start("answer-eu");
        press(banner().card(), "Privacy choices");
        Card card = banner().card();
        View under = card.content.findViewWithTag("switch-marketing");
        View foot = (View) button(card, "save").getParent().getParent();
        assertTrue("behind the choices", top(card, under) + under.getHeight() > top(card, foot));

        under.requestRectangleOnScreen(
                new android.graphics.Rect(0, 0, under.getWidth(), under.getHeight()), true);
        idle();
        assertTrue("still behind", top(card, under) + under.getHeight() <= top(card, foot));
    }

    /** Where a view is drawn, down from the card's top. */
    private static float top(Card card, View view) {
        float top = -card.getScrollY();
        for (View v = view; v != card.content; v = (View) v.getParent()) {
            top += v.getTop() + v.getTranslationY();
        }
        return top;
    }

    @Test
    @Config(qualifiers = "w390dp-h1600dp-xhdpi")
    public void whereEverythingFits_nothingIsHeld() throws Exception {
        start("answer-eu");
        press(banner().card(), "Privacy choices");
        Card card = banner().card();
        View foot = (View) button(card, "save").getParent().getParent();
        assertEquals(0f, foot.getTranslationY(), 0f);
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-xhdpi")
    public void atTheLargestTextOnAShortScreen_theFirstScreenKeepsItsButtonsInView()
            throws Exception {
        RuntimeEnvironment.setFontScale(2.0f);
        start("answer-eu");
        assertButtonsInView(banner().card());
    }

    @Test
    @Config(qualifiers = "de-w320dp-h240dp-xhdpi")
    public void buttonsTooTallToHold_scrollWithTheWords() throws Exception {
        RuntimeEnvironment.setFontScale(2.0f);
        start("answer-eu");
        Card card = banner().card();
        View foot = (View) button(card, "accept_all").getParent().getParent();
        assertTrue(foot.getHeight() > card.getHeight() * 0.6f);
        assertEquals(0f, foot.getTranslationY(), 0f);
    }

    /** Every choice is wholly inside the card as it stands, without a scroll. */
    private static void assertButtonsInView(Card card) {
        for (String tag : new String[] {"reject_all", "accept_all"}) {
            Button b = button(card, tag);
            float top = -card.getScrollY();
            for (View v = b; v != card.content; v = (View) v.getParent()) {
                top += v.getTop() + v.getTranslationY();
            }
            assertTrue(tag + " above the card", top >= 0);
            assertTrue(tag + " below the card: " + (top + b.getHeight()) + " of "
                    + card.getHeight(), top + b.getHeight() <= card.getHeight());
        }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-night-xhdpi")
    public void onADarkPhone_theDarkCard() throws Exception {
        start("answer-eu");
        assertEquals(Look.GROUND_DARK, banner().card().groundColour());
    }

    @Test
    public void onALightPhone_theLightCard() throws Exception {
        start("answer-eu");
        assertEquals(Look.GROUND_LIGHT, banner().card().groundColour());
    }

    @Test
    public void acceptAll_allowsAndTakesTheBannerAway() throws Exception {
        start("answer-eu");
        button(banner().card(), "accept_all").performClick();
        idle();
        assertNull(ConsentKit.screens().current());
        assertTrue(ConsentKit.isAllowed(Purpose.MARKETING));
        assertFalse(ConsentKit.isAllowed(Purpose.FUNCTIONAL));
    }

    @Test
    public void theChoicesWindow_opensFromTheSentence_andBackLeavesTheQuestion() throws Exception {
        start("answer-eu");
        CardHost first = banner();
        press(first.card(), "Privacy choices");
        Dialog d = ShadowDialog.getLatestDialog();
        assertTrue(d.isShowing());
        CardHost window = banner();
        assertEquals("choices", window.card().getTag());
        assertNoMaker(window.card());
        assertFairButtons(window.card());
        for (CompoundButton s : all(window.card(), CompoundButton.class)) {
            assertFalse("off until a yes", s.isChecked());
            assertTrue(dp(s, s.getHeight()) >= 48 - 0.5f);
        }
        View close = window.findViewWithTag("close");
        assertTrue(dp(close, close.getHeight()) >= 48 - 0.5f);
        d.cancel();
        idle();
        assertEquals(first, banner());
        assertFalse(ConsentKit.isAllowed(Purpose.ANALYTICS));
    }

    @Test
    public void savingOneSwitch_allowsThatPurposeAlone() throws Exception {
        Activity a = start("answer-eu");
        ConsentKit.openChoices(a);
        idle();
        CardHost window = banner();
        ((CompoundButton) window.findViewWithTag("switch-analytics")).performClick();
        button(window.card(), "save").performClick();
        idle();
        assertTrue(ConsentKit.isAllowed(Purpose.ANALYTICS));
        assertFalse(ConsentKit.isAllowed(Purpose.MARKETING));
        assertNull(ConsentKit.screens().current());
    }

    @Test
    public void theUsNotice_offersDoNotSell() throws Exception {
        start("answer-us");
        CardHost host = banner();
        assertEquals("notice", host.card().getTag());
        assertTrue(ConsentKit.isAllowed(Purpose.MARKETING));
        assertNoMaker(host.card());
    }

    @Test
    public void theUsChoices_sayWhatDoNotSellIsFor_aboveIt() throws Exception {
        Activity a = start("answer-us");
        ConsentKit.openChoices(a);
        idle();
        CardHost window = banner();
        TextView right = window.card().findViewWithTag("do-not-sell-right");
        assertTrue(right.getText().toString().contains("company behind an app"));
        View button = window.card().findViewWithTag("do-not-sell-now");
        assertTrue(right.getBottom() <= button.getTop());
        View limit = window.card().findViewWithTag("limit");
        View first = window.card().findViewWithTag("purpose-analytics");
        float density = a.getResources().getDisplayMetrics().density;
        assertEquals(10 * density, first.getTop() - limit.getBottom(), 1);
    }

    @Test
    public void whereTheAnswerSaysSo_theCompaniesAreFollowedByOtherCountries() throws Exception {
        String text = new String(Files.readAllBytes(
                Paths.get("src/test/resources/answer-eu.json")), StandardCharsets.UTF_8);
        JSONObject answer = new JSONObject(text).put("elsewhere", true);
        answer.getJSONObject("rule").put("id", "ch-opt-in").put("texts", "default");
        Activity a = startWith(answer.toString());
        ConsentKit.openChoices(a);
        idle();
        TextView companies = banner().card().findViewWithTag("recipients");
        String said = companies.getText().toString();
        assertTrue(said, said.endsWith(
                "Data may be processed in other countries, for example in the United States."));
    }

    @Test
    public void theEuropeanChoices_sayWhatDataToolsUse_underThoseSwitches() throws Exception {
        Activity a = start("answer-eu");
        ConsentKit.openChoices(a);
        idle();
        CardHost window = banner();
        TextView uses = window.card().findViewWithTag("uses-analytics");
        assertTrue(uses.getText().toString().contains("the screens you open"));
        assertEquals(window.card().findViewWithTag("purpose-analytics"), uses.getParent());
        assertTrue(uses.getPaddingTop() > 0);
        assertNull(window.card().findViewWithTag("profiles"));
        assertNotNull(window.card().findViewWithTag("uses-marketing"));
        assertFalse(((TextView) window.card().findViewWithTag("intro")).getText().toString()
                .contains("six months"));
    }

    @Test
    public void theQuebecChoices_sayHowLongAChoiceIsKept() throws Exception {
        String text = new String(Files.readAllBytes(
                Paths.get("src/test/resources/answer-eu.json")), StandardCharsets.UTF_8);
        JSONObject answer = new JSONObject(text);
        answer.getJSONObject("rule").put("id", "ca-qc-opt-in").put("texts", "ca-qc");
        Activity a = startWith(answer.toString());
        ConsentKit.openChoices(a);
        idle();
        CardHost window = banner();
        String intro = ((TextView) window.card().findViewWithTag("intro")).getText().toString();
        assertTrue(intro, intro.endsWith("Your choice is kept for about six months."));
        assertNull(window.card().findViewWithTag("uses-analytics"));
        TextView profiles = window.card().findViewWithTag("profiles");
        assertTrue(profiles.getText().toString().contains("build a profile of you"));
        assertTrue(window.card().findViewWithTag("intro").getBottom() < profiles.getTop());
    }
}
