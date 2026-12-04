package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

/**
 * Slides out beside the bubble while you talk: live waveform + timer + ✕ (cancel).
 * In the Matrix theme your voice becomes a stream of "secret language" glyphs instead.
 * While transcribing it shows a short status ("Transcribing…" / "DECRYPTING…").
 */
public class RecordingStrip extends View {
    private final Theme theme;
    private final float dp;
    private final Runnable onCancel;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG), txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] levels = new float[26];
    private final StringBuilder glyphs = new StringBuilder();
    private final Random rnd = new Random();
    private long start = SystemClock.elapsedRealtime();
    private String status;   // non-null → busy text instead of the waveform
    private float spin;
    private boolean pressedX;

    // half-width katakana, digits and symbols — the classic "digital rain" alphabet
    private static final String ALPHABET = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ0123456789Z:・.=*+-<>¦|";

    public RecordingStrip(Context c, Theme theme, Runnable onCancel) {
        super(c);
        this.theme = theme;
        this.onCancel = onCancel;
        dp = c.getResources().getDisplayMetrics().density;
        bg.setColor(theme.stripBg);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(theme.strokeDp * dp);
        stroke.setColor(theme.stroke);
        bar.setColor(theme.stripFg);
        txt.setColor(theme.stripFg);
        txt.setTypeface(theme.matrix || theme.arc ? Typeface.MONOSPACE : Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void reset() {
        start = SystemClock.elapsedRealtime();
        status = null;
        workStart = 0; workDone = false;
        glyphs.setLength(0);
        for (int i = 0; i < levels.length; i++) levels[i] = 0;
        invalidate();
    }

    public void setStatus(String s) { status = s; invalidate(); }

    // ── estimated progress: the outline fills green while it works ──
    private long workStart, workEstimate;
    private boolean workDone;
    private final Paint prog = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path border = new android.graphics.Path();
    private final android.graphics.PathMeasure pm = new android.graphics.PathMeasure();
    private final android.graphics.Path seg = new android.graphics.Path();

    /** Start filling the outline over roughly {@code ms} (an estimate — it never claims 100% until it's really done). */
    public void startProgress(long ms) { workStart = SystemClock.elapsedRealtime(); workEstimate = Math.max(400, ms); workDone = false; invalidate(); }

    /** Done: snap to full green. */
    public void finishProgress() { if (workStart > 0) { workDone = true; invalidate(); } }

    private float progress() {
        if (workStart == 0) return -1;
        if (workDone) return 1f;
        float t = (SystemClock.elapsedRealtime() - workStart) / (float) workEstimate;
        return (float) Math.min(0.92, 0.92 * (1 - Math.exp(-2.2 * t)));   // eases toward 92%, waits for the real finish
    }

    public void push(float level) {
        System.arraycopy(levels, 1, levels, 0, levels.length - 1);
        levels[levels.length - 1] = level;
        if (theme.matrix) {
            // louder → more glyphs; silence → the stream pauses
            int n = level < 0.12f ? 0 : 1 + (int) (level * 3.2f);
            for (int i = 0; i < n; i++) glyphs.append(ALPHABET.charAt(rnd.nextInt(ALPHABET.length())));
            if (level > 0.5f && rnd.nextInt(4) == 0) glyphs.append(' ');
            if (glyphs.length() > 120) glyphs.delete(0, glyphs.length() - 120);
        }
        invalidate();
    }

    private float corner() { return theme.cornerDp < 0 ? getHeight() / 2f : theme.cornerDp * dp; }

    private RectF xBox() {
        float h = getHeight(), s = h - 4 * dp;   // same diameter as the bubble's stop circle (button − 4dp)
        return new RectF(getWidth() - 2 * dp - s, 2 * dp, getWidth() - 2 * dp, 2 * dp + s);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cy = h / 2f;
        RectF body = new RectF(dp, dp, w - dp, h - dp);
        c.drawRoundRect(body, corner(), corner(), bg);
        c.drawRoundRect(body, corner(), corner(), stroke);

        // ✕ cancel
        RectF x = xBox();
        Paint xb = new Paint(Paint.ANTI_ALIAS_FLAG);
        xb.setColor(pressedX ? theme.stripDim : theme.chip);
        if (theme.square) c.drawRoundRect(x, 3 * dp, 3 * dp, xb); else c.drawOval(x, xb);
        Paint xl = new Paint(Paint.ANTI_ALIAS_FLAG);
        xl.setColor(theme.iconChip);
        xl.setStrokeWidth(2.2f * dp);
        xl.setStrokeCap(Paint.Cap.ROUND);
        float k = x.width() * 0.2f;
        c.drawLine(x.centerX() - k, x.centerY() - k, x.centerX() + k, x.centerY() + k, xl);
        c.drawLine(x.centerX() - k, x.centerY() + k, x.centerX() + k, x.centerY() - k, xl);

        float left = 9 * dp, right = x.left - 5 * dp;

        float pr = progress();
        if (pr > 0) {
            // green outline growing around the strip
            border.reset();
            border.addRoundRect(body, corner(), corner(), android.graphics.Path.Direction.CW);
            pm.setPath(border, true);
            seg.reset();
            pm.getSegment(0, pm.getLength() * pr, seg, true);
            prog.setStyle(Paint.Style.STROKE);
            prog.setStrokeWidth(2.4f * dp);
            prog.setStrokeCap(Paint.Cap.ROUND);
            prog.setColor(0xFF4ADE80);
            c.drawPath(seg, prog);
        }

        if (status != null) {
            // just the spinner — no words
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(2 * dp);
            sp.setStrokeCap(Paint.Cap.ROUND);
            sp.setColor(theme.stripFg);
            float r = 7 * dp, scx = (left + right) / 2f;
            c.drawArc(new RectF(scx - r, cy - r, scx + r, cy + r), spin, 260, false, sp);
            spin = (spin + 9) % 360;
            postInvalidateOnAnimation();
            return;
        }


        if (theme.matrix) {
            // the secret language: newest glyph brightest, older ones fade to the left
            txt.setTextAlign(Paint.Align.RIGHT);
            txt.setTextSize(15 * dp);
            float cw = txt.measureText("ｱ");
            int max = (int) ((right - left) / cw);
            int n = Math.min(max, glyphs.length());
            for (int i = 0; i < n; i++) {
                char g = glyphs.charAt(glyphs.length() - 1 - i);
                int alpha = i == 0 ? 255 : Math.max(40, 230 - i * 9);
                txt.setColor(i == 0 ? 0xFFCCFFCC : theme.stripFg);
                txt.setAlpha(alpha);
                // a little vertical jitter for the "live" feel
                float jy = (i < 3) ? (rnd.nextFloat() - 0.5f) * 2 * dp : 0;
                c.drawText(String.valueOf(g), right - i * cw, cy + 5.5f * dp + jy, txt);
            }
            txt.setAlpha(255);
            if (n == 0) {
                txt.setColor(theme.stripDim);
                txt.setTextSize(12 * dp);
                c.drawText("> listening_", right, cy + 4 * dp, txt);
            }
        } else if (theme.hearts) {
            // little hearts bouncing with your voice, newest on the right
            float step = 11 * dp;
            int count = Math.min((int) ((right - left) / step), levels.length);
            android.graphics.Path hp = new android.graphics.Path();
            for (int i = 0; i < count; i++) {
                float v = levels[levels.length - 1 - i];
                float s = (4 + v * 6) * dp;
                float hx = right - (i + 0.5f) * step, hy = cy - v * 1.5f * dp;
                hp.reset();
                hp.moveTo(hx, hy + 0.35f * s);
                hp.cubicTo(hx - 0.55f * s, hy - 0.05f * s, hx - 0.45f * s, hy - 0.55f * s, hx, hy - 0.25f * s);
                hp.cubicTo(hx + 0.45f * s, hy - 0.55f * s, hx + 0.55f * s, hy - 0.05f * s, hx, hy + 0.35f * s);
                bar.setAlpha(i == 0 ? 255 : Math.max(110, 255 - i * 6));
                c.drawPath(hp, bar);
            }
            bar.setAlpha(255);
        } else {
            // live waveform: newest on the right
            float bw = 2.2f * dp, gap = 2.6f * dp;   // slim and quiet
            int fit = (int) ((right - left) / (bw + gap));
            int count = Math.min(fit, levels.length);
            for (int i = 0; i < count; i++) {
                float v = levels[levels.length - 1 - i];
                float bh = Math.max(2 * dp, Math.min(h * 0.38f, v * h * 0.38f));
                float bx = right - (i + 1) * (bw + gap) + gap;
                bar.setAlpha(i == 0 ? 255 : Math.max(110, 255 - i * 5));
                c.drawRoundRect(new RectF(bx, cy - bh / 2, bx + bw, cy + bh / 2), bw / 2, bw / 2, bar);
            }
            bar.setAlpha(255);
        }
        postInvalidateDelayed(250);   // keep the timer ticking even in silence
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        RectF x = xBox();
        x.inset(-6 * dp, -6 * dp);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressedX = x.contains(e.getX(), e.getY());
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                boolean hit = pressedX && x.contains(e.getX(), e.getY());
                pressedX = false;
                invalidate();
                if (hit && onCancel != null) onCancel.run();
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressedX = false;
                invalidate();
                return true;
        }
        return false;
    }
}
