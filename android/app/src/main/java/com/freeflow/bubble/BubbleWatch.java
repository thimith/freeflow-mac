package com.freeflow.bubble;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;

/**
 * "Bubble is off" alert. Android (Samsung especially) can switch an accessibility service off after crashes,
 * and no app may switch it back on by itself. So we check after a phone restart, every ~15 min in the
 * background and whenever YaVoz opens; if it was on before and now isn't, one quiet notification
 * takes you straight to the switch. It goes away by itself once the bubble is back.
 */
public final class BubbleWatch {
    private BubbleWatch() { }
    static final String CHANNEL = "bubble_status";
    private static final int NOTIF_ID = 4711;
    private static final int JOB_PERIODIC = 4711, JOB_BOOT = 4712;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("watch", Context.MODE_PRIVATE); }

    static boolean serviceOn(Context c) {
        if (FlowService.instance != null) return true;
        String enabled = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName me = new ComponentName(c, FlowService.class);
        return enabled.contains(me.flattenToString()) || enabled.contains(me.flattenToShortString());
    }

    /** The bubble's service just started: remember it was on, and clear any alert. */
    static void serviceStarted(Context c) {
        sp(c).edit().putBoolean("wasOn", true).putBoolean("alerted", false).apply();
        cancel(c);
    }

    static void check(Context c) {
        if (serviceOn(c)) { sp(c).edit().putBoolean("wasOn", true).putBoolean("alerted", false).apply(); cancel(c); return; }
        SharedPreferences s = sp(c);
        if (!s.getBoolean("wasOn", false)) return;   // never set up: nothing to warn about
        if (s.getBoolean("alerted", false)) return;   // once per "off"
        s.edit().putBoolean("alerted", true).apply();
        Diag.log("bubble service is off → " + (new Prefs(c).offAlert() ? "alert shown" : "alert switched off in settings"));
        if (new Prefs(c).offAlert()) notifyOff(c);
    }

    private static void notifyOff(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, L.t("Bubble status"), NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_warning)
                .setContentTitle(L.t("Bubble is off"))
                .setContentText(L.t("Android switched it off. Tap to turn it back on."))
                .setContentIntent(PendingIntent.getActivity(c, 0, settingsIntent(c),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build();
        try { nm.notify(NOTIF_ID, n); } catch (Exception e) { Diag.error("off alert", e); }
    }

    /** Accessibility settings, pointed at YaVoz where the phone supports it. */
    static Intent settingsIntent(Context c) {
        Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        String key = new ComponentName(c, FlowService.class).flattenToString();
        Bundle args = new Bundle();
        args.putString(":settings:fragment_args_key", key);
        i.putExtra(":settings:fragment_args_key", key);
        i.putExtra(":settings:show_fragment_args", args);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    static void cancel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(NOTIF_ID);
    }

    /** The background check, every ~15 min (Android's minimum; it batches these with other work). */
    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null || js.getPendingJob(JOB_PERIODIC) != null) return;
        js.schedule(new JobInfo.Builder(JOB_PERIODIC, new ComponentName(c, Job.class))
                .setPeriodic(15 * 60_000L)
                .setPersisted(true)
                .build());
    }

    /** After a restart, give Android a minute or two to start the bubble before checking. */
    private static void scheduleAfterBoot(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null) return;
        js.schedule(new JobInfo.Builder(JOB_BOOT, new ComponentName(c, Job.class))
                .setMinimumLatency(90_000L)
                .setOverrideDeadline(5 * 60_000L)
                .build());
    }

    public static final class Job extends JobService {
        @Override public boolean onStartJob(JobParameters p) {
            try { check(this); } catch (Throwable t) { Diag.error("watch", t); }
            return false;
        }
        @Override public boolean onStopJob(JobParameters p) { return false; }
    }

    public static final class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
            Diag.log(Intent.ACTION_BOOT_COMPLETED.equals(a) ? "phone restarted" : "app updated");
            try { schedule(c); scheduleAfterBoot(c); } catch (Throwable t) { Diag.error("boot", t); }
        }
    }
}
