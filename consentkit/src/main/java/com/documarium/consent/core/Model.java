package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.ArrayList;
import java.util.List;

/** What a screen shows, fixed when it is drawn: an answer arriving later changes nothing on it. */
public final class Model {
    private Model() {}

    /** The settings a screen was drawn with, which its record names. */
    public static final class Drawn {
        public Rule rule;
        /** The answer says that data processed elsewhere is to be said. */
        public boolean elsewhere;
        /** How many days a choice made under an opt-in rule is kept here. */
        public int optInDays = Decide.CONSENT_OPT_IN_DAYS;
        /** {@code answer}, or {@code default} when we had none. */
        public String ruleFrom;
        public Config config;
        public String lang;
        public String wordsHash;
    }

    public static final class Action {
        public final String action;
        public final String label;

        public Action(String action, String label) {
            this.action = action;
            this.label = label;
        }
    }

    public static final class Link {
        public final String label;
        public final String url;

        public Link(String label, String url) {
            this.label = label;
            this.url = url;
        }
    }

    /** The first screen or the notice. */
    public static final class Banner {
        public Drawn drawn;
        /** {@code first} or {@code notice}. */
        public String kind;
        public boolean rightToLeft;
        public boolean middle;
        public List<String> elements;
        /** Read by a screen reader: the first screen's title, or the notice's name. */
        public String label;
        /** First screen: up to the settings link. Notice: the whole sentence. */
        public String lead;
        /** First screen: the settings link's own words. */
        public String settings;
        /** First screen: after the settings link. */
        public String end;
        /** Notice under a US rule with the app's own settings link. */
        public String doNotSell;
        public Link policy;
        public String stop;
        public List<Action> buttons = new ArrayList<>();
        /** California's icon stands on the choices button. */
        public boolean californiaIcon;
    }

    public static final class PurposeRow {
        public Purpose purpose;
        public String title;
        public String text;
        /** What data this purpose's tools use; {@code null} where the law doesn't ask for it. */
        public String uses;
        public String usedBy;
        public boolean checked;
    }

    /** The window with the choices. */
    public static final class Window {
        public Drawn drawn;
        public boolean rightToLeft;
        public List<String> elements;
        public String title;
        public String close;
        public String intro;
        /** That tools can build a profile; {@code null} where the law doesn't ask for it. */
        public String profiles;
        public String doNotSell;
        /** The right Do Not Sell or Share is for, said above it. */
        public String doNotSellRight;
        public String limitText;
        public Link limit;
        public List<PurposeRow> purposes = new ArrayList<>();
        public String recipientsBefore;
        public List<Link> recipients = new ArrayList<>();
        public String recipientsSeparator;
        public String recipientsAfter;
        public List<Action> buttons = new ArrayList<>();
        public String consentId;
        public Link policy;
    }
}
