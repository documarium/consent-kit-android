package com.documarium.consent.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.documarium.consent.Purpose;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

/** The kit's behaviour over time: asking, showing, offline, the queue and what is kept. */
public final class EngineTest {
    private static final long HOUR = 3_600_000L;
    private static final String KEY = "app0key1app0key1";
    private static final Parity PARITY = new Parity(Files.text("../parity/kit-parity.json"));
    private static final String WORDS = Files.text("../parity/app-words.json");

    static String answer(String name) {
        return Files.resource(name + ".json");
    }

    static String with(String text, String key, Object value) {
        try {
            JSONObject o = new JSONObject(text);
            if (key.startsWith("config.")) o.getJSONObject("config").put(key.substring(7), value);
            else o.put(key, value);
            return o.toString();
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    /** A phone whose clock and connection the test turns. */
    static final class Phone implements Engine.Host {
        long now = 1_798_365_600_000L;
        String state;
        String startingFile;
        boolean trial;
        boolean online = true;
        String answer = EngineTest.answer("answer-eu");
        int postStatus = 204;
        /** A record holding this is answered as malformed. */
        String refuses;
        /** Records sent under this key are answered as not found. */
        String gone;
        int ids;
        final List<String> gets = new ArrayList<>();
        final List<String> posts = new ArrayList<>();
        final List<String> paths = new ArrayList<>();
        final List<String> logs = new ArrayList<>();
        /** Requests not yet answered, when the test holds them. */
        boolean hold;
        final List<Runnable> held = new ArrayList<>();
        private final List<long[]> at = new ArrayList<>();
        private final List<Runnable> runs = new ArrayList<>();

        @Override public long now() {
            return now;
        }

        @Override public String load() {
            return state;
        }

        @Override public void save(String s) {
            state = s;
        }

        @Override public String startingFile() {
            return startingFile;
        }

        @Override public void get(String path, Engine.Response r) {
            gets.add(path);
            reply(() -> r.done(online ? 200 : 0, online ? answer : null));
        }

        @Override public void post(String path, String json, Engine.Response r) {
            paths.add(path);
            posts.add(json);
            int status = gone != null && path.endsWith(gone) ? 404
                    : refuses != null && json.contains(refuses) ? 400 : postStatus;
            reply(() -> r.done(online ? status : 0, null));
        }

        private void reply(Runnable run) {
            if (hold) held.add(run);
            else run.run();
        }

        @Override public void after(long millis, Runnable run) {
            at.add(new long[] {now + millis});
            runs.add(run);
        }

        /** Moves the clock and runs what falls due, in time order. */
        void pass(long millis) {
            long end = now + millis;
            while (true) {
                int next = -1;
                for (int i = 0; i < at.size(); i++) {
                    if (at.get(i)[0] <= end && (next < 0 || at.get(i)[0] < at.get(next)[0])) {
                        next = i;
                    }
                }
                if (next < 0) break;
                now = at.remove(next)[0];
                runs.remove(next).run();
            }
            now = end;
        }

        @Override public String newId() {
            return String.format("00000000-0000-4000-8000-%012d", ++ids);
        }

        @Override public List<String> languages() {
            return Collections.singletonList("en-GB");
        }

        @Override public boolean trialCopy() {
            return trial;
        }

        @Override public String appVersion() {
            return "2.4.0";
        }

        @Override public void log(String message) {
            logs.add(message);
        }
    }

    /** Keeps what it was given to show. */
    static final class Screen implements Engine.Presenter {
        final List<Model.Banner> banners = new ArrayList<>();
        final List<Model.Window> windows = new ArrayList<>();
        boolean up;

        @Override public boolean isShowing() {
            return up;
        }

        @Override public boolean show(Model.Banner b) {
            banners.add(b);
            up = true;
            return true;
        }

        @Override public void show(Model.Window w) {
            windows.add(w);
        }

        Model.Banner last() {
            return banners.get(banners.size() - 1);
        }
    }

    private static Engine engine(Phone phone) {
        return new Engine(phone, PARITY, WORDS, KEY, "0.1.0", "p".repeat(64), "android");
    }

    private static Engine started(Phone phone) {
        Engine e = engine(phone);
        e.start();
        return e;
    }

    private static Set<Purpose> allowed(Engine e) {
        Set<Purpose> out = EnumSet.noneOf(Purpose.class);
        for (Purpose p : Purpose.values()) {
            if (e.isAllowed(p)) out.add(p);
        }
        return out;
    }

    private static void press(Engine e, Screen s, String action) {
        s.up = false;
        e.choose(s.last().drawn, action, null, null);
    }

    private static JSONObject json(String text) {
        try {
            return new JSONObject(text);
        } catch (JSONException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void nothingIsAllowedBeforeAYes_andAYesIsKeptAndSent() throws JSONException {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        assertEquals(EnumSet.noneOf(Purpose.class), allowed(e));
        e.showIfNeeded(s);
        assertEquals("first", s.last().kind);
        assertEquals(EnumSet.noneOf(Purpose.class), allowed(e));
        assertEquals(1, phone.gets.size());
        assertTrue(phone.gets.get(0), phone.gets.get(0)
                .matches("/k/" + KEY + "\\.json\\?w=[0-9a-f]{64}&l=en"));

        press(e, s, "accept_all");
        assertEquals(EnumSet.of(Purpose.ANALYTICS, Purpose.MARKETING), allowed(e));
        assertEquals("/a/" + KEY, phone.paths.get(0));
        JSONObject r = json(phone.posts.get(0));
        Set<String> keys = new TreeSet<>();
        for (Iterator<String> it = r.keys(); it.hasNext(); ) keys.add(it.next());
        assertEquals(new TreeSet<>(Arrays.asList("v", "eventId", "consentId", "action", "choices",
                "chosenAt", "platform", "sentBy", "language", "shownRule", "ruleFrom",
                "ruleTableVersion", "configVersion", "policyCopy", "parityHash", "wordsHash",
                "kitVersion", "build", "appVersion")), keys);
        assertEquals("accept_all", r.getString("action"));
        assertEquals("eu-opt-in", r.getString("shownRule"));
        assertEquals("answer", r.getString("ruleFrom"));
        assertEquals("release", r.getString("build"));
        assertEquals(7, r.getInt("configVersion"));
        assertEquals(3, r.getInt("policyCopy"));
        assertTrue(phone.posts.get(0).getBytes().length <= 2048);
        assertEquals(0, e.waitingRecords());

        // A new launch knows the choice and asks nothing.
        Engine again = started(phone);
        assertEquals(EnumSet.of(Purpose.ANALYTICS, Purpose.MARKETING), allowed(again));
        Screen s2 = new Screen();
        again.showIfNeeded(s2);
        assertTrue(s2.banners.isEmpty());
        assertEquals(1, phone.gets.size());
    }

    @Test
    public void theListenerHearsNowAndAfterEveryChange() {
        Phone phone = new Phone();
        Engine e = started(phone);
        List<Set<Purpose>> heard = new ArrayList<>();
        e.onChange(heard::add);
        assertEquals(1, heard.size());
        assertTrue(heard.get(0).isEmpty());
        Screen s = new Screen();
        e.showIfNeeded(s);
        press(e, s, "accept_all");
        assertEquals(EnumSet.of(Purpose.ANALYTICS, Purpose.MARKETING), heard.get(1));
        e.openChoices(s);
        e.choose(s.windows.get(0).drawn, "reject_all", null, null);
        assertTrue(heard.get(heard.size() - 1).isEmpty());
        assertEquals("reject_all", json(phone.posts.get(1)).optString("action"));
    }

    @Test
    public void firstLaunchOffline_withoutAStartingFile_showsAndAllowsNothing() {
        Phone phone = new Phone();
        phone.online = false;
        phone.trial = true;
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.pass(10_000);
        assertTrue(s.banners.isEmpty());
        assertTrue(allowed(e).isEmpty());
        assertTrue(phone.logs.get(0).contains("starting file"));
        // Once an answer comes, the wish to show is kept.
        phone.online = true;
        phone.pass(2 * HOUR);
        assertEquals(1, s.banners.size());
    }

    @Test
    public void firstLaunchOffline_drawsTheStartingFileUnderTheStrictRule() throws JSONException {
        Phone phone = new Phone();
        phone.online = false;
        JSONObject file = json(answer("answer-us"));
        file.remove("rule");
        phone.startingFile = file.toString();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        assertEquals("first", s.last().kind);
        assertEquals("default-opt-in", s.last().drawn.rule.id);
        assertTrue(allowed(e).isEmpty());
        press(e, s, "accept_all");
        assertEquals(1, e.waitingRecords());
        phone.online = true;
        phone.pass(61_000);
        assertEquals(0, e.waitingRecords());
        JSONObject r = json(phone.posts.get(phone.posts.size() - 1));
        assertEquals("default", r.getString("ruleFrom"));
        assertEquals("default-opt-in", r.getString("shownRule"));
    }

    @Test
    public void theFirstScreenWaitsTwoSecondsForTheAnswer() {
        Phone phone = new Phone();
        phone.hold = true;
        JSONObject file = json(answer("answer-eu"));
        file.remove("rule");
        phone.startingFile = file.toString();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.pass(1_900);
        assertTrue(s.banners.isEmpty());
        phone.pass(200);
        assertEquals("default-opt-in", s.last().drawn.rule.id);
        // An answer arriving afterwards changes nothing on screen.
        phone.held.remove(0).run();
        assertEquals(1, s.banners.size());
    }

    @Test
    public void asksOnceADay() {
        Phone phone = new Phone();
        Engine e = started(phone);
        for (int i = 0; i < 5; i++) e.foreground();
        phone.pass(23 * HOUR);
        e.foreground();
        assertEquals(1, phone.gets.size());
        phone.pass(HOUR);
        e.foreground();
        assertEquals(2, phone.gets.size());
    }

    @Test
    public void afterAFailure_threeMoreTries_thenNotUntilTomorrow() {
        Phone phone = new Phone();
        phone.online = false;
        Engine e = started(phone);
        phone.pass(59_000);
        assertEquals(1, phone.gets.size());
        phone.pass(1_000);
        assertEquals(2, phone.gets.size());
        phone.pass(10 * 60_000);
        assertEquals(3, phone.gets.size());
        phone.pass(HOUR);
        assertEquals(4, phone.gets.size());
        phone.pass(5 * HOUR);
        e.foreground();
        e.foreground();
        assertEquals(4, phone.gets.size());
        phone.pass(19 * HOUR);
        e.foreground();
        assertEquals(5, phone.gets.size());
    }

    @Test
    public void anOlderVersionIsRefused_andABadAnswerKeepsTheLastGoodOne() {
        Phone phone = new Phone();
        Engine e = started(phone);
        for (String bad : new String[] {with(phone.answer, "config.configVersion", 6),
                "{\"status\":\"on\"}", "<html>", with(phone.answer, "config.purposes", "all")}) {
            phone.answer = bad;
            phone.pass(25 * HOUR);
            e.foreground();
        }
        Screen s = new Screen();
        e.showIfNeeded(s);
        assertEquals(7, s.last().drawn.config.configVersion);
    }

    @Test
    public void off_showsNothing_allowsNothing_evenWithAChoiceKept() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        press(e, s, "accept_all");
        phone.answer = "{\"status\":\"off\"}";
        phone.pass(25 * HOUR);
        e.foreground();
        assertTrue(allowed(e).isEmpty());
        Screen s2 = new Screen();
        e.showIfNeeded(s2);
        e.openChoices(s2);
        assertTrue(s2.banners.isEmpty());
        assertTrue(s2.windows.isEmpty());
    }

    @Test
    public void aTestBanner_showsOnlyInATrialCopy_underTheStrictRule() {
        Phone release = new Phone();
        release.answer = with(answer("answer-us"), "status", "test");
        Engine e = started(release);
        Screen s = new Screen();
        e.showIfNeeded(s);
        assertTrue(s.banners.isEmpty());
        assertTrue(allowed(e).isEmpty());
        assertTrue(release.posts.isEmpty());

        Phone trial = new Phone();
        trial.answer = release.answer;
        trial.trial = true;
        Engine t = started(trial);
        Screen s2 = new Screen();
        t.showIfNeeded(s2);
        assertEquals("default-opt-in", s2.last().drawn.rule.id);
        press(t, s2, "accept_all");
        assertEquals("debug", json(trial.posts.get(0)).optString("build"));
    }

    @Test
    public void aNotice_okSendsNoRecord_andIsNotAskedAgain() {
        Phone phone = new Phone();
        phone.answer = answer("answer-us");
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        assertEquals("notice", s.last().kind);
        press(e, s, "notice_ok");
        assertTrue(phone.posts.isEmpty());
        Screen s2 = new Screen();
        e.showIfNeeded(s2);
        assertTrue(s2.banners.isEmpty());
    }

    @Test
    public void aRecordThatDoesNotArrive_isTriedAgain_thenAtEachLaunch() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.online = false;
        press(e, s, "accept_all");
        phone.pass(60_000);
        phone.pass(10 * 60_000);
        phone.pass(HOUR);
        assertEquals(4, phone.posts.size());
        phone.pass(10 * HOUR);
        assertEquals(4, phone.posts.size());
        phone.online = true;
        Engine again = started(phone);
        assertEquals(0, again.waitingRecords());
        assertEquals(5, phone.posts.size());
        assertEquals(phone.posts.get(0), phone.posts.get(4));
    }

    @Test
    public void aRecordOurAddressRefuses_isGivenUpAfterFive() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.postStatus = 400;
        press(e, s, "accept_all");
        for (int i = 0; i < 3; i++) {
            phone.pass(25 * HOUR);
            e = started(phone);
        }
        assertEquals(1, e.waitingRecords());
        phone.pass(25 * HOUR);
        e = started(phone);
        assertEquals(0, e.waitingRecords());
    }

    @Test
    public void manyRefusalsInOneDay_countOnce_soANoIsNotLostInSeconds() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.postStatus = 400;
        press(e, s, "reject_all");
        for (int i = 0; i < 20; i++) e.foreground();
        for (int i = 0; i < 20; i++) e = started(phone);
        assertEquals(1, e.waitingRecords());
    }

    @Test
    public void aRefusedYes_doesNotHoldUpALaterNo() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.refuses = "accept_all";
        press(e, s, "accept_all");
        assertEquals(1, e.waitingRecords());
        e.openChoices(s);
        e.choose(s.windows.get(s.windows.size() - 1).drawn, "reject_all", null, null);
        assertEquals(0, e.waitingRecords());
        assertEquals("reject_all", json(phone.posts.get(phone.posts.size() - 1)).optString("action"));
    }

    @Test
    public void comingToTheFrontOften_leavesOneTimerForSending() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.online = false;
        press(e, s, "accept_all");
        for (int i = 0; i < 10; i++) e.foreground();
        int before = phone.posts.size();
        phone.pass(60_000);
        assertEquals(before + 1, phone.posts.size());
    }

    @Test
    public void comingToTheFront_doesNotBringTheNextAskForward() {
        Phone phone = new Phone();
        phone.online = false;
        Engine e = started(phone);
        for (int i = 0; i < 10; i++) e.foreground();
        assertEquals(1, phone.gets.size());
        phone.pass(60_000);
        assertEquals(2, phone.gets.size());
    }

    @Test
    public void aStartingFileThatSaysOff_doesNotDropTheWishToShow() {
        Phone phone = new Phone();
        phone.hold = true;
        phone.startingFile = with(answer("answer-eu"), "status", "off");
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.pass(2_100);
        assertTrue(s.banners.isEmpty());
        phone.held.remove(0).run();
        assertEquals(1, s.banners.size());
    }

    @Test
    public void theQueueHoldsFifty_droppingAYesBeforeANo() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.online = false;
        Model.Drawn d = s.last().drawn;
        e.choose(d, "reject_all", null, null);
        for (int i = 0; i < 70; i++) e.choose(d, "accept_all", null, null);
        e.choose(d, "reject_all", null, null);
        assertEquals(50, e.waitingRecords());
        phone.online = true;
        phone.posts.clear();
        e.foreground();
        assertEquals("reject_all", json(phone.posts.get(0)).optString("action"));
        assertEquals("reject_all",
                json(phone.posts.get(phone.posts.size() - 1)).optString("action"));
        assertEquals(0, e.waitingRecords());
    }

    @Test
    public void anotherAppKey_isAnotherBanner() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        press(e, s, "accept_all");
        Engine other = new Engine(phone, PARITY, WORDS, "zzzz0000zzzz0000", "0.1.0",
                "p".repeat(64), "android");
        phone.online = false;
        other.start();
        assertTrue(allowed(other).isEmpty());
    }

    @Test
    public void anOldKeyOurAddressDoesNotKnow_holdsUpNothing_andItsRecordIsKept() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        phone.online = false;
        press(e, s, "reject_all");

        // The app now has a new key, and the old one is turned off.
        phone.online = true;
        phone.gone = KEY;
        Engine other = new Engine(phone, PARITY, WORDS, "zzzz0000zzzz0000", "0.1.1",
                "p".repeat(64), "android");
        other.start();
        Screen second = new Screen();
        other.showIfNeeded(second);
        phone.paths.clear();
        press(other, second, "accept_all");
        assertEquals("/a/zzzz0000zzzz0000", phone.paths.get(phone.paths.size() - 1));
        assertEquals(1, other.waitingRecords());

        // Not asked again today; asked the next day; sent once the old key works again.
        phone.paths.clear();
        other.foreground();
        assertFalse(phone.paths.contains("/a/" + KEY));
        phone.now += 24 * 60 * 60_000L;
        other.foreground();
        assertEquals(1, Collections.frequency(phone.paths, "/a/" + KEY));
        phone.gone = null;
        phone.now += 24 * 60 * 60_000L;
        other.foreground();
        assertEquals(0, other.waitingRecords());
    }

    /** A choice made under the first key, then the app as it opens with another one. */
    private static Engine otherKey(Phone phone, String key) {
        Engine e = new Engine(phone, PARITY, WORDS, key, "0.1.2", "p".repeat(64), "android");
        e.start();
        return e;
    }

    @Test
    public void aChoiceIsKeptForAsLongAsOurAnswerSays() {
        long day = 24 * 60 * 60_000L;
        Phone phone = new Phone();
        phone.answer = with(answer("answer-eu"), "days", 184);
        Engine e = started(phone);
        Screen s = new Screen();
        e.openChoices(s);
        e.choose(s.windows.get(0).drawn, "accept_all", null, null);
        long chosen = phone.now;

        // With no connection, the time kept with the answer still holds.
        phone.online = false;
        phone.now = chosen + 183 * day;
        assertEquals(EnumSet.of(Purpose.ANALYTICS, Purpose.MARKETING), allowed(started(phone)));
        phone.now = chosen + 185 * day;
        assertEquals(Collections.emptySet(), allowed(started(phone)));
    }

    @Test
    public void aNewAppKeyKeepsEarlierRefusals_andNeverAYes() {
        Phone phone = new Phone();
        phone.answer = answer("answer-us");
        Engine e = started(phone);
        Screen s = new Screen();
        e.openChoices(s);
        e.choose(s.windows.get(0).drawn, "reject_all", null, null);
        assertEquals(Collections.emptySet(), allowed(e));

        Engine other = otherKey(phone, "zzzz0000zzzz0000");
        assertEquals(Collections.emptySet(), allowed(other));
        // Still so on the next launch, and under a third key.
        assertEquals(Collections.emptySet(), allowed(otherKey(phone, "zzzz0000zzzz0000")));
        assertEquals(Collections.emptySet(), allowed(otherKey(phone, "yyyy0000yyyy0000")));

        // A new choice speaks for itself.
        Screen second = new Screen();
        other = otherKey(phone, "zzzz0000zzzz0000");
        other.openChoices(second);
        other.choose(second.windows.get(0).drawn, "accept_all", null, null);
        assertEquals(EnumSet.allOf(Purpose.class), allowed(otherKey(phone, "zzzz0000zzzz0000")));
    }

    @Test
    public void aCarriedRefusalLastsAsLongAsTheChoiceWould_butANoToAdvertisingStays() {
        Phone phone = new Phone();
        phone.answer = answer("answer-us");
        Engine e = started(phone);
        Screen s = new Screen();
        e.openChoices(s);
        e.choose(s.windows.get(0).drawn, "reject_all", null, null);
        phone.now += 400L * 24 * 60 * 60_000;
        Engine other = otherKey(phone, "zzzz0000zzzz0000");
        assertFalse(other.isAllowed(Purpose.MARKETING));
        assertTrue(other.isAllowed(Purpose.ANALYTICS));
    }

    @Test
    public void aNewAppKeyDoesNotCarryAYesWhereAYesIsNeeded() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        press(e, s, "accept_all");
        assertEquals(Collections.emptySet(), allowed(otherKey(phone, "zzzz0000zzzz0000")));
    }

    /** Canada's rule: it asks before advertising and only tells about the rest. */
    private static String underCanadasRule(String answer) {
        return with(answer, "rule", json("{\"id\":\"ca-notice\",\"model\":\"opt-in\","
                + "\"perPurpose\":{\"functional\":\"notice\",\"analytics\":\"notice\","
                + "\"marketing\":\"ask\"},\"gpc\":false,\"usLinks\":false,\"texts\":\"ca\"}"));
    }

    @Test
    public void okOnANoticeUnderANewKeyKeepsWhatWasRefused() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.showIfNeeded(s);
        press(e, s, "reject_all");

        phone.answer = answer("answer-us");
        Engine other = otherKey(phone, "zzzz0000zzzz0000");
        Screen notice = new Screen();
        other.showIfNeeded(notice);
        assertEquals("notice", notice.last().kind);
        press(other, notice, "notice_ok");
        assertEquals(Collections.emptySet(), allowed(other));

        // The rule moves to one that only tells about measuring: the no still holds.
        phone.answer = underCanadasRule(answer("answer-us"));
        phone.now += 25 * HOUR;
        other.foreground();
        assertEquals(Collections.emptySet(), allowed(other));
        assertEquals(Collections.emptySet(), allowed(otherKey(phone, "yyyy0000yyyy0000")));
    }

    @Test
    public void okOnANoticeUnderOneNewKeyDoesNotLoseTheNoForTheNext() {
        Phone phone = new Phone();
        phone.answer = underCanadasRule(with(answer("answer-us"), "config.purposes",
                new org.json.JSONArray().put("analytics")));
        Engine e = started(phone);
        Screen s = new Screen();
        e.openChoices(s);
        e.choose(s.windows.get(0).drawn, "reject_all", null, null);
        Engine other = otherKey(phone, "zzzz0000zzzz0000");
        Screen notice = new Screen();
        other.showIfNeeded(notice);
        press(other, notice, "notice_ok");
        assertEquals(Collections.emptySet(), allowed(other));
        assertEquals(Collections.emptySet(), allowed(otherKey(phone, "yyyy0000yyyy0000")));
    }

    @Test
    public void aSavedSwitchIsCarriedByItself() {
        Phone phone = new Phone();
        phone.answer = answer("answer-us");
        Engine e = started(phone);
        Screen s = new Screen();
        e.openChoices(s);
        e.choose(s.windows.get(0).drawn, "custom", e.granted().with(Purpose.MARKETING, false),
                null);
        Engine other = otherKey(phone, "zzzz0000zzzz0000");
        assertFalse(other.isAllowed(Purpose.MARKETING));
        assertTrue(other.isAllowed(Purpose.ANALYTICS));
        // The choices window shows it off.
        assertFalse(other.granted().get(Purpose.MARKETING));
        assertTrue(other.granted().get(Purpose.ANALYTICS));
    }

    @Test
    public void theConsentIdStaysAndIsShownOnlyOnceThereIsOne() {
        Phone phone = new Phone();
        Engine e = started(phone);
        Screen s = new Screen();
        e.openChoices(s);
        assertNull(s.windows.get(0).consentId);
        e.choose(s.windows.get(0).drawn, "accept_all", null, null);
        e.openChoices(s);
        String line = s.windows.get(1).consentId;
        e.choose(s.windows.get(1).drawn, "reject_all", null, null);
        e.openChoices(s);
        assertEquals(line, s.windows.get(2).consentId);
        assertEquals(json(phone.posts.get(0)).optString("consentId"),
                json(phone.posts.get(1)).optString("consentId"));
        assertFalse(json(phone.posts.get(0)).optString("eventId")
                .equals(json(phone.posts.get(1)).optString("eventId")));
    }

    @Test
    public void unreadableStateAllowsNothing() {
        Phone phone = new Phone();
        phone.state = "{not json";
        phone.online = false;
        Engine e = started(phone);
        assertTrue(allowed(e).isEmpty());
    }

    @Test
    public void appKeyShape() {
        assertTrue(Engine.isAppKey(KEY));
        assertFalse(Engine.isAppKey("APP0KEY1APP0KEY1"));
        assertFalse(Engine.isAppKey(null));
        assertFalse(Engine.isAppKey("short"));
    }
}
