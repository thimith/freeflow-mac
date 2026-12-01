package com.freeflow.bubble;

/**
 * "What's new" shown once after an update (instead of the welcome/setup).
 * When you ship user-visible changes: bump ID and replace LATEST.
 */
public final class WhatsNew {
    private WhatsNew() { }

    static final int ID = 5;
    private static final String[] LATEST = {
            "New theme: Arc reactor — rings that spin up while you talk. Themes are now on the main settings screen.",
            "Something not working? Tap “Report a bug” at the bottom of the settings — it opens an email with the details filled in.",
    };

    public static String[] latest() { return LATEST; }
    public static boolean pending(Prefs p) { return p.whatsNewSeen() < ID; }
    public static void markSeen(Prefs p) { p.whatsNewSeen(ID); }
}
