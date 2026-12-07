package com.freeflow.bubble;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Mini rings theme: everything is a small hollow ring (12 dp across), no icons, no capsule.
 * Improve violet · Translate teal · Dictate coral; the smart bubble takes its mode's colour.
 * Recording: the ring glows and circles ripple outward with your voice. Working: green ring with a
 * spinning gap. Done: one soft green ring goes out. Hold: a thin arc fills around the ring.
 * Only used when {@code theme.mini}; no full-screen effect.
 */
final class MiniFx {
    private MiniFx() { }

    static final int VIOLET = 0xFF8B7CF6, TEAL = 0xFF22B8A8, CORAL = 0xFFFF6B5B, AMBER = 0xFFF5A524;
    static final int GREEN = 0xFF34C759, GREY = 0xFF9AA5B1;

    /** Ring radius in dp (12 dp across). */
    static final float RING_DP = 6f;

    static int kindColor(BubbleButton.Kind k) {
        switch (k) {
            case EDIT: return VIOLET;
            case TRANSLATE: return TEAL;
            default: return CORAL;
        }
    }

    /** Smart bubble: Translate only teal, Mostly translate amber, Assistant violet. */
    static int modeColor(String mode) {
        if ("translate".equals(mode)) return TEAL;
        if ("general".equals(mode)) return VIOLET;
        return AMBER;
    }

    private static final RectF box = new RectF();

    /**
     * The ring itself. glow (px) &gt; 0 adds a coloured glow; gapStart (degrees) draws a ring with a gap
     * that starts there (pass NaN for a full ring).
     */
    static void ring(Canvas c, float cx, float cy, float r, int color, float alpha, float glow, float gapStart, float dp, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setPathEffect(null);
        p.setStrokeWidth(2.4f * dp);
        p.setColor(color);
        p.setAlpha(Math.round(255 * alpha));
        // a soft shadow so it reads on light and dark apps; a coloured glow while it's live
        if (glow > 0) p.setShadowLayer(glow, 0, 0, withAlpha(color, alpha));
        else p.setShadowLayer(2.5f * dp, 0, 0.8f * dp, withAlpha(0x66000000, alpha));
        if (Float.isNaN(gapStart)) c.drawCircle(cx, cy, r, p);
        else {
            box.set(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(box, gapStart, 297, false, p);
        }
        p.clearShadowLayer();
    }

    /** One expanding circle (voice ripple, or the done ring). */
    static void ripple(Canvas c, float cx, float cy, float r, int color, float alpha, float width, Paint p) {
        if (alpha <= 0) return;
        p.setStyle(Paint.Style.STROKE);
        p.setPathEffect(null);
        p.clearShadowLayer();
        p.setStrokeWidth(width);
        p.setColor(color);
        p.setAlpha(Math.round(255 * Math.min(1f, alpha)));
        c.drawCircle(cx, cy, r, p);
    }

    /** Hold: a thin arc that fills around the ring while you keep your finger on it. */
    static void holdArc(Canvas c, float cx, float cy, float r, int color, float progress, float dp, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setPathEffect(null);
        p.clearShadowLayer();
        p.setStrokeWidth(2f * dp);
        p.setColor(color);
        box.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(box, -90, 360 * Math.min(1f, progress), false, p);
    }

    /** The little × that cancels a recording. */
    static void cross(Canvas c, float cx, float cy, float s, float dp, boolean pressed, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setPathEffect(null);
        p.setStrokeWidth(2f * dp);
        p.setColor(pressed ? 0xFFFFFFFF : 0xFFB4BCC5);
        p.setShadowLayer(2.5f * dp, 0, 0.6f * dp, 0xAA000000);
        c.drawLine(cx - s, cy - s, cx + s, cy + s, p);
        c.drawLine(cx - s, cy + s, cx + s, cy - s, p);
        p.clearShadowLayer();
    }

    static int withAlpha(int color, float a) {
        int al = Math.round(((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
        return (al << 24) | (color & 0x00FFFFFF);
    }
}
