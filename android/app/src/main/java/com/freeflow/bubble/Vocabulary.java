package com.freeflow.bubble;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Your words: names, places, jargon. One per line.
 *   Envigado            → a hint to the speech engine so it spells it right
 *   in Vigado -> Envigado → always replace what it keeps mishearing
 */
public final class Vocabulary {
    private Vocabulary() { }

    public static List<String> words(Prefs p) {
        List<String> out = new ArrayList<>();
        for (String line : p.dictionary().split("\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("#")) continue;
            int i = arrow(l);
            String w = i > 0 ? l.substring(i + 2).trim() : l;
            if (!w.isEmpty() && !out.contains(w)) out.add(w);
        }
        return out;
    }

    /**
     * Whisper "prompt": nudges it towards your spellings. Empty if you have no words.
     * Just the words, no label: Whisper sometimes repeats its prompt back, and a "Vocabulary:" label
     * used to end up typed into dictations.
     */
    public static String whisperPrompt(Prefs p) {
        List<String> w = words(p);
        if (w.isEmpty()) return "";
        if (w.size() > 60) w = w.subList(0, 60);
        return android.text.TextUtils.join(", ", w) + ".";
    }

    /** Applies your "wrong -> right" fixes (whole words, any capitalisation). */
    public static String apply(Prefs p, String s) {
        if (s == null || s.isEmpty()) return s;
        for (String line : p.dictionary().split("\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("#")) continue;
            int i = arrow(l);
            if (i <= 0) continue;
            String wrong = l.substring(0, i).trim(), right = l.substring(i + 2).trim();
            if (wrong.isEmpty() || right.isEmpty()) continue;
            Pattern pat = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(wrong) + "(?![\\p{L}\\p{N}])",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            s = pat.matcher(s).replaceAll(Matcher.quoteReplacement(right));
        }
        return s;
    }

    private static int arrow(String l) {
        int i = l.indexOf("->");
        if (i < 0) i = l.indexOf("=>");
        if (i < 0) i = l.indexOf("→");
        return i;
    }
}
