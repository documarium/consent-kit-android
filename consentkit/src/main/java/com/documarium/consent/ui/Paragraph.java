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
 * Words with links inside them. The policy link stays on one line where it fits on one, and it
 * stands at least 28 dp below the settings link's line where it starts a line under it.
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
        private int policyEnd = -1;
        /** Past the full stop after the link, which stays with its last word. */
        private int stopEnd = -1;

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
            policyEnd = policyAt + words.length();
            stopEnd = text.length();
            return this;
        }
    }

    // Layout's constant is the one that exists on Android 8; LineBreaker's, of the same value, is newer.
    @android.annotation.SuppressLint("WrongConstant")
    static TextView view(Context context, Ui ui, Builder builder) {
        final Whole view = new Whole(context);
        ui.type(view, 1f, 400);
        if (ui.rtl) {
            builder.text.insert(0, "\u200F");
            if (builder.policyAt >= 0) {
                builder.policyAt++;
                builder.policyEnd++;
                builder.stopEnd++;
            }
        }
        if (builder.policyAt >= 0 && builder.settingsAt >= 0) {
            builder.text.setSpan(new PolicyGap(ui, builder.policyAt), 0, builder.text.length(),
                    Spanned.SPAN_INCLUSIVE_INCLUSIVE);
        }
        view.say(builder.text, builder.policyAt, builder.policyEnd, builder.stopEnd);
        view.setMovementMethod(LinkMovementMethod.getInstance());
        view.setHighlightColor(Ui.alpha(ui.ink(), 0.16f));
        view.setLinkTextColor(ui.text());
        view.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
        Ui.leading(view, Look.TEXT_LEADING);
        return view;
    }

    /**
     * A text view that keeps the policy link's words on one line when the line is wide enough for
     * them: the link moves down whole and is not split. Longer words still wrap.
     */
    private static final class Whole extends TextView {
        private CharSequence spaced;
        private CharSequence joined;
        private int from = -1;
        private int to = -1;
        private int stop = -1;
        private boolean whole;

        Whole(Context context) {
            super(context);
        }

        void say(CharSequence text, int from, int to, int stop) {
            this.spaced = text;
            this.from = from;
            this.to = to;
            this.stop = stop;
            if (from >= 0) {
                SpannableStringBuilder bound = new SpannableStringBuilder(text);
                for (int i = from; i < to; i++) {
                    if (bound.charAt(i) == ' ') bound.replace(i, i + 1, "\u00a0");
                }
                this.joined = bound;
            }
            setText(text, BufferType.SPANNABLE);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            if (from >= 0 && MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED) {
                int room = MeasureSpec.getSize(widthSpec)
                        - getCompoundPaddingLeft() - getCompoundPaddingRight();
                // The full stop counts: it can't leave the link's last word.
                boolean fits = Layout.getDesiredWidth(spaced, from, stop, getPaint()) <= room;
                if (fits != whole) {
                    whole = fits;
                    setText(fits ? joined : spaced, BufferType.SPANNABLE);
                }
            }
            super.onMeasure(widthSpec, heightSpec);
        }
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
