package com.documarium.consent;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.LocaleList;
import android.os.Looper;
import android.util.AtomicFile;
import android.util.Log;
import com.documarium.consent.core.Engine;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** What the phone gives the engine: one private file, two requests, the clock and its languages. */
final class AndroidHost implements Engine.Host {
    static final String TAG = "ConsentKit";
    /** The starting file the developer adds to the app's assets. */
    static final String STARTING_FILE = "consent-start.json";
    private static final String STATE_FILE = "consentkit.json";
    private static final int CONNECT_MS = 5_000;
    private static final int READ_MS = 10_000;
    private static final int ANSWER_MAX = 1 << 20;

    private final Context context;
    private final String base;
    private final AtomicFile state;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newSingleThreadExecutor(run -> {
        Thread t = new Thread(run, "consentkit");
        t.setDaemon(true);
        return t;
    });

    AndroidHost(Context context, String base) {
        this.context = context;
        this.base = base;
        // Not backed up: a new phone asks again, and the consent ID stays on this one.
        this.state = new AtomicFile(new File(context.getNoBackupFilesDir(), STATE_FILE));
    }

    String asset(String name) {
        try (InputStream in = context.getAssets().open(name)) {
            return read(in);
        } catch (IOException e) {
            return null;
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) != -1; ) {
            out.write(buffer, 0, n);
            if (out.size() > ANSWER_MAX) throw new IOException("too large");
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    @Override
    public long now() {
        return System.currentTimeMillis();
    }

    @Override
    public String load() {
        try {
            return new String(state.readFully(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public void save(String text) {
        FileOutputStream out = null;
        try {
            out = state.startWrite();
            out.write(text.getBytes(StandardCharsets.UTF_8));
            state.finishWrite(out);
        } catch (IOException e) {
            if (out != null) state.failWrite(out);
            Log.w(TAG, "The choice could not be saved.");
        }
    }

    @Override
    public String startingFile() {
        return asset(STARTING_FILE);
    }

    @Override
    public void get(String path, Engine.Response response) {
        send(path, null, response);
    }

    @Override
    public void post(String path, String json, Engine.Response response) {
        send(path, json, response);
    }

    private void send(String path, String json, Engine.Response response) {
        network.execute(() -> {
            int status = 0;
            String body = null;
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(base + path).openConnection();
                c.setConnectTimeout(CONNECT_MS);
                c.setReadTimeout(READ_MS);
                c.setUseCaches(false);
                c.setInstanceFollowRedirects(false);
                // The phone's own would name its model and system version.
                c.setRequestProperty("User-Agent", "ConsentKit/" + ConsentKit.VERSION);
                if (json != null) {
                    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                    c.setRequestMethod("POST");
                    c.setRequestProperty("Content-Type", "application/json");
                    c.setDoOutput(true);
                    c.setFixedLengthStreamingMode(bytes.length);
                    try (OutputStream out = c.getOutputStream()) {
                        out.write(bytes);
                    }
                }
                status = c.getResponseCode();
                if (status == 200) {
                    try (InputStream in = c.getInputStream()) {
                        body = read(in);
                    }
                }
            } catch (IOException | RuntimeException e) {
                // No connection, or one that broke: asked again later.
                if (body == null && status == 200) status = 0;
            } finally {
                if (c != null) c.disconnect();
            }
            final int s = status;
            final String b = body;
            main.post(() -> response.done(s, b));
        });
    }

    @Override
    public void after(long millis, Runnable run) {
        main.postDelayed(run, millis);
    }

    @Override
    public String newId() {
        return UUID.randomUUID().toString();
    }

    @Override
    @SuppressWarnings("deprecation")
    public List<String> languages() {
        List<String> out = new ArrayList<>();
        LocaleList list = context.getResources().getConfiguration().getLocales();
        for (int i = 0; i < list.size(); i++) out.add(list.get(i).toLanguageTag());
        return out;
    }

    @Override
    public boolean trialCopy() {
        return (context.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    @Override
    public String appVersion() {
        try {
            return context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    @Override
    public void log(String message) {
        Log.w(TAG, message);
    }
}
