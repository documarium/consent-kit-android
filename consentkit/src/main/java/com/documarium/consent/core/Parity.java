package com.documarium.consent.core;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The data the kit reads from the parity file at run time: its screens, rows and strict rule. */
public final class Parity {
    public static final class Element {
        public final String element;
        public final List<String> keys;
        public final String when;

        Element(String element, List<String> keys, String when) {
            this.element = element;
            this.keys = keys;
            this.when = when;
        }

        public String id() {
            return element + "#" + (keys.isEmpty() ? "" : keys.get(0));
        }
    }

    public static final class Button {
        public final String key;
        public final String action;

        Button(String key, String action) {
            this.key = key;
            this.action = action;
        }
    }

    public final Rule strictRule;
    private final JSONObject screens = new JSONObject();
    private final JSONObject rows;

    public Parity(String json) {
        try {
            JSONObject o = new JSONObject(json);
            strictRule = Rule.fromJson(o.getJSONObject("strictRule"));
            if (strictRule == null) throw new IllegalStateException("parity: no strict rule");
            JSONArray list = o.getJSONArray("screens");
            for (int i = 0; i < list.length(); i++) {
                JSONObject s = list.getJSONObject(i);
                screens.put(s.getString("id"), s.getJSONArray("elements"));
            }
            rows = o.getJSONObject("rows");
        } catch (JSONException e) {
            throw new IllegalStateException("parity file unreadable", e);
        }
    }

    public List<Element> screen(String id) {
        JSONArray a = screens.optJSONArray(id);
        List<Element> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject e = a.optJSONObject(i);
            JSONArray k = e.optJSONArray("keys");
            List<String> keys = new ArrayList<>();
            for (int j = 0; k != null && j < k.length(); j++) keys.add(k.optString(j));
            out.add(new Element(e.optString("element"), keys, e.optString("when")));
        }
        return out;
    }

    public List<Button> row(String screen) {
        JSONArray a = rows.optJSONArray(screen);
        List<Button> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject b = a.optJSONObject(i);
            out.add(new Button(b.optString("key"), b.optString("action")));
        }
        return out;
    }
}
