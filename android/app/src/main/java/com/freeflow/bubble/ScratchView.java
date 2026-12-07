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
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

/**
 * Scratch-card foil laid over the quiz answer card. The finger wipes the foil away;
 * once about 60% is gone the rest fades out and {@link #onCleared} runs.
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
    private float lastX, lastY, hapticDist;
    private long lastHaptic;
    private boolean cleared;

    ScratchView(Context c, String label) {
        super(c);
        this.label = label;
        density = c.getResources().getDisplayMetrics().density;
        eraser.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        eraser.setStyle(Paint.Style.STROKE);
        eraser.setStrokeCap(Paint.Cap.ROUND);
        eraser.setStrokeJoin(Paint.Join.ROUND);
        eraser.setStrokeWidth(30 * density);
        setContentDescription(label);
    }

    private float dp(float v) { return v * density; }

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

    /** Silver-violet foil with a soft sheen, fine speckle and the label. */
    private void paintFoil(int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xFFB4AED6, 0xFF8F87BD, 0xFFC9C4E6, 0xFF9B93C6, 0xFFB9B3DA},
                null, Shader.TileMode.CLAMP));
        fc.drawRect(0, 0, w, h, p);
        p.setShader(new LinearGradient(0, 0, w, 0,
                new int[]{0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF}, new float[]{0.25f, 0.45f, 0.65f}, Shader.TileMode.CLAMP));
        fc.drawRect(0, 0, w, h, p);
        p.setShader(null);
        Random r = new Random(7);
        int n = (int) (w * h / (dp(6) * dp(6)));
        for (int i = 0; i < n; i++) {
            p.setColor(r.nextBoolean() ? 0x22FFFFFF : 0x14000000);
            fc.drawCircle(r.nextFloat() * w, r.nextFloat() * h, dp(0.8f), p);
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
                fc.drawPoint(x, y, eraser);
                tick(0);
                break;
            case MotionEvent.ACTION_MOVE:
                fc.drawLine(lastX, lastY, x, y, eraser);
                tick((float) Math.hypot(x - lastX, y - lastY));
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

    /** A light tick every ~20 dp of scratching, no more than ~16 a second. */
    private void tick(float moved) {
        hapticDist += moved;
        long now = System.currentTimeMillis();
        if (moved > 0 && (hapticDist < dp(20) || now - lastHaptic < 60)) return;
        hapticDist = 0;
        lastHaptic = now;
        performHapticFeedback(Build.VERSION.SDK_INT >= 34
                ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK : HapticFeedbackConstants.CLOCK_TICK);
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
