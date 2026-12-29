package com.documarium.consent.ui;

import android.content.Context;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.TextView;
import com.documarium.consent.core.Model;

/** The first screen or the notice, drawn element by element from the parity file's list. */
public final class BannerView {
    private BannerView() {}

    /** The heading a screen reader starts at. */
    public static final String HEADING = "consent-heading";

    public static CardHost create(Context context, final Model.Banner m, final Press press) {
        Ui ui = new Ui(context, m.drawn.config.ground, m.rightToLeft);
        Card card = new Card(context, ui, false);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        card.setTag(m.kind);
        card.add(heading(context, m.label), 0, 0);

        Paragraph.Builder words = new Paragraph.Builder().words(m.lead);
        if (m.kind.equals("first")) {
            words.settingsLink(m.settings, () -> press.openChoices(false)).words(m.end);
        }
        ButtonRow row = new ButtonRow(context, ui);
        int button = 0;
        for (String element : m.elements) {
            String name = element.substring(0, element.indexOf('#'));
            switch (name) {
                case "Do Not Sell or Share, a sentence":
                    words.words(Look.LINK_GAP).link(m.doNotSell, "consent:do-not-sell",
                            () -> press.openChoices(true), m.stop);
                    break;
                case "the policy link, a sentence":
                    if (m.policy == null) continue;
                    words.words(Look.LINK_GAP).policyLink(m.policy.label, m.policy.url,
                            () -> press.openLink(m.policy.url), m.stop);
                    break;
                case "button":
                case "button, with California\u2019s icon under a US rule":
                    Model.Action a = m.buttons.get(button++);
                    Button b = Buttons.choice(context, ui, a.label, a.action);
                    if (m.californiaIcon && a.action.equals("choose")) {
                        CaliforniaIcon icon = new CaliforniaIcon(ui);
                        b.setCompoundDrawables(ui.rtl ? null : icon, null,
                                ui.rtl ? icon : null, null);
                        b.setCompoundDrawablePadding(ui.dp(Look.ICON_GAP));
                    }
                    b.setOnClickListener(v -> {
                        if (a.action.equals("choose")) press.openChoices(false);
                        else press.choose(m.drawn, a.action, null, null);
                    });
                    row.addView(b);
                    break;
                case "title, for a screen reader only":
                case "what runs without a question":
                case "the question":
                case "how many companies would receive data":
                case "the withdrawal sentence, the settings link inside it":
                case "the notice":
                case "that information may be sold":
                    break; // Part of the heading or the sentence above.
                default:
                    // An element this kit doesn't know is a failed test, never a guess.
                    throw new IllegalStateException("unknown element: " + element);
            }
            card.drawn.add(element);
        }
        TextView paragraph = Paragraph.view(context, ui, words);
        paragraph.setTag("words");
        card.add(paragraph, 0, 0);
        card.addChoices(row, (int) Look.ROW_MARGIN[0], (int) Look.ROW_MARGIN[2]);
        CardHost host = new CardHost(context, ui, card, m.middle);
        host.fadeIn(card);
        return host;
    }

    /** Named for a screen reader only: the words below say what the card is. */
    private static View heading(Context context, String label) {
        View heading = new View(context) {
            @Override
            public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(info);
                if (android.os.Build.VERSION.SDK_INT >= 28) info.setHeading(true);
            }
        };
        heading.setContentDescription(label);
        heading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        heading.setTag(HEADING);
        heading.setMinimumHeight(1);
        return heading;
    }
}
