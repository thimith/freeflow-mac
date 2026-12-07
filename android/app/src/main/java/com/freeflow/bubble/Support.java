package com.freeflow.bubble;

/** Transcription time: every recording adds to a running total, shown in the settings header. */
public final class Support {
    private Support() { }

    /** Add recording time to the total. */
    static void add(Prefs p, long ms) { p.recordedMs(p.recordedMs() + Math.max(0, ms)); }

    /** "12 min" under an hour, "3 h 12 min" after that. */
    static String format(long ms) {
        long min = ms / 60_000;
        if (min < 60) return min + " min";
        return (min / 60) + " h " + (min % 60) + " min";
    }
}
