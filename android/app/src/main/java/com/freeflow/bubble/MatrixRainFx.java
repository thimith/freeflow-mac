package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Random;

/**
 * Matrix code rain while you talk. Full screen: faint green columns fall down the whole screen behind everything.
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

    @Override public void setOnIdle(Idle i) { onIdle = i; }
    @Override public void setOrigin(float x, float y) { ox = x; oy = y; }
    @Override public void setLevel(float l) { level = level * 0.6f + Math.max(0, Math.min(1, l)) * 0.4f; }
    @Override public void start() { spawning = true; lastNs = 0; invalidate(); }
    @Override public void stopSpawning() { spawning = false; }

    /** The text landed: one quick bright wave. */
    @Override public void burst() {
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

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.elapsedRealtimeNanos();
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
