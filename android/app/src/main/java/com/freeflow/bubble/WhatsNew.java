package com.freeflow.bubble;

/**
 * "What's new" shown once after an update (instead of the welcome/setup).
 * When you ship user-visible changes: bump ID and replace LATEST.
 */
public final class WhatsNew {
    private WhatsNew() { }

    static final int ID = 10;
    private static final String[] LATEST = {
            "FreeFlow Bubble is now VoxFlow 1.00 🎉 Same app, new name — your settings stay.",
            "Share with a friend: the button at the top sends them a simple download page.",
            "Updates show their size and a progress bar, and the reminder only pops up every 3 days.",
            "The bubble now checks it really appeared, and puts itself back if Android hid it.",
    };

    public static String[] latest() { return LATEST; }
    public static boolean pending(Prefs p) { return p.whatsNewSeen() < ID; }
    public static void markSeen(Prefs p) { p.whatsNewSeen(ID); }
}
