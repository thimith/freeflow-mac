package com.freeflow.bubble;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * Matrix theme only: pixel (stair-step) shapes, the recording glitch, falling-code "processing" fill,
 * pixel check / X, and the status words. Nothing here is used by the other themes.
 */
final class MatrixFx {
    private MatrixFx() { }

    static final String ALPHABET = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ0123456789Z:・.=*+-<>¦|";
    static final int GREEN = 0xFF00FF41, LIME = 0xFFC8FF00, DARK = 0xFF000800, DIM = 0xFF00C032;

    /** Typed out above the strip while you talk, one after another. */
    static final String[] REC_WORDS = {
            "ESTABLISHING UPLINK", "CONNECTION SECURE", "INFILTRATING", "AGENTS DETECTED",
            "TRACE PROGRAM RUNNING", "SIGNAL LOCKED", "OPERATOR ONLINE"
    };

    // ───────── pixel shape: two stair steps on every corner ─────────

    static Path pixel(Path p, RectF r, float s) {
        float l = r.left, t = r.top, R = r.right, b = r.bottom, a = s, d = 2 * s;
        p.reset();
        p.moveTo(l + d, t); p.lineTo(R - d, t); p.lineTo(R - d, t + a); p.lineTo(R - a, t + a); p.lineTo(R - a, t + d); p.lineTo(R, t + d);
        p.lineTo(R, b - d); p.lineTo(R - a, b - d); p.lineTo(R - a, b - a); p.lineTo(R - d, b - a); p.lineTo(R - d, b);
        p.lineTo(l + d, b); p.lineTo(l + d, b - a); p.lineTo(l + a, b - a); p.lineTo(l + a, b - d); p.lineTo(l, b - d);
        p.lineTo(l, t + d); p.lineTo(l + a, t + d); p.lineTo(l + a, t + a); p.lineTo(l + d, t + a);
        p.close();
        return p;
    }

    // ───────── recording glitch: two short twitches every 1.1 s ─────────

    /** Sideways twitch for "now" (0 most of the time). */
    static float jitter(float dp) {
        float ph = (SystemClock.uptimeMillis() % 1100) / 1100f;
        if (ph >= 0.08f && ph < 0.12f) return 2 * dp;
        if (ph >= 0.46f && ph < 0.50f) return -2 * dp;
        return 0;
    }

    /** A see-through lime slice that jumps sideways, clipped to the shape. */
    static void slice(Canvas c, Path shape, RectF r, float dp, Paint p) {
        float ph = (SystemClock.uptimeMillis() % 1100) / 1100f;
        float top, bot, dx;
        if (ph >= 0.08f && ph < 0.12f) { top = 0.20f; bot = 0.45f; dx = 3 * dp; }
        else if (ph >= 0.46f && ph < 0.50f) { top = 0.60f; bot = 0.85f; dx = -3 * dp; }
        else return;
        c.save();
        c.clipPath(shape);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x59C8FF00);
        c.drawRect(r.left + dx, r.top + r.height() * top, r.right + dx, r.top + r.height() * bot, p);
        c.restore();
    }

    // ───────── processing: falling code inside a button ─────────

    static void rain(Canvas c, Path shape, RectF r, float dp, Paint txt) {
        long now = SystemClock.uptimeMillis();
        c.save();
        c.clipPath(shape);
        txt.setTypeface(Typeface.MONOSPACE);
        txt.setTextAlign(Paint.Align.CENTER);
        float size = Math.max(7 * dp, r.height() * 0.22f);
        txt.setTextSize(size);
        for (int col = 0; col < 3; col++) {
            float x = r.left + r.width() * (col + 1) / 4f;
            float ph = ((now % 900) / 900f + col / 3f) % 1f;
            float head = r.top + ph * (r.height() + size * 5);
            for (int j = 0; j < 6; j++) {
                float y = head - j * size;
                if (y < r.top - size || y > r.bottom + size) continue;
                int idx = (int) ((now / 140 + col * 7 + j * 3) % ALPHABET.length());
                txt.setColor(j == 0 ? 0xFFCCFFCC : col == 1 ? LIME : GREEN);
                txt.setAlpha(j == 0 ? 255 : Math.max(50, 230 - j * 40));
                c.drawText(String.valueOf(ALPHABET.charAt(idx)), x, y, txt);
            }
        }
        txt.setAlpha(255);
        c.restore();
    }

    // ───────── pixel icons ─────────

    private static void cells(Canvas c, float cx, float cy, float u, int[][] grid, Paint p) {
        int rows = grid.length, cols = grid[0].length;
        float x0 = cx - cols * u / 2f, y0 = cy - rows * u / 2f;
        p.setStyle(Paint.Style.FILL);
        for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++)
            if (grid[y][x] == 1) c.drawRect(x0 + x * u, y0 + y * u, x0 + (x + 1) * u + 0.5f, y0 + (y + 1) * u + 0.5f, p);
    }

    private static final int[][] CHECK = {
            {0, 0, 0, 0, 0, 0, 0, 1, 1},
            {0, 0, 0, 0, 0, 0, 1, 1, 1},
            {1, 1, 0, 0, 0, 1, 1, 1, 0},
            {1, 1, 1, 0, 1, 1, 1, 0, 0},
            {0, 1, 1, 1, 1, 1, 0, 0, 0},
            {0, 0, 1, 1, 1, 0, 0, 0, 0},
            {0, 0, 0, 1, 0, 0, 0, 0, 0},
    };
    private static final int[][] CROSS = {
            {1, 1, 0, 0, 0, 1, 1},
            {1, 1, 1, 0, 1, 1, 1},
            {0, 1, 1, 1, 1, 1, 0},
            {0, 0, 1, 1, 1, 0, 0},
            {0, 1, 1, 1, 1, 1, 0},
            {1, 1, 1, 0, 1, 1, 1},
            {1, 1, 0, 0, 0, 1, 1},
    };
    private static final int[][] STOP = {
            {0, 1, 1, 1, 1, 0},
            {1, 1, 1, 1, 1, 1},
            {1, 1, 1, 1, 1, 1},
            {1, 1, 1, 1, 1, 1},
            {1, 1, 1, 1, 1, 1},
            {0, 1, 1, 1, 1, 0},
    };

    static void check(Canvas c, float cx, float cy, float r, Paint p) { cells(c, cx, cy, r * 0.13f, CHECK, p); }
    static void cross(Canvas c, float cx, float cy, float r, Paint p) { cells(c, cx, cy, r * 0.12f, CROSS, p); }
    static void stop(Canvas c, float cx, float cy, float r, Paint p) { cells(c, cx, cy, r * 0.12f, STOP, p); }

    // ───────── status words ─────────

    /** The word being typed {@code ms} after recording started: 3 letters every ~100 ms, a new word every 1.5 s. */
    static String typed(long ms) {
        String w = REC_WORDS[(int) ((ms / 1500) % REC_WORDS.length)];
        int n = (int) Math.min(w.length(), (ms % 1500) / 33);
        return w.substring(0, n);
    }

    static boolean cursorOn() { return (SystemClock.uptimeMillis() / 300) % 2 == 0; }

    /** "▮▮▯▯" for 0..1. */
    static String blocks(float p) {
        int n = Math.max(1, Math.min(4, (int) Math.ceil(p * 4)));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 4; i++) b.append(i < n ? '▮' : '▯');
        return b.toString();
    }

    // ───────── backgrounds for the capsule, the smart bubble, menus and cards ─────────

    static final class PixelDrawable extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF r = new RectF();
        private final float step, strokeW;

        PixelDrawable(int fillColor, int strokeColor, float strokeW, float step) {
            this.step = step; this.strokeW = strokeW;
            fill.setColor(fillColor);
            line.setColor(strokeColor);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(strokeW);
            line.setStrokeJoin(Paint.Join.MITER);
        }

        void setFill(int color) { fill.setColor(color); invalidateSelf(); }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float h = strokeW / 2f;
            r.set(b.left + h, b.top + h, b.right - h, b.bottom - h);
            pixel(path, r, step);
            c.drawPath(path, fill);
            if (strokeW > 0) c.drawPath(path, line);
        }

        @Override public void getOutline(android.graphics.Outline o) { o.setRect(getBounds()); o.setAlpha(0f); }
        @Override public void setAlpha(int a) { fill.setAlpha(a); line.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); line.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
