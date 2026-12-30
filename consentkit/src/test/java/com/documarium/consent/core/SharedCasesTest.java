package com.documarium.consent.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.documarium.consent.Purpose;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

/**
 * The cases the website and both kits answer alike ({@code parity/cases.json}). A failure here is a
 * kit that asks too often, too rarely, or draws something else.
 */
public final class SharedCasesTest {
    private static final JSONObject CASES = Files.json("../parity/cases.json");
    private static final Parity PARITY = new Parity(Files.text("../parity/kit-parity.json"));
    private static final JSONObject WORDS = Files.json("../parity/app-words.json");

    @Test
    public void theCopiesAreTheOnesTheirHashesName() throws Exception {
        for (String name : new String[] {"cases.json", "kit-parity.json", "app-words.json"}) {
            String want = Files.text("../parity/" + name + ".sha256").split(" ")[0];
            assertEquals(name, want, sha256(Files.text("../parity/" + name)));
        }
        assertEquals(Files.text("../parity/kit-parity.json"),
                Files.text("src/main/assets/consentkit_parity.json"));
        assertEquals(Files.text("../parity/app-words.json"),
                Files.text("src/main/assets/consentkit_words.json"));
    }

    static String sha256(String text) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(text.getBytes("UTF-8"));
        StringBuilder s = new StringBuilder();
        for (byte b : d) s.append(String.format("%02x", b & 0xff));
        return s.toString();
    }

    @Test
    public void whetherToAsk() throws JSONException {
        JSONArray cases = CASES.getJSONArray("cases");
        assertTrue(cases.length() >= 30);
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            String name = c.getString("name");
            Rule rule = Rule.fromJson(c.getJSONObject("rule"));
            JSONObject config = c.getJSONObject("config");
            // The website may hold a choice in two places; a phone keeps one, the newest.
            Decide.Decision d = Decide.decide(rule, purposes(config.getJSONArray("purposes")),
                    config.getInt("purposesVersion"), config.getInt("reaskAcceptedVersion"),
                    config.optBoolean("measuringSold"), newest(c.getJSONArray("stored")),
                    c.getLong("now"), c.getBoolean("gpc"),
                    c.optInt("days", Decide.CONSENT_OPT_IN_DAYS));
            JSONObject e = c.getJSONObject("expect");
            assertEquals(name, e.getString("ask"), d.ask);
            assertChoices(name, e.getJSONObject("allowed"), d.granted);
            assertEquals(name, e.getBoolean("noAds"), d.noAds);
            assertEquals(name, e.getBoolean("noSold"), d.noSold);
            assertEquals(name, e.getString("language"), Words.pickLanguage(
                    strings(config.getJSONArray("languages")),
                    strings(c.getJSONArray("visitor")), rule.id));
        }
    }

    @Test
    public void whatAPressStores() throws JSONException {
        JSONArray cases = CASES.getJSONArray("choose");
        assertTrue(cases.length() >= 12);
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            String name = c.getString("name");
            Rule rule = Rule.fromJson(c.getJSONObject("rule"));
            JSONObject config = c.getJSONObject("config");
            List<Purpose> declared = purposes(config.getJSONArray("purposes"));
            Decide.Decision d = Decide.decide(rule, declared, config.getInt("purposesVersion"),
                    config.getInt("reaskAcceptedVersion"), config.optBoolean("measuringSold"),
                    newest(c.getJSONArray("stored")), c.getLong("now"), false,
                    Decide.CONSENT_OPT_IN_DAYS);
            Choosing.Outcome o = Choosing.afterChoice(c.getString("action"),
                    c.has("custom") ? Choices.fromJson(c.getJSONObject("custom")) : null,
                    c.has("press") ? c.getString("press") : null, rule, declared, d.granted,
                    d.noAds, d.noSold, d.sold, d.valid == null ? null : d.valid.c);
            JSONObject e = c.getJSONObject("expect");
            assertEquals(name, e.getString("action"), o.action);
            assertChoices(name, e.getJSONObject("choices"), o.choices);
            assertEquals(name, e.getBoolean("noAds"), o.noAds);
            assertEquals(name, e.getBoolean("noSold"), o.noSold);
        }
    }

    @Test
    public void whichElementsAScreenShows() throws JSONException {
        JSONArray cases = CASES.getJSONArray("elements");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            JSONObject config = c.getJSONObject("config");
            Elements.Input input = new Elements.Input();
            input.rule = Rule.fromJson(c.getJSONObject("rule"));
            input.purposes = purposes(config.getJSONArray("purposes"));
            input.policyUrl = config.isNull("policyUrl") ? null : config.getString("policyUrl");
            input.ownReopenLink = config.getBoolean("ownReopenLink");
            input.measuringSold = config.optBoolean("measuringSold");
            JSONObject r = config.optJSONObject("recipients");
            if (r != null) {
                input.recipients = r.getJSONArray("names").length();
                Object abroad = r.get("abroad");
                input.abroad = abroad instanceof String ? (String) abroad : null;
            }
            input.gpc = c.getBoolean("gpc");
            input.elsewhere = c.optBoolean("elsewhere");
            assertEquals(c.getString("name"), strings(c.getJSONArray("expect")),
                    Elements.shown(PARITY, c.getString("screen"), input));
        }
    }

    @Test
    public void theScreensWords() throws JSONException {
        JSONArray cases = CASES.getJSONArray("appWords");
        assertTrue(cases.length() >= 7);
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            String name = c.getString("name");
            String lang = c.getString("lang");
            Rule rule = Rule.fromJson(c.getJSONObject("rule"));
            Words w = new Words(WORDS.getJSONObject("languages").getJSONObject(lang)
                    .getJSONObject("strings"), lang, "", rule.usLinks);
            List<Purpose> declared = purposes(c.getJSONArray("purposes"));
            List<Purpose> asking = purposes(c.getJSONArray("asking"));
            List<Config.Script> scripts = new ArrayList<>();
            JSONArray s = c.getJSONArray("scripts");
            for (int k = 0; k < s.length(); k++) {
                JSONObject one = s.getJSONObject(k);
                scripts.add(new Config.Script("x", one.getString("purpose"),
                        one.optBoolean("google")));
            }
            List<Purpose> running = Words.runningUnasked(declared, rule);
            String[] first = w.firstWords("Shop",
                    running.isEmpty() ? null : w.purposeList(running, scripts),
                    w.purposeList(asking, scripts),
                    "eu".equals(rule.texts) ? w.receivesWords(recipients(c)) : "");
            JSONObject e = c.getJSONObject("expect");
            for (Iterator<String> it = e.keys(); it.hasNext(); ) {
                String key = it.next();
                String got;
                switch (key) {
                    case "lead":
                        got = first[0];
                        break;
                    case "end":
                        got = first[1];
                        break;
                    case "settings":
                        got = w.settings(rule.usLinks, c.getBoolean("ownReopenLink"));
                        break;
                    case "notice":
                        got = w.noticeWords("Shop", w.purposeList(declared, scripts),
                                Words.saysSale(rule.texts, declared,
                                        c.getBoolean("measuringSold")));
                        break;
                    case "stop":
                        got = w.fullStop();
                        break;
                    case "title":
                        got = w.t("title", "name", "Shop");
                        break;
                    default:
                        throw new AssertionError("a word this test doesn't know: " + key);
                }
                assertEquals(name + " " + key, e.getString(key), got);
            }
        }
    }

    /** A case's companies, as a banner's settings hold them; {@code null} where it has none. */
    private static Config.Recipients recipients(JSONObject c) throws JSONException {
        JSONObject r = c.optJSONObject("recipients");
        if (r == null) return null;
        Object abroad = r.get("abroad");
        return new Config.Recipients(strings(r.getJSONArray("names")), r.getInt("count"),
                abroad instanceof String ? (String) abroad : null, new ArrayList<String>());
    }

    static Stored newest(JSONArray all) throws JSONException {
        Stored newest = null;
        for (int i = 0; i < all.length(); i++) {
            Stored s = Stored.fromJson(all.getJSONObject(i));
            assertTrue("a stored choice the kit can't read", s != null);
            if (newest == null || s.at > newest.at) newest = s;
        }
        return newest;
    }

    private static void assertChoices(String name, JSONObject want, Choices got)
            throws JSONException {
        for (Purpose p : Purpose.values()) {
            assertEquals(name + " " + p.key(), want.getBoolean(p.key()), got.get(p));
        }
    }

    static List<Purpose> purposes(JSONArray a) throws JSONException {
        List<Purpose> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) out.add(Purpose.of(a.getString(i)));
        return out;
    }

    static List<String> strings(JSONArray a) throws JSONException {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        return out;
    }
}
