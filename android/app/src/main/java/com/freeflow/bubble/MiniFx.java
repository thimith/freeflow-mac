package com.freeflow.bubble;

import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * Mini icons theme: the bubbles are bare white icons (no circle, no capsule) with a soft dark shadow so they
 * read on light and dark apps. Recording = one thin white wave line beside the icon with a little × at its far
 * end. Working = the line goes faint and a short green dash slides along it. Done = a small green check.
 * Only used when {@code theme.mini}; no full-screen effect.
 */
final class MiniFx {
    private MiniFx() { }

    static final int CORAL = 0xFFFF6B5B, VIOLET = 0xFF8B7CF6, TEAL = 0xFF22B8A8, AMBER = 0xFFF5A524;
    static final int GREEN = 0xFF34C759, GREY = 0xFF9AA5B1, ICON = 0xFFFFFFFF;

    /** Icon "radius" handed to the BubbleButton icon painters (~18 dp tall icons). */
    static final float ICON_DP = 18f;

    /** Frosted dark backing: the pill behind the three icons, the circle behind the smart bubble,
     *  and slim chips behind the smart bubble's small labels. Dark see-through so white stays readable. */
    static final int FROST = 0x940E1014, FROST_EDGE = 0x1AFFFFFF;
    static GradientDrawable frost(float dp, boolean oval, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        if (oval) g.setShape(GradientDrawable.OVAL); else g.setCornerRadius(radiusDp * dp);
        g.setColor(FROST);
        g.setStroke(Math.max(1, Math.round(dp)), FROST_EDGE);
        return g;
    }

    /** Icons follow Bubble size: Small / Medium / Large buttons (34 / 40 / 46 dp) → ~15 / 18 / 21 dp icons. */
    static float iconScale(float viewPx, float dp) { return viewPx <= 0 ? 1f : Math.max(0.7f, Math.min(1.3f, viewPx / (40f * dp))); }

    /** Smart bubble mode label colour: Translate only teal, Mostly translate amber, Assistant violet. */
    static int modeColor(String mode) {
        if ("translate".equals(mode)) return TEAL;
        if ("general".equals(mode)) return VIOLET;
        return AMBER;
    }

    /** The soft shadow every Mini element gets, so white reads on white apps too. */
    static void shadow(Paint p, float dp) { p.setShadowLayer(2.6f * dp, 0, 0.8f * dp, 0x8C000000); }

    private static final Path line = new Path();

    /**
     * The recording wave: a thin white line from x0 (next to the icon) to x1, moving with the voice.
     * level 0..1 (smoothed); t = time in ms for the flow.
     */
    static void wave(Canvas c, float x0, float x1, float cy, float level, long t, float dp, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setPathEffect(null);
        p.setStrokeWidth(1.6f * dp);
        p.setColor(ICON);
        shadow(p, dp);
        line.reset();
        int n = 60;
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n, x = x0 + (x1 - x0) * f;
            float env = (float) Math.sin(Math.PI * Math.min(1f, f * 1.05f));
            float y = cy + (float) (Math.sin(f * 22 - t / 70.0) * Math.sin(f * 7 + t / 310.0)) * level * 10 * dp * env;
            if (i == 0) line.moveTo(x, y); else line.lineTo(x, y);
        }
        c.drawPath(line, p);
        p.clearShadowLayer();
    }

    /** Working: a faint hairline with a short green dash sliding back and forth along it. */
    static void work(Canvas c, float x0, float x1, float cy, long t, float dp, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setPathEffect(null);
        p.clearShadowLayer();
        p.setStrokeWidth(1.2f * dp);
        p.setColor(0x59FFFFFF);
        shadow(p, dp);
        c.drawLine(x0, cy, x1, cy, p);
        float lo = Math.min(x0, x1), hi = Math.max(x0, x1), len = (hi - lo) * 0.28f;
        float k = (float) (Math.sin(t / 260.0) + 1) / 2f, s = lo + (hi - lo - len) * k;
        p.setStrokeWidth(2f * dp);
        p.setColor(GREEN);
        c.drawLine(s, cy, s + len, cy, p);
        p.clearShadowLayer();
    }

    /** The little × that cancels a recording. */
    static void cross(Canvas c, float cx, float cy, float s, float dp, boolean pressed, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setPathEffect(null);
        p.setStrokeWidth(1.8f * dp);
        p.setColor(pressed ? 0xFFFFFFFF : 0xFFD7DCE2);
        shadow(p, dp);
        c.drawLine(cx - s, cy - s, cx + s, cy + s, p);
        c.drawLine(cx - s, cy + s, cx + s, cy - s, p);
        p.clearShadowLayer();
    }

    /** Done: a small green check. */
    static void check(Canvas c, float cx, float cy, float dp, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setPathEffect(null);
        p.setStrokeWidth(2.2f * dp);
        p.setColor(GREEN);
        shadow(p, dp);
        line.reset();
        line.moveTo(cx - 6 * dp, cy);
        line.lineTo(cx - 1.8f * dp, cy + 4.2f * dp);
        line.lineTo(cx + 6.5f * dp, cy - 4.5f * dp);
        c.drawPath(line, p);
        p.clearShadowLayer();
    }
}
