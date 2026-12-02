package com.freeflow.bubble;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** "Support FreeFlow": donation links + when to ask (by recording time, not by days). */
public final class Support {
    private Support() { }

    /** Change this one line to switch provider. (Buy Me a Coffee can't pre-fill an amount: people pick on the page.) */
    static final String LINK = "https://buymeacoffee.com/tbonetools";
    static final long FIRST_ASK_MS = 30L * 60_000;          // 30 min of recording
    static final long AFTER_LATER_MS = 30L * 60_000;        // "Maybe later" → another 30 min
    static final long AFTER_DONATE_MS = 5L * 60 * 60_000;   // tapped an amount → 5 h

    static final String MESSAGE = "Hi, I'm Thierry 👋 I built FreeFlow for fun, to help people talk instead of type. "
            + "It's free. If it makes your day easier and you feel like supporting it, any amount helps 🙏";

    /** The support note in the phone's language (can be changed remotely: "support_message"). */
    static String message(Context c) { return Remote.text(c, "support_message", L.t(MESSAGE)); }

    /** Add recording time; true if it's time to ask. */
    static boolean addAndCheck(Prefs p, long ms) {
        long total = p.recordedMs() + Math.max(0, ms);
        p.recordedMs(total);
        long next = p.supportAskAtMs() > 0 ? p.supportAskAtMs() : FIRST_ASK_MS;
        return total >= next;
    }

    static void later(Prefs p) { p.supportAskAtMs(p.recordedMs() + AFTER_LATER_MS); }

    static void donate(Context c, Prefs p) {
        p.supportAskAtMs(p.recordedMs() + AFTER_DONATE_MS);
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Remote.str(c, "support_link", LINK))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) { }
    }
}
