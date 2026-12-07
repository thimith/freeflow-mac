package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

/**
 * Arc reactor "target lock": sonar rings pulse out of the bubble while you talk (more and stronger when you're
 * louder), contacts around the screen get picked up by the rings and locked with brackets + a range readout, and
 * one bright shockwave goes out when the text lands. Voice edit also locks onto the text field you're editing;
 * Translate (no voice) does one radar sweep that finds the text field instead.
 * Full screen off: the rings stay small around the bubble and there are no contacts.
 * Same overlay contract as {@link HeartFx}: ignores touches, stops spawning on request, tells the host when it's idle.
 */
public class ArcSonarFx extends HeartFx {
    private static final int CYAN = 0xFF4FE3FF, RED = 0xFFFF3B30, SHADE = 0xFF061420;
    private static final long RING_MS = 2600, BLIP_MS = 2600, SHOCK_MS = 1200, SWEEP_MS = 1500;

    private static final class Ring { long t; float power; }
    private static final class Blip { float x, y; long t; int id; }

    private final ArrayList<Ring> rings = new ArrayList<>();
    private final ArrayList<Blip> blips = new ArrayList<>();
    private final float[][] spots = new float[9][2];
    private final Random rnd = new Random();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final int[] loc = new int[2];
    private final RectF field = new RectF();
    private float ox, oy, level;
    private boolean spawning, full, hasField, sweep, spotsReady;
    private float sweepTo;
    private long lastRing, lockAt, releaseAt, shockAt, sweepAt, startAt;
    private int slow;
    private long lastNs;
    private Idle onIdle;

    public ArcSonarFx(Context c, boolean fullScreen) {
        super(c, fullScreen);
        dp = c.getResources().getDisplayMetrics().density;
        full = fullScreen;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.SQUARE);
        label.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        label.setTextSize(9.5f * dp);
    }

    @Override public void setOrigin(float x, float y) { ox = x; oy = y; }
    @Override public void setLevel(float l) { level = level * 0.6f + Math.max(0, Math.min(1, l)) * 0.4f; }
    @Override public void start() { spawning = true; startAt = now(); lastNs = 0; invalidate(); }
    @Override public void stopSpawning() { spawning = false; }

    /** The host wants to wrap up: let go of the text lock so we can go idle. */
    @Override public void setOnIdle(Idle i) { onIdle = i; release(); invalidate(); }

    /** The text landed: one bright shockwave, and the lock lets go. */
    @Override public void burst() { shockAt = now(); release(); invalidate(); }

    /** Screen bounds of the text field to lock onto (Voice edit, Translate). lockDelayMs: when the brackets start closing in. */
    public void lockField(Rect screen, long lockDelayMs) {
        if (screen == null || screen.isEmpty()) return;
        field.set(screen);
        hasField = true;
        lockAt = now() + lockDelayMs;
        releaseAt = 0;
    }

    /** Translate: no voice, so one radar sweep from the button finds the text field, then it holds the lock. */
    public void startSweep(Rect screen) {
        sweep = true;
        sweepAt = startAt = now();
        spawning = false;
        // the beam turns clockwise and crosses the text field at 85% of the sweep, then the lock starts
        sweepTo = screen == null || screen.isEmpty() ? 0f
                : (float) Math.toDegrees(Math.atan2(screen.exactCenterY() - oy, screen.exactCenterX() - ox));
        lockField(screen, SWEEP_MS * 85 / 100);
        lastNs = 0;
        invalidate();
    }

    private void release() { if (hasField && releaseAt == 0) releaseAt = now(); }

    private static long now() { return SystemClock.elapsedRealtime(); }

    private void makeSpots() {
        // hidden contacts spread over the screen, kept away from the bubble itself
        int w = getWidth(), h = getHeight();
        for (float[] s : spots) {
            for (int tries = 0; tries < 8; tries++) {
                s[0] = loc[0] + (0.08f + rnd.nextFloat() * 0.84f) * w;
                s[1] = loc[1] + (0.06f + rnd.nextFloat() * 0.7f) * h;
                if (Math.hypot(s[0] - ox, s[1] - oy) > 90 * dp) break;
            }
        }
        spotsReady = true;
    }

    @Override
    protected void onDraw(Canvas c) {
        long t = now();
        long ns = SystemClock.elapsedRealtimeNanos();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.05f, (ns - lastNs) / 1e9f);
        lastNs = ns;
        getLocationOnScreen(loc);
        if (!spotsReady && getWidth() > 0) makeSpots();
        c.translate(-loc[0], -loc[1]);   // draw in screen coordinates

        // phone struggling? drop to the small version
        if (dt > 0.028f) { if (++slow > 20) { slow = 0; full = false; } } else slow = Math.max(0, slow - 1);

        float maxR = full ? (float) Math.hypot(Math.max(ox - loc[0], loc[0] + getWidth() - ox), Math.max(oy - loc[1], loc[1] + getHeight() - oy)) : 150 * dp;

        // a whisper of shade so cyan still reads over white apps
        boolean busy = spawning || sweep || !rings.isEmpty() || !blips.isEmpty() || hasField || shockAt > 0;
        if (full && busy) {
            float in = Math.min(1, (t - startAt) / 250f);
            dot.setColor(SHADE);
            dot.setAlpha((int) (26 * in));
            c.drawRect(loc[0], loc[1], loc[0] + getWidth(), loc[1] + getHeight(), dot);
        }

        // new ring: every ~0.9 s in silence, ~0.4 s when you're loud
        if (spawning && t - lastRing > 900 - 500 * level) {
            Ring r = new Ring(); r.t = t; r.power = 0.35f + level * 0.65f;
            rings.add(r); lastRing = t;
        }

        for (int i = rings.size() - 1; i >= 0; i--) {
            Ring r = rings.get(i);
            float k = (t - r.t) / (float) RING_MS;
            if (k >= 1) { rings.remove(i); continue; }
            float rad = 24 * dp + k * maxR * 0.9f, prev = 24 * dp + Math.max(0, k - dt * 1000 / RING_MS) * maxR * 0.9f;
            float a = (1 - k) * r.power;
            stroke(c, ox, oy, rad, (1 + 2 * r.power) * dp, a * 0.8f);
            line.setStrokeWidth(10 * dp); line.setColor(CYAN); line.setAlpha((int) (255 * a * 0.12f));
            c.drawCircle(ox, oy, rad, line);
            // contacts this ring just passed over
            if (full && r.power > 0.45f && blips.size() < 5) {
                for (int s = 0; s < spots.length; s++) {
                    float d = (float) Math.hypot(spots[s][0] - ox, spots[s][1] - oy);
                    if (d > prev && d <= rad && rnd.nextInt(3) == 0 && !showing(s, t)) {
                        Blip b = new Blip(); b.x = spots[s][0]; b.y = spots[s][1]; b.t = t; b.id = s;
                        blips.add(b);
                    }
                }
            }
        }

        for (int i = blips.size() - 1; i >= 0; i--) {
            Blip b = blips.get(i);
            long age = t - b.t;
            if (age >= BLIP_MS) { blips.remove(i); continue; }
            drawBlip(c, b, age);
        }

        if (sweep) {
            float k = (t - sweepAt) / (float) SWEEP_MS;
            if (k >= 1) sweep = false;
            else drawSweep(c, k, maxR);
        }

        if (hasField) {
            if (!drawLock(c, t)) hasField = false;
        }

        if (shockAt > 0) {
            float k = (t - shockAt) / (float) SHOCK_MS;
            if (k >= 1) shockAt = 0;
            else {
                float rad = 24 * dp + k * (full ? maxR : 200 * dp);
                stroke(c, ox, oy, rad, (6 - 4 * k) * dp, 1 - k);
            }
        }

        boolean alive = spawning || sweep || !rings.isEmpty() || !blips.isEmpty() || hasField || shockAt > 0;
        if (alive) postInvalidateOnAnimation();
        else if (onIdle != null) { Idle i = onIdle; onIdle = null; post(i::done); }
    }

    private boolean showing(int id, long t) {
        for (Blip b : blips) if (b.id == id && t - b.t < 1500) return true;
        return false;
    }

    /** A cyan line with a faint dark halo under it, so it shows on light and dark apps. */
    private void stroke(Canvas c, float x, float y, float r, float w, float a) {
        if (a <= 0) return;
        line.setStrokeWidth(w + 2 * dp); line.setColor(SHADE); line.setAlpha((int) (255 * a * 0.35f));
        c.drawCircle(x, y, r, line);
        line.setStrokeWidth(w); line.setColor(CYAN); line.setAlpha((int) (255 * Math.min(1, a)));
        c.drawCircle(x, y, r, line);
    }

    private void drawBlip(Canvas c, Blip b, long age) {
        float a = 1 - age / (float) BLIP_MS;
        float lock = Math.min(1, age / 350f);
        dot.setColor(CYAN); dot.setAlpha((int) (255 * a));
        dot.setShadowLayer(8 * dp, 0, 0, CYAN);
        c.drawCircle(b.x, b.y, 3.5f * dp, dot);
        dot.clearShadowLayer();
        line.setStrokeWidth(1 * dp); line.setColor(CYAN); line.setAlpha((int) (128 * a));
        c.drawCircle(b.x, b.y, (3.5f + 9 * (1 - a)) * dp, line);
        float sz = (22 - 10 * lock) * dp, l = 5 * dp;
        brackets(c, b.x - sz, b.y - sz, b.x + sz, b.y + sz, l, 1.5f * dp, lock < 1 ? CYAN : RED, a);
        int range = Math.round((float) Math.hypot(b.x - ox, b.y - oy) / dp / 10);
        String s = String.format(Locale.US, "TGT-%02d  %dm", b.id + 1, range);
        text(c, s, b.x + 14 * dp, b.y - 12 * dp, CYAN, a);
    }

    /** Brackets closing in on the text field, cyan while acquiring, red once locked. False when fully faded out. */
    private boolean drawLock(Canvas c, long t) {
        if (t < lockAt) return true;
        float a = 1;
        if (releaseAt > 0) { a = 1 - (t - releaseAt) / 300f; if (a <= 0) return false; }
        float lock = Math.min(1, (t - lockAt) / 450f);
        float pad = (26 - 20 * lock) * dp;
        int col = lock < 1 ? CYAN : RED;
        brackets(c, field.left - pad, field.top - pad, field.right + pad, field.bottom + pad, 10 * dp, 2 * dp, col, a);
        text(c, lock < 1 ? "ACQUIRING…" : "TARGET · TEXT", field.left - pad, field.top - pad - 6 * dp, col, a);
        return true;
    }

    private void drawSweep(Canvas c, float k, float maxR) {
        float ang = sweepTo - 110 + k * 130;
        float r = full ? maxR : 150 * dp;
        SweepGradient g = new SweepGradient(ox, oy,
                new int[]{0x004FE3FF, 0x004FE3FF, 0x594FE3FF, 0x004FE3FF},
                new float[]{0f, 0.86f, 0.999f, 1f});
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setRotate(ang, ox, oy);
        g.setLocalMatrix(m);
        dot.setShader(g);
        dot.setAlpha(255);
        c.drawCircle(ox, oy, r, dot);
        dot.setShader(null);
        double rad = Math.toRadians(ang);
        line.setStrokeWidth(1.5f * dp); line.setColor(CYAN); line.setAlpha(180);
        c.drawLine(ox, oy, ox + (float) Math.cos(rad) * r, oy + (float) Math.sin(rad) * r, line);
    }

    private void brackets(Canvas c, float x0, float y0, float x1, float y1, float l, float w, int col, float a) {
        line.setStrokeWidth(w); line.setColor(col); line.setAlpha((int) (255 * a));
        c.drawLine(x0, y0, x0 + l, y0, line); c.drawLine(x0, y0, x0, y0 + l, line);
        c.drawLine(x1, y0, x1 - l, y0, line); c.drawLine(x1, y0, x1, y0 + l, line);
        c.drawLine(x0, y1, x0 + l, y1, line); c.drawLine(x0, y1, x0, y1 - l, line);
        c.drawLine(x1, y1, x1 - l, y1, line); c.drawLine(x1, y1, x1, y1 - l, line);
    }

    private void text(Canvas c, String s, float x, float y, int col, float a) {
        label.setStyle(Paint.Style.STROKE); label.setStrokeWidth(3 * dp); label.setColor(SHADE); label.setAlpha((int) (140 * a));
        c.drawText(s, x, y, label);
        label.setStyle(Paint.Style.FILL); label.setColor(col); label.setAlpha((int) (255 * a));
        c.drawText(s, x, y, label);
    }
}
