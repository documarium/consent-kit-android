package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.EnumMap;
import org.json.JSONObject;

/** How a place wants to be asked. */
public final class Rule {
    public final String id;
    /** {@code opt-in}: nothing until a yes. Otherwise a notice. */
    public final boolean optIn;
    private final EnumMap<Purpose, Boolean> ask;
    public final boolean gpc;
    public final boolean usLinks;
    public final String texts;

    private Rule(String id, boolean optIn, EnumMap<Purpose, Boolean> ask, boolean gpc,
            boolean usLinks, String texts) {
        this.id = id;
        this.optIn = optIn;
        this.ask = ask;
        this.gpc = gpc;
        this.usLinks = usLinks;
        this.texts = texts;
    }

    /** Whether this purpose is asked about, rather than noticed. */
    public boolean asks(Purpose p) {
        return Boolean.TRUE.equals(ask.get(p));
    }

    /** {@code null} when the shape is wrong. */
    public static Rule fromJson(JSONObject o) {
        if (o == null) return null;
        Object id = o.opt("id");
        Object model = o.opt("model");
        JSONObject per = o.optJSONObject("perPurpose");
        Object gpc = o.opt("gpc");
        Object usLinks = o.opt("usLinks");
        Object texts = o.opt("texts");
        if (!(id instanceof String) || per == null || !(gpc instanceof Boolean)
                || !(usLinks instanceof Boolean) || !(texts instanceof String)) {
            return null;
        }
        if (!"opt-in".equals(model) && !"notice".equals(model)) return null;
        EnumMap<Purpose, Boolean> ask = new EnumMap<>(Purpose.class);
        for (Purpose p : Purpose.values()) {
            Object v = per.opt(p.key());
            if (!"ask".equals(v) && !"notice".equals(v)) return null;
            ask.put(p, "ask".equals(v));
        }
        return new Rule((String) id, "opt-in".equals(model), ask, (Boolean) gpc,
                (Boolean) usLinks, (String) texts);
    }
}
