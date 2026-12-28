package com.documarium.consent.ui;

import android.content.Context;
import android.graphics.Paint;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.LineHeightSpan;
import android.text.style.URLSpan;
import android.text.style.UnderlineSpan;
import android.view.View;
import android.widget.TextView;

/**
 * Words with links inside them. The policy link stands at least 28 dp below the settings link's
 * line where it starts a line under it.
 */
final class Paragraph {
    private Paragraph() {}

    /** A link's words: only they are underlined, and only they are its name. */
    static final class Link extends URLSpan {
        private final Runnable press;

        Link(String address, Runnable press) {
            super(address);
            this.press = press;
        }

        @Override
        public void onClick(View widget) {
            press.run();
        }

        @Override
        public void updateDrawState(android.text.TextPaint paint) {
            // The text's own colour; the underline is a span of its own.
        }
    }

    static final class Builder {
        private final SpannableStringBuilder text = new SpannableStringBuilder();
        private int settingsAt = -1;
        private int policyAt = -1;

        Builder words(String words) {
            text.append(words);
            return this;
        }

        private int linked(String words, String address, Runnable press, String after) {
            int start = text.length();
            text.append(words);
            int end = text.length();
            text.setSpan(new Link(address, press), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.append(after);
            return start;
        }

        /** A short name stays on one line; a long one wraps like the words around it. */
        Builder settingsLink(String name, Runnable press) {
            String shown = name.length() > 20 ? name : name.replace(' ', '\u00a0');
            settingsAt = linked(shown, "consent:choices", press, "");
            return this;
        }

        /** The full stop stays at the link's last word. */
        Builder link(String words, String address, Runnable press, String stop) {
            linked(words, address, press, "\u2060" + stop);
            return this;
        }

        Builder policyLink(String words, String address, Runnable press, String stop) {
            policyAt = linked(words, address, press, "\u2060" + stop);
            return this;
        }
    }

    // Layout's constant is the one that exists on Android 8; LineBreaker's, of the same value, is newer.
    @android.annotation.SuppressLint("WrongConstant")
    static TextView view(Context context, Ui ui, Builder builder) {
        final TextView view = new TextView(context);
        ui.type(view, 1f, 400);
        if (ui.rtl) {
            builder.text.insert(0, "\u200F");
            if (builder.policyAt >= 0) builder.policyAt++;
        }
        if (builder.policyAt >= 0 && builder.settingsAt >= 0) {
            builder.text.setSpan(new PolicyGap(ui, builder.policyAt), 0, builder.text.length(),
                    Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        }
        view.setText(builder.text, TextView.BufferType.SPANNABLE);
        view.setMovementMethod(LinkMovementMethod.getInstance());
        view.setHighlightColor(Ui.alpha(ui.ink(), 0.16f));
        view.setLinkTextColor(ui.text());
        view.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
        Ui.leading(view, Look.TEXT_LEADING);
        return view;
    }

    /** Adds room above the line the policy link starts, up to the approved least distance. */
    static final class PolicyGap implements LineHeightSpan {
        private final Ui ui;
        private final int policyAt;

        PolicyGap(Ui ui, int policyAt) {
            this.ui = ui;
            this.policyAt = policyAt;
        }

        @Override
        public void chooseHeight(CharSequence text, int start, int end, int spanstartv,
                int lineHeight, Paint.FontMetricsInt fm) {
            if (start != policyAt || start == 0) return;
            // The line above ends this far above this one: its spacing is what the text view adds.
            float pitch = Math.max(fm.descent - fm.ascent,
                    ui.dpf(Look.TEXT_SIZE * Look.TEXT_LEADING)
                            * ui.context.getResources().getConfiguration().fontScale);
            int extra = Math.round(ui.dpf(Look.POLICY_PHONE_GAP) - pitch);
            if (extra > 0) {
                fm.ascent -= extra;
                fm.top -= extra;
            }
        }
    }
}
