package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.ArrayList;
import java.util.List;

/** Which of a screen's elements are drawn: the website's {@code shownElements}, ported. */
public final class Elements {
    private Elements() {}

    public static final class Input {
        public Rule rule;
        public List<Purpose> purposes;
        public String policyUrl;
        public boolean ownReopenLink;
        public boolean measuringSold;
        /** How many companies are named; 0 when none. */
        public int recipients;
        /** {@code us}, {@code other} or {@code null}. */
        public String abroad;
        /** The answer says that data processed elsewhere is to be said. */
        public boolean elsewhere;
        /** An app has no privacy signal; only the shared cases set it. */
        public boolean gpc;
    }

    static boolean holds(String when, Input i) {
        switch (when) {
            case "always":
                return true;
            case "rule.usLinks":
                return i.rule.usLinks;
            case "rule.usLinks && config.ownReopenLink":
                return i.rule.usLinks && i.ownReopenLink;
            case "rule.usLinks && !config.ownReopenLink":
                return i.rule.usLinks && !i.ownReopenLink;
            case "config.policyUrl":
                return i.policyUrl != null;
            case "privacy signal":
                return i.gpc;
            case "running purposes":
                return !Words.runningUnasked(i.purposes, i.rule).isEmpty();
            case "config.recipients":
                return i.recipients > 0;
            case "rule.texts === eu":
                return "eu".equals(i.rule.texts);
            case "rule.texts === eu && config.recipients":
                return "eu".equals(i.rule.texts) && i.recipients > 0;
            case "data.elsewhere && config.recipients":
                return i.elsewhere && i.recipients > 0;
            case "saysProfiles(rule.id, config.purposes)":
                return Words.saysProfiles(i.rule.id, i.purposes);
            case "saysKept(rule.id)":
                return Words.saysKept(i.rule.id);
            case "saysUses(rule.id, purpose)":
                // Listed once when any declared purpose says it; drawn under each such switch.
                for (Purpose p : i.purposes) {
                    if (Words.saysUses(i.rule.id, p)) return true;
                }
                return false;
            case "rule.texts === us && (config.purposes has marketing || config.measuringSold)":
                return Words.saysSale(i.rule.texts, i.purposes, i.measuringSold);
            default:
                // A condition this kit doesn't know is a failed test, never a guess.
                throw new IllegalStateException("unknown condition: " + when);
        }
    }

    public static List<String> shown(Parity parity, String screen, Input i) {
        List<String> out = new ArrayList<>();
        for (Parity.Element e : parity.screen(screen)) {
            if (!holds(e.when, i)) continue;
            if (!e.keys.isEmpty() && e.keys.get(0).startsWith("recipients.abroad")
                    && (i.recipients == 0 || i.abroad == null)) {
                continue;
            }
            // It ends the same paragraph, and only where the sentence on the EEA does not.
            if (!e.keys.isEmpty() && e.keys.get(0).startsWith("recipients.elsewhere")
                    && "eu".equals(i.rule.texts) && i.abroad != null) {
                continue;
            }
            out.add(e.id());
        }
        return out;
    }
}
