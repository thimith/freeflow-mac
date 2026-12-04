package com.freeflow.bubble;

/**
 * "What's new" shown once after an update (instead of the welcome/setup).
 * When you ship user-visible changes: bump ID and replace LATEST.
 */
public final class WhatsNew {
    private WhatsNew() { }

    static final int ID = 11;
    private static final String[] LATEST = {
            "New: the smart bubble 😊 — tap it and ask “how do you say … in Spanish?” or any quick question. Turn it on under Features.",
            "Features: switch dictation, translation, text improvement and the smart bubble on or off — settings only show what you use.",
            "Separate lists for the languages you speak and the ones you translate to, with regional versions.",
            "A copy button after each dictation, music pauses while you talk, and no more made-up “thank you” at the end.",
            "Works in more places (like Instagram in Chrome), a new icon, and a cleaner settings screen.",
    };

    public static String[] latest() { return LATEST; }
    public static boolean pending(Prefs p) { return p.whatsNewSeen() < ID; }
    public static void markSeen(Prefs p) { p.whatsNewSeen(ID); }
}
