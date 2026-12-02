package com.freeflow.bubble;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import org.json.JSONObject;

/**
 * Settings Thierry can change for everyone without a new version: edit remote/android.json on GitHub,
 * phones pick it up next time FreeFlow opens (checked at most every few hours). Anything missing → built-in value.
 */
public final class Remote {
    private Remote() { }

    static final String URL = "https://raw.githubusercontent.com/thimith/freeflow-mac/main/remote/android.json";
    private static final long EVERY_MS = 3L * 60 * 60 * 1000;
    private static JSONObject cache;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("remote", Context.MODE_PRIVATE); }

    /** Fetch in the background if it's been a while. Safe to call often. */
    public static void refresh(Context c) {
        final Context app = c.getApplicationContext();
        long last = sp(app).getLong("at", 0);
        if (System.currentTimeMillis() - last < EVERY_MS) return;
        new Thread(() -> {
            try {
                HttpURLConnection h = (HttpURLConnection) new URL(URL + "?t=" + System.currentTimeMillis() / 60000).openConnection();
                h.setConnectTimeout(8000);
                h.setReadTimeout(8000);
                if (h.getResponseCode() != 200) return;
                String body = read(h.getInputStream());
                new JSONObject(body);   // only keep it if it's valid
                sp(app).edit().putString("json", body).putLong("at", System.currentTimeMillis()).apply();
                synchronized (Remote.class) { cache = null; }
                Diag.log("remote settings updated");
            } catch (Exception e) { Diag.log("remote settings: " + e.getMessage()); }
        }).start();
    }

    private static synchronized JSONObject json(Context c) {
        if (cache == null) {
            try { cache = new JSONObject(sp(c.getApplicationContext()).getString("json", "{}")); }
            catch (Exception e) { cache = new JSONObject(); }
        }
        return cache;
    }

    public static String str(Context c, String key, String def) {
        String v = json(c).optString(key, "");
        return v.isEmpty() ? def : v;
    }

    /** A text that can be given per language: {"en": "...", "fr": "...", "es": "..."} or a plain string. */
    public static String text(Context c, String key, String def) {
        JSONObject j = json(c);
        Object v = j.opt(key);
        if (v instanceof String && !((String) v).isEmpty()) return (String) v;
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            String lang = Locale.getDefault().getLanguage();
            String s = o.optString(lang, o.optString("en", ""));
            if (!s.isEmpty()) return s;
        }
        return def;
    }

    static String read(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close();
        return b.toString("UTF-8");
    }
}
