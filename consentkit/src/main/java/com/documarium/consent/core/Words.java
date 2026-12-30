package com.documarium.consent.core;

import com.documarium.consent.Purpose;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/**
 * One language's app words and how they are put together: the website's word functions, ported and
 * held to the {@code appWords} cases.
 */
public final class Words {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)\\}");
    private static final Pattern AMERICAN =
            Pattern.compile("(analy|personali)s", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRADITIONAL = Pattern.compile("-(tw|hk|mo|hant)\\b");
    private static final List<String> RIGHT_TO_LEFT = Arrays.asList("ar", "he", "fa", "ur");

    private final JSONObject strings;
    public final String lang;
    public final String hash;
    private final boolean american;

    public Words(JSONObject strings, String lang, String hash, boolean usLinks) {
        this.strings = strings;
        this.lang = lang;
        this.hash = hash;
        this.american = usLinks && "en".equals(lang);
    }

    public boolean rightToLeft() {
        return RIGHT_TO_LEFT.contains(lang.toLowerCase(Locale.ROOT).split("-")[0]);
    }

    private String raw(String key) {
        Object v = strings.opt(key);
        return v instanceof String ? (String) v : "";
    }

    private static String usSpelling(String text) {
        String out = AMERICAN.matcher(text).replaceAll("$1z");
        return out.replaceFirst("honoured", "honored");
    }

    private static String fillIn(String text, String... vars) {
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String value = m.group();
            for (int i = 0; i + 1 < vars.length; i += 2) {
                if (vars[i].equals(m.group(1))) value = vars[i + 1];
            }
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** One string by its key, filled in: pairs of name and value. */
    public String t(String key, String... vars) {
        String text = raw(key);
        return fillIn(american ? usSpelling(text) : text, vars);
    }

    static String joinList(List<String> items, String separator, String and) {
        if (items.isEmpty()) return "";
        String last = items.get(items.size() - 1);
        if (items.size() == 1) return last;
        StringBuilder head = new StringBuilder(items.get(0));
        for (int i = 1; i < items.size() - 1; i++) head.append(separator).append(items.get(i));
        return head + and + last;
    }

    /** The purposes in words, with Google named last when one of its scripts gets data. */
    public String purposeList(List<Purpose> purposes, List<Config.Script> scripts) {
        List<String> items = new ArrayList<>();
        for (Purpose p : purposes) items.add(t("purpose." + p.key()));
        for (Config.Script s : scripts) {
            Purpose p = Purpose.of(s.purpose);
            if (s.google && (p == Purpose.ANALYTICS || p == Purpose.MARKETING)
                    && purposes.contains(p)) {
                items.add(t("google"));
                break;
            }
        }
        return joinList(items, raw("list.separator"), raw("list.and"));
    }

    public static List<Purpose> runningUnasked(List<Purpose> purposes, Rule rule) {
        List<Purpose> out = new ArrayList<>();
        for (Purpose p : purposes) {
            if (!rule.asks(p)) out.add(p);
        }
        return out;
    }

    /** What the settings link and the window are called. */
    public String settings(boolean usLinks, boolean ownReopenLink) {
        return t(usLinks && !ownReopenLink ? "privacyChoices" : "reopen");
    }

    /** The language's own full stop, taken from the end of {@code notice.text}. */
    public String fullStop() {
        String n = raw("notice.text");
        return n.isEmpty() ? "" : n.substring(n.length() - 1);
    }

    /** Whether the window says these tools can identify a person or build a profile. */
    static boolean saysProfiles(String ruleId, List<Purpose> purposes) {
        return "ca-qc-opt-in".equals(ruleId)
                && (purposes.contains(Purpose.ANALYTICS) || purposes.contains(Purpose.MARKETING));
    }

    /** Whether a choice's six months are said in the window. */
    static boolean saysKept(String ruleId) {
        return "ca-qc-opt-in".equals(ruleId);
    }

    /** Whether the data a purpose's tools use is said under its switch. */
    static boolean saysUses(String ruleId, Purpose purpose) {
        return "eu-opt-in".equals(ruleId)
                && (purpose == Purpose.ANALYTICS || purpose == Purpose.MARKETING);
    }

    public static boolean saysSale(String texts, List<Purpose> purposes, boolean measuringSold) {
        return "us".equals(texts) && (purposes.contains(Purpose.MARKETING) || measuringSold);
    }

    /** A text split where {@code {name}} goes, so a link can stand there. */
    public String[] splitAt(String key, String name, String... vars) {
        String[] all = Arrays.copyOf(vars, vars.length + 2);
        all[vars.length] = name;
        all[vars.length + 1] = "\u0000";
        String text = t(key, all);
        int at = text.indexOf('\u0000');
        if (at < 0) return new String[] {text, ""};
        int next = text.indexOf('\u0000', at + 1);
        return new String[] {
            text.substring(0, at), text.substring(at + 1, next < 0 ? text.length() : next)
        };
    }

    /**
     * How many companies would receive personal data, and that it may leave the European Economic
     * Area where one of them may process it there. Empty where the banner lists no company.
     */
    public String receivesWords(Config.Recipients r) {
        if (r == null || r.names.isEmpty()) return "";
        // Up to ten the number is a word, each count with a sentence of its own.
        String text = r.count <= 10 ? t("text.receives." + r.count) : "";
        if (text.isEmpty()) text = t("text.receives", "count", String.valueOf(r.count));
        return r.abroad == null ? text : text + " " + t("text.receives.abroad");
    }

    /**
     * The first screen's words before its settings link ({@code [0]}) and after it.
     *
     * @param receives {@link #receivesWords}, where it is said; else empty
     */
    public String[] firstWords(String name, String running, String asking, String receives) {
        String question = t(running == null ? "text" : "text.more", "purposes", asking);
        String before = running == null
                ? "" : t("notice.text", "name", name, "purposes", running) + " ";
        String[] withdraw = splitAt("text.withdraw", "button");
        String said = receives.isEmpty() ? "" : receives + " ";
        return new String[] {before + question + " " + said + withdraw[0], withdraw[1]};
    }

    /** The notice's sentence, and that information may be sold where it may. */
    public String noticeWords(String name, String purposes, boolean sale) {
        String text = t("notice.text", "name", name, "purposes", purposes);
        return sale ? text + " " + t("notice.sale") : text;
    }

    /** Which language to speak, from the app's languages and the phone's. */
    public static String pickLanguage(List<String> languages, List<String> visitor, String ruleId) {
        for (String raw : visitor) {
            String want = raw == null ? "" : raw.toLowerCase(Locale.ROOT);
            String primary = want.split("-", -1)[0];
            String mapped = null;
            if (primary.equals("zh")) {
                mapped = TRADITIONAL.matcher(want).find() ? "zh-hant" : "zh-hans";
            } else if (primary.equals("no") || primary.equals("nn")) {
                mapped = "nb";
            } else if (primary.equals("tl")) {
                mapped = "fil";
            }
            String hit = find(languages, want);
            if (hit == null) hit = find(languages, mapped);
            if (hit == null) {
                for (String l : languages) {
                    if (l.toLowerCase(Locale.ROOT).split("-", -1)[0].equals(primary)) {
                        hit = l;
                        break;
                    }
                }
            }
            if (hit != null) return hit;
        }
        if (ruleId.equals("br-opt-in")) return "pt-BR";
        if (ruleId.equals("ca-qc-opt-in")) return "fr";
        return languages.isEmpty() ? "en" : languages.get(0);
    }

    private static String find(List<String> languages, String code) {
        if (code == null) return null;
        for (String l : languages) {
            if (l.toLowerCase(Locale.ROOT).equals(code)) return l;
        }
        return null;
    }
}
