package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;

/** A yes or a no for each purpose. Immutable. */
public final class Choices {
    public static final Choices NONE = new Choices(new boolean[3]);

    private final boolean[] on;

    private Choices(boolean[] on) {
        this.on = on;
    }

    public static Choices of(boolean functional, boolean analytics, boolean marketing) {
        return new Choices(new boolean[] {functional, analytics, marketing});
    }

    public boolean get(Purpose p) {
        return on[p.ordinal()];
    }

    public Choices with(Purpose p, boolean value) {
        boolean[] next = on.clone();
        next[p.ordinal()] = value;
        return new Choices(next);
    }

    public boolean any() {
        return on[0] || on[1] || on[2];
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        for (Purpose p : Purpose.values()) o.put(p.key(), get(p));
        return o;
    }

    /** All three, each a boolean, or {@code null}. */
    public static Choices fromJson(JSONObject o) {
        if (o == null) return null;
        boolean[] on = new boolean[3];
        for (Purpose p : Purpose.values()) {
            Object v = o.opt(p.key());
            if (!(v instanceof Boolean)) return null;
            on[p.ordinal()] = (Boolean) v;
        }
        return new Choices(on);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Choices && Arrays.equals(on, ((Choices) other).on);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(on);
    }

    @Override
    public String toString() {
        return "functional=" + on[0] + " analytics=" + on[1] + " marketing=" + on[2];
    }
}
