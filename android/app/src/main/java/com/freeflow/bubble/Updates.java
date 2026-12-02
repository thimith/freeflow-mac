package com.freeflow.bubble;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** "Update available": checks GitHub releases, downloads the new APK and hands it to Android's installer. */
public final class Updates {
    private Updates() { }

    static final String RELEASES = "https://api.github.com/repos/thimith/freeflow-mac/releases?per_page=30";
    private static final long CHECK_MS = 2L * 60 * 60 * 1000;       // the bubble asks GitHub at most every 2 h
    private static final long CARD_EVERY_MS = 3L * 24 * 60 * 60 * 1000;  // shown once, then quiet for 3 days (ignored or "Later")

    public static final class Available {
        public final String version, apkUrl;
        public final int code;
        public final long size;   // bytes, 0 = unknown
        Available(String version, int code, String apkUrl, long size) { this.version = version; this.code = code; this.apkUrl = apkUrl; this.size = size; }
    }

    public interface Callback { void done(Available a); }

    static int currentCode(Context c) {
        try { return (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); }
        catch (Exception e) { return Integer.MAX_VALUE; }
    }

    /** Looks for a newer android-v… release. Calls back on a background thread (null = up to date / offline). */
    public static void check(Context ctx, Callback cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            Available found = null;
            try {
                HttpURLConnection h = (HttpURLConnection) new URL(RELEASES).openConnection();
                h.setRequestProperty("Accept", "application/vnd.github+json");
                h.setConnectTimeout(8000);
                h.setReadTimeout(10000);
                if (h.getResponseCode() == 200) {
                    JSONArray rs = new JSONArray(Remote.read(h.getInputStream()));
                    int mine = currentCode(c);
                    boolean beta = new Prefs(c).betaUpdates();
                    for (int i = 0; i < rs.length(); i++) {
                        JSONObject r = rs.getJSONObject(i);
                        String tag = r.optString("tag_name");
                        boolean isBeta = tag.startsWith("android-beta-v");
                        if (r.optBoolean("draft")) continue;
                        if (isBeta ? !beta : (!tag.startsWith("android-v") || r.optBoolean("prerelease"))) continue;
                        String ver = tag.substring(isBeta ? "android-beta-v".length() : "android-v".length());
                        int code;
                        try { code = Integer.parseInt(ver.substring(ver.lastIndexOf('.') + 1)); } catch (Exception e) { continue; }
                        // "1.00.44" = version 1.00, build 44 → show "1.00"
                        if (ver.matches("\\d+\\.\\d{2}\\.\\d+")) ver = ver.substring(0, ver.lastIndexOf('.'));
                        if (isBeta) ver += " beta";
                        if (code <= mine) continue;
                        JSONArray as = r.optJSONArray("assets");
                        if (as == null) continue;
                        for (int k = 0; k < as.length(); k++) {
                            JSONObject a = as.getJSONObject(k);
                            if (a.optString("name").endsWith(".apk")) {
                                if (found == null || code > found.code) found = new Available(ver, code, a.optString("browser_download_url"), a.optLong("size", 0));
                            }
                        }
                    }
                }
            } catch (Exception e) { Diag.log("update check: " + e.getMessage()); }
            cb.done(found);
        }).start();
    }

    private static android.content.SharedPreferences sp(Context c) { return c.getSharedPreferences("updates", Context.MODE_PRIVATE); }

    /** From the bubble: ask GitHub at most every 2 hours; remember what it found. */
    public static void checkInBackground(Context ctx, Callback cb) {
        final Context c = ctx.getApplicationContext();
        android.content.SharedPreferences sp = sp(c);
        if (System.currentTimeMillis() - sp.getLong("at", 0) < CHECK_MS) return;
        sp.edit().putLong("at", System.currentTimeMillis()).apply();
        check(c, a -> { remember(c, a); cb.done(a); });
    }

    static void remember(Context c, Available a) {
        if (a == null) return;
        sp(c).edit().putInt("code", a.code).putString("ver", a.version).putString("url", a.apkUrl).putLong("size", a.size).apply();
    }

    /** Forget a remembered update (e.g. after switching beta updates on/off). */
    static void clearPending(Context c) { sp(c).edit().remove("code").remove("ver").remove("url").remove("size").apply(); }

    /** A newer version found earlier (null if none / already installed). */
    public static Available pending(Context c) {
        android.content.SharedPreferences sp = sp(c);
        int code = sp.getInt("code", 0);
        if (code <= currentCode(c)) return null;
        return new Available(sp.getString("ver", "?"), code, sp.getString("url", ""), sp.getLong("size", 0));
    }

    /** Not snoozed with "Later", and not shown in the last couple of hours. */
    public static boolean shouldShowCard(Context c, Available a) {
        android.content.SharedPreferences sp = sp(c);
        long now = System.currentTimeMillis();
        return now >= sp.getLong("snoozeUntil", 0) && now - sp.getLong("cardAt", 0) > CARD_EVERY_MS;
    }

    public static void cardShown(Context c) { sp(c).edit().putLong("cardAt", System.currentTimeMillis()).apply(); }
    public static void later(Context c) { sp(c).edit().putLong("snoozeUntil", System.currentTimeMillis() + CARD_EVERY_MS).apply(); }

    public interface Progress {
        void step(String msg);
        /** Bytes downloaded so far out of total (total 0 = unknown). */
        default void bytes(long done, long total) { }
    }

    /** "4.2 MB" */
    public static String mb(long b) {
        return String.format(java.util.Locale.ROOT, "%.1f MB", b / 1048576.0);
    }

    /** Downloads the APK straight into an Android install session; Android then shows "Update this app?". */
    public static void install(Context ctx, Available a, Progress p) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                p.step(L.t("Downloading…"));
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(c.getPackageName());
                int id = pi.createSession(params);
                try (PackageInstaller.Session s = pi.openSession(id)) {
                    HttpURLConnection h = (HttpURLConnection) new URL(a.apkUrl).openConnection();
                    h.setInstanceFollowRedirects(true);
                    h.setConnectTimeout(10000);
                    h.setReadTimeout(30000);
                    long total = h.getContentLengthLong();
                    if (total <= 0) total = a.size;
                    try (InputStream in = h.getInputStream(); OutputStream out = s.openWrite("update.apk", 0, -1)) {
                        byte[] buf = new byte[65536];
                        int n;
                        long done = 0, lastTell = 0;
                        p.bytes(0, total);
                        while ((n = in.read(buf)) > 0) {
                            out.write(buf, 0, n);
                            done += n;
                            long now = System.currentTimeMillis();
                            if (now - lastTell > 100) { lastTell = now; p.bytes(done, total); }
                        }
                        p.bytes(done, total);
                        s.fsync(out);
                    }
                    Intent done = new Intent(c, UpdateReceiver.class);
                    PendingIntent pend = PendingIntent.getBroadcast(c, id, done, PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                    s.commit(pend.getIntentSender());
                }
                p.step(null);
            } catch (Exception e) {
                Diag.error("update install", e);
                p.step(L.t("Couldn't download the update — check your connection and try again"));
            }
        }).start();
    }
}
