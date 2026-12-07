package com.freeflow.bubble;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/**
 * First-run tips, one bubble at a time: the screen dims (the bubble stays lit, with a ring),
 * a short label sits beside it and a hand-drawn curly arrow draws itself towards it — stopping short.
 * A tap anywhere goes to the next tip; after the last one it calls {@code onDone}.
 */
public class TipOverlay extends View {
    public static final class Tip {
        final View anchor; final String title, lines;
        public Tip(View anchor, String title, String lines) { this.anchor = anchor; this.title = title; this.lines = lines; }
    }

    private final List<Tip> tips;
    private final Runnable onDone;
    private final float dp;
    private int at = 0;
    private float progress = 0f;
    private ValueAnimator anim;

    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
            arrow = new Paint(Paint.ANTI_ALIAS_FLAG), pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint title = new TextPaint(Paint.ANTI_ALIAS_FLAG), body = new TextPaint(Paint.ANTI_ALIAS_FLAG),
            ok = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public TipOverlay(Context c, List<Tip> tips, Runnable onDone) {
        super(c);
        this.tips = tips; this.onDone = onDone;
        dp = c.getResources().getDisplayMetrics().density;
        float sp = c.getResources().getDisplayMetrics().scaledDensity;
        dim.setColor(0x9E0A0A10);
        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(3 * dp); ring.setColor(0xFFC8BEFF);
        arrow.setStyle(Paint.Style.STROKE); arrow.setStrokeWidth(2.8f * dp); arrow.setColor(0xFFC8BEFF);
        arrow.setStrokeCap(Paint.Cap.ROUND); arrow.setStrokeJoin(Paint.Join.ROUND);
        pill.setColor(0xFF4ADE80);
        title.setColor(Color.WHITE); title.setTextSize(19 * sp); title.setFakeBoldText(true);
        body.setColor(0xE6FFFFFF); body.setTextSize(14 * sp);
        ok.setColor(0xFF0B3B1E); ok.setTextSize(14 * sp); ok.setFakeBoldText(true);
        setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_UP) next();
            return true;
        });
        start();
    }

    private void start() {
        if (anim != null) anim.cancel();
        progress = 0f;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(600);
        anim.setStartDelay(150);
        anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    private void next() {
        at++;
        // skip a bubble that isn't on screen any more
        while (at < tips.size() && !tips.get(at).anchor.isShown()) at++;
        if (at >= tips.size()) { if (anim != null) anim.cancel(); onDone.run(); return; }
        start();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (at >= tips.size()) return;
        Tip t = tips.get(at);
        int[] me = new int[2], a = new int[2];
        getLocationOnScreen(me);
        t.anchor.getLocationOnScreen(a);
        float pad = 5 * dp;
        RectF target = new RectF(a[0] - me[0] - pad, a[1] - me[1] - pad,
                a[0] - me[0] + t.anchor.getWidth() + pad, a[1] - me[1] + t.anchor.getHeight() + pad);
        float rad = Math.min(target.width(), target.height()) / 2f;

        // dim everything except the bubble
        Path hole = new Path();
        hole.setFillType(Path.FillType.EVEN_ODD);
        hole.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        hole.addRoundRect(target, rad, rad, Path.Direction.CW);
        c.drawPath(hole, dim);
        c.drawRoundRect(target, rad, rad, ring);

        // the label, on the side away from the edge the bubble sits on
        boolean bubbleOnRight = target.centerX() > getWidth() / 2f;
        int w = (int) Math.min(220 * dp, getWidth() * 0.55f);
        StaticLayout tl = StaticLayout.Builder.obtain(t.title, 0, t.title.length(), title, w).build();
        StaticLayout bl = StaticLayout.Builder.obtain(t.lines, 0, t.lines.length(), body, w)
                .setLineSpacing(3 * dp, 1f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
        float blockH = tl.getHeight() + 6 * dp + bl.getHeight() + 18 * dp + 36 * dp;
        float gapForArrow = 92 * dp;
        float x = bubbleOnRight ? Math.max(16 * dp, target.left - gapForArrow - w) : Math.min(getWidth() - 16 * dp - w, target.right + gapForArrow);
        float y = Math.max(40 * dp, Math.min(getHeight() - blockH - 40 * dp, target.top - tl.getHeight() / 2f));
        c.save(); c.translate(x, y); tl.draw(c); c.restore();
        c.save(); c.translate(x, y + tl.getHeight() + 6 * dp); bl.draw(c); c.restore();

        // "Got it"
        String g = L.t("Got it");
        float gw = ok.measureText(g) + 36 * dp;
        float gy = y + tl.getHeight() + 6 * dp + bl.getHeight() + 18 * dp;
        RectF gr = new RectF(x, gy, x + gw, gy + 36 * dp);
        c.drawRoundRect(gr, 18 * dp, 18 * dp, pill);
        Paint.FontMetrics fm = ok.getFontMetrics();
        c.drawText(g, gr.left + 18 * dp, gr.centerY() - (fm.ascent + fm.descent) / 2f, ok);

        // curly arrow from the label to the bubble — it stops ~14 dp short so it never touches it
        float sx = bubbleOnRight ? x + Math.min(w, tl.getLineWidth(0)) + 10 * dp : x - 10 * dp;
        float sy = y + tl.getHeight() / 2f;
        float ex = bubbleOnRight ? target.left - 14 * dp : target.right + 14 * dp;
        float ey = target.centerY();
        float dx = ex - sx, dir = Math.signum(dx == 0 ? 1 : dx);
        Path p = new Path();
        p.moveTo(sx, sy);
        // a little loop, then a swoop to the bubble
        p.cubicTo(sx + dx * 0.30f, sy - 34 * dp, sx + dx * 0.55f, sy + 30 * dp, sx + dx * 0.36f, sy + 18 * dp);
        p.cubicTo(sx + dx * 0.20f, sy + 8 * dp, sx + dx * 0.45f, sy - 14 * dp, sx + dx * 0.62f, (sy + ey) / 2f);
        p.cubicTo(sx + dx * 0.78f, ey, ex - dir * 18 * dp, ey, ex, ey);
        PathMeasure pm = new PathMeasure(p, false);
        Path part = new Path();
        pm.getSegment(0, pm.getLength() * progress, part, true);
        c.drawPath(part, arrow);
        if (progress >= 0.98f) {
            Path head = new Path();
            head.moveTo(ex - dir * 11 * dp, ey - 8 * dp);
            head.lineTo(ex, ey);
            head.lineTo(ex - dir * 11 * dp, ey + 8 * dp);
            c.drawPath(head, arrow);
        }
    }
}
