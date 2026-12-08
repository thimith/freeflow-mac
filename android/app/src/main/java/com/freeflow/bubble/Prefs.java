package com.freeflow.bubble;

import android.content.Context;
import android.content.SharedPreferences;

/** All settings, stored in SharedPreferences. */
public final class Prefs {
    private final SharedPreferences p;
    private final Context ctx;
    public Context ctx() { return ctx; }

    public Prefs(Context c) { ctx = c.getApplicationContext(); p = c.getSharedPreferences("freeflow", Context.MODE_PRIVATE); }

    public String groqKey() { return p.getString("groqKey", "").trim(); }
    public void groqKey(String v) { p.edit().putString("groqKey", v.trim()).apply(); }

    /** "auto" or an ISO code like "es". */
    public String spokenLanguage() { return p.getString("spoken", "auto"); }
    public void spokenLanguage(String v) { p.edit().putString("spoken", v).apply(); }

    /** With Auto-detect, dictation is only ever written in these (ISO codes). */
    public java.util.List<String> myLanguages() {
        // older versions had a single "I speak" choice: carry a fixed language over as your only language
        String old = p.getString("spoken", "auto");
        if (!"auto".equals(old)) { p.edit().putString("myLangs", old).putString("spoken", "auto").apply(); }
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String c : p.getString("myLangs", "en,es").split(",")) if (!c.trim().isEmpty()) out.add(c.trim());
        return out;
    }
    public void myLanguages(java.util.List<String> v) { p.edit().putString("myLangs", android.text.TextUtils.join(",", v)).apply(); }
    /** Your words / fixes, one per line (see {@link Vocabulary}). */
    public String dictionary() { return p.getString("dictionary", ""); }
    public void dictionary(String v) { p.edit().putString("dictionary", v).apply(); }

    /** Code words, one per line: "my email | email address => you@example.com" (see {@link Snippets}). */
    public String snippets() { return p.getString("snippets", ""); }
    public void snippets(String v) { p.edit().putString("snippets", v).apply(); }

    /** Last "What's new" the user has seen (see {@link WhatsNew}). */
    public int whatsNewSeen() { return p.getInt("whatsNewSeen", 0); }
    public void whatsNewSeen(int v) { p.edit().putInt("whatsNewSeen", v).apply(); }

    /** Total time spent recording (see {@link Support}). supportAskAt is no longer used. */
    public long recordedMs() { return p.getLong("recordedMs", 0); }
    public void recordedMs(long v) { p.edit().putLong("recordedMs", v).apply(); }
    public long supportAskAtMs() { return p.getLong("supportAskAt", 0); }
    public void supportAskAtMs(long v) { p.edit().putLong("supportAskAt", v).apply(); }

    /** Theme effects cover the whole screen (only themes with {@link Theme#fullFx}); off (default) = only around the bubble. */
    public boolean effectsFull() { return p.getBoolean("fxFull", false); }
    public void effectsFull(boolean v) { p.edit().putBoolean("fxFull", v).apply(); }

    /** The one-time "long-press for settings" tip was shown. */
    public boolean bubbleHintShown() { return p.getBoolean("bubbleHint", false); }
    public void bubbleHintShown(boolean v) { p.edit().putBoolean("bubbleHint", v).apply(); }

    /** Finished the first-run setup. */
    public boolean onboarded() { return p.getBoolean("onboarded", false); }
    public void onboarded(boolean v) { p.edit().putBoolean("onboarded", v).apply(); }
    /** Show the 文A translate button on the bubble. */
    public boolean translateEnabled() { return p.getBoolean("translateOn", true); }
    public void translateEnabled(boolean v) { p.edit().putBoolean("translateOn", v).apply(); }

    public boolean limitToMyLanguages() { return p.getBoolean("limitLangs", true); }
    public void limitToMyLanguages(boolean v) { p.edit().putBoolean("limitLangs", v).apply(); }

    public String whisperModel() { return p.getString("whisperModel", "whisper-large-v3-turbo"); }
    public void whisperModel(String v) { p.edit().putString("whisperModel", v).apply(); }
    public String llmModel() {
        // Groq moved Llama 3.3 70B to Enterprise-only: move everyone to GPT-OSS 120B once
        if (!p.getBoolean("llmGptOss", false)) {
            p.edit().putString("llmModel", "openai/gpt-oss-120b").putBoolean("llmGptOss", true).apply();
        }
        return p.getString("llmModel", "openai/gpt-oss-120b");
    }
    public void llmModel(String v) { p.edit().putString("llmModel", v).apply(); }

    /** Off by default: dictation comes back exactly as Whisper heard it (minus artifacts). */
    public boolean aiCleanup() { return p.getBoolean("aiCleanup", false); }
    public void aiCleanup(boolean v) { p.edit().putBoolean("aiCleanup", v).apply(); }

    public boolean onlyWithKeyboard() { return p.getBoolean("onlyWithKeyboard", true); }
    public void onlyWithKeyboard(boolean v) { p.edit().putBoolean("onlyWithKeyboard", v).apply(); }

    public boolean largeBubble() { return p.getBoolean("largeBubble", false); }
    /** Bubble size: 0 small, 1 medium (default), 2 large. Old "Large bubble" on → large. */
    public int bubbleSize() { return p.getInt("bubbleSize", largeBubble() ? 2 : 1); }
    public void bubbleSize(int v) { p.edit().putInt("bubbleSize", Math.max(0, Math.min(2, v))).apply(); }
    /** Button size in dp for the current bubble size. */
    public int bubbleBtnDp() { int s = bubbleSize(); return s == 0 ? 34 : s == 2 ? 46 : 40; }
    /** Admin: also receive test (beta) builds. Hidden — tap the version 7 times. */
    public boolean betaUpdates() { return p.getBoolean("betaUpdates", false); }
    public void betaUpdates(boolean v) { p.edit().putBoolean("betaUpdates", v).apply(); }
    /** Language variety you're learning (instant translator answers like a local there). */
    public String learnDialect() { return p.getString("learnDialect", "es-CO"); }
    public void learnDialect(String v) { p.edit().putString("learnDialect", v).apply(); }
    /** Lessons: your level (A1–C1) and how much of the quiz is your own words (the rest is new words). */
    public String learnLevel() { return p.getString("learnLevel", "A2"); }
    public void learnLevel(String v) { p.edit().putString("learnLevel", v).apply(); }
    public int mixMine() { return p.getInt("mixMine", 70); }
    public void mixMine(int v) { p.edit().putInt("mixMine", v).apply(); }
    /** Ask bubble mode: "translate" (only translates), "lean" (translation first, quick answers too), "general" (assistant). */
    public String askMode() { return p.getString("askMode", "lean"); }
    public void askMode(String v) { p.edit().putString("askMode", v).apply(); }
    /** The always-on instant translator / ask bubble. */
    public boolean askBubble() { return p.getBoolean("askBubble", false); }
    public void askBubble(boolean v) { p.edit().putBoolean("askBubble", v).apply(); }
    public int askBubbleY(int def) { return p.getInt("askBubbleY", def); }
    public void setAskBubbleY(int v) { p.edit().putInt("askBubbleY", v).apply(); }
    public boolean askBubbleLeft() { return p.getBoolean("askBubbleLeft", false); }
    public void askBubbleLeft(boolean v) { p.edit().putBoolean("askBubbleLeft", v).apply(); }
    public void largeBubble(boolean v) { p.edit().putBoolean("largeBubble", v).apply(); }

    public String theme() { return p.getString("theme", "aurora"); }
    public void theme(String id) { p.edit().putString("theme", id).apply(); }

    public boolean haptics() { return p.getBoolean("haptics", true); }
    /** Feature switches: which buttons the bubble has. */
    public boolean featDictate() { return p.getBoolean("featDictate", true); }
    public void featDictate(boolean v) { p.edit().putBoolean("featDictate", v).apply(); }
    public boolean featImprove() { return p.getBoolean("featImprove", true); }
    public void featImprove(boolean v) { p.edit().putBoolean("featImprove", v).apply(); }
    /** Pause music / videos while recording (audio focus). */
    public boolean pauseMedia() { return p.getBoolean("pauseMedia", true); }
    public void pauseMedia(boolean v) { p.edit().putBoolean("pauseMedia", v).apply(); }
    public void haptics(boolean v) { p.edit().putBoolean("haptics", v).apply(); }
    /** Notify me if Android switches the bubble off (on by default). */
    public boolean offAlert() { return p.getBoolean("offAlert", true); }
    public void offAlert(boolean v) { p.edit().putBoolean("offAlert", v).apply(); }

    /** Your main language (explanations are written in it). Defaults to the first language you speak. */
    public String primaryLanguage() {
        String p0 = p.getString("primaryLang", null);
        if (p0 != null) return p0;
        java.util.List<String> mine = myLanguages();
        return mine.isEmpty() ? "en" : mine.get(0);
    }
    public void primaryLanguage(String code) { p.edit().putString("primaryLang", code).apply(); }

    /** Your "Translate to" list (Langs ids, e.g. es-CO, fr-FR) — separate from the languages you speak. */
    public String[] quickLangs() {
        String saved = p.getString("translateTo", null);
        if (saved != null) {
            java.util.List<String> out = new java.util.ArrayList<>();
            for (String id : saved.split(",")) if (Langs.byId(id.trim()) != null && !out.contains(id.trim())) out.add(id.trim());
            return out.toArray(new String[0]);
        }
        // first run after the update: start from what the translate button showed before, and keep it from now on
        String[] start = fromSpoken();
        translateTo(java.util.Arrays.asList(start));
        return start;
    }

    public void translateTo(java.util.List<String> ids) { p.edit().putString("translateTo", android.text.TextUtils.join(",", ids)).apply(); }

    private String[] fromSpoken() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String code : myLanguages()) {
            String id = variantFor(code);
            if (Langs.byId(id) == null) id = code;
            if (Langs.byId(id) != null && !out.contains(id)) out.add(id);
        }
        return out.toArray(new String[0]);
    }

    /** Which variety of a language you translate into. */
    public String variantFor(String code) {
        String def;
        switch (code) {
            case "es": def = "es-CO"; break;
            case "en": def = "en-US"; break;
            case "fr": def = "fr-FR"; break;
            case "pt": def = "pt-BR"; break;
            default: def = code;
        }
        return p.getString("variant_" + code, def);
    }
    public void variantFor(String code, String id) { p.edit().putString("variant_" + code, id).apply(); }

    public void quickLang(int i, String id) { p.edit().putString("quick" + i, id).apply(); }

    public int bubbleY(int def) { return p.getInt("bubbleY", def); }
    public boolean bubbleLeft() { return p.getBoolean("bubbleLeft", false); }
    public void bubblePos(int y, boolean left) { p.edit().putInt("bubbleY", y).putBoolean("bubbleLeft", left).apply(); }
    public void resetBubble() { p.edit().remove("bubbleY").remove("bubbleLeft").apply(); }
}
