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
    // ───────── streak: days in a row you practised ─────────

    private static String day(long ms) { return new java.text.SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new java.util.Date(ms)); }

    /** Call when you answer something in the lessons. */
    static synchronized void practiced(Context c) {
        String today = day(System.currentTimeMillis());
        String days = sp(c).getString("days", "");
        if (days.startsWith(today)) return;
        String all = today + (days.isEmpty() ? "" : "," + days);
        if (all.length() > 9 * 120) all = all.substring(0, 9 * 120);
        sp(c).edit().putString("days", all).apply();
    }

    /** Days in a row, counting today if you've practised today, otherwise up to yesterday. */
    static synchronized int streak(Context c) {
        java.util.Set<String> set = new java.util.HashSet<>(java.util.Arrays.asList(sp(c).getString("days", "").split(",")));
        long now = System.currentTimeMillis(), dayMs = 86_400_000L;
        int n = 0;
        long t = set.contains(day(now)) ? now : now - dayMs;
        while (set.contains(day(t))) { n++; t -= dayMs; }
        return n;
    }

    /** Daily words come in sets of this many. */
    static final int SET_SIZE = 6;

    /**
     * Today's Daily words session: 1 Meet → 2 Recognise → 3 Recall → 4 Say it → 5 Results.
     * A word you miss goes back to the end of the round; "I know this" drops it from the set.
     */
    static final class DailySet {
        String id = "";
        List<NewWord> words = new ArrayList<>();
        int round = 1;
        final List<Integer> queue = new ArrayList<>();
        final java.util.Set<Integer> dropped = new java.util.HashSet<>();
        int[] miss = new int[0];
        final java.util.Set<Integer> addedIdx = new java.util.HashSet<>();
        boolean saved;

        List<Integer> active() {
            List<Integer> a = new ArrayList<>();
            for (int i = 0; i < words.size(); i++) if (!dropped.contains(i)) a.add(i);
            return a;
        }

        /** Next round, every remaining word, in a new order (round 5 = results). */
        void nextRound() {
            round++;
            queue.clear();
            if (round <= 4) { queue.addAll(active()); java.util.Collections.shuffle(queue); }
            if (queue.isEmpty() && round <= 4) round = 5;
        }

        JSONObject json() throws Exception {
            JSONArray q = new JSONArray(); for (int i : queue) q.put(i);
            JSONArray d = new JSONArray(); for (int i : dropped) d.put(i);
            JSONArray m = new JSONArray(); for (int i : miss) m.put(i);
            JSONArray ad = new JSONArray(); for (int i : addedIdx) ad.put(i);
            return new JSONObject().put("id", id).put("r", round).put("q", q).put("d", d).put("m", m).put("ad", ad).put("s", saved);
        }
    }

    static synchronized DailySet dailySet(Context c) {
        List<NewWord> pack = pack(c);
        if (pack.isEmpty()) return null;
        DailySet s = new DailySet();
        s.words = pack;
        s.id = pack.get(0).id;
        s.miss = new int[pack.size()];
        try {
            JSONObject j = new JSONObject(sp(c).getString("dw", "{}"));
            if (s.id.equals(j.optString("id"))) {
                s.round = j.optInt("r", 1);
                JSONArray q = j.optJSONArray("q"); if (q != null) for (int i = 0; i < q.length(); i++) { int x = q.optInt(i); if (x < pack.size()) s.queue.add(x); }
                JSONArray d = j.optJSONArray("d"); if (d != null) for (int i = 0; i < d.length(); i++) s.dropped.add(d.optInt(i));
                JSONArray m = j.optJSONArray("m"); if (m != null) for (int i = 0; i < Math.min(m.length(), s.miss.length); i++) s.miss[i] = m.optInt(i);
                JSONArray ad = j.optJSONArray("ad"); if (ad != null) for (int i = 0; i < ad.length(); i++) s.addedIdx.add(ad.optInt(i));
                s.saved = j.optBoolean("s", false);
                if (s.round <= 4 && s.queue.isEmpty()) s.nextRound();
                return s;
            }
        } catch (Exception ignored) { }
        for (int i = 0; i < pack.size(); i++) s.queue.add(i);   // Meet: in the order they came
        saveSet(c, s);
        return s;
    }

    /** "End" mid-set: same words, back to round 1, misses forgotten. */
    static synchronized void restartSet(Context c) {
        DailySet s = dailySet(c);
        if (s == null) return;
        s.round = 1;
        s.queue.clear();
        s.queue.addAll(s.active());
        s.miss = new int[s.words.size()];
        s.saved = false;
        saveSet(c, s);
    }

    static synchronized void saveSet(Context c, DailySet s) {
        try { sp(c).edit().putString("dw", s.json().toString()).apply(); } catch (Exception ignored) { }
    }

    /** Close enough? Ignores accents, articles, punctuation and one small slip per 5 letters. */
    static boolean sameWord(String heard, NewWord w) {
        String h = key(heard);
        if (h.isEmpty()) return false;
        for (String t : new String[]{w.local, w.neutral}) {
            String k = key(t);
            if (k.isEmpty()) continue;
            if (h.equals(k) || h.endsWith(" " + k) || h.contains(k)) return true;
            if (edits(h, k) <= Math.max(1, k.length() / 5)) return true;
        }
        return false;
    }

    private static int edits(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++)
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    static synchronized List<NewWord> pack(Context c) {
        List<NewWord> out = new ArrayList<>();
        if (!today().equals(sp(c).getString("packDate", ""))) return out;
        try {
            JSONArray a = new JSONArray(sp(c).getString("pack", "[]"));
            java.util.Set<String> seenKeys = new java.util.HashSet<>();
            for (int i = 0; i < a.length(); i++) {
                NewWord w = NewWord.of(a.getJSONObject(i));
                if (seenKeys.add(key(w.local))) out.add(w);
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** "La guayaba," / "guayaba" / "las guayabas" → "guayaba" — for spotting the same word twice. */
    static String key(String s) {
        if (s == null) return "";
        String t = java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
        t = t.replaceFirst("^(el|la|los|las|un|una|unos|unas|lo|le|les|l|the|a|an|to) ", "");
        if (t.length() > 4 && t.endsWith("s")) t = t.substring(0, t.length() - 1);
        return t;
    }

    /** True if this word is already one of your saved words. */
    static boolean inMyWords(Context c, NewWord w) {
        String k = key(w.local), kn = key(w.neutral);
        for (AskHistory.Item it : AskHistory.all(c)) {
            if (!it.translation) continue;
            String a = key(it.answer);
            if (a.equals(k) || (!kn.isEmpty() && a.equals(kn))) return true;
        }
        return false;
    }

    /** Takes a Discover word back out of your saved words. */
    static void removeFromMyWords(Context c, NewWord w) {
        String k = key(w.local), kn = key(w.neutral);
        for (AskHistory.Item it : AskHistory.all(c)) {
            if (!it.translation) continue;
            String a = key(it.answer);
            if (a.equals(k) || (!kn.isEmpty() && a.equals(kn))) AskHistory.delete(c, it.at);
        }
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
                + "Give 14 useful, high-frequency everyday words or short phrases they probably don't know yet — words they would actually use this week. "
                + "Mix nouns, verbs, adjectives and two or three expressions. Spread them over DIFFERENT areas of daily life (e.g. feelings, time, work, home, "
                + "going out, transport, food, health, money, small talk) — at most ONE word per area, never two words about the same thing. "
                + "No rare or niche items (no specific fruits, plants, tools or animals). Every word must be different. Nouns ALWAYS with their article.\n"
                + "One per line, exactly: LOCAL || NEUTRAL || MEANING || EXAMPLE || EXAMPLE_TRANSLATION\n"
                + "LOCAL = how locals say it" + (d.region.isEmpty() ? "" : " in " + d.region) + "; NEUTRAL = the standard " + d.baseName
                + " form, or empty if the same; MEANING in " + main + "; EXAMPLE = a short natural sentence in " + d.baseName
                + "; EXAMPLE_TRANSLATION in " + main + ". No numbering, no extra text. Everything must be correctly spelled.";
        String user = "To judge their level only (don't pick words about the same topics): " + mine + "\nDo NOT include any of these: " + avoid;
        String raw = Groq.learnChat(prefs, sys, user);
        List<NewWord> out = new ArrayList<>();
        long base = System.currentTimeMillis();
        java.util.Set<String> taken = new java.util.HashSet<>();
        for (AskHistory.Item it : AskHistory.all(c)) if (it.translation) taken.add(key(it.answer));
        try {
            JSONArray k = new JSONArray(sp(c).getString("known", "[]"));
            for (int i = 0; i < k.length(); i++) taken.add(key(k.getString(i)));
            JSONArray s2 = new JSONArray(sp(c).getString("seen", "[]"));
            for (int i = 0; i < s2.length(); i++) taken.add(key(s2.getString(i)));
        } catch (Exception ignored) { }
        for (String line : raw.split("\n")) {
            String[] f = line.split("\\|\\|");
            if (f.length < 3) continue;
            String local = clean(f[0]);
            if (local.isEmpty()) continue;
            String neutral = clean(f[1]);
            if (neutral.equalsIgnoreCase(local)) neutral = "";
            if (!taken.add(key(local))) continue;              // same word twice, or one you already have
            if (!neutral.isEmpty() && taken.contains(key(neutral)) && !key(neutral).equals(key(local))) continue;
            out.add(new NewWord("d" + (base + out.size()), local, neutral, clean(f[2]),
                    f.length > 3 ? clean(f[3]) : "", f.length > 4 ? clean(f[4]) : "", 1.0));
            if (out.size() == SET_SIZE) break;
        }
        if (out.isEmpty()) throw new Exception(raw.contains("||") ? "Every suggested word was one you've already seen" : "No words came back");
        JSONArray a = new JSONArray();
        for (NewWord w : out) { a.put(w.json()); markSeenWord(c, w.local); }
        sp(c).edit().putString("pack", a.toString()).putString("packDate", today()).putInt("packPos", 0).apply();
        return out;
    }

    /** What you typed in "Add a word", turned into a word you can check before saving. */
    static final class Suggestion {
        String typed = "", local = "", neutral = "", meaning = "", example = "", exampleTr = "", tip = "";
    }

    static Suggestion suggest(Context c, Prefs prefs, String typed) throws Exception {
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        String main = Langs.spokenName(prefs.primaryLanguage());
        String sys = "The user is a " + prefs.learnLevel() + " learner of " + d.baseName + (d.region.isEmpty() ? "" : " as spoken in " + d.region)
                + ". Their main language is " + main + ". They typed a word or short phrase, in either language, to add to their word list.\n"
                + "Reply with exactly these lines and nothing else:\n"
                + "LOCAL: the " + d.baseName + " word or phrase" + (d.region.isEmpty() ? "" : " as people in " + d.region + " say it") + " (nouns ALWAYS with their article; if they typed " + d.baseName + ", their word with spelling fixed)\n"
                + "NEUTRAL: the standard " + d.baseName + " form, or nothing if it's the same\n"
                + "MEANING: a short meaning in " + main + " (a few words)\n"
                + "EX: a short natural example sentence in " + d.baseName + " || its translation in " + main + "\n"
                + "TIP: one short usage note in " + main + ", or nothing\n"
                + "Everything correctly spelled, with accents. No markdown.";
        String raw = Groq.learnChat(prefs, sys, typed);
        Suggestion g = new Suggestion();
        g.typed = typed;
        for (String line : raw.split("\n")) {
            String l = line.replace("*", "").trim(), up = l.toUpperCase(Locale.ROOT);
            if (up.startsWith("LOCAL:")) g.local = l.substring(6).trim();
            else if (up.startsWith("NEUTRAL:")) g.neutral = l.substring(8).trim();
            else if (up.startsWith("MEANING:")) g.meaning = l.substring(8).trim();
            else if (up.startsWith("TIP:")) g.tip = l.substring(4).trim();
            else if (up.startsWith("EX:")) {
                String[] f = l.substring(3).split("\\|\\|");
                g.example = f[0].trim();
                g.exampleTr = f.length > 1 ? f[1].trim() : "";
            }
        }
        if (g.neutral.equalsIgnoreCase(g.local) || g.neutral.equals("-") || g.neutral.equalsIgnoreCase("none")) g.neutral = "";
        if (g.local.isEmpty()) throw new Exception("No translation came back");
        return g;
    }

    /** Saves a checked suggestion to My words (your language → the one you're learning). */
    static void addWord(Context c, Prefs prefs, String local, String neutral, String meaning, Suggestion g) {
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        StringBuilder ctx = new StringBuilder();
        if (!neutral.isEmpty() && !neutral.equalsIgnoreCase(local)) ctx.append("= ").append(neutral).append("\n");
        if (!meaning.isEmpty()) ctx.append("MEANING: ").append(meaning).append("\n");
        if (g != null && !g.example.isEmpty()) ctx.append("EX: ").append(g.example).append(" || ").append(g.exampleTr).append("\n");
        if (g != null && !g.tip.isEmpty()) ctx.append("TIP: ").append(g.tip);
        AskHistory.save(c, meaning.isEmpty() ? (g == null ? local : g.typed) : meaning, local, ctx.toString().trim(), true, d.base);
    }

    /** For older words saved without examples: meaning, two examples and a tip, in the same format. */
    static String examplesFor(Context c, Prefs prefs, String source, String target) throws Exception {
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        String main = Langs.spokenName(prefs.primaryLanguage());
        String sys = "Explain a " + d.baseName + " word for a " + prefs.learnLevel() + " learner whose main language is " + main + ".\n"
                + "Reply with exactly these lines and nothing else:\n"
                + "MEANING: a short meaning in " + main + "\n"
                + "EX: a short natural " + d.baseName + " sentence" + (d.region.isEmpty() ? "" : " as said in " + d.region) + " || its translation in " + main + "\n"
                + "EX: another one || its translation\n"
                + "TIP: one short usage note in " + main + ", or nothing\n"
                + "Correct spelling and accents. No markdown.";
        String raw = Groq.learnChat(prefs, sys, target + "  (" + source + ")");
        StringBuilder b = new StringBuilder();
        for (String line : raw.split("\n")) {
            String l = line.replace("*", "").trim(), up = l.toUpperCase(Locale.ROOT);
            if (up.startsWith("MEANING:") || up.startsWith("EX:") || (up.startsWith("TIP:") && l.length() > 5)) b.append(l).append("\n");
        }
        if (b.length() == 0) throw new Exception("No examples came back");
        return b.toString().trim();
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


    // ═════════════ Verbs: multiple-choice conjugation quiz ═════════════

    /** id, Spanish name, English name, a hint (English, translated on screen). */
    static final String[][] TENSES = {
            {"pres", "Presente", "Present", "e.g. I speak"},
            {"prog", "Presente progresivo", "Present progressive", "e.g. I'm speaking"},
            {"pret", "Pretérito", "Preterite (simple past)", "e.g. I spoke"},
            {"imp", "Imperfecto", "Imperfect", "e.g. I used to speak / was speaking"},
            {"perf", "Pretérito perfecto", "Present perfect", "e.g. I have spoken"},
            {"plus", "Pluscuamperfecto", "Past perfect", "e.g. I had spoken"},
            {"ira", "Ir a + infinitivo", "Near future (ir a)", "e.g. I'm going to speak"},
            {"fut", "Futuro", "Future", "e.g. I will speak"},
            {"cond", "Condicional", "Conditional", "e.g. I would speak"},
            {"impv", "Imperativo", "Imperative", "e.g. Speak!"},
            {"subj", "Subjuntivo presente", "Present subjunctive", "e.g. …that I speak"},
            {"subji", "Subjuntivo imperfecto", "Imperfect subjunctive", "e.g. …if I spoke"},
    };

    static String tenseName(String id, boolean spanish) {
        for (String[] t : TENSES) if (t[0].equals(id)) return spanish ? t[1] : t[2];
        return id;
    }

    static synchronized List<String> tenses(Context c) {
        List<String> out = new ArrayList<>();
        for (String x : sp(c).getString("tenses", "").split(",")) if (!x.trim().isEmpty()) out.add(x.trim());
        return out;
    }

    static synchronized void setTenses(Context c, List<String> ids) {
        String v = android.text.TextUtils.join(",", ids);
        SharedPreferences.Editor e = sp(c).edit().putString("tenses", v);
        if (!v.equals(sp(c).getString("tenses", ""))) e.remove("vq").putInt("vqPos", 0);
        e.apply();
    }

    static final class VerbQ {
        String verb = "", meaning = "", tense = "", person = "", sentence = "", sentenceTr = "", correct = "", example = "", exampleTr = "";
        final List<String> options = new ArrayList<>();
        final List<String[]> table = new ArrayList<>();   // {person, form}

        JSONObject json() throws Exception {
            JSONArray o = new JSONArray(); for (String x : options) o.put(x);
            JSONArray t = new JSONArray(); for (String[] r : table) t.put(new JSONArray().put(r[0]).put(r[1]));
            return new JSONObject().put("v", verb).put("m", meaning).put("t", tense).put("p", person).put("s", sentence).put("st", sentenceTr)
                    .put("c", correct).put("e", example).put("et", exampleTr).put("o", o).put("tb", t);
        }
        static VerbQ of(JSONObject j) {
            VerbQ q = new VerbQ();
            q.verb = j.optString("v"); q.meaning = j.optString("m"); q.tense = j.optString("t"); q.person = j.optString("p");
            q.sentence = j.optString("s"); q.sentenceTr = j.optString("st"); q.correct = j.optString("c");
            q.example = j.optString("e"); q.exampleTr = j.optString("et");
            JSONArray o = j.optJSONArray("o"); if (o != null) for (int i = 0; i < o.length(); i++) q.options.add(o.optString(i));
            JSONArray t = j.optJSONArray("tb");
            if (t != null) for (int i = 0; i < t.length(); i++) { JSONArray r = t.optJSONArray(i); if (r != null) q.table.add(new String[]{r.optString(0), r.optString(1)}); }
            return q;
        }
    }

    /** The question you're on, or null when a new batch is needed. */
    static synchronized VerbQ verbQ(Context c) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("vq", "[]"));
            int pos = sp(c).getInt("vqPos", 0);
            if (pos < a.length()) return VerbQ.of(a.getJSONObject(pos));
        } catch (Exception ignored) { }
        return null;
    }

    static synchronized boolean irregularOnly(Context c) { return sp(c).getBoolean("irregular", false); }
    static synchronized void irregularOnly(Context c, boolean on) {
        sp(c).edit().putBoolean("irregular", on).remove("vq").putInt("vqPos", 0).apply();
    }

    static synchronized void nextVerbQ(Context c) { sp(c).edit().putInt("vqPos", sp(c).getInt("vqPos", 0) + 1).apply(); }

    /** What the current questions were made for — if it changes while loading, that load is thrown away. */
    static synchronized String verbKey(Context c) { return sp(c).getString("tenses", "") + "|" + irregularOnly(c); }

    static synchronized int verbQsLeft(Context c) {
        try { return new JSONArray(sp(c).getString("vq", "[]")).length() - sp(c).getInt("vqPos", 0); } catch (Exception e) { return 0; }
    }

    private static synchronized String verbsInQueue(Context c) {
        StringBuilder b = new StringBuilder();
        try {
            JSONArray a = new JSONArray(sp(c).getString("vq", "[]"));
            for (int i = 0; i < a.length(); i++) b.append(a.getJSONObject(i).optString("v")).append(", ");
        } catch (Exception ignored) { }
        return b.toString();
    }

    /** Ask for {@code n} more questions and add them to the queue (1 first for speed, then more in the background). */
    static void generateVerbQs(Context c, Prefs prefs, int count) throws Exception {
        final int howMany = count;
        String startKey = verbKey(c);
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        boolean es = d.base.equals("es");
        boolean vosotros = d.region.toLowerCase(Locale.ROOT).contains("spain") || d.region.toLowerCase(Locale.ROOT).contains("españa");
        String main = Langs.spokenName(prefs.primaryLanguage());
        StringBuilder list = new StringBuilder();
        for (String id : tenses(c)) for (String[] t : TENSES) if (t[0].equals(id))
            list.append("\n- ").append(es ? t[1] : t[2]).append(" (").append(t[2]).append(", ").append(t[3]).append(")");
        String recent = verbsInQueue(c) + sp(c).getString("vqVerbs", "");
        String sys = "You write a multiple-choice verb conjugation quiz for a " + prefs.learnLevel() + " learner of " + d.baseName
                + (d.region.isEmpty() ? "" : " as spoken in " + d.region) + ". Their main language is " + main + ".\n"
                + "Tenses to practise — spread the questions evenly across them, and write TENSE exactly as named here (the part before the brackets):" + list + "\n"
                + (irregularOnly(c)
                    ? "Write " + howMany + (howMany == 1 ? " question with a" : " questions, each with a DIFFERENT") + " common IRREGULAR verb (fully irregular like ser, ir, tener, hacer, decir, poner, venir, saber, "
                      + "or stem-changing like poder, querer, dormir, pedir, pensar, jugar — and verbs with spelling changes). Only verbs that are irregular in the tense asked. Vary the person"
                    : "Write " + howMany + (howMany == 1 ? " question with a" : " questions, each with a DIFFERENT") + " common, useful verb (mix regular and irregular). Vary the person")
                + (vosotros ? "." : "; never use vosotros.") + "\n"
                + "Reply with ONE JSON object only, shaped like this:\n"
                + "{\"questions\":[{\"verb\":\"ir\",\"meaning\":\"to go\",\"tense\":\"Pretérito\",\"person\":\"nosotros\","
                + "\"sentence\":\"Ayer ___ al cine con Ana.\",\"translation\":\"Yesterday we went to the cinema with Ana.\","
                + "\"correct\":\"fuimos\",\"wrong\":[\"vamos\",\"fueron\",\"íbamos\"],"
                + "\"table\":[[\"yo\",\"fui\"],[\"tú\",\"fuiste\"],[\"él/ella/usted\",\"fue\"],[\"nosotros\",\"fuimos\"],[\"ellos/ustedes\",\"fueron\"]],"
                + "\"example\":\"¿Fuiste a la fiesta?\",\"example_translation\":\"Did you go to the party?\"}]}\n"
                + "Rules: \"verb\" is the infinitive. \"sentence\" is an everyday " + d.baseName + " sentence with ___ where the conjugated verb goes; "
                + "its subject must make the person obvious. \"correct\" fills the blank exactly. \"wrong\" = 3 real forms of the same verb that are "
                + "wrong here (other persons or tenses), all different. \"table\" = the FULL conjugation of the verb in that tense (yo, tú, él/ella/usted, nosotros, "
                + (vosotros ? "vosotros, " : "") + "ellos/ustedes; imperative: tú, usted, nosotros, ustedes). Compound tenses include the helper verb "
                + "(he hablado, voy a hablar, estoy hablando). \"example\" = another short natural sentence with the verb in that tense. "
                + "\"meaning\" and the translations are in " + main + ". Everything correctly spelled, with accents.";
        String user = "Don't use these verbs, they came up recently: " + recent;
        String raw = Groq.learnJson(prefs, sys, user);
        int s0 = raw.indexOf('{'), s1 = raw.lastIndexOf('}');
        if (s0 < 0 || s1 <= s0) throw new Exception("The answer wasn't readable");
        JSONObject root = new JSONObject(raw.substring(s0, s1 + 1));
        JSONArray qs = root.optJSONArray("questions");
        if (qs == null) throw new Exception("The answer had no questions");
        List<VerbQ> out = new ArrayList<>();
        java.util.Random r = new java.util.Random();
        for (int i = 0; i < qs.length(); i++) {
            JSONObject j = qs.optJSONObject(i);
            if (j == null) continue;
            VerbQ n = new VerbQ();
            n.verb = j.optString("verb").trim(); n.meaning = j.optString("meaning").trim(); n.tense = j.optString("tense").trim();
            n.person = j.optString("person").trim(); n.sentence = j.optString("sentence").trim(); n.sentenceTr = j.optString("translation").trim();
            n.correct = j.optString("correct").trim();
            n.example = j.optString("example").trim(); n.exampleTr = j.optString("example_translation").trim();
            if (n.correct.isEmpty() || n.sentence.isEmpty()) continue;
            if (!n.sentence.contains("_")) {   // no blank? make one where the answer is
                int k = n.sentence.toLowerCase(Locale.ROOT).indexOf(n.correct.toLowerCase(Locale.ROOT));
                if (k < 0) continue;
                n.sentence = n.sentence.substring(0, k) + "___" + n.sentence.substring(k + n.correct.length());
            }
            n.sentence = n.sentence.replaceAll("_{2,}", "___");
            n.options.add(n.correct);
            JSONArray w = j.optJSONArray("wrong");
            if (w != null) for (int x = 0; x < w.length() && n.options.size() < 4; x++) {
                String o = w.optString(x).trim();
                boolean dup = o.isEmpty();
                for (String have : n.options) if (have.equalsIgnoreCase(o)) dup = true;
                if (!dup) n.options.add(o);
            }
            if (n.options.size() < 3) continue;
            java.util.Collections.shuffle(n.options, r);
            JSONArray tb = j.optJSONArray("table");
            if (tb != null) for (int x = 0; x < tb.length(); x++) {
                JSONArray row = tb.optJSONArray(x);
                JSONObject ro = tb.optJSONObject(x);
                if (row != null && row.length() >= 2) n.table.add(new String[]{row.optString(0), row.optString(1)});
                else if (ro != null) n.table.add(new String[]{ro.optString("person"), ro.optString("form")});
            }
            out.add(n);
        }
        if (out.isEmpty()) throw new Exception("No questions came back");
        appendVerbQs(c, out, startKey);
    }

    private static synchronized void appendVerbQs(Context c, List<VerbQ> out, String startKey) throws Exception {
        if (!startKey.equals(verbKey(c))) return;   // you changed tenses meanwhile
        JSONArray a = new JSONArray(sp(c).getString("vq", "[]"));
        int pos = sp(c).getInt("vqPos", 0);
        JSONArray now = new JSONArray();
        for (int i = pos; i < a.length(); i++) now.put(a.get(i));   // drop the ones you've done
        int newPos = 0;
        StringBuilder verbs = new StringBuilder();
        for (VerbQ v : out) { now.put(v.json()); verbs.append(v.verb).append(", "); }
        String keep = verbs + sp(c).getString("vqVerbs", "");
        if (keep.length() > 500) keep = keep.substring(0, 500);
        sp(c).edit().putString("vq", now.toString()).putInt("vqPos", newPos).putString("vqVerbs", keep).apply();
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
