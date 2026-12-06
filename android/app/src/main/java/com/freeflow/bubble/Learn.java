package com.freeflow.bubble;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * General learning beyond your own words: Discover (daily packs of new words) and Grammar
 * (a small daily lesson + the real mistakes you made when speaking).
 */
final class Learn {
    private Learn() { }

    static final String[] LEVELS = {"A1", "A2", "B1", "B2", "C1"};

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("learn", Context.MODE_PRIVATE); }

    static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    // ═════════════ Discover ═════════════

    static final class NewWord {
        final String id, local, neutral, meaning, example, exampleTr;
        double weight;
        NewWord(String id, String local, String neutral, String meaning, String ex, String exTr, double w) {
            this.id = id; this.local = local; this.neutral = neutral; this.meaning = meaning; example = ex; exampleTr = exTr; weight = w;
        }
        JSONObject json() throws Exception {
            return new JSONObject().put("id", id).put("l", local).put("n", neutral).put("m", meaning).put("e", example).put("et", exampleTr).put("w", weight);
        }
        static NewWord of(JSONObject o) {
            return new NewWord(o.optString("id"), o.optString("l"), o.optString("n"), o.optString("m"), o.optString("e"), o.optString("et"), o.optDouble("w", 1.0));
        }
    }

    /** Today's pack (may be empty until generated). */
    static synchronized List<NewWord> pack(Context c) {
        List<NewWord> out = new ArrayList<>();
        if (!today().equals(sp(c).getString("packDate", ""))) return out;
        try {
            JSONArray a = new JSONArray(sp(c).getString("pack", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(NewWord.of(a.getJSONObject(i)));
        } catch (Exception ignored) { }
        return out;
    }

    static synchronized int packPos(Context c) { return sp(c).getInt("packPos", 0); }
    static synchronized void packPos(Context c, int p) { sp(c).edit().putInt("packPos", p).apply(); }

    /** New words you've seen and neither kept nor marked known — they join the mixed quiz as "New". */
    static synchronized List<NewWord> pool(Context c) {
        List<NewWord> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("pool", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(NewWord.of(a.getJSONObject(i)));
        } catch (Exception ignored) { }
        return out;
    }

    private static synchronized void savePool(Context c, List<NewWord> l) {
        try {
            JSONArray a = new JSONArray();
            for (NewWord w : l) a.put(w.json());
            sp(c).edit().putString("pool", a.toString()).apply();
        } catch (Exception ignored) { }
    }

    static synchronized void toPool(Context c, NewWord w) {
        List<NewWord> l = pool(c);
        for (NewWord x : l) if (x.id.equals(w.id)) return;
        l.add(w);
        savePool(c, l);
    }

    static synchronized void dropFromPool(Context c, String id) {
        List<NewWord> l = pool(c);
        List<NewWord> keep = new ArrayList<>();
        for (NewWord x : l) if (!x.id.equals(id)) keep.add(x);
        savePool(c, keep);
    }

    static synchronized void setPoolWeight(Context c, String id, double w) {
        List<NewWord> l = pool(c);
        for (NewWord x : l) if (x.id.equals(id)) x.weight = w;
        savePool(c, l);
    }

    static synchronized boolean isKnown(Context c, String local) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("known", "[]"));
            String k = local.toLowerCase(Locale.ROOT);
            for (int i = 0; i < a.length(); i++) if (k.equals(a.getString(i))) return true;
        } catch (Exception ignored) { }
        return false;
    }

    /** Skip: move it to the end of today's pack — it comes back later in Discover, it isn't added anywhere. */
    static synchronized void skipLater(Context c, int pos) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("pack", "[]"));
            if (pos < 0 || pos >= a.length()) return;
            JSONObject w = a.getJSONObject(pos);
            JSONObject o = new JSONObject(w.toString()).put("skips", w.optInt("skips") + 1);
            JSONArray now = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (i != pos) now.put(a.get(i));
            now.put(o);
            sp(c).edit().putString("pack", now.toString()).apply();
        } catch (Exception ignored) { }
    }

    /** True if every word left from here on has already been skipped (so we don't loop forever). */
    static synchronized boolean onlySkippedLeft(Context c, int pos) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("pack", "[]"));
            for (int i = pos; i < a.length(); i++) if (a.getJSONObject(i).optInt("skips") == 0) return false;
            return pos < a.length();
        } catch (Exception e) { return false; }
    }

    /** One-time: skipped words used to be put into the quiz — take them back out. */
    static synchronized void clearOldPool(Context c) {
        if (sp(c).getBoolean("poolCleared", false)) return;
        sp(c).edit().putString("pool", "[]").putBoolean("poolCleared", true).apply();
    }

    /** "I know this" — never offered again. */
    static synchronized void markKnown(Context c, NewWord w) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("known", "[]"));
            a.put(w.local.toLowerCase(Locale.ROOT));
            while (a.length() > 600) a.remove(0);
            sp(c).edit().putString("known", a.toString()).apply();
        } catch (Exception ignored) { }
        dropFromPool(c, w.id);
    }

    /** "Keep" — goes into My words (your saved translations) for the regular quiz. */
    static void keep(Context c, Prefs prefs, NewWord w) {
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        String extras = (w.neutral.isEmpty() ? "" : "= " + w.neutral + "\n")
                + (w.example.isEmpty() ? "" : "EX: " + w.example + " || " + w.exampleTr);
        AskHistory.save(c, w.meaning, w.local, extras, true, d.base);
        markSeenWord(c, w.local);
        dropFromPool(c, w.id);
    }

    private static synchronized void markSeenWord(Context c, String local) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("seen", "[]"));
            a.put(local.toLowerCase(Locale.ROOT));
            while (a.length() > 800) a.remove(0);
            sp(c).edit().putString("seen", a.toString()).apply();
        } catch (Exception ignored) { }
    }

    /** Make a new pack of 10 (today's, or "more words"). Runs the AI — call off the main thread. */
    static List<NewWord> generatePack(Context c, Prefs prefs) throws Exception {
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        String main = Langs.spokenName(prefs.primaryLanguage());
        StringBuilder avoid = new StringBuilder();
        try {
            JSONArray k = new JSONArray(sp(c).getString("known", "[]"));
            JSONArray s = new JSONArray(sp(c).getString("seen", "[]"));
            for (int i = Math.max(0, k.length() - 150); i < k.length(); i++) avoid.append(k.getString(i)).append(", ");
            for (int i = Math.max(0, s.length() - 150); i < s.length(); i++) avoid.append(s.getString(i)).append(", ");
        } catch (Exception ignored) { }
        StringBuilder mine = new StringBuilder();
        int n = 0;
        for (AskHistory.Item it : AskHistory.all(c)) {
            if (!it.translation) continue;
            mine.append(it.answer).append(", ");
            if (++n >= 40) break;
        }
        String sys = "You build a daily vocabulary pack for a " + prefs.learnLevel() + " learner of " + d.baseName
                + (d.region.isEmpty() ? "" : " as spoken in " + d.region) + ". Their main language is " + main + ".\n"
                + "Give 10 useful everyday words or short phrases they probably don't know yet. Mix nouns, verbs, adjectives and one or two expressions. "
                + "Pick topics close to the words they already look up (below) — real-life, practical. Nouns ALWAYS with their article.\n"
                + "One per line, exactly: LOCAL || NEUTRAL || MEANING || EXAMPLE || EXAMPLE_TRANSLATION\n"
                + "LOCAL = how locals say it" + (d.region.isEmpty() ? "" : " in " + d.region) + "; NEUTRAL = the standard " + d.baseName
                + " form, or empty if the same; MEANING in " + main + "; EXAMPLE = a short natural sentence in " + d.baseName
                + "; EXAMPLE_TRANSLATION in " + main + ". No numbering, no extra text. Everything must be correctly spelled.";
        String user = "Words they already look up: " + mine + "\nDo NOT include any of these: " + avoid;
        String raw = Groq.learnChat(prefs, sys, user);
        List<NewWord> out = new ArrayList<>();
        long base = System.currentTimeMillis();
        for (String line : raw.split("\n")) {
            String[] f = line.split("\\|\\|");
            if (f.length < 3) continue;
            String local = clean(f[0]);
            if (local.isEmpty()) continue;
            String neutral = clean(f[1]);
            if (neutral.equalsIgnoreCase(local)) neutral = "";
            out.add(new NewWord("d" + (base + out.size()), local, neutral, clean(f[2]),
                    f.length > 3 ? clean(f[3]) : "", f.length > 4 ? clean(f[4]) : "", 1.0));
            if (out.size() == 10) break;
        }
        if (out.isEmpty()) throw new Exception("No words came back");
        JSONArray a = new JSONArray();
        for (NewWord w : out) { a.put(w.json()); markSeenWord(c, w.local); }
        sp(c).edit().putString("pack", a.toString()).putString("packDate", today()).putInt("packPos", 0).apply();
        return out;
    }

    private static String clean(String s) { return s.replaceAll("^\\s*\\d+[.)]\\s*", "").replace("*", "").trim(); }

    // ═════════════ Grammar ═════════════

    static final String[] ES_TOPICS = {
            "Gender and articles (el / la / los / las)", "Ser vs estar", "Present tense: regular verbs", "Present tense: common irregular verbs",
            "Por vs para", "Gustar and similar verbs", "Reflexive verbs", "Direct and indirect object pronouns",
            "Preterite: regular verbs", "Preterite: irregular verbs (estar, hacer, poder, tener…)", "Imperfect vs preterite",
            "Future and 'ir a' + infinitive", "Conditional", "Commands (imperative)", "Present subjunctive: basics",
            "Subjunctive after wishes and emotions", "Comparisons (más… que, tan… como)", "Diminutives and Colombian expressions"};

    static final class Lesson {
        String title = "", explain = "";
        final List<String[]> questions = new ArrayList<>();   // {sentence with ___, answer, hint}
    }

    static synchronized Lesson lesson(Context c) {
        if (!today().equals(sp(c).getString("lessonDate", ""))) return null;
        return parseLesson(sp(c).getString("lesson", ""));
    }

    static synchronized String chosenTopic(Context c) { return sp(c).getString("topic", ""); }
    static synchronized void chooseTopic(Context c, String t) { sp(c).edit().putString("topic", t).remove("lessonDate").apply(); }

    static Lesson generateLesson(Context c, Prefs prefs) throws Exception {
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        String main = Langs.spokenName(prefs.primaryLanguage());
        String topic = chosenTopic(c);
        String done = sp(c).getString("doneTopics", "");
        if (topic.isEmpty() && d.base.equals("es")) {
            int idx = sp(c).getInt("topicIdx", 0) % ES_TOPICS.length;
            topic = ES_TOPICS[idx];
        }
        StringBuilder mist = new StringBuilder();
        for (String[] m : mistakes(c)) { mist.append(m[0]).append(" → ").append(m[1]).append("; "); if (mist.length() > 600) break; }
        String sys = "You are a friendly " + d.baseName + " teacher. Make ONE short grammar lesson for a " + prefs.learnLevel()
                + " learner whose main language is " + main + ".\n"
                + (topic.isEmpty() ? "Pick the next most useful topic for this level that isn't in: " + done + ".\n" : "Topic: " + topic + ".\n")
                + "Format exactly:\nTITLE: <topic>\nEXPLAIN: <3 short lines max, in " + main + ", with tiny examples>\n"
                + "Q: <a " + d.baseName + " sentence with ___ for the missing word(s)> || <the answer> || <the sentence's meaning in " + main + ">\n"
                + "(exactly 3 Q lines, everyday sentences" + (d.region.isEmpty() ? "" : ", natural in " + d.region) + ")\n"
                + "No markdown. Everything correctly spelled.";
        String user = mist.length() > 0 ? "If it fits the topic, reuse situations from their recent mistakes: " + mist : "Go.";
        String raw = Groq.learnChat(prefs, sys, user);
        Lesson l = parseLesson(raw);
        if (l.questions.isEmpty()) throw new Exception("No lesson came back");
        sp(c).edit().putString("lesson", raw).putString("lessonDate", today())
                .putInt("topicIdx", sp(c).getInt("topicIdx", 0) + 1)
                .putString("doneTopics", (done + "; " + l.title).trim()).apply();
        return l;
    }

    private static Lesson parseLesson(String raw) {
        Lesson l = new Lesson();
        if (raw == null) return l;
        StringBuilder ex = new StringBuilder();
        for (String line : raw.split("\n")) {
            String t = line.trim();
            String up = t.toUpperCase(Locale.ROOT);
            if (up.startsWith("TITLE:")) l.title = t.substring(6).trim();
            else if (up.startsWith("EXPLAIN:")) ex.append(t.substring(8).trim());
            else if (up.startsWith("Q:")) {
                String[] f = t.substring(2).split("\\|\\|");
                if (f.length >= 2) l.questions.add(new String[]{f[0].trim(), f[1].trim(), f.length > 2 ? f[2].trim() : ""});
            } else if (!t.isEmpty() && ex.length() > 0 && l.questions.isEmpty()) ex.append('\n').append(t);
        }
        l.explain = ex.toString();
        return l;
    }

    /** A real mistake you made when speaking (not spelling — that's the speech recognition). {said, correct, why} */
    static synchronized void addMistake(Context c, String said, String correct, String why) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("mistakes", "[]"));
            JSONArray now = new JSONArray();
            now.put(new JSONObject().put("s", said).put("c", correct).put("w", why).put("at", System.currentTimeMillis()));
            for (int i = 0; i < a.length() && now.length() < 200; i++) now.put(a.get(i));
            sp(c).edit().putString("mistakes", now.toString()).apply();
        } catch (Exception ignored) { }
    }

    static synchronized List<String[]> mistakes(Context c) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("mistakes", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new String[]{o.optString("s"), o.optString("c"), o.optString("w"), String.valueOf(o.optLong("at"))});
            }
        } catch (Exception ignored) { }
        return out;
    }

    static synchronized void deleteMistake(Context c, long at) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("mistakes", "[]"));
            JSONArray now = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optLong("at") != at) now.put(a.get(i));
            sp(c).edit().putString("mistakes", now.toString()).apply();
        } catch (Exception ignored) { }
    }

    // ═════════════ List order (stays put until you shuffle) ═════════════

    static synchronized List<Long> listOrder(Context c) {
        List<Long> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("listOrder", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getLong(i));
        } catch (Exception ignored) { }
        return out;
    }

    static synchronized void listOrder(Context c, List<Long> ats) {
        JSONArray a = new JSONArray();
        for (Long x : ats) a.put(x);
        sp(c).edit().putString("listOrder", a.toString()).apply();
    }
}
