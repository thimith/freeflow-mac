package com.freeflow.bubble;

/**
 * "What's new" shown once after an update (instead of the welcome/setup).
 * When you ship user-visible changes: bump ID and replace LATEST.
 */
public final class WhatsNew {
    private WhatsNew() { }

    static final int ID = 1;
    private static final String[] LATEST = {
            "Simpler settings: power-user options are now under “Advanced settings”.",
            "FreeFlow now speaks your phone's language (English, French or Spanish).",
            "Don't need translation? Turn off the translate button and the bubble gets smaller.",
    };

    public static String[] latest() { return LATEST; }
    public static boolean pending(Prefs p) { return p.whatsNewSeen() < ID; }
    public static void markSeen(Prefs p) { p.whatsNewSeen(ID); }
}
