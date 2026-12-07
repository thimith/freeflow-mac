package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Random;

/**
 * Matrix code rain while you talk. Full screen: like the movie — every column streams code under a dark green veil
 * that fades in while you talk and out when you stop (the writing bubble stays clear on top).
 * Off: a few short columns drip around the bubble only. Same overlay contract as {@link HeartFx} (it ignores touches,
 * stops spawning when you stop talking, and tells the host when the last drop has gone), so the service can
 * use either. Gets lighter by itself if the phone starts dropping frames.
 */
public class MatrixRainFx extends HeartFx {
    private static final class Drop { float x, y, v, top, bottom; int len; char[] g; float alpha; }

    private final ArrayList<Drop> drops = new ArrayList<>();
    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp, glyph;
    private final int[] loc = new int[2];
    private float ox, oy, level, spawnAcc;
    private boolean spawning, full;
    private int cap, slow;
    private long lastNs;
    private Idle onIdle;

    public MatrixRainFx(Context c, boolean fullScreen) {
        super(c, fullScreen);
        dp = c.getResources().getDisplayMetrics().density;
        full = fullScreen;
        cap = full ? 46 : 12;
        glyph = 14 * dp;
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(glyph);
    }

    // ── full-screen mode: one stream per column over a grid of flickering glyphs ──
    private char[][] grid;
    private float[] sy, sv;
    private int[] slen;
    private boolean[] son;
    private int cols, rows;
    private float veil;          // 0..1 → 0..62% dark green
    private boolean thin;        // phone really struggling: every other column only
    private final android.graphics.RectF clear = new android.graphics.RectF();
    private final Paint veilPaint = new Paint();

    /** Screen area (the writing bubble) the veil and the rain leave alone. */
    public void keepClear(android.graphics.RectF r) { clear.set(r); invalidate(); }

    @Override public void setOnIdle(Idle i) { onIdle = i; }
    @Override public void setOrigin(float x, float y) { ox = x; oy = y; }
    @Override public void setLevel(float l) { level = level * 0.6f + Math.max(0, Math.min(1, l)) * 0.4f; }
    @Override public void start() { spawning = true; lastNs = 0; invalidate(); }
    @Override public void stopSpawning() { spawning = false; }

    /** The text landed: one quick bright wave. */
    @Override public void burst() {
        if (full && sv != null) { for (int i = 0; i < cols; i++) sv[i] *= 1.6f; invalidate(); return; }
        int n = full ? 18 : 6;
        for (int i = 0; i < n; i++) add(1.6f);
        invalidate();
    }

    private void add(float speedUp) {
        if (drops.size() >= cap + 20) return;
        Drop d = new Drop();
        d.len = 6 + rnd.nextInt(full ? 12 : 6);
        d.g = new char[d.len];
        for (int i = 0; i < d.len; i++) d.g[i] = MatrixFx.ALPHABET.charAt(rnd.nextInt(MatrixFx.ALPHABET.length()));
        d.v = (full ? 160 : 90) * dp * (1 + rnd.nextFloat()) * speedUp;
        if (full) {
            // snap to a column grid so it reads as "the" rain, not confetti
            int cols = Math.max(1, (int) (getWidth() / (glyph * 1.15f)));
            d.x = loc[0] + (rnd.nextInt(cols) + 0.5f) * getWidth() / (float) cols;
            d.top = loc[1];
            d.bottom = loc[1] + getHeight();
            d.y = d.top - rnd.nextFloat() * 120 * dp;
            d.alpha = 0.35f + rnd.nextFloat() * 0.25f;   // faint: you can still read what's underneath
        } else {
            d.x = ox + (rnd.nextInt(9) - 4) * glyph * 1.1f;
            d.top = oy - 110 * dp;
            d.bottom = oy + 110 * dp;
            d.y = d.top + rnd.nextFloat() * 40 * dp;
            d.alpha = 0.55f + rnd.nextFloat() * 0.3f;
        }
        drops.add(d);
    }

    private char rndGlyph() { return MatrixFx.ALPHABET.charAt(rnd.nextInt(MatrixFx.ALPHABET.length())); }

    private void newStream(int i, boolean anywhere) {
        float h = getHeight();
        sy[i] = anywhere ? -rnd.nextFloat() * h : -rnd.nextFloat() * 200 * dp;
        sv[i] = (130 + rnd.nextFloat() * 170) * dp;
        slen[i] = 10 + rnd.nextInt(22);
        son[i] = true;
    }

    private void drawFull(Canvas c, float dt) {
        if (grid == null) {
            if (getWidth() == 0) { postInvalidateOnAnimation(); return; }
            cols = Math.max(1, (int) (getWidth() / glyph));
            rows = (int) (getHeight() / glyph) + 2;
            grid = new char[cols][rows];
            for (int i = 0; i < cols; i++) for (int j = 0; j < rows; j++) grid[i][j] = rndGlyph();
            sy = new float[cols]; sv = new float[cols]; slen = new int[cols]; son = new boolean[cols];
            for (int i = 0; i < cols; i++) newStream(i, true);
        }
        veil = Math.max(0, Math.min(1, veil + (spawning ? dt * 3f : -dt * 1.4f)));
        boolean clr = !clear.isEmpty();
        if (clr) { c.save(); clipOut(c); }
        if (veil > 0) {
            veilPaint.setColor(0xFF000800);
            veilPaint.setAlpha((int) (158 * veil));   // ~62%
            c.drawRect(0, 0, getWidth(), getHeight(), veilPaint);
        }
        float colW = getWidth() / (float) cols;
        boolean any = false;
        for (int i = 0; i < cols; i++) {
            if (thin && (i & 1) == 1) continue;
            if (!son[i]) continue;
            any = true;
            sy[i] += sv[i] * (1 + level * 0.5f) * dt;
            int head = (int) (sy[i] / glyph);
            if ((head - slen[i]) * glyph > getHeight()) {
                if (spawning) newStream(i, false); else son[i] = false;
                continue;
            }
            float x = (i + 0.5f) * colW;
            for (int k = 0; k < slen[i]; k++) {
                int r = head - k;
                if (r < 0 || r >= rows) continue;
                if (rnd.nextInt(30) == 0) grid[i][r] = rndGlyph();
                float a = (k == 0 ? 1f : 0.9f * (1 - k / (float) slen[i])) * Math.max(veil, spawning ? 0.3f : veil);
                paint.setColor(k == 0 ? 0xFFDCFFDC : MatrixFx.GREEN);
                paint.setAlpha((int) (255 * a));
                if (k == 0) paint.setShadowLayer(6 * dp, 0, 0, MatrixFx.GREEN); else paint.clearShadowLayer();
                c.drawText(grid[i], r, 1, x, r * glyph, paint);
            }
        }
        paint.clearShadowLayer();
        if (clr) c.restore();
        if (spawning || any || veil > 0) postInvalidateOnAnimation();
        else if (onIdle != null) { Idle i = onIdle; onIdle = null; post(i::done); }
    }

    private void clipOut(Canvas c) {
        getLocationOnScreen(loc);
        android.graphics.RectF r = new android.graphics.RectF(clear);
        r.offset(-loc[0], -loc[1]);
        if (android.os.Build.VERSION.SDK_INT >= 26) c.clipOutRect(r);
        else c.clipRect(r, android.graphics.Region.Op.DIFFERENCE);
    }

    private int slowFull;

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.elapsedRealtimeNanos();
        if (full) {
            float dt = lastNs == 0 ? 0.016f : Math.min(0.05f, (now - lastNs) / 1e9f);
            lastNs = now;
            // only thin it out if the phone is really struggling (sustained < ~22 fps)
            if (dt > 0.045f) { if (++slowFull > 45 && !thin) thin = true; } else slowFull = Math.max(0, slowFull - 1);
            drawFull(c, dt);
            return;
        }
        float dt = lastNs == 0 ? 0.016f : Math.min(0.05f, (now - lastNs) / 1e9f);
        lastNs = now;
        getLocationOnScreen(loc);

        // phone struggling? fewer drops, then only around the bubble
        if (dt > 0.028f) { if (++slow > 20) { slow = 0; cap = Math.max(8, cap - 8); if (cap <= 16) full = false; } }
        else slow = Math.max(0, slow - 1);

        if (spawning && drops.size() < cap) {
            spawnAcc += dt * (full ? 6 + level * 22 : 2 + level * 7);
            while (spawnAcc >= 1) { spawnAcc -= 1; add(1f); }
        }

        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            d.y += d.v * dt;
            if (d.y - d.len * glyph > d.bottom) { drops.remove(i); continue; }
            if (rnd.nextInt(8) == 0) d.g[rnd.nextInt(d.len)] = MatrixFx.ALPHABET.charAt(rnd.nextInt(MatrixFx.ALPHABET.length()));
            for (int j = 0; j < d.len; j++) {
                float y = d.y - j * glyph;
                if (y < d.top || y > d.bottom + glyph) continue;
                float a = d.alpha * (1 - j / (float) d.len);
                if (!full) {   // local: fade out away from the bubble
                    float dist = Math.abs(y - oy) / (d.bottom - oy);
                    a *= Math.max(0, 1 - dist);
                }
                paint.setColor(j == 0 ? 0xFFCCFFCC : MatrixFx.GREEN);
                paint.setAlpha((int) (255 * Math.min(1, a)));
                c.drawText(String.valueOf(d.g[j]), d.x - loc[0], y - loc[1], paint);
            }
        }

        if (spawning || !drops.isEmpty()) postInvalidateOnAnimation();
        else if (onIdle != null) { Idle i = onIdle; onIdle = null; post(i::done); }
    }
}
