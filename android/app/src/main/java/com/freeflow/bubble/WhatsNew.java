package com.freeflow.bubble;

/**
 * "What's new" shown once after an update (instead of the welcome/setup).
 * When you ship user-visible changes: bump ID and replace LATEST.
 */
public final class WhatsNew {
    private WhatsNew() { }

    static final int ID = 12;
    private static final String[] LATEST = {
            "New: Spanish lessons — hold the smart bubble and tap Review. Quiz your saved words, discover 10 new words a day, and practise verbs by tense.",
            "Your word list: add words yourself, tap one to see examples, and watch each word's score fill up as you learn it.",
            "Hold the main bubble to copy your last two dictations, and undo a dictation right after it lands.",
            "Fixed: text sometimes pasted twice, and a false “didn't accept the text” after Improve.",
            "New icons, cleaner pop-ups, and recording stops when the screen turns off.",
    };

    public static String[] latest() { return LATEST; }
    public static boolean pending(Prefs p) { return p.whatsNewSeen() < ID; }
    public static void markSeen(Prefs p) { p.whatsNewSeen(ID); }
}
