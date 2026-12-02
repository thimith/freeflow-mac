package com.freeflow.bubble;

/**
 * "What's new" shown once after an update (instead of the welcome/setup).
 * When you ship user-visible changes: bump ID and replace LATEST.
 */
public final class WhatsNew {
    private WhatsNew() { }

    static final int ID = 7;
    private static final String[] LATEST = {
            "Updates now show at the top of your screen, with Update or Later.",
            "Bubble not showing? Pull down quick settings and tap “FreeFlow report” right away — add it from Advanced → Diagnostics.",
            "New theme: Bubblegum hearts — the bubble dances and hearts fly while you talk.",
    };

    public static String[] latest() { return LATEST; }
    public static boolean pending(Prefs p) { return p.whatsNewSeen() < ID; }
    public static void markSeen(Prefs p) { p.whatsNewSeen(ID); }
}
