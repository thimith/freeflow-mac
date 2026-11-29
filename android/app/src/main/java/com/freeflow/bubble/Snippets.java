package com.freeflow.bubble;

import java.text.DateFormat;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Code words: say a phrase, get your text. One per line:
 *   my email | email address => you@example.com
 *   my sign off => Talk soon,\nThierry
 *   today => {date}
 * Variables: {date} {time} {day} {tomorrow} {year}. \n = new line. Alternatives separated by |.
 */
public final class Snippets {
    private Snippets() { }

    private static final class Entry {
        final List<String> triggers = new ArrayList<>();
        String text;
    }

    private static List<Entry> parse(Prefs p) {
        List<Entry> out = new ArrayList<>();
        for (String line : p.snippets().split("\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("#")) continue;
            int i = l.indexOf("=>");
            if (i < 0) i = l.indexOf("->");
            if (i <= 0) continue;
            String text = l.substring(i + 2).trim();
            if (text.isEmpty()) continue;
            Entry e = new Entry();
            for (String t : l.substring(0, i).split("\\|")) if (!t.trim().isEmpty()) e.triggers.add(t.trim());
            if (e.triggers.isEmpty()) continue;
            e.text = text.replace("\\n", "\n");
            out.add(e);
        }
        return out;
    }

    /** Lowercase, no accents or punctuation — so "My email." matches "my email". */
    private static String norm(String s) {
        String d = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return d.replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static String fill(String t) {
        Calendar now = Calendar.getInstance();
        Calendar tmr = Calendar.getInstance();
        tmr.add(Calendar.DAY_OF_YEAR, 1);
        DateFormat date = DateFormat.getDateInstance(DateFormat.MEDIUM);
        return t.replace("{date}", date.format(now.getTime()))
                .replace("{tomorrow}", date.format(tmr.getTime()))
                .replace("{time}", DateFormat.getTimeInstance(DateFormat.SHORT).format(now.getTime()))
                .replace("{day}", new SimpleDateFormat("EEEE", Locale.getDefault()).format(now.getTime()))
                .replace("{year}", String.valueOf(now.get(Calendar.YEAR)));
    }

    /** The whole dictation was just a code word → its text (or null). */
    public static String exact(Prefs p, String raw) {
        String n = norm(raw);
        if (n.isEmpty()) return null;
        for (Entry e : parse(p)) for (String t : e.triggers) if (norm(t).equals(n)) return fill(e.text);
        return null;
    }

    /** Code words said inside a sentence ("send it to my email") are replaced in place. */
    public static String inline(Prefs p, String s) {
        if (s == null || s.isEmpty()) return s;
        for (Entry e : parse(p)) {
            String text = fill(e.text);
            for (String t : e.triggers) {
                Pattern pat = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(t) + "(?![\\p{L}\\p{N}])",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
                s = pat.matcher(s).replaceAll(Matcher.quoteReplacement(text));
            }
        }
        return s;
    }
}
