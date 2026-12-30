package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.ArrayList;
import java.util.List;

/** Puts a screen together from the settings, the decision and the words. */
final class Builder {
    private Builder() {}

    private static Elements.Input input(Model.Drawn d) {
        Elements.Input i = new Elements.Input();
        i.rule = d.rule;
        i.purposes = d.config.purposes;
        i.policyUrl = d.config.policyUrl;
        i.ownReopenLink = d.config.ownReopenLink;
        i.measuringSold = d.config.measuringSold;
        i.recipients = d.config.recipients == null ? 0 : d.config.recipients.names.size();
        i.abroad = d.config.recipients == null ? null : d.config.recipients.abroad;
        i.elsewhere = d.elsewhere;
        return i;
    }

    private static List<Model.Action> buttons(Parity parity, String screen, Words w) {
        List<Model.Action> out = new ArrayList<>();
        for (Parity.Button b : parity.row(screen)) out.add(new Model.Action(b.action, w.t(b.key)));
        return out;
    }

    private static Model.Link policy(Model.Drawn d, Words w) {
        String url = Links.safe(d.config.policyUrl);
        return url == null ? null : new Model.Link(w.t("policy"), url);
    }

    static Model.Banner banner(Parity parity, Model.Drawn d, Words w, Decide.Decision decision,
            boolean middle) {
        Config c = d.config;
        Model.Banner b = new Model.Banner();
        b.drawn = d;
        b.kind = decision.ask;
        b.rightToLeft = w.rightToLeft();
        b.policy = policy(d, w);
        b.stop = w.fullStop();
        b.elements = Elements.shown(parity, b.kind, input(d));
        b.buttons = buttons(parity, b.kind, w);
        if (b.kind.equals("first")) {
            b.middle = middle;
            b.label = w.t("title", "name", c.name);
            List<Purpose> running = Words.runningUnasked(c.purposes, d.rule);
            String[] first = w.firstWords(c.name,
                    running.isEmpty() ? null : w.purposeList(running, c.scripts),
                    w.purposeList(decision.asking, c.scripts),
                    "eu".equals(d.rule.texts) ? w.receivesWords(c.recipients) : "");
            b.lead = first[0];
            b.end = first[1];
            b.settings = w.settings(d.rule.usLinks, c.ownReopenLink);
        } else {
            b.label = w.t("notice.label");
            b.lead = w.noticeWords(c.name, w.purposeList(c.purposes, c.scripts),
                    Words.saysSale(d.rule.texts, c.purposes, c.measuringSold));
            if (d.rule.usLinks && c.ownReopenLink) b.doNotSell = w.t("doNotSell");
            b.californiaIcon = d.rule.usLinks;
        }
        return b;
    }

    /**
     * @param consentId {@code null} until a first choice has made one: its line is then left out
     * @param marketingFirst the window was opened by Do Not Sell or Share
     */
    static Model.Window window(Parity parity, Model.Drawn d, Words w, Choices granted,
            String consentId, boolean marketingFirst) {
        Config c = d.config;
        Model.Window m = new Model.Window();
        m.drawn = d;
        m.rightToLeft = w.rightToLeft();
        m.elements = Elements.shown(parity, "choices", input(d));
        m.title = w.settings(d.rule.usLinks, c.ownReopenLink);
        m.close = w.t("choices.close");
        m.intro = w.t("choices.intro", "name", c.name) + " "
                + w.t("choices.change", "button", m.title)
                + (Words.saysKept(d.rule.id) ? " " + w.t("choices.kept") : "");
        if (Words.saysProfiles(d.rule.id, c.purposes)) m.profiles = w.t("choices.profiles");
        if (d.rule.usLinks) {
            m.doNotSell = w.t("doNotSell");
            m.doNotSellRight = w.t("doNotSell.right");
            String url = Links.safe(c.limitUrl);
            if (url != null) {
                m.limitText = w.t("limit.yes");
                m.limit = new Model.Link(w.t("limit.link"), url);
            } else {
                m.limitText = w.t(c.hasLimit && c.limitUrl == null ? "limit.none" : "limit.unknown");
            }
        }
        List<Purpose> order = new ArrayList<>(c.purposes);
        if (marketingFirst && order.remove(Purpose.MARKETING)) order.add(0, Purpose.MARKETING);
        for (Purpose p : order) {
            Model.PurposeRow row = new Model.PurposeRow();
            row.purpose = p;
            row.title = w.t("row." + p.key() + ".title");
            row.text = w.t("row." + p.key() + ".text");
            if (Words.saysUses(d.rule.id, p)) row.uses = w.t("row.uses");
            List<String> names = new ArrayList<>();
            for (Config.Script s : c.scripts) {
                if (s.purpose.equals(p.key()) && !names.contains(s.name)) names.add(s.name);
            }
            if (!names.isEmpty()) row.usedBy = w.t("usedBy", "names", String.join(", ", names));
            row.checked = granted.get(p);
            m.purposes.add(row);
        }
        Config.Recipients r = c.recipients;
        if (r != null && !r.names.isEmpty()) {
            String[] around = w.splitAt("recipients", "names", "count", String.valueOf(r.count));
            m.recipientsBefore = around[0];
            m.recipientsSeparator = w.t("list.separator");
            for (int i = 0; i < r.names.size(); i++) {
                String link = i < r.links.size() ? Links.safe(r.links.get(i)) : null;
                m.recipients.add(new Model.Link(r.names.get(i), link));
            }
            String abroad = "";
            if ("eu".equals(d.rule.texts) && r.abroad != null) {
                abroad = " " + w.t(r.abroad.equals("us")
                        ? "recipients.abroad.us" : "recipients.abroad");
            } else if (d.elsewhere) {
                // A company that keeps the data in Europe keeps it in another country too.
                abroad = " " + w.t("us".equals(r.abroad)
                        ? "recipients.elsewhere.us" : "recipients.elsewhere");
            }
            m.recipientsAfter = (r.count > r.names.size() ? " …" : "") + around[1] + abroad;
        }
        m.buttons = buttons(parity, "choices", w);
        if (consentId != null) m.consentId = w.t("consentId", "id", consentId);
        m.policy = policy(d, w);
        return m;
    }
}
