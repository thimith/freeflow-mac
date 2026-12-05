package com.freeflow.bubble;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Keeps a copy of your saved words in Downloads/VoxFlow so they survive uninstalling the app,
 * and reads it back with "Restore from backup".
 */
final class Backup {
    private Backup() { }

    static final String NAME = "VoxFlow words backup.csv";
    private static final Object LOCK = new Object();
    private static final android.os.Handler H = new android.os.Handler(android.os.Looper.getMainLooper());
    private static Runnable pending;

    /** Called after every change; writes a moment later (several quick changes → one write). */
    static void soon(Context ctx) {
        final Context c = ctx.getApplicationContext();
        H.post(() -> {
            if (pending != null) H.removeCallbacks(pending);
            pending = () -> new Thread(() -> write(c)).start();
            H.postDelayed(pending, 1500);
        });
    }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("backup", Context.MODE_PRIVATE); }

    static void write(Context c) {
        synchronized (LOCK) {
            try {
                String csv = toCsv(c);
                Uri uri = null;
                String saved = sp(c).getString("uri", null);
                if (saved != null) uri = Uri.parse(saved);
                OutputStream o = null;
                if (uri != null) {
                    try { o = c.getContentResolver().openOutputStream(uri, "wt"); } catch (Exception gone) { o = null; }
                }
                if (o == null) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.MediaColumns.DISPLAY_NAME, NAME);
                    cv.put(MediaStore.MediaColumns.MIME_TYPE, "text/csv");
                    cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/VoxFlow");
                    uri = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri == null) return;
                    sp(c).edit().putString("uri", uri.toString()).apply();
                    o = c.getContentResolver().openOutputStream(uri, "wt");
                }
                try (OutputStream out = o) { out.write(csv.getBytes(StandardCharsets.UTF_8)); }
            } catch (Exception e) {
                Diag.error("backup", e);
            }
        }
    }

    private static final String[] COLS = {"What I said", "Translation", "Extras", "Language", "Weight", "Saved", "Kind"};

    static String toCsv(Context c) {
        StringBuilder b = new StringBuilder("﻿");
        for (int i = 0; i < COLS.length; i++) { if (i > 0) b.append(','); b.append(q(COLS[i])); }
        b.append("\r\n");
        for (AskHistory.Item it : AskHistory.all(c)) {
            b.append(q(it.question)).append(',').append(q(it.answer)).append(',').append(q(it.context)).append(',')
                    .append(q(it.lang)).append(',').append(q(String.valueOf(it.weight))).append(',')
                    .append(q(String.valueOf(it.at))).append(',').append(q(it.translation ? "translation" : "answer")).append("\r\n");
        }
        return b.toString();
    }

    private static String q(String v) { return "\"" + (v == null ? "" : v.replace("\"", "\"\"")) + "\""; }

    /** Read a backup (or an Export) file and add its words back. Returns how many were added. */
    static int restore(Context c, Uri uri) throws Exception {
        String text;
        try (InputStream in = c.getContentResolver().openInputStream(uri);
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
            text = sb.toString();
        }
        if (text.startsWith("﻿")) text = text.substring(1);
        List<List<String>> rows = parse(text);
        if (rows.isEmpty()) return 0;
        List<String> head = rows.get(0);
        boolean full = head.size() >= 7;   // our backup; otherwise an Export (said, translation, neutral)
        JSONArray items = new JSONArray();
        long base = System.currentTimeMillis();
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() < 2 || row.get(1).trim().isEmpty()) continue;
            JSONObject o = new JSONObject();
            o.put("q", row.get(0));
            o.put("a", row.get(1));
            if (full) {
                o.put("c", row.get(2));
                o.put("l", row.get(3));
                try { o.put("w", Double.parseDouble(row.get(4))); } catch (Exception e) { o.put("w", 1.0); }
                try { o.put("at", Long.parseLong(row.get(5))); } catch (Exception e) { o.put("at", base - i); }
                o.put("t", !"answer".equals(row.get(6)));
            } else {
                o.put("c", row.size() > 2 && !row.get(2).isEmpty() ? "= " + row.get(2) : "");
                o.put("at", base - i);
                o.put("t", true);
            }
            items.put(o);
        }
        return AskHistory.merge(c, items);
    }

    /** CSV with quotes, doubled quotes and line breaks inside quotes. */
    static List<List<String>> parse(String s) {
        List<List<String>> out = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder f = new StringBuilder();
        boolean inQ = false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (inQ) {
                if (ch == '"') {
                    if (i + 1 < s.length() && s.charAt(i + 1) == '"') { f.append('"'); i++; }
                    else inQ = false;
                } else f.append(ch);
            } else if (ch == '"') inQ = true;
            else if (ch == ',') { row.add(f.toString()); f.setLength(0); }
            else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < s.length() && s.charAt(i + 1) == '\n') i++;
                row.add(f.toString()); f.setLength(0);
                if (!(row.size() == 1 && row.get(0).isEmpty())) out.add(row);
                row = new ArrayList<>();
            } else f.append(ch);
        }
        if (f.length() > 0 || !row.isEmpty()) { row.add(f.toString()); out.add(row); }
        return out;
    }
}
