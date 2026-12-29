package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Everything the kit does that is not drawing: what is stored, when we are asked, what is allowed,
 * and what is sent. Every method but {@link #isAllowed} is called on one thread.
 */
public final class Engine {
    /** How long the first screen waits for our answer when there is none yet. */
    static final long FIRST_WAIT_MS = 2_000;
    static final long HOUR_MS = 3_600_000L;
    static final long DAY_MS = 24 * HOUR_MS;
    /** After a failed ask: three more tries that day, further apart each time. */
    static final long[] ASK_RETRY_MS = {60_000, 600_000, HOUR_MS};
    /** A record that did not arrive: after 1 minute, 10 minutes, 1 hour, then at each launch. */
    static final long[] SEND_RETRY_MS = {60_000, 600_000, HOUR_MS};
    static final int QUEUE_MAX = 50;
    /** A record our address calls malformed is given up after this many, counted once a day. */
    static final int REFUSALS_MAX = 5;

    public interface Response {
        /** {@code status} 0 is no answer at all. Called on the engine's thread. */
        void done(int status, String body);
    }

    /** The phone, as the engine needs it. */
    public interface Host {
        long now();

        /** The one stored blob, or {@code null}. */
        String load();

        /** Written in one piece. */
        void save(String state);

        /** The starting file the developer added, or {@code null}. */
        String startingFile();

        void get(String path, Response response);

        void post(String path, String json, Response response);

        void after(long millis, Runnable run);

        String newId();

        /** The phone's languages, the most wanted first. */
        List<String> languages();

        /** The app is a developer's trial copy. */
        boolean trialCopy();

        String appVersion();

        void log(String message);
    }

    /** Where screens are put. */
    public interface Presenter {
        /** Whether one of our screens is already up. */
        boolean isShowing();

        /** Returns false when it could not be shown now; the engine keeps the wish. */
        boolean show(Model.Banner banner);

        void show(Model.Window window);
    }

    public interface Listener {
        void changed(Set<Purpose> allowed);
    }

    private final Host host;
    private final Parity parity;
    private final JSONObject bundledWords;
    private final String appKey;
    private final String kitVersion;
    private final String parityHash;
    private final String platform;
    private final List<Listener> listeners = new ArrayList<>();

    // The stored state.
    private Stored choice;
    /** The choice made under an app key used before, kept only for what it refused. */
    private Stored earlier;
    private String answer;
    private long answerAt;
    private int highestConfigVersion;
    private JSONObject answerWords = new JSONObject();
    private long triesFrom;
    private int failedAsks;
    private final List<JSONObject> queue = new ArrayList<>();

    private volatile Set<Purpose> allowed = Collections.emptySet();
    private boolean asking;
    /** After a failed ask, nothing asks again before this. */
    private long askAfter;
    /** The record being sent, if one is. */
    private JSONObject inFlight;
    private int sendRetries;
    /** Only the newest timer for sending does anything. */
    private int sendTimer;
    private Presenter waiting;

    public Engine(Host host, Parity parity, String appWords, String appKey, String kitVersion,
            String parityHash, String platform) {
        this.host = host;
        this.parity = parity;
        this.appKey = appKey;
        this.kitVersion = kitVersion;
        this.parityHash = parityHash;
        this.platform = platform;
        try {
            this.bundledWords = new JSONObject(appWords).getJSONObject("languages");
        } catch (JSONException e) {
            throw new IllegalStateException("app words unreadable", e);
        }
    }

    public static boolean isAppKey(String key) {
        return key != null && key.matches("[a-z0-9]{16}");
    }

    // ------------------------------------------------------------------ the five calls

    public void start() {
        load();
        if (current() == null && host.startingFile() == null && host.trialCopy()) {
            host.log("No starting file: on a first launch without a connection nothing is shown "
                    + "and nothing is allowed. A consent-start.json asset in your app covers that.");
        }
        refresh(false);
        flush();
        maybeAsk();
    }

    public void showIfNeeded(Presenter presenter) {
        waiting = presenter;
        if (answer == null && asking) {
            host.after(FIRST_WAIT_MS, this::resolveShow);
        } else {
            resolveShow();
        }
    }

    /** The switches' state for the choices window. */
    public Choices granted() {
        Settings s = current();
        if (!active(s)) return Choices.NONE;
        return decide(drawn(s)).granted;
    }

    public boolean isAllowed(Purpose purpose) {
        return purpose != null && allowed.contains(purpose);
    }

    /** Called at once with what is allowed now, and again after every change. */
    public void onChange(Listener listener) {
        listeners.add(listener);
        listener.changed(allowed);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    /** The app came to the front: ask again when a day has passed, and send what waits. */
    public void foreground() {
        sendRetries = 0;
        refresh(false);
        flush();
        maybeAsk();
    }

    public void openChoices(Presenter presenter) {
        openChoices(presenter, false);
    }

    public void openChoices(Presenter presenter, boolean marketingFirst) {
        Settings s = current();
        if (!active(s)) {
            host.log("The choices cannot be opened: there are no settings yet, or it is off.");
            return;
        }
        Model.Drawn d = drawn(s);
        presenter.show(Builder.window(parity, d, words(d, s), decide(d).granted,
                choice == null ? null : choice.id, marketingFirst));
    }

    /**
     * A press on a screen.
     *
     * @param drawn the settings the screen was drawn with
     * @param action {@code accept_all}, {@code reject_all}, {@code custom} or {@code notice_ok}
     * @param custom the switches, for {@code custom}
     * @param press {@code no-sale} for Do Not Sell or Share, else {@code null}
     */
    public void choose(Model.Drawn drawn, String action, Choices custom, String press) {
        waiting = null;
        Decide.Decision d = decide(drawn);
        Choosing.Outcome o = Choosing.afterChoice(action, custom, press, drawn.rule,
                drawn.config.purposes, d.granted, d.noAds, d.noSold, d.sold,
                d.valid == null ? null : d.valid.c);
        String id = choice != null ? choice.id : host.newId();
        long now = host.now();
        choice = new Stored(id, o.choices, o.action, drawn.rule.optIn, now,
                drawn.config.configVersion, drawn.config.purposesVersion,
                drawn.config.reaskAcceptedVersion, o.noAds, o.noSold);
        // OK on a notice chooses nothing: what was refused before it still speaks.
        if (!action.equals("notice_ok")) earlier = null;
        if (isRecorded(o)) enqueue(record(drawn, o, id, now));
        save();
        refresh(true);
        sendRetries = 0;
        flush();
    }

    // ------------------------------------------------------------------ what is allowed

    private Settings current() {
        Settings s = Settings.parse(answer, true);
        if (s != null) {
            // Words arrive beside the settings and are kept apart from them.
            s.words = answerWords;
            return s;
        }
        Settings file = Settings.parse(host.startingFile(), false);
        if (file != null) file.rule = null;
        return file;
    }

    private boolean active(Settings s) {
        if (s == null || s.status.equals("off")) return false;
        // A banner being tried shows in a trial copy only.
        return !s.status.equals("test") || host.trialCopy();
    }

    private Model.Drawn drawn(Settings s) {
        Model.Drawn d = new Model.Drawn();
        d.config = s.config;
        d.elsewhere = s.elsewhere;
        d.optInDays = s.optInDays;
        if (s.status.equals("test")) {
            d.rule = s.testRule != null ? s.testRule : parity.strictRule;
            d.ruleFrom = s.rule == null ? "default" : "answer";
        } else if (s.rule != null) {
            d.rule = s.rule;
            d.ruleFrom = "answer";
        } else {
            d.rule = parity.strictRule;
            d.ruleFrom = "default";
        }
        List<String> mine = new ArrayList<>(s.config.languages);
        mine.removeIf(l -> !bundledWords.has(l));
        d.lang = Words.pickLanguage(mine, host.languages(), d.rule.id);
        if (!bundledWords.has(d.lang)) d.lang = "en";
        d.wordsHash = wordsFor(d.lang, s.words).optString("hash");
        return d;
    }

    private JSONObject wordsFor(String lang, JSONObject newer) {
        JSONObject w = newer.optJSONObject(lang);
        return w != null ? w : bundledWords.optJSONObject(lang);
    }

    private Words words(Model.Drawn d, Settings s) {
        JSONObject w = wordsFor(d.lang, s.words);
        JSONObject strings = w.optJSONObject("strings");
        JSONObject bundled = bundledWords.optJSONObject(d.lang).optJSONObject("strings");
        // A newer set is laid over ours, so a key it lacks is never blank.
        JSONObject all = new JSONObject();
        try {
            for (Iterator<String> it = bundled.keys(); it.hasNext(); ) {
                String key = it.next();
                all.put(key, bundled.get(key));
            }
            for (Iterator<String> it = strings.keys(); it.hasNext(); ) {
                String key = it.next();
                all.put(key, strings.get(key));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return new Words(all, d.lang, d.wordsHash, d.rule.usLinks);
    }

    private Decide.Decision decide(Model.Drawn d) {
        Config c = d.config;
        Decide.Decision decision = Decide.decide(d.rule, c.purposes, c.purposesVersion,
                c.reaskAcceptedVersion, c.measuringSold, choice, host.now(), false, d.optInDays);
        if (earlier != null) {
            Decide.carry(decision, d.rule, earlier, host.now(), d.optInDays);
        }
        return decision;
    }

    /** Works out what is allowed and tells the listeners when it changed, or when told to. */
    private void refresh(boolean always) {
        Set<Purpose> next = EnumSet.noneOf(Purpose.class);
        Settings s = current();
        if (active(s)) {
            Choices granted = decide(drawn(s)).granted;
            for (Purpose p : Purpose.values()) {
                if (granted.get(p)) next.add(p);
            }
        }
        boolean changed = !next.equals(allowed);
        allowed = Collections.unmodifiableSet(next);
        if (changed || always) {
            for (Listener l : new ArrayList<>(listeners)) l.changed(allowed);
        }
    }

    // ------------------------------------------------------------------ showing

    private void resolveShow() {
        if (waiting == null) return;
        Settings s = current();
        if (s == null) return; // Shown when an answer comes.
        if (!active(s)) {
            // A starting file that says off or test is not the last word: the answer may differ.
            if (answer != null) waiting = null;
            return;
        }
        if (waiting.isShowing()) return;
        Model.Drawn d = drawn(s);
        Decide.Decision decision = decide(d);
        if (decision.ask.equals("none")) {
            waiting = null;
            return;
        }
        Presenter p = waiting;
        if (p.show(Builder.banner(parity, d, words(d, s), decision, s.middle))) waiting = null;
    }

    // ------------------------------------------------------------------ asking our address

    private boolean due(long now) {
        if (answer == null) return true;
        Settings s = Settings.parse(answer, true);
        long every = (s == null ? 24 : s.everyHours) * HOUR_MS;
        return now - answerAt >= every || answerAt - now > DAY_MS;
    }

    private void maybeAsk() {
        long now = host.now();
        if (asking || !due(now) || (now < askAfter && askAfter - now <= DAY_MS)) return;
        if (now - triesFrom >= DAY_MS || triesFrom - now > DAY_MS) {
            triesFrom = now;
            failedAsks = 0;
        }
        if (failedAsks > ASK_RETRY_MS.length) return;
        asking = true;
        Settings s = current();
        List<String> mine = new ArrayList<>();
        if (s != null && s.config != null) {
            mine.addAll(s.config.languages);
            mine.removeIf(l -> !bundledWords.has(l));
        }
        if (mine.isEmpty()) {
            mine.add("en");
            for (Iterator<String> it = bundledWords.keys(); it.hasNext(); ) {
                String l = it.next();
                if (!l.equals("en")) mine.add(l);
            }
        }
        String rule = s != null && s.rule != null ? s.rule.id : parity.strictRule.id;
        String lang = Words.pickLanguage(mine, host.languages(), rule);
        if (!bundledWords.has(lang)) lang = "en";
        String hash = wordsFor(lang, answerWords).optString("hash");
        host.get("/k/" + appKey + ".json?w=" + hash + "&l=" + lang, this::answered);
    }

    private void answered(int status, String body) {
        asking = false;
        Settings s = status == 200 ? Settings.parse(body, true) : null;
        boolean older = s != null && s.config != null
                && s.config.configVersion < highestConfigVersion;
        if (s == null || older) {
            failedAsks++;
            if (failedAsks <= ASK_RETRY_MS.length) {
                askAfter = host.now() + ASK_RETRY_MS[failedAsks - 1];
                host.after(ASK_RETRY_MS[failedAsks - 1], () -> {
                    // The timer's clock is not the wall clock: it may be early by the latter.
                    askAfter = 0;
                    maybeAsk();
                });
            }
        } else {
            failedAsks = 0;
            askAfter = 0;
            answer = body;
            answerAt = host.now();
            if (s.config != null) highestConfigVersion = s.config.configVersion;
            try {
                JSONObject only = new JSONObject(body);
                only.remove("words");
                answer = only.toString();
                for (Iterator<String> it = s.words.keys(); it.hasNext(); ) {
                    String lang = it.next();
                    answerWords.put(lang, s.words.getJSONObject(lang));
                }
            } catch (JSONException e) {
                host.log("The answer's words could not be kept.");
            }
        }
        save();
        refresh(false);
        resolveShow();
    }

    // ------------------------------------------------------------------ records

    /** A notice's OK is not a record, and neither is a choice that says nothing. */
    private static boolean isRecorded(Choosing.Outcome o) {
        if (o.action.equals("notice_ok")) return false;
        if (o.action.equals("accept_all")) return o.choices.any();
        return !o.action.equals("reject_all") || !o.choices.any();
    }

    private JSONObject record(Model.Drawn d, Choosing.Outcome o, String consentId, long now) {
        try {
            JSONObject r = new JSONObject();
            r.put("v", 2);
            r.put("eventId", host.newId());
            r.put("consentId", consentId);
            r.put("action", o.action);
            r.put("choices", o.choices.toJson());
            r.put("chosenAt", Instant.ofEpochMilli(now).toString());
            r.put("platform", platform);
            r.put("sentBy", "kit");
            r.put("language", d.lang);
            r.put("shownRule", d.rule.id);
            r.put("ruleFrom", d.ruleFrom);
            r.put("ruleTableVersion", d.config.ruleTableVersion);
            r.put("configVersion", d.config.configVersion);
            r.put("policyCopy", d.config.policyCopy == null
                    ? JSONObject.NULL : (Object) d.config.policyCopy);
            r.put("parityHash", parityHash);
            r.put("wordsHash", d.wordsHash);
            r.put("kitVersion", kitVersion);
            r.put("build", host.trialCopy() ? "debug" : "release");
            String version = host.appVersion();
            if (version != null && version.matches("[!-;=?-~]{1,64}")) r.put("appVersion", version);
            return new JSONObject().put("key", appKey).put("body", r).put("refusals", 0);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A yes to everything, which a later record may stand in for; a no is never dropped. */
    private static boolean droppable(JSONObject item) {
        JSONObject body = item.optJSONObject("body");
        String action = body.optString("action");
        if (action.equals("reject_all") || action.equals("withdraw")) return false;
        JSONObject c = body.optJSONObject("choices");
        if (action.equals("accept_all")) return true;
        for (Purpose p : Purpose.values()) {
            if (!c.optBoolean(p.key())) return false;
        }
        return true;
    }

    private void enqueue(JSONObject item) {
        queue.add(item);
        // The newest is never dropped, nor is the one being sent.
        for (int i = 0; queue.size() > QUEUE_MAX && i < queue.size() - 1; ) {
            if (queue.get(i) != inFlight && droppable(queue.get(i))) queue.remove(i);
            else i++;
        }
    }

    public void flush() {
        if (inFlight != null) return;
        JSONObject item = next();
        if (item == null) return;
        inFlight = item;
        host.post("/a/" + item.optString("key"), item.optJSONObject("body").toString(),
                (status, body) -> sent(item, status));
    }

    /**
     * The oldest record that may go now. One whose key the app no longer has, and that our address
     * did not know, waits a day so that it holds nothing back. It is kept: that key may work again.
     */
    private JSONObject next() {
        long now = host.now();
        for (JSONObject item : queue) {
            if (appKey.equals(item.optString("key"))
                    || Math.abs(now - item.optLong("notFoundAt")) >= DAY_MS) {
                return item;
            }
        }
        return null;
    }

    private void sent(JSONObject item, int status) {
        inFlight = null;
        if (status == 404 && !appKey.equals(item.optString("key"))) {
            try {
                item.put("notFoundAt", host.now());
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
            save();
            flush();
            return;
        }
        boolean arrived = status >= 200 && status < 300;
        boolean malformed = status == 400 || status == 413 || status == 415;
        if (malformed && Math.abs(host.now() - item.optLong("refusedAt")) >= DAY_MS) {
            try {
                item.put("refusals", item.optInt("refusals") + 1);
                item.put("refusedAt", host.now());
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
        // A refused yes with a later record behind it goes now: that one stands in for it, and
        // would otherwise wait for days. A refused no is never passed.
        boolean stoodInFor = malformed && queue.indexOf(item) < queue.size() - 1 && droppable(item);
        if (arrived || stoodInFor || (malformed && item.optInt("refusals") >= REFUSALS_MAX)) {
            queue.remove(item);
            save();
            if (arrived) sendRetries = 0;
            flush();
            return;
        }
        save();
        if (sendRetries < SEND_RETRY_MS.length) {
            final int mine = ++sendTimer;
            host.after(SEND_RETRY_MS[sendRetries++], () -> {
                if (mine == sendTimer) flush();
            });
        }
    }

    /** How many records wait to be sent. */
    public int waitingRecords() {
        return queue.size();
    }

    // ------------------------------------------------------------------ storage

    private void load() {
        String text = host.load();
        if (text == null) return;
        try {
            JSONObject o = new JSONObject(text);
            JSONArray q = o.optJSONArray("queue");
            for (int i = 0; q != null && i < q.length(); i++) {
                JSONObject item = q.optJSONObject(i);
                if (item != null && item.optJSONObject("body") != null) queue.add(item);
            }
            // Another app key is another banner: its settings and choices are not this one's,
            // but a no given before is still a no.
            if (!appKey.equals(o.optString("appKey"))) {
                Stored last = Stored.fromJson(o.optJSONObject("choice"));
                Stored before = Stored.fromJson(o.optJSONObject("earlier"));
                earlier = last == null || before != null && last.a.equals("notice_ok")
                        ? before : last;
                return;
            }
            choice = Stored.fromJson(o.optJSONObject("choice"));
            earlier = Stored.fromJson(o.optJSONObject("earlier"));
            answer = o.has("answer") ? o.optString("answer") : null;
            answerAt = o.optLong("answerAt");
            highestConfigVersion = o.optInt("highestConfigVersion");
            triesFrom = o.optLong("triesFrom");
            failedAsks = o.optInt("failedAsks");
            // Words from an older kit may be older than the ones this kit carries.
            JSONObject w = o.optJSONObject("words");
            if (w != null && kitVersion.equals(o.optString("kit"))) answerWords = w;
        } catch (JSONException e) {
            host.log("The stored state could not be read; nothing is allowed until asked again.");
        }
    }

    private void save() {
        try {
            JSONObject o = new JSONObject();
            o.put("appKey", appKey);
            o.put("kit", kitVersion);
            if (choice != null) o.put("choice", choice.toJson());
            if (earlier != null) o.put("earlier", earlier.toJson());
            if (answer != null) o.put("answer", answer);
            o.put("answerAt", answerAt);
            o.put("highestConfigVersion", highestConfigVersion);
            o.put("triesFrom", triesFrom);
            o.put("failedAsks", failedAsks);
            o.put("words", answerWords);
            o.put("queue", new JSONArray(queue));
            host.save(o.toString());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
