package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** A self-drawn bubble button (mic, translate, ✨ edit), styled by the current Theme. */
public class BubbleButton extends View {
    public enum Kind { MIC, TRANSLATE, EDIT }
    public enum State { IDLE, RECORDING, EDIT_RECORDING, BUSY, DONE, ERROR, WHITE }

    private final Kind kind;
    private Theme theme;
    private State state = State.IDLE;
    private float level, spin;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;

    public BubbleButton(Context c, Kind kind, Theme theme) {
        super(c);
        this.kind = kind;
        this.theme = theme;
        dp = c.getResources().getDisplayMetrics().density;
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeCap(Paint.Cap.ROUND);
        icon.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    // estimated progress drawn as a green ring around the button (with a spinning arc) while it works
    private long workStart, workEstimate;
    private boolean workDone;
    private float wheel;
    private final Paint progRing = new Paint(Paint.ANTI_ALIAS_FLAG);

    public void startProgress(long ms) { workStart = android.os.SystemClock.elapsedRealtime(); workEstimate = Math.max(400, ms); workDone = false; invalidate(); }
    public void finishProgress() { if (workStart > 0) { workDone = true; invalidate(); postDelayed(() -> { workStart = 0; invalidate(); }, 450); } }
    public void clearProgress() { workStart = 0; workDone = false; invalidate(); }

    @Override
    public void draw(android.graphics.Canvas c) {
        super.draw(c);
        if (workStart == 0 || theme.matrix || theme.mini) return;   // Matrix: the falling code is the progress; Mini: the green spinning ring
        float d = getResources().getDisplayMetrics().density;
        float p = workDone ? 1f : (float) Math.min(0.92, 0.92 * (1 - Math.exp(-2.2 * (android.os.SystemClock.elapsedRealtime() - workStart) / (double) workEstimate)));
        float w = getWidth(), hh = getHeight(), r = Math.min(w, hh) / 2f - 1.6f * d;
        android.graphics.RectF o = new android.graphics.RectF(w / 2 - r, hh / 2 - r, w / 2 + r, hh / 2 + r);
        progRing.setStyle(Paint.Style.STROKE);
        progRing.setStrokeCap(Paint.Cap.ROUND);
        progRing.setStrokeWidth(2.6f * d);
        progRing.setColor(0x334ADE80);
        c.drawArc(o, 0, 360, false, progRing);
        progRing.setColor(0xFF4ADE80);
        c.drawArc(o, -90, 360 * p, false, progRing);
        if (!workDone) {   // the spinning wheel on top
            progRing.setStrokeWidth(1.6f * d);
            progRing.setColor(0xCCFFFFFF);
            float r2 = r - 4.5f * d;
            c.drawArc(new android.graphics.RectF(w / 2 - r2, hh / 2 - r2, w / 2 + r2, hh / 2 + r2), wheel, 70, false, progRing);
            wheel = (wheel + 8) % 360;
            postInvalidateOnAnimation();
        }
    }

    /** Optional: told whenever the state changes. */
    Runnable onStateChange;

    public void setState(State s) {
        if (theme.matrix && s == State.WHITE) s = State.DONE;   // Matrix: one "access granted" look for every success
        if (theme.mini && s != state) { doneAt = 0; if (s != State.RECORDING && s != State.EDIT_RECORDING) ripples.clear(); }
        state = s;
        if (s != State.RECORDING && s != State.EDIT_RECORDING) level = 0;
        invalidate();
        if (theme.mini && getParent() instanceof android.view.ViewGroup) {   // the other rings fade back while one is live
            android.view.ViewGroup g = (android.view.ViewGroup) getParent();
            for (int i = 0; i < g.getChildCount(); i++) g.getChildAt(i).invalidate();
        }
        if (onStateChange != null) onStateChange.run();
    }

    public State state() { return state; }

    public void setLevel(float l) { level = level * 0.5f + l * 0.5f; invalidate(); }

    private boolean recording() { return state == State.RECORDING || state == State.EDIT_RECORDING; }

    /** Button outline: circle, or a rounded square for the Matrix theme. */
    private final Path mx = new Path();

    private void shape(Canvas c, float cx, float cy, float r, Paint p) {
        if (theme.matrix) {
            c.drawPath(MatrixFx.pixel(mx, new RectF(cx - r, cy - r, cx + r, cy + r), Math.max(1.5f * dp, r * 0.12f)), p);
        } else if (theme.square) {
            float k = 3 * dp;
            c.drawRoundRect(new RectF(cx - r, cy - r, cx + r, cy + r), k, k, p);
        } else c.drawCircle(cx, cy, r, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) / 2f - 2 * dp;
        if (theme.mini) { drawMini(c, cx, cy); return; }
        if (theme.arc) { drawArcReactor(c, cx, cy, r); return; }

        // body
        float br = recording() ? r * (0.90f + 0.08f * level) : r;
        // Matrix: still when idle; while recording it twitches sideways now and then
        boolean glitch = theme.matrix && recording();
        if (glitch) { c.save(); c.translate(MatrixFx.jitter(dp), 0); }
        fill.setShader(null);
        int iconColor = theme.iconChip;
        switch (state) {
            case RECORDING: fill.setColor(theme.rec); iconColor = theme.matrix ? theme.iconAccent : 0xFFFFFFFF; break;
            case EDIT_RECORDING: fill.setColor(theme.editRec); iconColor = theme.matrix ? theme.iconAccent : 0xFFFFFFFF; break;
            case DONE: fill.setColor(theme.done); iconColor = theme.matrix ? 0xFF000000 : 0xFFFFFFFF; break;
            case ERROR: fill.setColor(theme.err); iconColor = 0xFF000000; break;
            case WHITE: fill.setColor(0xFFFFFFFF); iconColor = 0xFF1A1A22; break;   // "done" flash for translations
            default:
                if (kind == Kind.MIC) {
                    fill.setShader(new LinearGradient(0, 0, w, h, theme.micA, theme.micB, Shader.TileMode.CLAMP));
                    iconColor = theme.iconAccent;
                } else if (kind == Kind.EDIT) {
                    fill.setShader(new LinearGradient(0, 0, w, h, theme.editA, theme.editB, Shader.TileMode.CLAMP));
                    iconColor = theme.matrix ? theme.iconAccent : 0xFFFFFFFF;
                } else fill.setColor(theme.chip);
        }
        shape(c, cx, cy, br, fill);
        fill.setShader(null);
        if (theme.matrix) {
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(1.2f * dp);
            ring.setColor(theme.stroke);
            shape(c, cx, cy, br, ring);
            if (drawMatrix(c, cx, cy, br, iconColor)) {
                if (glitch) c.restore();
                return;
            }
        }

        icon.setColor(iconColor);
        text.setColor(iconColor);
        icon.setStrokeWidth(Math.max(2f, br * 0.11f));

        if (state == State.BUSY) {
            ring.setStyle(Paint.Style.STROKE);
            ring.setColor(iconColor);
            ring.setStrokeWidth(2.4f * dp);
            ring.setStrokeCap(Paint.Cap.ROUND);
            float sr = br * 0.55f;
            c.drawArc(new RectF(cx - sr, cy - sr, cx + sr, cy + sr), spin, 260, false, ring);
            spin = (spin + 10) % 360;
            postInvalidateOnAnimation();
            return;
        }
        if (state == State.DONE && theme.hearts) {
            icon.setStyle(Paint.Style.FILL);
            Path hp = new Path();
            float s = br * 0.95f;
            hp.moveTo(cx, cy + 0.35f * s);
            hp.cubicTo(cx - 0.55f * s, cy - 0.05f * s, cx - 0.45f * s, cy - 0.55f * s, cx, cy - 0.25f * s);
            hp.cubicTo(cx + 0.45f * s, cy - 0.55f * s, cx + 0.55f * s, cy - 0.05f * s, cx, cy + 0.35f * s);
            c.drawPath(hp, icon);
            icon.setStyle(Paint.Style.STROKE);
            return;
        }
        if (state == State.DONE) {
            Path p = new Path();
            p.moveTo(cx - br * 0.36f, cy + br * 0.02f);
            p.lineTo(cx - br * 0.08f, cy + br * 0.28f);
            p.lineTo(cx + br * 0.38f, cy - br * 0.24f);
            c.drawPath(p, icon);
            return;
        }
        if (state == State.ERROR) {
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextSize(br * 1.1f);
            c.drawText("!", cx, cy + br * 0.38f, text);
            return;
        }
        if (recording()) {   // stop square
            icon.setStyle(Paint.Style.FILL);
            float s = br * 0.34f;
            c.drawRoundRect(new RectF(cx - s, cy - s, cx + s, cy + s), s * 0.3f, s * 0.3f, icon);
            icon.setStyle(Paint.Style.STROKE);
            return;
        }
        switch (kind) {
            case MIC: drawMic(c, cx, cy, br); break;
            case EDIT: drawEdit(c, cx, cy, br); break;
            default: drawTranslate(c, cx, cy, br);
        }
    }

    /** Matrix-only faces: pixel stop, falling-code processing, pixel check, pixel X. True if it drew the face. */
    private boolean drawMatrix(Canvas c, float cx, float cy, float br, int iconColor) {
        RectF box = new RectF(cx - br, cy - br, cx + br, cy + br);
        icon.setColor(iconColor);
        switch (state) {
            case BUSY:
                MatrixFx.rain(c, MatrixFx.pixel(mx, box, Math.max(1.5f * dp, br * 0.12f)), box, dp, text);
                postInvalidateOnAnimation();
                return true;
            case DONE: MatrixFx.check(c, cx, cy, br, icon); icon.setStyle(Paint.Style.STROKE); return true;
            case ERROR: MatrixFx.cross(c, cx, cy, br, icon); icon.setStyle(Paint.Style.STROKE); return true;
            case RECORDING:
            case EDIT_RECORDING:
                MatrixFx.stop(c, cx, cy, br, icon);
                icon.setStyle(Paint.Style.STROKE);
                MatrixFx.slice(c, MatrixFx.pixel(mx, box, Math.max(1.5f * dp, br * 0.12f)), box, dp, ring);
                postInvalidateDelayed(40);
                return true;
            default: return false;
        }
    }

    private float spinB;

    // ───────── Mini rings ─────────

    private final java.util.ArrayList<float[]> ripples = new java.util.ArrayList<>();   // {start ms, strength}
    private long lastRipple, doneAt, holdStart, holdMs;
    private int miniColor;
    private final Paint miniP = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Mini rings: override the ring colour (the smart bubble uses its mode's colour). */
    public void setMiniColor(int color) { miniColor = color; invalidate(); }

    /** Mini rings: a thin arc fills around the ring while a finger holds it. */
    public void startHold(long ms) { if (!theme.mini) return; holdStart = android.os.SystemClock.uptimeMillis(); holdMs = Math.max(100, ms); invalidate(); }

    public void cancelHold() { if (holdStart != 0) { holdStart = 0; invalidate(); } }

    /** Another ring in the same bubble is recording / working → this one fades back. */
    private boolean siblingLive() {
        if (!(getParent() instanceof android.view.ViewGroup)) return false;
        android.view.ViewGroup g = (android.view.ViewGroup) getParent();
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v != this && v instanceof BubbleButton && ((BubbleButton) v).state != State.IDLE) return true;
        }
        return false;
    }

    private void drawMini(Canvas c, float cx, float cy) {
        long now = android.os.SystemClock.uptimeMillis();
        int col = miniColor != 0 ? miniColor : MiniFx.kindColor(kind);
        float R = MiniFx.RING_DP * dp, maxR = Math.min(getWidth(), getHeight()) / 2f - 1 * dp;
        boolean anim = false;
        float ringR = R;
        if (recording()) {
            // circles ripple outward with your voice: louder → bigger and stronger
            if (level > 0.25f && now - lastRipple > 170) { ripples.add(new float[]{now, level}); lastRipple = now; }
            for (int i = ripples.size() - 1; i >= 0; i--) {
                float[] rp = ripples.get(i);
                float p = (now - rp[0]) / 1000f;
                if (p >= 1) { ripples.remove(i); continue; }
                float e = 1 - (1 - p) * (1 - p);
                MiniFx.ripple(c, cx, cy, R + e * (maxR - R) * (0.55f + 0.45f * rp[1]), col,
                        (1 - p) * (0.35f + 0.5f * rp[1]), (1.8f * (1 - p) + 0.4f) * dp, miniP);
            }
            ringR = R * (1 + 0.25f * level);
            MiniFx.ring(c, cx, cy, ringR, col, 1f, (6 + 10 * level) * dp, Float.NaN, dp, miniP);
            anim = true;
        } else if (state == State.BUSY) {
            spin = (spin + 6) % 360;
            MiniFx.ring(c, cx, cy, R, MiniFx.GREEN, 1f, 6 * dp, spin, dp, miniP);
            anim = true;
        } else {
            if (state == State.DONE || state == State.WHITE) {
                if (doneAt == 0) doneAt = now;
                float p = (now - doneAt) / 700f;
                if (p < 1) { MiniFx.ripple(c, cx, cy, R + p * (maxR - R), MiniFx.GREEN, 1 - p, 2 * dp, miniP); anim = true; }
            }
            int rc = state == State.ERROR ? MiniFx.GREY : col;
            float a = state == State.IDLE && siblingLive() ? 0.28f : 1f;
            if (holdStart != 0) ringR = R * 0.88f;
            MiniFx.ring(c, cx, cy, ringR, rc, a, 0, Float.NaN, dp, miniP);
        }
        if (holdStart != 0) {
            float p = (now - holdStart) / (float) holdMs;
            MiniFx.holdArc(c, cx, cy, Math.min(maxR - 1 * dp, R + 5 * dp), col, p, dp, miniP);
            if (p < 1) anim = true;
        }
        if (anim) postInvalidateOnAnimation();
    }

    /** Arc reactor theme: dark core, two dashed rings; they spin up while recording and race while processing. */
    private void drawArcReactor(Canvas c, float cx, float cy, float r) {
        final int CYAN = 0xFF4FE3FF, CYAN_DIM = 0xFF2AA9C9, ICON = 0xFF9FF1FF, LINE = 0xFF1F4D60;
        boolean active = kind == Kind.MIC || (kind == Kind.EDIT && (state == State.EDIT_RECORDING || state == State.BUSY || state == State.DONE));
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFF0A1824);
        c.drawCircle(cx, cy, r, fill);

        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.BUTT);
        if (!active) {   // ✨ / 文A at rest: thin static ring, cyan icon
            ring.setPathEffect(null);
            ring.setStrokeWidth(1f * dp);
            ring.setColor(LINE);
            c.drawCircle(cx, cy, r * 0.95f, ring);
        } else {
            float speed = state == State.BUSY ? 14f : recording() ? 2.5f : state == State.DONE ? 3f : 1.2f;
            spin = (spin + speed) % 360;
            spinB = (spinB - speed * 0.7f) % 360;
            float ro = r * 0.95f, ri = r * 0.76f;
            ring.setStrokeWidth(1.5f * dp);
            ring.setColor(CYAN);
            ring.setPathEffect(new DashPathEffect(new float[]{ro * 0.55f, ro * 0.22f}, 0));
            c.save(); c.rotate(spin, cx, cy); c.drawCircle(cx, cy, ro, ring); c.restore();
            ring.setStrokeWidth(1f * dp);
            ring.setColor(CYAN_DIM);
            ring.setPathEffect(new DashPathEffect(new float[]{ri * 0.12f, ri * 0.12f}, 0));
            c.save(); c.rotate(spinB, cx, cy); c.drawCircle(cx, cy, ri, ring); c.restore();
            ring.setPathEffect(null);
            // the core: breathes with your voice, flashes when done
            float core = state == State.DONE ? r * 0.72f : state == State.BUSY ? r * 0.42f : r * (0.5f + 0.24f * (recording() ? level : 0));
            fill.setColor(state == State.DONE ? 0x664FE3FF : recording() ? (level > 0.6f ? 0x554FE3FF : 0x334FE3FF) : 0x224FE3FF);
            c.drawCircle(cx, cy, core, fill);
            ring.setStrokeWidth(1f * dp);
            ring.setColor(CYAN);
            c.drawCircle(cx, cy, core, ring);
            // idle: a slow spin at ~20 fps (easy on the battery); talking/processing: smooth
            if (recording() || state == State.BUSY || state == State.DONE) postInvalidateOnAnimation();
            else postInvalidateDelayed(50);
        }

        int iconColor = state == State.ERROR ? 0xFFFF9F0A : state == State.DONE ? 0xFFFFFFFF : active ? 0xFFE6FDFF : ICON;
        icon.setColor(iconColor);
        text.setColor(iconColor);
        float ir = r * 0.78f;
        icon.setStrokeWidth(Math.max(2f, ir * 0.11f));
        if (state == State.DONE) {
            Path p = new Path();
            p.moveTo(cx - ir * 0.36f, cy + ir * 0.02f);
            p.lineTo(cx - ir * 0.08f, cy + ir * 0.28f);
            p.lineTo(cx + ir * 0.38f, cy - ir * 0.24f);
            icon.setStyle(Paint.Style.STROKE);
            c.drawPath(p, icon);
            return;
        }
        if (state == State.ERROR) {
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextSize(ir * 1.1f);
            c.drawText("!", cx, cy + ir * 0.38f, text);
            return;
        }
        switch (kind) {
            case MIC: drawMic(c, cx, cy, ir); break;
            case EDIT: drawEdit(c, cx, cy, ir); break;
            default: drawTranslate(c, cx, cy, ir);
        }
    }

    private void drawMic(Canvas c, float cx, float cy, float r) {
        float cw = r * 0.24f, top = cy - r * 0.52f, bot = cy + r * 0.10f;
        icon.setStyle(Paint.Style.FILL);
        c.drawRoundRect(new RectF(cx - cw, top, cx + cw, bot), cw, cw, icon);
        icon.setStyle(Paint.Style.STROKE);
        float ar = r * 0.42f;
        c.drawArc(new RectF(cx - ar, cy - ar - r * 0.12f, cx + ar, cy + ar - r * 0.12f), 15, 150, false, icon);
        c.drawLine(cx, cy + ar - r * 0.12f, cx, cy + r * 0.48f, icon);
    }

    private void drawTranslate(Canvas c, float cx, float cy, float r) {
        text.setTypeface(theme.matrix ? Typeface.MONOSPACE : Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        text.setTextSize(r * 0.70f);
        c.drawText("文", cx - r * 0.22f, cy + r * 0.04f, text);
        text.setTextSize(r * 0.62f);
        c.drawText("A", cx + r * 0.30f, cy + r * 0.48f, text);
    }

    /** Pencil + sparkles: "improve my text by voice". */
    private void drawEdit(Canvas c, float cx, float cy, float r) {
        float s = r * 0.46f;
        icon.setStyle(Paint.Style.STROKE);
        c.drawLine(cx - s * 0.8f, cy + s * 0.8f, cx + s * 0.45f, cy - s * 0.45f, icon);
        icon.setStyle(Paint.Style.FILL);
        star(c, cx + s * 0.55f, cy - s * 0.80f, r * 0.22f);
        star(c, cx + s * 1.0f, cy + s * 0.05f, r * 0.13f);
        icon.setStyle(Paint.Style.STROKE);
    }

    private void star(Canvas c, float x, float y, float s) {
        Path p = new Path();
        p.moveTo(x, y - s); p.quadTo(x, y, x + s, y); p.quadTo(x, y, x, y + s); p.quadTo(x, y, x - s, y); p.quadTo(x, y, x, y - s);
        c.drawPath(p, icon);
    }
}
