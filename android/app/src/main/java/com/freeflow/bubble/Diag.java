package com.freeflow.bubble;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** A short rolling log of what the bubble saw and decided — copy it from the app when something misbehaves. */
public final class Diag {
    private Diag() { }
    private static final ArrayDeque<String> lines = new ArrayDeque<>();
    private static final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
    private static String last;
    private static File file;

    public static synchronized void init(Context c) { if (file == null) file = new File(c.getFilesDir(), "diagnostics.txt"); }

    public static synchronized void log(String s) {
        if (s.equals(last)) return;   // skip identical repeats
        last = s;
        lines.addLast(fmt.format(new Date()) + "  " + s);
        while (lines.size() > 150) lines.removeFirst();
        save();
    }

    public static void error(String where, Throwable t) {
        StringBuilder sb = new StringBuilder("ERROR in ").append(where).append(": ").append(t);
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < Math.min(4, st.length); i++) sb.append("\n      at ").append(st[i]);
        log(sb.toString());
    }

    private static void save() {
        if (file == null) return;
        try (FileOutputStream o = new FileOutputStream(file)) {
            o.write(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    public static String read(Context c) {
        init(c);
        try {
            byte[] b = java.nio.file.Files.readAllBytes(file.toPath());
            return new String(b, StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }

    public static synchronized void clear(Context c) {
        init(c);
        lines.clear(); last = null;
        try { file.delete(); } catch (Exception ignored) { }
    }
}
