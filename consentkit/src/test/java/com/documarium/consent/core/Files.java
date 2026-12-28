package com.documarium.consent.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import org.json.JSONException;
import org.json.JSONObject;

/** The files the tests read, from the repository's root and the test resources. */
final class Files {
    private Files() {}

    static String text(String path) {
        try {
            return new String(java.nio.file.Files.readAllBytes(Paths.get(path)),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    static JSONObject json(String path) {
        try {
            return new JSONObject(text(path));
        } catch (JSONException e) {
            throw new AssertionError(path, e);
        }
    }

    static String resource(String name) {
        return text("src/test/resources/" + name);
    }
}
