package com.freeflow.bubble;

import java.util.ArrayList;
import java.util.List;

/**
 * The extras under a translation, split into meaning / examples / local tip.
 * New answers come labelled (MEANING: / EX: sentence || translation / TIP:); older free-text ones are split by best guess.
 */
final class Extras {
    String meaning = "";
    final List<String[]> examples = new ArrayList<>();   // {sentence, translation}
    String tip = "";

    static Extras parse(String raw) {
        Extras e = new Extras();
        if (raw == null) return e;
        StringBuilder meaning = new StringBuilder();
        for (String line : raw.split("\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("= ")) continue;   // "= neutral" is shown separately
            String up = l.toUpperCase(java.util.Locale.ROOT);
            if (up.startsWith("MEANING:")) { add(meaning, l.substring(8).trim()); continue; }
            if (up.startsWith("TIP:")) { e.tip = l.substring(4).trim(); continue; }
            if (up.startsWith("FIX:")) continue;   // used to correct the answer before saving
            if (up.startsWith("EX:")) { e.examples.add(split(l.substring(3).trim())); continue; }
            if (up.startsWith("ALSO:")) { add(meaning, l); continue; }
            // older free text: a line with a bracketed translation is an example; a line starting with a flag is the tip
            if (Character.isSurrogate(l.charAt(0)) && !Character.isLetter(l.codePointAt(0))) { e.tip = l; continue; }
            if (l.matches(".*[(\\[].+[)\\]]\\s*$")) { e.examples.add(split(l)); continue; }
            add(meaning, l);
        }
        e.meaning = meaning.toString();
        return e;
    }

    private static void add(StringBuilder b, String s) {
        if (s.isEmpty()) return;
        if (b.length() > 0) b.append('\n');
        b.append(s);
    }

    /** "Confío en tu criterio || I trust your judgment"  or  "Confío en tu criterio (I trust your judgment)" */
    private static String[] split(String l) {
        int bar = l.indexOf("||");
        if (bar > 0) return new String[]{l.substring(0, bar).trim(), l.substring(bar + 2).trim()};
        int open = Math.max(l.lastIndexOf(" ("), l.lastIndexOf(" ["));
        if (open > 0) {
            String tr = l.substring(open + 2).trim();
            if (tr.endsWith(")") || tr.endsWith("]")) tr = tr.substring(0, tr.length() - 1);
            return new String[]{l.substring(0, open).trim(), tr.trim()};
        }
        return new String[]{l, ""};
    }

    /** Plain, readable text for small places (the answer card, the history list). */
    String plain() {
        StringBuilder b = new StringBuilder();
        if (!meaning.isEmpty()) b.append(meaning);
        for (String[] ex : examples) {
            if (b.length() > 0) b.append('\n');
            b.append("• ").append(ex[0]);
            if (!ex[1].isEmpty()) b.append("\n   ").append(ex[1]);
        }
        if (!tip.isEmpty()) { if (b.length() > 0) b.append('\n'); b.append(tip); }
        return b.toString();
    }
}
