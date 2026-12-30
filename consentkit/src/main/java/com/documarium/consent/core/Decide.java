package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Whether to ask, as one function: the website banner's {@code decideAsk}, ported. Held to
 * {@code parity/cases.json} with the website and the iPhone kit; change none of them alone.
 */
public final class Decide {
    private Decide() {}

    private static final long DAY_MS = 86_400_000L;
    public static final int CONSENT_OPT_IN_DAYS = 182;
    public static final int CONSENT_NOTICE_DAYS = 365;
    /** The actions a person took on the banner: only these grant under an opt-in rule. */
    static final List<String> EXPLICIT =
            Arrays.asList("accept_all", "custom", "reject_all", "withdraw");

    public static final class Decision {
        /** The declared purposes the rule asks about. */
        public List<Purpose> asking;
        /** The stored choice, if still in force. */
        public Stored valid;
        public boolean noAds;
        public boolean noSold;
        /** Under the US rule, measuring by a company that may use the data itself is a sale. */
        public boolean sold;
        public Choices granted;
        /** {@code first}, {@code notice} or {@code none}. */
        public String ask;
    }

    static boolean withinConsentAge(Stored s, long now, int optInDays) {
        long age = now - s.at;
        int days = s.optInModel ? optInDays : CONSENT_NOTICE_DAYS;
        return age >= -DAY_MS && age <= days * DAY_MS;
    }

    static Choices ruleDefault(Rule rule) {
        Choices c = Choices.NONE;
        for (Purpose p : Purpose.values()) c = c.with(p, !rule.optIn || !rule.asks(p));
        return c;
    }

    private static boolean acceptedAny(Rule rule, Choices c) {
        for (Purpose p : Purpose.values()) {
            if (!c.get(p)) continue;
            if (!rule.optIn) return true;
            if (rule.asks(p)) return true;
        }
        return false;
    }

    private static boolean isValid(Stored s, Rule rule, int purposesVersion,
            int reaskAcceptedVersion, long now, int optInDays) {
        if (s.pv != purposesVersion) return false;
        if (!withinConsentAge(s, now, optInDays)) return false;
        if (s.cv < reaskAcceptedVersion && acceptedAny(rule, s.c)) return false;
        // A notice or a dismissal made under a notice rule never grants in an opt-in region.
        if (rule.optIn && !s.optInModel && !EXPLICIT.contains(s.a)) return false;
        return true;
    }

    /**
     * Takes away what the person refused under an app key the app no longer uses, until they choose
     * again under this one. Only a no is carried, never a yes. It lasts as long as that choice
     * would have; a no to advertising or to sold measuring stays, as it does under one key.
     * A choice saved under an opt-in rule holds "off" for a use its screen never listed too: that
     * is carried as a no, the safer reading.
     */
    static void carry(Decision d, Rule rule, Stored earlier, long now, int optInDays) {
        d.noAds |= storedNo(earlier, earlier.n, Purpose.MARKETING);
        d.noSold |= storedNo(earlier, earlier.s, Purpose.ANALYTICS);
        Choices c = d.granted;
        if (withinConsentAge(earlier, now, optInDays)) {
            for (Purpose p : Purpose.values()) {
                if (refused(earlier, p)) c = c.with(p, false);
            }
        }
        d.granted = lessRefused(c, rule, false, d.noAds, d.sold && d.noSold);
    }

    private static boolean refused(Stored s, Purpose p) {
        switch (s.a) {
            case "reject_all":
                return true;
            case "custom":
            case "withdraw":
                return !s.c.get(p);
            case "notice_ok":
                // Under a notice, what is off was refused before; under opt-in it was never asked.
                return !s.optInModel && !s.c.get(p);
            default:
                return false;
        }
    }

    /** The no a stored choice carries for a purpose, whatever its age. */
    private static boolean storedNo(Stored s, Boolean flag, Purpose p) {
        if (s == null) return false;
        if (flag != null) return flag;
        return !s.optInModel
                && (s.a.equals("reject_all") || s.a.equals("withdraw") || s.a.equals("custom"))
                && !s.c.get(p);
    }

    /** What is granted, less what is refused. */
    public static Choices lessRefused(Choices c, Rule rule, boolean gpc, boolean noAds,
            boolean noMeasuring) {
        return c.with(Purpose.MARKETING,
                        c.get(Purpose.MARKETING) && !gpc && !(noAds && !rule.optIn))
                .with(Purpose.ANALYTICS, c.get(Purpose.ANALYTICS) && !noMeasuring);
    }

    public static Decision decide(Rule rule, List<Purpose> declared, int purposesVersion,
            int reaskAcceptedVersion, boolean measuringSold, Stored stored, long now, boolean gpc,
            int optInDays) {
        Decision d = new Decision();
        d.asking = new ArrayList<>();
        if (rule.optIn) {
            for (Purpose p : declared) {
                if (rule.asks(p)) d.asking.add(p);
            }
        }
        d.sold = rule.gpc && measuringSold;
        d.valid = stored != null
                && isValid(stored, rule, purposesVersion, reaskAcceptedVersion, now, optInDays)
                ? stored : null;
        d.noAds = storedNo(stored, stored == null ? null : stored.n, Purpose.MARKETING);
        d.noSold = storedNo(stored, stored == null ? null : stored.s, Purpose.ANALYTICS);
        boolean noMeasuring = d.sold && (gpc || d.noSold);
        d.granted = lessRefused(d.valid == null ? ruleDefault(rule) : d.valid.c, rule, gpc,
                d.noAds, noMeasuring);
        d.ask = declared.isEmpty() || d.valid != null ? "none"
                : !d.asking.isEmpty() ? "first" : "notice";
        return d;
    }
}
