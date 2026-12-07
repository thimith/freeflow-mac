package com.freeflow.bubble;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Every question asked to the ask bubble, newest first, so you can revisit words later. */
final class AskHistory {
    private AskHistory() { }

    static final int MAX = 500;

    static final class Item {
        final long at;
        final String question, answer, context;
        final boolean translation;
        final String lang;
        final double weight;   // how often it comes up in lessons (1 = normal, "Show less" halves it)
        Item(long at, String q, String a, String c, boolean t, String l, double w) {
            this.at = at; question = q; answer = a; context = c; translation = t; lang = l; weight = w;
        }
    }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("ask_history", Context.MODE_PRIVATE); }

    static synchronized List<Item> all(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("items", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Item(o.optLong("at"), o.optString("q"), o.optString("a"), o.optString("c"), o.optBoolean("t"), o.optString("l"), o.optDouble("w", 1.0)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Adds a new entry (or fills in the context of the newest one if it's the same question). */
    static synchronized void save(Context c, String q, String a, String ctx, boolean translation) { save(c, q, a, ctx, translation, ""); }

    static synchronized void save(Context c, String q, String a, String ctx, boolean translation, String lang) {
        try {
            JSONArray old = new JSONArray(sp(c).getString("items", "[]"));
            JSONArray now = new JSONArray();
            int start = 0;
            if (old.length() > 0) {
                JSONObject first = old.getJSONObject(0);
                if (first.optString("q").equals(q) && first.optString("a").equals(a)
                        && System.currentTimeMillis() - first.optLong("at") < 60_000) start = 1;   // update, don't duplicate
            }
            now.put(new JSONObject().put("at", System.currentTimeMillis()).put("q", q).put("a", a)
                    .put("c", ctx == null ? "" : ctx).put("t", translation).put("l", lang == null ? "" : lang));
            for (int i = start; i < old.length() && now.length() < MAX; i++) now.put(old.get(i));
            sp(c).edit().putString("items", now.toString()).apply();
            Backup.soon(c);
        } catch (Exception ignored) { }
    }

    /** One entry as stored (for undo). */
    static synchronized JSONObject raw(Context c, long at) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("items", "[]"));
            for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optLong("at") == at) return new JSONObject(a.getJSONObject(i).toString());
        } catch (Exception ignored) { }
        return null;
    }

    static synchronized void delete(Context c, long at) {
        try {
            JSONArray old = new JSONArray(sp(c).getString("items", "[]"));
            JSONArray now = new JSONArray();
            for (int i = 0; i < old.length(); i++) if (old.getJSONObject(i).optLong("at") != at) now.put(old.get(i));
            sp(c).edit().putString("items", now.toString()).apply();
            Backup.soon(c);
        } catch (Exception ignored) { }
    }

    /** Replace a word's two sides (clean-up). */
    static synchronized void update(Context c, long at, String q, String a) {
        try {
            JSONArray arr = new JSONArray(sp(c).getString("items", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (o.optLong("at") == at) { o.put("q", q); o.put("a", a); break; }
            }
            sp(c).edit().putString("items", arr.toString()).apply();
            Backup.soon(c);
        } catch (Exception ignored) { }
    }

    /** Replace the examples/meaning saved with a word. */
    static synchronized void setContext(Context c, long at, String ctx) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("items", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optLong("at") == at) { o.put("c", ctx); break; }
            }
            sp(c).edit().putString("items", a.toString()).apply();
            Backup.soon(c);
        } catch (Exception ignored) { }
    }

    /** "Show less": store a word's new lesson weight. */
    static synchronized void setWeight(Context c, long at, double w) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("items", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optLong("at") == at) { o.put("w", w); break; }
            }
            sp(c).edit().putString("items", a.toString()).apply();
            Backup.soon(c);
        } catch (Exception ignored) { }
    }

    /** Remove the newest entry if it's this question/answer (used by "Do not save"). */
    static synchronized void deleteNewest(Context c, String q, String a) {
        try {
            JSONArray old = new JSONArray(sp(c).getString("items", "[]"));
            if (old.length() == 0) return;
            JSONObject first = old.getJSONObject(0);
            if (!first.optString("q").equals(q) || !first.optString("a").equals(a)) return;
            JSONArray now = new JSONArray();
            for (int i = 1; i < old.length(); i++) now.put(old.get(i));
            sp(c).edit().putString("items", now.toString()).apply();
            Backup.soon(c);
        } catch (Exception ignored) { }
    }

    static synchronized void clear(Context c) { sp(c).edit().remove("items").apply(); Backup.soon(c); }

    /** Add restored words (skips ones already here), newest first. Returns how many were added. */
    static synchronized int merge(Context c, JSONArray incoming) {
        try {
            JSONArray cur = new JSONArray(sp(c).getString("items", "[]"));
            java.util.Set<String> have = new java.util.HashSet<>();
            java.util.List<JSONObject> all = new java.util.ArrayList<>();
            for (int i = 0; i < cur.length(); i++) {
                JSONObject o = cur.getJSONObject(i);
                have.add(o.optString("q").toLowerCase(java.util.Locale.ROOT) + "|" + o.optString("a").toLowerCase(java.util.Locale.ROOT));
                all.add(o);
            }
            int added = 0;
            for (int i = 0; i < incoming.length(); i++) {
                JSONObject o = incoming.getJSONObject(i);
                String k = o.optString("q").toLowerCase(java.util.Locale.ROOT) + "|" + o.optString("a").toLowerCase(java.util.Locale.ROOT);
                if (have.add(k)) { all.add(o); added++; }
            }
            all.sort((x, y) -> Long.compare(y.optLong("at"), x.optLong("at")));
            JSONArray now = new JSONArray();
            for (int i = 0; i < all.size() && i < MAX; i++) now.put(all.get(i));
            sp(c).edit().putString("items", now.toString()).apply();
            Backup.soon(c);
            return added;
        } catch (Exception e) { return 0; }
    }
}
