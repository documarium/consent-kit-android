package com.documarium.consent.core;

import org.json.JSONException;
import org.json.JSONObject;

/** The choice kept on the phone: the website cookie's own shape. */
public final class Stored {
    public final String id;
    public final Choices c;
    /** {@code accept_all}, {@code reject_all}, {@code custom}, {@code withdraw} or {@code notice_ok}. */
    public final String a;
    public final boolean optInModel;
    public final long at;
    public final int cv;
    public final int pv;
    public final int rv;
    /** A no to advertising that outlives its choice; {@code null} when not written. */
    public final Boolean n;
    /** The same for measuring that is sold. */
    public final Boolean s;

    public Stored(String id, Choices c, String a, boolean optInModel, long at, int cv, int pv,
            int rv, Boolean n, Boolean s) {
        this.id = id;
        this.c = c;
        this.a = a;
        this.optInModel = optInModel;
        this.at = at;
        this.cv = cv;
        this.pv = pv;
        this.rv = rv;
        this.n = n;
        this.s = s;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("v", 1);
        o.put("id", id);
        o.put("c", c.toJson());
        o.put("a", a);
        o.put("m", optInModel ? "opt-in" : "notice");
        o.put("at", at);
        o.put("cv", cv);
        o.put("pv", pv);
        o.put("rv", rv);
        if (n != null) o.put("n", n ? 1 : 0);
        if (s != null) o.put("s", s ? 1 : 0);
        return o;
    }

    /** {@code null} for anything that is not a whole stored choice. */
    public static Stored fromJson(JSONObject o) {
        if (o == null || o.optInt("v") != 1) return null;
        Choices c = Choices.fromJson(o.optJSONObject("c"));
        Object id = o.opt("id");
        Object a = o.opt("a");
        Object m = o.opt("m");
        if (c == null || !(id instanceof String) || !(a instanceof String)
                || !("opt-in".equals(m) || "notice".equals(m))
                || !(o.opt("at") instanceof Number) || !(o.opt("cv") instanceof Number)
                || !(o.opt("pv") instanceof Number)) {
            return null;
        }
        return new Stored((String) id, c, (String) a, "opt-in".equals(m), o.optLong("at"),
                o.optInt("cv"), o.optInt("pv"), o.optInt("rv"),
                o.has("n") ? o.optInt("n") == 1 : null,
                o.has("s") ? o.optInt("s") == 1 : null);
    }
}
