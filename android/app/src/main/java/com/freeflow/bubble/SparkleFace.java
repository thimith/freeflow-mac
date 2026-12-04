package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

/** The smart bubble's face for the settings picture: centred emoji in a round bubble, with a little sparkle orbiting the edge. */
final class SparkleFace extends FrameLayout {
    final TextView face;
    private final float dp;
    private final Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    SparkleFace(Context c, Theme t, String emoji) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(t.capsule);
        g.setStroke(Math.max(1, Math.round(dp)), t.stroke);
        setBackground(g);
        setClipChildren(false);
        setWillNotDraw(false);
        face = new TextView(c);
        face.setText(emoji);
        face.setTextSize(20);
        face.setGravity(Gravity.CENTER);
        face.setIncludeFontPadding(false);
        addView(face, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));
        star.setColor(0xFFFFF3B0);
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f;
        long now = SystemClock.uptimeMillis();
        double a = (now % 3600) / 3600.0 * Math.PI * 2;              // one lap every 3.6 s
        float twinkle = 0.65f + 0.35f * (float) Math.sin(now / 160.0);   // gentle pulse
        float x = (float) (w / 2 + Math.cos(a) * (r - 1.5f * dp));
        float y = (float) (h / 2 + Math.sin(a) * (r - 1.5f * dp));
        float s = 3.6f * dp * twinkle;
        path.reset();   // four-point sparkle
        path.moveTo(x, y - s);
        path.quadTo(x, y, x + s, y);
        path.quadTo(x, y, x, y + s);
        path.quadTo(x, y, x - s, y);
        path.quadTo(x, y, x, y - s);
        star.setAlpha((int) (255 * Math.min(1f, getAlpha() < 0.5f ? 0.4f : 1f)));
        c.drawPath(path, star);
        if (isShown()) postInvalidateOnAnimation();
    }
}
