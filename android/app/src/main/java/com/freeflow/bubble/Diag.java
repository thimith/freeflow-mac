package com.freeflow.bubble;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * A short rolling log of what the bubble saw and decided — copy it from the app when something misbehaves.
 * It lives in a file, survives crashes and restarts (the old lines are loaded back on start), and records
 * every crash in full just before the app dies. Writes are batched every few seconds to save battery.
 */
public final class Diag {
    private Diag() { }
    private static final int MAX = 400;
    private static final ArrayDeque<String> lines = new ArrayDeque<>();
    private static final SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);
    private static String last;
    private static File file;
    private static Context app;
    private static boolean dirty;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Runnable flushSoon = () -> new Thread(Diag::flush, "diag-save").start();

    public static synchronized void init(Context c) {
        if (file != null) return;
        app = c.getApplicationContext();
        file = new File(app.getFilesDir(), "diagnostics.txt");
        // keep what was there before this start (that's where the clue to a crash is)
        try {
            if (file.exists()) {
                String old = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                for (String l : old.split("\n")) if (!l.isEmpty()) lines.addLast(l);
                while (lines.size() > MAX) lines.removeFirst();
            }
        } catch (Exception ignored) { }
        android.content.SharedPreferences sp = app.getSharedPreferences("diag", Context.MODE_PRIVATE);
        String why = sp.getBoolean("crashed", false) ? "after a crash"
                : SystemClock.elapsedRealtime() < 5 * 60_000L ? "after phone restart" : "app was restarted";
        sp.edit().putBoolean("crashed", false).apply();
        add("── YaVoz started (" + why + ")");
        installCrashCatcher();
    }

    /** Last words: write the whole crash to the log (synchronously), then let Android handle it as usual. */
    private static void installCrashCatcher() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((th, t) -> {
            try {
                StringBuilder sb = new StringBuilder("CRASH on ").append(th.getName()).append(": ").append(t);
                appendStack(sb, t, 25);
                Throwable cause = t.getCause();
                for (int k = 0; cause != null && k < 3; k++, cause = cause.getCause()) {
                    sb.append("\n      caused by ").append(cause);
                    appendStack(sb, cause, 10);
                }
                synchronized (Diag.class) { add(sb.toString()); }
                flush();
                if (app != null) app.getSharedPreferences("diag", Context.MODE_PRIVATE).edit().putBoolean("crashed", true).commit();
            } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(th, t);
        });
    }

    private static void appendStack(StringBuilder sb, Throwable t, int max) {
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < Math.min(max, st.length); i++) sb.append("\n      at ").append(st[i]);
    }

    public static synchronized void log(String s) {
        if (s.equals(last)) return;   // skip identical repeats
        add(s);
    }

    private static void add(String s) {
        last = s;
        lines.addLast(fmt.format(new Date()) + "  " + s);
        while (lines.size() > MAX) lines.removeFirst();
        if (!dirty) { dirty = true; H.postDelayed(flushSoon, 3000); }
    }

    public static void error(String where, Throwable t) {
        StringBuilder sb = new StringBuilder("ERROR in ").append(where).append(": ").append(t);
        appendStack(sb, t, 6);
        log(sb.toString());
    }

    /** Write the log to its file now. */
    public static void flush() {
        String text;
        synchronized (Diag.class) {
            if (file == null) return;
            dirty = false;
            H.removeCallbacks(flushSoon);
            text = String.join("\n", lines);
        }
        synchronized (H) {   // one writer at a time
            try (FileOutputStream o = new FileOutputStream(file)) {
                o.write(text.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) { }
        }
    }

    public static String read(Context c) {
        init(c);
        synchronized (Diag.class) { return String.join("\n", lines); }
    }

    public static synchronized void clear(Context c) {
        init(c);
        lines.clear(); last = null;
        dirty = false;
        H.removeCallbacks(flushSoon);
        try { file.delete(); } catch (Exception ignored) { }
    }
}
