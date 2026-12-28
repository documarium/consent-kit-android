package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** The app's settings, as the answer carries them. Keys the kit doesn't read are ignored. */
public final class Config {
    public static final class Script {
        public final String name;
        public final String purpose;
        public final boolean google;

        public Script(String name, String purpose, boolean google) {
            this.name = name;
            this.purpose = purpose;
            this.google = google;
        }
    }

    /** Who receives data when everything is allowed. */
    public static final class Recipients {
        public final List<String> names;
        public final int count;
        /** {@code us}, {@code other}, or {@code null} for no. */
        public final String abroad;
        public final List<String> links;

        Recipients(List<String> names, int count, String abroad, List<String> links) {
            this.names = names;
            this.count = count;
            this.abroad = abroad;
            this.links = links;
        }
    }

    public String key;
    public String name;
    public String policyUrl;
    public List<String> languages;
    /** {@code light}, {@code dark} or {@code auto}: the member's choice of card. */
    public String ground;
    public boolean ownReopenLink;
    public int configVersion;
    public int purposesVersion;
    public int reaskAcceptedVersion;
    public String ruleTableVersion;
    public List<Purpose> purposes;
    public List<Script> scripts;
    public String textVersion;
    public Integer policyCopy;
    public boolean measuringSold;
    public Recipients recipients;
    /** Set when the config has a {@code limit} object; its address may still be {@code null}. */
    public boolean hasLimit;
    public String limitUrl;

    private static String text(JSONObject o, String key) {
        Object v = o.opt(key);
        return v instanceof String ? (String) v : null;
    }

    private static Integer integer(JSONObject o, String key) {
        Object v = o.opt(key);
        if (!(v instanceof Number)) return null;
        double d = ((Number) v).doubleValue();
        return d == Math.rint(d) && Math.abs(d) <= Integer.MAX_VALUE ? (int) d : null;
    }

    private static List<String> strings(JSONArray a) {
        if (a == null) return null;
        List<String> out = new ArrayList<>(a.length());
        for (int i = 0; i < a.length(); i++) {
            Object v = a.opt(i);
            if (!(v instanceof String)) return null;
            out.add((String) v);
        }
        return out;
    }

    /** {@code null} when a key the kit needs is missing or of another type. */
    public static Config fromJson(JSONObject o) {
        if (o == null) return null;
        Config c = new Config();
        c.key = text(o, "key");
        c.name = text(o, "name");
        Object policy = o.opt("policyUrl");
        if (policy instanceof String) c.policyUrl = (String) policy;
        else if (policy != JSONObject.NULL) return null;
        c.languages = strings(o.optJSONArray("languages"));
        String ground = text(o, "ground");
        c.ground = ground == null ? "auto" : ground;
        Object own = o.opt("ownReopenLink");
        Integer configVersion = integer(o, "configVersion");
        Integer purposesVersion = integer(o, "purposesVersion");
        Integer reask = integer(o, "reaskAcceptedVersion");
        c.ruleTableVersion = text(o, "ruleTableVersion");
        c.textVersion = text(o, "textVersion");
        List<String> purposes = strings(o.optJSONArray("purposes"));
        JSONArray scripts = o.optJSONArray("scripts");
        if (c.key == null || c.name == null || c.languages == null || !(own instanceof Boolean)
                || configVersion == null || purposesVersion == null || reask == null
                || c.ruleTableVersion == null || c.textVersion == null || purposes == null
                || scripts == null) {
            return null;
        }
        c.ownReopenLink = (Boolean) own;
        c.configVersion = configVersion;
        c.purposesVersion = purposesVersion;
        c.reaskAcceptedVersion = reask;
        List<Purpose> declared = new ArrayList<>();
        for (String s : purposes) {
            Purpose p = Purpose.of(s);
            if (p == null) return null;
            declared.add(p);
        }
        c.purposes = Collections.unmodifiableList(declared);
        List<Script> list = new ArrayList<>();
        for (int i = 0; i < scripts.length(); i++) {
            JSONObject s = scripts.optJSONObject(i);
            if (s == null || text(s, "name") == null || text(s, "purpose") == null) return null;
            list.add(new Script(text(s, "name"), text(s, "purpose"), s.optBoolean("google", false)));
        }
        c.scripts = Collections.unmodifiableList(list);
        c.policyCopy = integer(o, "policyCopy");
        c.measuringSold = o.optBoolean("measuringSold", false);
        JSONObject r = o.optJSONObject("recipients");
        if (r != null) {
            List<String> names = strings(r.optJSONArray("names"));
            Integer count = integer(r, "count");
            Object abroad = r.opt("abroad");
            if (names == null || count == null) return null;
            List<String> links = strings(o.optJSONArray("recipientLinks"));
            c.recipients = new Recipients(names, count,
                    "us".equals(abroad) || "other".equals(abroad) ? (String) abroad : null,
                    links == null ? Collections.<String>emptyList() : links);
        }
        JSONObject limit = o.optJSONObject("limit");
        if (limit != null) {
            c.hasLimit = true;
            c.limitUrl = text(limit, "url");
        }
        return c;
    }
}
