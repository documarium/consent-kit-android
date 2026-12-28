package com.documarium.consent.core;

import java.util.Locale;

/** An address becomes a link only when it is a plain {@code https:} one, with no name or password. */
public final class Links {
    private Links() {}

    public static String safe(String url) {
        if (url == null || !url.toLowerCase(Locale.ROOT).startsWith("https://")) return null;
        String rest = url.substring("https://".length());
        int end = rest.length();
        for (char stop : new char[] {'/', '?', '#', '\\'}) {
            int at = rest.indexOf(stop);
            if (at >= 0 && at < end) end = at;
        }
        String authority = rest.substring(0, end);
        if (authority.isEmpty() || authority.contains("@")) return null;
        for (int i = 0; i < url.length(); i++) {
            if (url.charAt(i) <= ' ') return null;
        }
        return url;
    }
}
