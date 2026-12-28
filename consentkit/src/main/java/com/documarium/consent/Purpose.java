package com.documarium.consent;

import java.util.Locale;

/** What a person can allow. What the app needs to run is not asked about. */
public enum Purpose {
    FUNCTIONAL,
    ANALYTICS,
    MARKETING;

    /** The name the settings and the records use. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Purpose of(String key) {
        for (Purpose p : values()) {
            if (p.key().equals(key)) return p;
        }
        return null;
    }
}
