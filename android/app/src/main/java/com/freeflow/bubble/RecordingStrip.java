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

    // ── Matrix only: a band above (and below, to stay centred) for the typed status line ──
    static float band(Theme t, float dp) { return t.matrix ? 16 * dp : 0; }
    /** Extra window height the strip needs in this theme (0 for every theme but Matrix). */
    static int extraHeight(Theme t, float dp) { return Math.round(2 * band(t, dp)); }
    private final android.graphics.Path mxPath = new android.graphics.Path();
    private final Paint fx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean failed;
    /** Matrix: the readout ends on SIGNAL LOST instead of ACCESS GRANTED. */
    public void fail() { failed = true; if (status == null) status = ""; invalidate(); }
    private String doneWord = "ACCESS GRANTED";
    /** Matrix: what the readout says when it worked (ACCESS GRANTED, PATCH APPLIED…). */
    public void setDoneWord(String w) { doneWord = w; }
    /** Matrix: show the success word now (also when nothing was processing). */
    public void granted() { if (status == null) status = ""; workDone = true; invalidate(); }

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

    // ── discard: the recording was thrown away (✕, Type it, Lessons) ──
    private long discardAt;
    private static final long FLATTEN_MS = 90;

    /** Play the "audio thrown away" look: bars drop flat into one muted red line. The host then shrinks the strip away. */
    public void discard() {
        if (discardAt > 0) return;
        discardAt = SystemClock.elapsedRealtime();
        status = null;
        workStart = 0;
        postInvalidateOnAnimation();
    }

    public boolean discarding() { return discardAt > 0; }

    public void push(float level) {
        if (discardAt > 0) return;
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
        float B = band(theme, dp);
        float h = getHeight() - 2 * B, s = h - 4 * dp;   // same diameter as the bubble's stop circle (button − 4dp)
        return new RectF(getWidth() - 2 * dp - s, B + 2 * dp, getWidth() - 2 * dp, B + 2 * dp + s);
    }

    // ── Mini icons: transparent window, one thin wave line from the bubble side, × at the far end ──
    private boolean bubbleOnRight = true;
    private float miniLevel;
    private float miniK = 1f;

    /** Mini icons: line thickness and × follow Bubble size (Small / Medium / Large). */
    public void setMiniScale(float k) { miniK = Math.max(0.7f, Math.min(1.3f, k)); invalidate(); }

    /** Mini icons: which side the bubble is on, so the line starts next to it and the × sits at the far end. */
    public void setSide(boolean bubbleRight) { bubbleOnRight = bubbleRight; invalidate(); }

    private float miniX() { return bubbleOnRight ? 10 * dp : getWidth() - 10 * dp; }   // centre of the ×

    private void drawMini(Canvas c) {
        float cy = getHeight() / 2f, xX = miniX();
        float near = bubbleOnRight ? getWidth() - 2 * dp : 2 * dp;          // the end next to the bubble
        float far = bubbleOnRight ? xX + 10 * dp : xX - 10 * dp;            // just before the ×
        long t = SystemClock.uptimeMillis();
        float d = dp * miniK;
        if (discardAt > 0) {   // thrown away: the line flattens and fades
            float a = Math.max(0f, 1f - (SystemClock.elapsedRealtime() - discardAt) / (float) FLATTEN_MS);
            if (a <= 0) return;
            c.saveLayerAlpha(0, 0, getWidth(), getHeight(), Math.round(255 * a));
            MiniFx.wave(c, near, far, cy, 0, t, d, bar);
            c.restore();
            postInvalidateOnAnimation();
            return;
        }
        if (status != null || workStart != 0) {   // working: faint line, a green dash slides along it
            MiniFx.work(c, near, xX, cy, t, d, bar);
            postInvalidateOnAnimation();
            return;
        }
        float lv = levels[levels.length - 1] * 0.6f + levels[levels.length - 2] * 0.4f;
        miniLevel = miniLevel * 0.7f + lv * 0.3f;
        MiniFx.wave(c, near, far, cy, miniLevel, t, d, bar);
        MiniFx.cross(c, xX, cy, 3.4f * d, d, pressedX, bar);
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (theme.mini) { drawMini(c); return; }   // Mini icons: no strip — a thin wave line + a little ×
        boolean mxRec = theme.matrix && status == null && discardAt == 0;
        if (!mxRec) { drawStrip(c); return; }
        // Matrix while recording: the strip twitches, a lime slice jumps, and the status line types above it
        c.save();
        c.translate(MatrixFx.jitter(dp), 0);
        drawStrip(c);
        c.restore();
        float B = band(theme, dp);
        RectF body = new RectF(dp, B + dp, getWidth() - dp, getHeight() - B - dp);
        MatrixFx.slice(c, MatrixFx.pixel(mxPath, body, 2.5f * dp), body, dp, fx);
        fx.setStyle(Paint.Style.FILL);
        fx.setTypeface(Typeface.MONOSPACE);
        fx.setTextAlign(Paint.Align.LEFT);
        fx.setTextSize(9 * dp);
        fx.setColor(MatrixFx.GREEN);
        fx.setShadowLayer(3 * dp, 0, 0, 0xFF000000);
        String line = "> " + MatrixFx.typed(SystemClock.elapsedRealtime() - start) + (MatrixFx.cursorOn() ? "_" : "");
        c.drawText(line, 3 * dp, B - 5 * dp, fx);
        fx.clearShadowLayer();
    }

    private void drawStrip(Canvas c) {
        float B = band(theme, dp);
        float w = getWidth(), h = getHeight() - 2 * B, cy = getHeight() / 2f;
        RectF body = new RectF(dp, B + dp, w - dp, B + h - dp);
        if (theme.matrix) {
            MatrixFx.pixel(mxPath, body, 2.5f * dp);
            c.drawPath(mxPath, bg);
            c.drawPath(mxPath, stroke);
        } else {
            c.drawRoundRect(body, corner(), corner(), bg);
            c.drawRoundRect(body, corner(), corner(), stroke);
        }

        // ✕ cancel
        RectF x = xBox();
        Paint xb = new Paint(Paint.ANTI_ALIAS_FLAG);
        xb.setColor(pressedX ? theme.stripDim : theme.chip);
        if (theme.matrix) c.drawPath(MatrixFx.pixel(new android.graphics.Path(), x, 2 * dp), xb);
        else if (theme.square) c.drawRoundRect(x, 3 * dp, 3 * dp, xb); else c.drawOval(x, xb);
        Paint xl = new Paint(Paint.ANTI_ALIAS_FLAG);
        xl.setColor(theme.iconChip);
        xl.setStrokeWidth(2.2f * dp);
        xl.setStrokeCap(Paint.Cap.ROUND);
        float k = x.width() * 0.2f;
        c.drawLine(x.centerX() - k, x.centerY() - k, x.centerX() + k, x.centerY() + k, xl);
        c.drawLine(x.centerX() - k, x.centerY() + k, x.centerX() + k, x.centerY() - k, xl);

        float left = 9 * dp, right = x.left - 5 * dp;

        float pr = progress();
        if (pr > 0 && !theme.matrix) {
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

        if (discardAt > 0) {
            // 0 → 1 over FLATTEN_MS: whatever was showing collapses into a thin red line
            float t = Math.min(1f, (SystemClock.elapsedRealtime() - discardAt) / (float) FLATTEN_MS);
            float e = 1 - (1 - t) * (1 - t);   // ease out
            int red = 0xFFF87171;
            Paint ln = new Paint(Paint.ANTI_ALIAS_FLAG);
            ln.setColor(blend(theme.stripFg, red, e));
            if (!theme.matrix && !theme.hearts) {
                float bw = 3f * dp, gap = 2.6f * dp;
                int fit = (int) ((right - left) / (bw + gap));
                int count = Math.min(fit, levels.length);
                for (int i = 0; i < count; i++) {
                    float v = levels[levels.length - 1 - i];
                    float full = Math.max(3 * dp, Math.min(h * 0.72f, v * h * 0.76f));
                    float bh = full + (2.4f * dp - full) * e;
                    float bx = right - (i + 1) * (bw + gap) + gap;
                    // the gaps close up as the bars flatten, so it ends as one line
                    float wv = bw + gap * e;
                    c.drawRoundRect(new RectF(bx - gap * e, cy - bh / 2, bx - gap * e + wv, cy + bh / 2), bw / 2, bw / 2, ln);
                }
            } else {
                // themed strips (glyphs / hearts): the red line just draws itself in from the bubble side
                float lh = 2.4f * dp, len = (right - left) * e;
                c.drawRoundRect(new RectF(right - len, cy - lh / 2, right, cy + lh / 2), lh / 2, lh / 2, ln);
            }
            if (t < 1f) postInvalidateOnAnimation();
            return;
        }

        if (status != null && theme.matrix) {
            // Matrix: a terminal readout instead of the spinner — DECRYPTING ▮▮▯▯ → ACCESS GRANTED / SIGNAL LOST
            String s = failed ? "SIGNAL LOST" : workDone ? doneWord : status + " " + MatrixFx.blocks(Math.max(0.05f, progress()));
            txt.setTextAlign(Paint.Align.LEFT);
            float size = 11 * dp;
            txt.setTextSize(size);
            String full = "> " + s;
            while (size > 7 * dp && txt.measureText(full) > right - left) { size -= 0.5f * dp; txt.setTextSize(size); }
            txt.setColor(failed || workDone ? MatrixFx.LIME : theme.stripFg);
            txt.setFakeBoldText(failed || workDone);
            c.drawText(full, left, cy + size * 0.35f, txt);
            txt.setFakeBoldText(false);
            if (!workDone && !failed) postInvalidateDelayed(150);
            return;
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

        if (theme.arc) {
            // Arc reactor: a red REC light just left of the ✕, fading on and off once a second
            right -= 12 * dp;
            long ph = (SystemClock.elapsedRealtime() - start) % 1000;
            float a = ph < 550 ? 1f : ph < 700 ? 1f - (ph - 550) / 150f : ph < 850 ? 0f : (ph - 850) / 150f;
            if (a > 0) {
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(0xFFFF3B30);
                dot.setAlpha((int) (255 * a));
                dot.setShadowLayer(5 * dp * a, 0, 0, 0xFFFF3B30);
                c.drawCircle(x.left - 8 * dp, 10 * dp, 3.5f * dp, dot);
            }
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
                float s = (5 + v * 11) * dp;
                float hx = right - (i + 0.5f) * step, hy = cy - v * 3f * dp;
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
            float bw = 3f * dp, gap = 2.6f * dp;
            int fit = (int) ((right - left) / (bw + gap));
            int count = Math.min(fit, levels.length);
            for (int i = 0; i < count; i++) {
                float v = levels[levels.length - 1 - i];
                float bh = Math.max(3 * dp, Math.min(h * 0.72f, v * h * 0.76f));
                float bx = right - (i + 1) * (bw + gap) + gap;
                bar.setAlpha(i == 0 ? 255 : Math.max(110, 255 - i * 5));
                c.drawRoundRect(new RectF(bx, cy - bh / 2, bx + bw, cy + bh / 2), bw / 2, bw / 2, bar);
            }
            bar.setAlpha(255);
        }
        postInvalidateDelayed(theme.arc ? 33 : theme.matrix ? 50 : 250);   // keep the timer ticking even in silence (Arc: the REC light fading; Matrix: the typing)
    }

    private static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int br = (b >> 16) & 0xff, bg2 = (b >> 8) & 0xff, bb = b & 0xff;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg2 - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (discardAt > 0) return true;   // already on its way out
        RectF x = theme.mini ? new RectF(miniX() - 12 * dp, 0, miniX() + 12 * dp, getHeight()) : xBox();   // Mini icons: the little ×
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
