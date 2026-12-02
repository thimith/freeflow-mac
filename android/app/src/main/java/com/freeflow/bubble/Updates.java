package com.freeflow.bubble;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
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
    private static final long EVERY_MS = 6L * 60 * 60 * 1000;

    public static final class Available {
        public final String version, apkUrl;
        public final int code;
        Available(String version, int code, String apkUrl) { this.version = version; this.code = code; this.apkUrl = apkUrl; }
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
                    for (int i = 0; i < rs.length(); i++) {
                        JSONObject r = rs.getJSONObject(i);
                        String tag = r.optString("tag_name");
                        if (!tag.startsWith("android-v") || r.optBoolean("draft") || r.optBoolean("prerelease")) continue;
                        String ver = tag.substring("android-v".length());
                        int code;
                        try { code = Integer.parseInt(ver.substring(ver.lastIndexOf('.') + 1)); } catch (Exception e) { continue; }
                        if (code <= mine) continue;
                        JSONArray as = r.optJSONArray("assets");
                        if (as == null) continue;
                        for (int k = 0; k < as.length(); k++) {
                            JSONObject a = as.getJSONObject(k);
                            if (a.optString("name").endsWith(".apk")) {
                                if (found == null || code > found.code) found = new Available(ver, code, a.optString("browser_download_url"));
                            }
                        }
                    }
                }
            } catch (Exception e) { Diag.log("update check: " + e.getMessage()); }
            cb.done(found);
        }).start();
    }

    /** From the bubble service, at most every few hours: a quiet notification when there's a new version. */
    public static void checkAndNotify(Context ctx) {
        final Context c = ctx.getApplicationContext();
        android.content.SharedPreferences sp = c.getSharedPreferences("updates", Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - sp.getLong("at", 0) < EVERY_MS) return;
        sp.edit().putLong("at", System.currentTimeMillis()).apply();
        check(c, a -> {
            if (a == null || sp.getInt("notified", 0) >= a.code) return;
            sp.edit().putInt("notified", a.code).apply();
            try {
                NotificationManager nm = c.getSystemService(NotificationManager.class);
                if (nm.getNotificationChannel("updates") == null)
                    nm.createNotificationChannel(new NotificationChannel("updates", L.t("Updates"), NotificationManager.IMPORTANCE_DEFAULT));
                PendingIntent open = PendingIntent.getActivity(c, 7, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                Notification n = new Notification.Builder(c, "updates")
                        .setSmallIcon(android.R.drawable.stat_sys_download_done)
                        .setContentTitle(L.t("FreeFlow update available") + " · v" + a.version)
                        .setContentText(L.t("Tap to install it"))
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build();
                nm.notify(77, n);
            } catch (Exception e) { Diag.log("update notification: " + e.getMessage()); }
        });
    }

    public interface Progress { void step(String msg); }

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
                    try (InputStream in = h.getInputStream(); OutputStream out = s.openWrite("update.apk", 0, -1)) {
                        byte[] buf = new byte[65536];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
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
