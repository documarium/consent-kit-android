package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.List;

/**
 * What a press on the banner stores: the website's {@code choicesFor}, its lasting noes and its
 * {@code afterChoice}, ported and held to the {@code choose} cases. An app has no privacy signal.
 */
public final class Choosing {
    private Choosing() {}

    public static final class Outcome {
        public String action;
        public Choices choices;
        public boolean noAds;
        public boolean noSold;
    }

    static Choices choicesFor(String action, Rule rule, List<Purpose> declared, Choices granted,
            Choices custom) {
        Choices c = Choices.NONE;
        for (Purpose p : Purpose.values()) {
            boolean value;
            switch (action) {
                case "accept_all":
                    value = !rule.optIn || declared.contains(p);
                    break;
                case "reject_all":
                    value = false;
                    break;
                case "custom":
                case "withdraw":
                    value = custom != null ? custom.get(p) : granted.get(p);
                    break;
                default:
                    value = granted.get(p);
            }
            c = c.with(p, value);
        }
        return c;
    }

    /** {@code press} is {@code no-sale} for Do Not Sell or Share, else {@code null}. */
    static boolean refusedAds(String action, Choices choices, List<Purpose> declared, String press,
            boolean before) {
        if ("no-sale".equals(press)) return true;
        if (!declared.contains(Purpose.MARKETING)) return before;
        if (choices.get(Purpose.MARKETING)) return false;
        if (action.equals("reject_all")) return true;
        return action.equals("custom") || action.equals("withdraw") || before;
    }

    static boolean refusedSold(String action, Choices choices, Choices before,
            List<Purpose> declared, String press, boolean was) {
        if ("no-sale".equals(press) || action.equals("reject_all")) return true;
        if (!declared.contains(Purpose.ANALYTICS)) return was;
        boolean saved = action.equals("custom") || action.equals("withdraw");
        if (choices.get(Purpose.ANALYTICS)) {
            return was && !(action.equals("accept_all")
                    || (saved && !before.get(Purpose.ANALYTICS)));
        }
        return was || (saved && press == null);
    }

    /**
     * @param granted what is allowed now
     * @param previous the choice in force before this one, or {@code null}
     */
    public static Outcome afterChoice(String action, Choices custom, String press, Rule rule,
            List<Purpose> declared, Choices granted, boolean noAds, boolean noSold, boolean sold,
            Choices previous) {
        Choices asked = choicesFor(action, rule, declared, granted, custom);
        Outcome o = new Outcome();
        o.noAds = refusedAds(action, asked, declared, press, noAds);
        o.noSold = refusedSold(action, asked, granted, declared, press, noSold);
        o.choices = Decide.lessRefused(asked, rule, false, o.noAds, sold && o.noSold);
        o.action = action;
        if (action.equals("custom") && previous != null) {
            for (Purpose p : Purpose.values()) {
                if (previous.get(p) && !o.choices.get(p)) o.action = "withdraw";
            }
        }
        return o;
    }
}
