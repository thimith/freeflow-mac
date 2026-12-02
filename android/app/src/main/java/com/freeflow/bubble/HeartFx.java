package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;
import java.util.ArrayList;
import java.util.Random;

/**
 * Bubblegum hearts: hearts burst out of the mic while you talk (more when you're louder), drift up from the bottom,
 * and a big burst when the text lands. One transparent layer that ignores touches; everything drawn in one pass.
 * Self-limiting: at most ~60 hearts, and it gets lighter by itself if the phone starts dropping frames.
 */
public class HeartFx extends View {
    public interface Idle { void done(); }

    private static final class P { float x, y, vx, vy, g, r, vr, life, max, size; int color; }

    private static final int[] COLORS = {0xFFFF4F9A, 0xFFFF8FC1, 0xFFFF2D7A, 0xFFFFB3D4, 0xFFFF6FAE};
    private final ArrayList<P> ps = new ArrayList<>();
    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path heart = new Path();
    private final float dp;
    private final int[] loc = new int[2];
    private float ox, oy, level, spawnAcc;
    private boolean spawning, full;
    private int cap = 60, slow;
    private long lastNs;
    private Idle onIdle;

    public HeartFx(Context c, boolean fullScreen) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        full = fullScreen;
        // a unit heart centred on 0,0
        heart.moveTo(0, 0.35f);
        heart.cubicTo(-0.55f, -0.05f, -0.45f, -0.55f, 0, -0.25f);
        heart.cubicTo(0.45f, -0.55f, 0.55f, -0.05f, 0, 0.35f);
        heart.close();
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void setOnIdle(Idle i) { onIdle = i; }
    /** Where the hearts come from, in screen pixels (the mic's centre). */
    public void setOrigin(float x, float y) { ox = x; oy = y; }
    public void setLevel(float l) { level = level * 0.6f + Math.max(0, Math.min(1, l)) * 0.4f; }
    public void start() { spawning = true; lastNs = 0; invalidate(); }
    public void stopSpawning() { spawning = false; }

    /** The "text landed" finale. */
    public void burst() {
        int n = full ? 45 : 18;
        for (int i = 0; i < n; i++) add(true, false);
        invalidate();
    }

    private void add(boolean burst, boolean fromBottom) {
        if (ps.size() >= (burst ? cap + 40 : cap)) return;
        P p = new P();
        p.color = COLORS[rnd.nextInt(COLORS.length)];
        p.size = (burst ? 12 : 10) * dp + rnd.nextFloat() * (burst ? 20 : 14) * dp;
        p.r = rnd.nextFloat() * 40 - 20;
        p.vr = (rnd.nextFloat() - 0.5f) * (burst ? 300 : 160);
        if (fromBottom) {
            p.x = rnd.nextFloat() * getWidth() + loc[0];
            p.y = getHeight() + loc[1] + p.size;
            p.vx = (rnd.nextFloat() - 0.5f) * 20 * dp;
            p.vy = -(60 + rnd.nextFloat() * 70) * dp;
            p.g = 0;
            p.max = 5 + rnd.nextFloat() * 3;
        } else {
            double a = Math.PI * (1.0 + rnd.nextFloat());          // anywhere in the upper half
            float sp = full ? (burst ? 260 : 150) + rnd.nextFloat() * (burst ? 260 : 150)
                            : (burst ? 90 : 55) + rnd.nextFloat() * 50;
            p.x = ox; p.y = oy;
            p.vx = (float) Math.cos(a) * sp * dp / 2.6f;
            p.vy = (float) Math.sin(a) * sp * dp / 2.6f;
            p.g = (burst ? 110 : 50) * dp / 2.6f;
            p.max = full ? (burst ? 1.6f : 2.0f) + rnd.nextFloat() * 0.8f : 0.9f + rnd.nextFloat() * 0.4f;
        }
        ps.add(p);
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.elapsedRealtimeNanos();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.05f, (now - lastNs) / 1e9f);
        lastNs = now;
        getLocationOnScreen(loc);

        // phone struggling? fewer hearts, then only around the bubble
        if (dt > 0.028f) { if (++slow > 20) { slow = 0; cap = Math.max(15, cap - 10); if (cap <= 25) full = false; } }
        else slow = Math.max(0, slow - 1);

        if (spawning) {
            spawnAcc += dt * (full ? 5 + level * 26 : 3 + level * 10);
            while (spawnAcc >= 1) { spawnAcc -= 1; add(false, full && rnd.nextFloat() < 0.3f); }
        }

        for (int i = ps.size() - 1; i >= 0; i--) {
            P p = ps.get(i);
            p.life += dt;
            p.vy += p.g * dt;
            p.vx *= 0.995f;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.r += p.vr * dt;
            float k = p.life / p.max;
            if (k >= 1) { ps.remove(i); continue; }
            float a = k < 0.1f ? k / 0.1f : k > 0.6f ? (1 - k) / 0.4f : 1f;
            paint.setColor(p.color);
            paint.setAlpha((int) (255 * a));
            c.save();
            c.translate(p.x - loc[0], p.y - loc[1]);
            c.rotate(p.r);
            c.scale(p.size, p.size);
            c.drawPath(heart, paint);
            c.restore();
        }

        if (spawning || !ps.isEmpty()) postInvalidateOnAnimation();
        else if (onIdle != null) { Idle i = onIdle; onIdle = null; post(i::done); }
    }
}
