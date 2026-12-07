package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/**
 * Daily words, last round: words on the left, meanings on the right.
 * Drag a line from a word to its meaning (or tap one, then the other).
 * Right → the pair turns green and locks. Wrong → both flash red and it counts as a miss.
 */
public class MatchView extends View {
    public interface Listener {
        void onRight(int left);
        void onWrong(int left);
        void onAllDone();
    }

    private final List<String> left, right;
    private final int[] answer;          // answer[i] = index in `right` that matches left[i]
    private final boolean[] done;
    private final Listener listener;
    private final float dp;
    private final RectF[] lr, rr;
    private final Paint card = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private int from = -1;               // left card being dragged / selected
    private float px, py;
    private boolean moved;
    private int flashL = -1, flashR = -1;

    public MatchView(Context c, List<String> left, List<String> right, int[] answer, Listener l) {
        super(c);
        this.left = left; this.right = right; this.answer = answer; this.listener = l;
        done = new boolean[left.size()];
        lr = new RectF[left.size()];
        rr = new RectF[right.size()];
        dp = c.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(dp * 1.5f);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(dp * 3);
        line.setStrokeCap(Paint.Cap.ROUND);
        tp.setColor(Color.WHITE);
        tp.setTextSize(15 * c.getResources().getDisplayMetrics().scaledDensity);
        tp.setFakeBoldText(true);
    }

    private float rowH() { return dp * 62; }
    private float gap() { return dp * 10; }

    @Override
    protected void onMeasure(int w, int h) {
        int n = Math.max(left.size(), right.size());
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (n * (rowH() + gap())));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float colW = w * 0.40f;
        for (int i = 0; i < lr.length; i++) { float t = i * (rowH() + gap()); lr[i] = new RectF(0, t, colW, t + rowH()); }
        for (int i = 0; i < rr.length; i++) { float t = i * (rowH() + gap()); rr[i] = new RectF(w - colW, t, w, t + rowH()); }
    }

    @Override
    protected void onDraw(Canvas c) {
        // finished pairs: green lines
        line.setColor(0xFF4ADE80);
        for (int i = 0; i < done.length; i++) if (done[i]) drawLink(c, lr[i], rr[answer[i]]);
        // the line you're drawing
        if (from >= 0 && moved) {
            line.setColor(0xFF7C4DFF);
            c.drawLine(lr[from].right, lr[from].centerY(), px, py, line);
        }
        for (int i = 0; i < lr.length; i++) drawCard(c, lr[i], left.get(i), done[i], i == from, i == flashL);
        for (int j = 0; j < rr.length; j++) {
            boolean d = false;
            for (int i = 0; i < done.length; i++) if (done[i] && answer[i] == j) d = true;
            drawCard(c, rr[j], right.get(j), d, false, j == flashR);
        }
    }

    private void drawLink(Canvas c, RectF a, RectF b) { c.drawLine(a.right, a.centerY(), b.left, b.centerY(), line); }

    private void drawCard(Canvas c, RectF r, String s, boolean ok, boolean picked, boolean bad) {
        float rad = dp * 12;
        card.setColor(ok ? 0x334ADE80 : bad ? 0x33FF5A5A : picked ? 0x337C4DFF : Color.rgb(32, 32, 44));
        c.drawRoundRect(r, rad, rad, card);
        stroke.setColor(ok ? 0xFF4ADE80 : bad ? 0xFFFF8A8A : picked ? 0xFF7C4DFF : 0x40FFFFFF);
        c.drawRoundRect(r, rad, rad, stroke);
        int pad = (int) (dp * 10);
        int w = (int) r.width() - pad * 2;
        tp.setAlpha(ok ? 200 : 255);
        StaticLayout sl = StaticLayout.Builder.obtain(s, 0, s.length(), tp, Math.max(1, w))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build();
        c.save();
        c.translate(r.left + pad, r.centerY() - sl.getHeight() / 2f);
        sl.draw(c);
        c.restore();
    }

    private int hit(RectF[] rs, float x, float y) {
        for (int i = 0; i < rs.length; i++) if (rs[i] != null && rs[i].contains(x, y)) return i;
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                getParent().requestDisallowInterceptTouchEvent(true);   // don't let the page scroll while drawing
                int l = hit(lr, x, y);
                if (l >= 0 && !done[l]) { from = l; moved = false; px = x; py = y; invalidate(); return true; }
                // tapped a meaning while a word is selected
                int r = hit(rr, x, y);
                if (r >= 0 && from >= 0) { check(from, r); return true; }
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (from < 0) return true;
                if (Math.hypot(x - px, y - py) > dp * 8) moved = true;
                px = x; py = y;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                getParent().requestDisallowInterceptTouchEvent(false);
                if (from >= 0 && moved) {
                    int r = hit(rr, x, y);
                    if (r >= 0) check(from, r);
                    else { moved = false; invalidate(); }   // dropped nowhere: keep it selected
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                from = -1; moved = false; invalidate();
                return true;
        }
        return true;
    }

    private void check(int l, int r) {
        boolean already = false;
        for (int i = 0; i < done.length; i++) if (done[i] && answer[i] == r) already = true;
        if (already) { from = -1; moved = false; invalidate(); return; }
        if (answer[l] == r) {
            done[l] = true;
            from = -1; moved = false;
            performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            invalidate();
            listener.onRight(l);
            boolean all = true;
            for (boolean d : done) all &= d;
            if (all) postDelayed(listener::onAllDone, 600);
        } else {
            flashL = l; flashR = r;
            from = -1; moved = false;
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            invalidate();
            listener.onWrong(l);
            postDelayed(() -> { flashL = -1; flashR = -1; invalidate(); }, 450);
        }
    }
}
