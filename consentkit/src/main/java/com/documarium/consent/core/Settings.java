package com.documarium.consent.core;

import org.json.JSONException;
import org.json.JSONObject;

/** The settings in force: from our last good answer, or from the starting file. */
public final class Settings {
    /** {@code on}, {@code test} or {@code off}. */
    public String status;
    public int everyHours = 24;
    public Config config;
    /** The rule the answer gave for where the phone was; {@code null} in a starting file. */
    public Rule rule;
    public Rule testRule;
    public boolean middle;
    public boolean elsewhere;
    /** How long a choice made under an opt-in rule is kept here, where the answer says. */
    public int optInDays = Decide.CONSENT_OPT_IN_DAYS;
    /** Words the text carried: by language, each {@code {hash, strings}}. */
    public JSONObject words = new JSONObject();

    /**
     * Reads an answer or a starting file. {@code null} when it is not one the kit can use.
     *
     * @param needsRule an answer must carry the rule; a starting file has none
     */
    public static Settings parse(String text, boolean needsRule) {
        if (text == null) return null;
        try {
            JSONObject o = new JSONObject(text);
            Settings s = new Settings();
            Object status = o.opt("status");
            if (!"on".equals(status) && !"test".equals(status) && !"off".equals(status)) {
                return null;
            }
            s.status = (String) status;
            Object every = o.opt("every");
            if (every instanceof Number && ((Number) every).doubleValue() >= 1) {
                s.everyHours = ((Number) every).intValue();
            }
            if (s.status.equals("off")) return s;
            s.config = Config.fromJson(o.optJSONObject("config"));
            if (s.config == null) return null;
            if (o.has("rule")) {
                s.rule = Rule.fromJson(o.optJSONObject("rule"));
                if (s.rule == null) return null;
            } else if (needsRule) {
                return null;
            }
            s.testRule = Rule.fromJson(o.optJSONObject("testRule"));
            s.middle = o.optBoolean("middle", false);
            s.elsewhere = o.optBoolean("elsewhere", false);
            Object days = o.opt("days");
            if (days instanceof Number && ((Number) days).doubleValue() >= 1
                    && ((Number) days).doubleValue() <= 36_500) {
                s.optInDays = ((Number) days).intValue();
            }
            addWords(s.words, o.optJSONObject("words"));
            JSONObject many = o.optJSONObject("wordsByLanguage");
            if (many != null) {
                JSONObject copy = new JSONObject(many.toString());
                for (java.util.Iterator<String> it = copy.keys(); it.hasNext(); ) {
                    addWords(s.words, copy.optJSONObject(it.next()));
                }
            }
            return s;
        } catch (JSONException e) {
            return null;
        }
    }

    private static void addWords(JSONObject into, JSONObject w) throws JSONException {
        if (w == null) return;
        Object lang = w.opt("lang");
        Object hash = w.opt("hash");
        JSONObject strings = w.optJSONObject("strings");
        if (!(lang instanceof String) || !(hash instanceof String) || strings == null
                || !((String) hash).matches("[0-9a-f]{64}")) {
            return;
        }
        into.put((String) lang, new JSONObject().put("hash", hash).put("strings", strings));
    }
}
