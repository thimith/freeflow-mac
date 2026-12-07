package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

/**
 * Scratch-card foil laid over the quiz answer card. The finger scrapes the foil off like a coin edge:
 * parallel streaks of uneven width and strength, so going over a spot again cleans it more. Once about 60% is gone the rest fades out and {@link #onCleared} runs.
 */
class ScratchView extends View {
    private static final int GX = 24, GY = 8;          // coverage sampling grid
    private static final float DONE_AT = 0.6f;

    Runnable onCleared;
    private final String label;
    private final float density;
    private Bitmap foil;
    private Canvas fc;
    private final Paint eraser = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint draw = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private float lastX, lastY, nx = 0, ny = 1;
    private final Random rnd = new Random();
    private float[] laneO, laneW;
    private int[] laneA;
    private boolean cleared;

    ScratchView(Context c, String label) {
        super(c);
        this.label = label;
        density = c.getResources().getDisplayMetrics().density;
        eraser.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        eraser.setStyle(Paint.Style.STROKE);
        eraser.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription(label);
    }

    private float dp(float v) { return v * density; }
    private static int clamp(int v) { return v < 0 ? 0 : Math.min(255, v); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        clip.reset();
        clip.addRoundRect(new RectF(0, 0, w, h), dp(14), dp(14), Path.Direction.CW);
        if (w <= 0 || h <= 0 || cleared) return;
        if (foil != null && foil.getWidth() == w && foil.getHeight() == h) return;
        foil = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        fc = new Canvas(foil);
        paintFoil(w, h);
    }

    /** Silver foil: metallic gradient, fine grain, faint brushed lines, then the label. */
    private void paintFoil(int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xFFC9C6D6, 0xFF9C98B2, 0xFFD8D5E4, 0xFFA19DB8, 0xFFBDB9CE},
                new float[]{0f, 0.35f, 0.55f, 0.8f, 1f}, Shader.TileMode.CLAMP));
        fc.drawRect(0, 0, w, h, p);
        Random r = new Random(12345);
        int[] px = new int[w * h];
        foil.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) {
            int n = (int) ((r.nextFloat() - 0.5f) * 34), c = px[i];
            px[i] = 0xFF000000 | clamp(((c >> 16) & 255) + n) << 16 | clamp(((c >> 8) & 255) + n) << 8 | clamp((c & 255) + n);
        }
        foil.setPixels(px, 0, w, 0, 0, w, h);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(0.5f));
        p.setColor(0x17FFFFFF);
        for (int i = 0; i < 60; i++) {
            float y = r.nextFloat() * h;
            fc.drawLine(0, y, w, y + (r.nextFloat() - 0.5f) * dp(10), p);
        }
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(0xFF2A2550);
        t.setTextSize(dp(15));
        t.setTextAlign(Paint.Align.CENTER);
        try { t.setTypeface(Fonts.body(getContext(), true)); } catch (Throwable ignored) {}
        Paint.FontMetrics fm = t.getFontMetrics();
        fc.drawText(label, w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f, t);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (foil == null || cleared && getAlpha() == 0f) return;
        canvas.save();
        canvas.clipPath(clip);
        canvas.drawBitmap(foil, 0, 0, draw);
        canvas.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (cleared || foil == null) return false;
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                lastX = x; lastY = y;
                startStroke();
                scrape(x, y, x + 0.01f, y);
                break;
            case MotionEvent.ACTION_MOVE:
                scrape(lastX, lastY, x, y);
                lastX = x; lastY = y;
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                break;
        }
        invalidate();
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN && coverage() >= DONE_AT) clearNow();
        return true;
    }

    /** A new stroke gets its own set of lanes (the coin's edge): offset, width and strength each. */
    private void startStroke() {
        int n = 0;
        float[] o = new float[20], w = new float[20];
        int[] a = new int[20];
        for (float off = -15f; off <= 15f; off += 1.75f) {
            if (rnd.nextFloat() < 0.12f) continue;
            o[n] = dp(off);
            w[n] = dp(0.5f + rnd.nextFloat() * 1.75f);
            a[n] = (int) (255 * (0.3f + rnd.nextFloat() * 0.7f));
            n++;
        }
        laneO = java.util.Arrays.copyOf(o, n);
        laneW = java.util.Arrays.copyOf(w, n);
        laneA = java.util.Arrays.copyOf(a, n);
    }

    /** One segment of the scrape: each lane is a thin erasing line, offset across the direction of travel. */
    private void scrape(float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay, len = (float) Math.hypot(dx, dy);
        if (len > 0.5f) { nx = -dy / len; ny = dx / len; }
        for (int i = 0; i < laneO.length; i++) {
            laneO[i] += (rnd.nextFloat() - 0.5f) * dp(0.4f);   // a little wobble keeps the streaks organic
            float o = laneO[i];
            eraser.setStrokeWidth(laneW[i]);
            eraser.setAlpha(laneA[i]);
            fc.drawLine(ax + o * nx, ay + o * ny, bx + o * nx, by + o * ny, eraser);
        }
    }

    private float coverage() {
        int w = foil.getWidth(), h = foil.getHeight(), gone = 0;
        for (int j = 0; j < GY; j++) for (int i = 0; i < GX; i++) {
            int px = (int) ((i + 0.5f) * w / GX), py = (int) ((j + 0.5f) * h / GY);
            if (Color.alpha(foil.getPixel(px, py)) < 128) gone++;
        }
        return gone / (float) (GX * GY);
    }

    /** Fade the rest of the foil away (also used by Tap to reveal). */
    void clearNow() {
        if (cleared) return;
        cleared = true;
        animate().alpha(0f).setDuration(260).withEndAction(() -> {
            setVisibility(GONE);
            if (foil != null) { foil.recycle(); foil = null; fc = null; }
        }).start();
        if (onCleared != null) onCleared.run();
    }
}
