package com.documarium.consent.ui;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.documarium.consent.Purpose;
import com.documarium.consent.core.Choices;
import com.documarium.consent.core.Model;
import java.util.EnumMap;
import java.util.Map;

/** The window with the choices, drawn element by element from the parity file's list. */
public final class WindowView {
    private WindowView() {}

    public static CardHost create(Context context, final Model.Window m, final Choices granted,
            final Press press) {
        final Ui ui = new Ui(context, m.drawn.config.ground, m.rightToLeft);
        Card card = new Card(context, ui, true);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        card.setTag("choices");
        final Map<Purpose, PurposeSwitch> switches = new EnumMap<>(Purpose.class);
        ButtonRow row = new ButtonRow(context, ui);
        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.add(top, 0, 0);
        int button = 0;
        boolean purposesDrawn = false;
        boolean rowAdded = false;
        for (String element : m.elements) {
            String name = element.substring(0, element.indexOf('#'));
            switch (name) {
                case "title": {
                    TextView title = text(context, ui, m.title, Look.TITLE_SIZE, Look.TITLE_WEIGHT);
                    Ui.leading(title, Look.TITLE_LEADING);
                    title.setTag("title");
                    // The window's first focus. Without it the consent ID, which can be selected and
                    // so takes focus, scrolls the window to its foot as it opens.
                    title.setFocusableInTouchMode(true);
                    if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
                    top.addView(title, ui.rtl ? top.getChildCount() : 0, new LinearLayout.LayoutParams(0,
                            LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                    break;
                }
                case "close": {
                    Button close = new Button(context);
                    ui.type(close, Look.CLOSE_GLYPH / Look.TEXT_SIZE, 400);
                    close.setText("\u00d7");
                    close.setContentDescription(m.close);
                    close.setTag("close");
                    close.setStateListAnimator(null);
                    close.setBackground(ui.buttonFaceNone());
                    close.setMinWidth(0);
                    close.setMinimumWidth(0);
                    close.setMinHeight(0);
                    close.setMinimumHeight(0);
                    close.setPadding(0, 0, 0, 0);
                    close.setOnClickListener(v -> press.close());
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                            ui.dp(Look.CLOSE_SIZE), ui.dp(Look.CLOSE_SIZE));
                    int gap = ui.dp(Look.TOP_GAP[1]);
                    int outer = ui.dp(Look.CLOSE_MARGIN[1]);
                    p.leftMargin = ui.rtl ? outer : gap;
                    p.rightMargin = ui.rtl ? gap : outer;
                    top.addView(close, ui.rtl ? 0 : top.getChildCount(), p);
                    break;
                }
                case "the window\u2019s first sentence":
                    // A sentence that follows it is a paragraph's gap below, and then comes the gap.
                    card.add(tagged(body(context, ui, m.intro), "intro"),
                            0, (int) (m.profiles == null ? Look.INTRO_GAP : Look.PARAGRAPH_GAP));
                    break;
                case "after the intro: that these tools can identify the visitor or build a profile":
                    card.add(tagged(small(context, ui, m.profiles), "profiles"),
                            0, (int) Look.INTRO_GAP);
                    break;
                case "the right Do Not Sell or Share is for":
                    card.add(tagged(small(context, ui, m.doNotSellRight), "do-not-sell-right"),
                            (int) Look.PARAGRAPH_GAP, 0);
                    break;
                case "Do Not Sell or Share, across the window": {
                    Button wide = Buttons.choice(context, ui, m.doNotSell, "do-not-sell-now");
                    wide.setOnClickListener(v -> press.choose(m.drawn, "custom",
                            granted.with(Purpose.MARKETING, false), "no-sale"));
                    card.add(wide, (int) Look.WIDE_MARGIN[0], (int) Look.WIDE_MARGIN[2]);
                    break;
                }
                case "the California line": {
                    SpannableStringBuilder s = new SpannableStringBuilder(m.limitText);
                    if (m.limit != null) {
                        s.append(' ');
                        link(s, m.limit.label, m.limit.url, press);
                    }
                    card.add(tagged(small(context, ui, s), "limit"), 0, (int) Look.INTRO_GAP);
                    break;
                }
                case "at the end of the intro: how long a choice is kept":
                    break; // The end of the first sentence.
                case "under the measuring and the advertising switch: what data these tools use":
                    break; // Drawn inside those purposes' rows.
                case "a purpose: its name, its switch, its sentence, its scripts, the signal\u2019s lock":
                    for (Model.PurposeRow r : m.purposes) {
                        card.add(purpose(context, ui, r, switches), 0, 0);
                    }
                    purposesDrawn = true;
                    break;
                case "the companies that receive data": {
                    SpannableStringBuilder s = new SpannableStringBuilder(m.recipientsBefore);
                    for (int i = 0; i < m.recipients.size(); i++) {
                        if (i > 0) s.append(m.recipientsSeparator);
                        Model.Link l = m.recipients.get(i);
                        if (l.url != null) link(s, l.label, l.url, press);
                        else s.append(l.label);
                    }
                    s.append(m.recipientsAfter);
                    card.add(tagged(small(context, ui, s), "recipients"),
                            (int) Look.PARAGRAPH_GAP, 0);
                    break;
                }
                case "where they may be":
                case "that data may be processed in other countries":
                    break; // The end of the companies' sentence.
                case "button": {
                    Model.Action a = m.buttons.get(button++);
                    Button b = Buttons.choice(context, ui, a.label, a.action);
                    b.setOnClickListener(v -> {
                        if (a.action.equals("save")) {
                            Choices c = granted;
                            for (Map.Entry<Purpose, PurposeSwitch> e : switches.entrySet()) {
                                c = c.with(e.getKey(), e.getValue().isChecked());
                            }
                            press.choose(m.drawn, "custom", c, null);
                        } else {
                            press.choose(m.drawn, a.action, null, null);
                        }
                    });
                    row.addView(b);
                    if (!rowAdded) {
                        card.addChoices(row, (int) Look.CHOICES_ROW_MARGIN[0],
                                (int) Look.CHOICES_ROW_MARGIN[2]);
                        rowAdded = true;
                    }
                    break;
                }
                case "the consent ID": {
                    if (m.consentId == null) continue;
                    TextView id = small(context, ui, m.consentId);
                    id.setTextIsSelectable(true);
                    // It can be pressed and held, so it is as tall as anything pressed.
                    id.setGravity(Gravity.CENTER_VERTICAL);
                    id.setMinHeight(ui.dp(48));
                    card.add(tagged(id, "consent-id"), (int) Look.ID_GAP, 0);
                    break;
                }
                case "the policy link": {
                    if (m.policy == null) continue;
                    SpannableStringBuilder s = new SpannableStringBuilder(m.policy.label);
                    s.setSpan(new UnderlineSpan(), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    TextView policy = text(context, ui, s, Look.LINK_SIZE, 400);
                    policy.setTag("policy");
                    policy.setGravity(Gravity.CENTER_VERTICAL);
                    policy.setMinHeight(ui.dp(Look.LINK_HEIGHT));
                    policy.setBackground(ui.buttonFaceNone());
                    policy.setOnClickListener(v -> press.openLink(m.policy.url));
                    card.add(policy, 0, 0);
                    break;
                }
                default:
                    throw new IllegalStateException("unknown element: " + element);
            }
            card.drawn.add(element);
        }
        if (!purposesDrawn && !m.purposes.isEmpty()) {
            throw new IllegalStateException("the purposes have no place");
        }
        CardHost host = new CardHost(context, ui, card, false);
        host.fadeIn(card);
        return host;
    }

    private static View tagged(View view, String tag) {
        view.setTag(tag);
        return view;
    }

    private static TextView text(Context context, Ui ui, CharSequence words, float em,
            float weight) {
        TextView v = new TextView(context);
        ui.type(v, em, weight);
        v.setText(ui.words(words));
        return v;
    }

    private static TextView body(Context context, Ui ui, CharSequence words) {
        TextView v = text(context, ui, words, 1f, 400);
        Ui.leading(v, Look.TEXT_LEADING);
        return v;
    }

    private static TextView small(Context context, Ui ui, CharSequence words) {
        TextView v = text(context, ui, words, Look.SMALL_SIZE, 400);
        Ui.leading(v, Look.TEXT_LEADING);
        // Only words with a link in them take touches: a movement method makes the view a target.
        if (words instanceof Spanned && ((Spanned) words)
                .getSpans(0, words.length(), ClickableSpan.class).length > 0) {
            v.setMovementMethod(LinkMovementMethod.getInstance());
        }
        v.setLinkTextColor(ui.text());
        return v;
    }

    private static void link(SpannableStringBuilder s, String words, String url,
            final Press press) {
        int start = s.length();
        s.append(words);
        s.setSpan(new Paragraph.Link(url, () -> press.openLink(url)), start, s.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new UnderlineSpan(), start, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static View purpose(Context context, Ui ui, Model.PurposeRow r,
            Map<Purpose, PurposeSwitch> switches) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("purpose-" + r.purpose.key());
        View rule = new View(context);
        rule.setBackgroundColor(Ui.alpha(ui.ink(), Look.PURPOSE_RULE_ALPHA));
        box.addView(rule, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Math.max(1, ui.dp(Look.PURPOSE_RULE_WIDTH))));
        box.setPadding(0, 0, 0, ui.dp(Look.PURPOSE_PADDING[2]));
        PurposeSwitch s = new PurposeSwitch(context, ui, r.title);
        s.setChecked(r.checked);
        s.setTag("switch-" + r.purpose.key());
        switches.put(r.purpose, s);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = ui.dp(Look.PURPOSE_PADDING[0]);
        box.addView(s, p);
        box.addView(body(context, ui, r.text));
        if (r.uses != null) {
            TextView uses = body(context, ui, r.uses);
            uses.setTag("uses-" + r.purpose.key());
            uses.setPadding(0, ui.dp(Look.PARAGRAPH_GAP), 0, 0);
            box.addView(uses);
        }
        if (r.usedBy != null) {
            TextView used = small(context, ui, r.usedBy);
            used.setPadding(0, ui.dp(Look.SMALL_GAP), 0, 0);
            box.addView(used);
        }
        return box;
    }
}
