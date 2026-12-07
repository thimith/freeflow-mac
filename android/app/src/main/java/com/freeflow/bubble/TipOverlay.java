package com.freeflow.bubble;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * First-run tips, one screen at a time. The screen dims except the bubble (which gets a ring);
 * a heading sits at the top, short labels sit level with what they point at, and gently curved
 * arrows draw themselves in, stopping ~14 dp short. A tap anywhere = Next; after the last tip → onDone.
 */
public class TipOverlay extends View {

    /** One arrow: from a label to a button. */
    public static final class Pointer {
        final View anchor; final String title, sub;
        public Pointer(View anchor, String title, String sub) { this.anchor = anchor; this.title = title; this.sub = sub; }
    }

    /** One line of the list under the labels (icon, name, what it does). */
    public static final class Item {
        final int icon; final String title, sub;
        public Item(int icon, String title, String sub) { this.icon = icon; this.title = title; this.sub = sub; }
    }

    public static final class Tip {
        final View lit;                     // the bubble that stays lit, with a ring
        final String heading, headingSub;
        final List<Pointer> pointers = new ArrayList<>();
        String listHeading;
        final List<Item> items = new ArrayList<>();
        Runnable onShow;
        int preview, previewIcon;           // a small drawn picture: PREVIEW_MENU (hold menu) / PREVIEW_BUTTONS (smart bubble's 3 buttons)
        public Tip(View lit, String heading, String headingSub) { this.lit = lit; this.heading = heading; this.headingSub = headingSub; }
        public Tip point(View anchor, String title, String sub) { pointers.add(new Pointer(anchor, title, sub)); return this; }
        public Tip list(String heading, Item... its) { listHeading = heading; for (Item i : its) items.add(i); return this; }
        public Tip onShow(Runnable r) { onShow = r; return this; }
        public Tip preview(int kind) { preview = kind; return this; }
        public Tip preview(int kind, int icon) { preview = kind; previewIcon = icon; return this; }
    }

    public static final int PREVIEW_MENU = 1, PREVIEW_BUTTONS = 2;

    private final List<Tip> tips;
    private final Runnable onDone;
    private final float dp;
    private int at = 0;
    private float progress = 0f;
    private ValueAnimator anim;

    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
            arrow = new Paint(Paint.ANTI_ALIAS_FLAG), pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint h1 = new TextPaint(Paint.ANTI_ALIAS_FLAG), h1sub = new TextPaint(Paint.ANTI_ALIAS_FLAG),
            title = new TextPaint(Paint.ANTI_ALIAS_FLAG), body = new TextPaint(Paint.ANTI_ALIAS_FLAG),
            small = new TextPaint(Paint.ANTI_ALIAS_FLAG), ok = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public TipOverlay(Context c, List<Tip> tips, Runnable onDone) {
        super(c);
        this.tips = tips; this.onDone = onDone;
        dp = c.getResources().getDisplayMetrics().density;
        float sp = c.getResources().getDisplayMetrics().scaledDensity;
        dim.setColor(0xFF0A0A10);   // solid: nothing of the app behind shows, only the lit bubble
        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(3 * dp); ring.setColor(0xFFC8BEFF);
        arrow.setStyle(Paint.Style.STROKE); arrow.setStrokeWidth(2.6f * dp); arrow.setColor(0xFFC8BEFF);
        arrow.setStrokeCap(Paint.Cap.ROUND); arrow.setStrokeJoin(Paint.Join.ROUND);
        pill.setColor(0xFF4ADE80);
        h1.setColor(Color.WHITE); h1.setTextSize(22 * sp); h1.setFakeBoldText(true);
        h1sub.setColor(0xBFFFFFFF); h1sub.setTextSize(14 * sp);
        title.setColor(Color.WHITE); title.setTextSize(17 * sp); title.setFakeBoldText(true);
        body.setColor(0xCCFFFFFF); body.setTextSize(13 * sp);
        small.setColor(0x99FFFFFF); small.setTextSize(13 * sp);
        ok.setColor(0xFF0B3B1E); ok.setTextSize(15 * sp); ok.setFakeBoldText(true);
        // a soft dark halo under the tip text, so it stays readable over whatever is left of the background
        for (TextPaint p : new TextPaint[]{h1, h1sub, title, body, small}) p.setShadowLayer(6 * dp, 0, 1 * dp, 0xE6000000);
        setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_UP) next();
            return true;
        });
        while (at < tips.size() && !tips.get(at).lit.isShown()) at++;
        show();
    }

    private void show() {
        if (at >= tips.size()) { onDone.run(); return; }
        Tip t = tips.get(at);
        if (t.onShow != null) t.onShow.run();
        if (anim != null) anim.cancel();
        progress = 0f;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(500);
        anim.setStartDelay(220);   // let a tucked bubble slide out first
        anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
        invalidate();
    }

    private void next() {
        at++;
        while (at < tips.size() && !tips.get(at).lit.isShown()) at++;
        if (at >= tips.size()) { if (anim != null) anim.cancel(); onDone.run(); return; }
        show();
    }

    /** A mini card: the hold menu (last dictations + settings) or the top of the settings screen. Returns its bottom. */
    private float drawPreview(Canvas c, Tip t, float x, float y, int w) {
        int kind = t.preview;
        if (kind == PREVIEW_BUTTONS) return drawButtons(c, t.previewIcon, x, y, w);
        float h = 118 * dp, r = 12 * dp;
        RectF card = new RectF(x, y, x + w, y + h);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(kind == PREVIEW_MENU ? 0xF21C1A2B : 0xF20F0F17);
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(1 * dp); line.setColor(0x55C8BEFF);
        bar.setColor(0x33FFFFFF);
        c.drawRoundRect(card, r, r, fill);
        c.drawRoundRect(card, r, r, line);
        TextPaint hp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        hp.setColor(Color.WHITE); hp.setFakeBoldText(true); hp.setTextSize(10.5f * dp);
        float px = x + 10 * dp, py = y + 18 * dp, inner = w - 20 * dp;
        if (kind == PREVIEW_MENU) {
            c.drawText(L.t("Last dictations"), px, py, hp);
            float[] ws = {0.92f, 0.7f, 0.82f};
            for (int i = 0; i < ws.length; i++) {
                float ry = py + 10 * dp + i * 19 * dp;
                c.drawRoundRect(new RectF(px, ry, px + inner, ry + 15 * dp), 5 * dp, 5 * dp, bar);
                Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG); txt.setColor(0x66FFFFFF);
                c.drawRoundRect(new RectF(px + 6 * dp, ry + 6 * dp, px + 6 * dp + (inner - 12 * dp) * ws[i], ry + 9 * dp), 2 * dp, 2 * dp, txt);
            }
            float fy = y + h - 12 * dp;
            Drawable cog = getContext().getDrawable(R.drawable.ic_settings);
            if (cog != null) { cog = cog.mutate(); cog.setTint(0xCCFFFFFF); cog.setBounds((int) px, (int) (fy - 11 * dp), (int) (px + 13 * dp), (int) (fy + 2 * dp)); cog.draw(c); }
            TextPaint sp2 = new TextPaint(hp); sp2.setFakeBoldText(false); sp2.setColor(0xCCFFFFFF);
            c.drawText(L.t("Settings"), px + 17 * dp, fy, sp2);
        }
        return y + h;
    }

    /** The smart bubble's waveform strip with its three round buttons under it (Type it · Lessons · Mode). */
    private float drawButtons(Canvas c, int faceIcon, float x, float y, int w) {
        Paint strip = new Paint(Paint.ANTI_ALIAS_FLAG), wave = new Paint(Paint.ANTI_ALIAS_FLAG), btn = new Paint(Paint.ANTI_ALIAS_FLAG);
        strip.setColor(0xFF2A2340);
        wave.setColor(0xFFC8BEFF);
        btn.setColor(0xFF3C3260);
        float sh = 26 * dp;
        c.drawRoundRect(new RectF(x, y, x + w, y + sh), sh / 2, sh / 2, strip);
        int bars = 18;
        float gap = (w - 24 * dp) / bars;
        for (int i = 0; i < bars; i++) {
            float bh = (float) (4 + 12 * Math.abs(Math.sin(i * 0.9))) * dp;
            float bx = x + 12 * dp + i * gap + gap / 2;
            c.drawRoundRect(new RectF(bx - 1.2f * dp, y + sh / 2 - bh / 2, bx + 1.2f * dp, y + sh / 2 + bh / 2), 1.2f * dp, 1.2f * dp, wave);
        }
        float br = 15 * dp, by = y + sh + 10 * dp + br;
        int[] icons = {R.drawable.ic_keyboard, R.drawable.ic_school, faceIcon};
        float[] xs = {x + br, x + w / 2f, x + w - br};
        for (int i = 0; i < 3; i++) {
            c.drawCircle(xs[i], by, br, btn);
            Drawable d = icons[i] == 0 ? null : getContext().getDrawable(icons[i]);
            if (d != null) {
                d = d.mutate(); d.setTint(Color.WHITE);
                int s2 = (int) (10 * dp);
                d.setBounds((int) xs[i] - s2, (int) by - s2, (int) xs[i] + s2, (int) by + s2);
                d.draw(c);
            }
        }
        return by + br;
    }

    private RectF rectOf(View v, int[] me) {
        int[] a = new int[2];
        v.getLocationOnScreen(a);
        // a bubble sliding out: count its final position
        float tx = v.getTranslationX();
        return new RectF(a[0] - me[0] - tx, a[1] - me[1], a[0] - me[0] - tx + v.getWidth(), a[1] - me[1] + v.getHeight());
    }

    private StaticLayout lay(String s, TextPaint p, int w) {
        return StaticLayout.Builder.obtain(s, 0, s.length(), p, Math.max(1, w)).setLineSpacing(2 * dp, 1f)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
    }

    private static float widest(StaticLayout l) {
        float m = 0;
        for (int i = 0; i < l.getLineCount(); i++) m = Math.max(m, l.getLineWidth(i));
        return m;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (at >= tips.size()) return;
        Tip t = tips.get(at);
        int[] me = new int[2];
        getLocationOnScreen(me);
        float pad = 5 * dp;
        RectF lit = rectOf(t.lit, me);
        lit.inset(-pad, -pad);
        float rad = Math.min(lit.width(), lit.height()) / 2f;

        Path hole = new Path();
        hole.setFillType(Path.FillType.EVEN_ODD);
        hole.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        hole.addRoundRect(lit, rad, rad, Path.Direction.CW);
        c.drawPath(hole, dim);
        c.drawRoundRect(lit, rad, rad, ring);

        boolean onRight = lit.centerX() > getWidth() / 2f;
        float margin = 24 * dp;
        int labelW = (int) Math.min(170 * dp, getWidth() * 0.45f);
        float labelX = onRight ? margin : getWidth() - margin - labelW;

        // heading, above the bubble (or below it if the bubble is very high up)
        int hw = (int) (getWidth() - 2 * margin);
        StaticLayout hl = lay(t.heading, h1, hw), hs = t.headingSub == null ? null : lay(t.headingSub, h1sub, hw);
        float headH = hl.getHeight() + (hs == null ? 0 : 4 * dp + hs.getHeight());
        float headY = lit.top - 40 * dp - headH;
        if (headY < 48 * dp) headY = 48 * dp;
        c.save(); c.translate(margin, headY); hl.draw(c);
        if (hs != null) { c.translate(0, hl.getHeight() + 4 * dp); hs.draw(c); }
        c.restore();
        float floor = headY + headH + 20 * dp;   // labels start below the heading

        // labels level with their buttons; arrows from the label to the button
        for (Pointer p : t.pointers) {
            RectF r = rectOf(p.anchor, me);
            StaticLayout tl = lay(p.title, title, labelW), sl = p.sub == null ? null : lay(p.sub, body, labelW);
            float h = tl.getHeight() + (sl == null ? 0 : 1 * dp + sl.getHeight());
            float y = Math.max(floor, r.centerY() - tl.getHeight() / 2f);
            c.save(); c.translate(labelX, y); tl.draw(c);
            if (sl != null) { c.translate(0, tl.getHeight() + 1 * dp); sl.draw(c); }
            c.restore();
            floor = y + h + 12 * dp;

            float textW = Math.max(widest(tl), sl == null ? 0 : widest(sl));
            float sx = onRight ? labelX + Math.min(labelW, textW) + 10 * dp : labelX - 10 * dp;
            float sy = y + tl.getHeight() / 2f;
            float ex = onRight ? r.left - 14 * dp : r.right + 14 * dp;
            float ey = r.centerY();
            if (Math.abs(ex - sx) < 24 * dp) continue;   // no room for an arrow: the label is enough
            float cx = (sx + ex) / 2f + (onRight ? 6 : -6) * dp, cy = sy;
            Path path = new Path();
            path.moveTo(sx, sy);
            path.quadTo(cx, cy, ex, ey);
            PathMeasure pm = new PathMeasure(path, false);
            Path part = new Path();
            pm.getSegment(0, pm.getLength() * progress, part, true);
            c.drawPath(part, arrow);
            if (progress >= 0.98f) {
                // arrowhead along the line's last direction
                double ang = Math.atan2(ey - cy, ex - cx);
                float len = 10 * dp; double spread = Math.toRadians(30);
                Path head = new Path();
                head.moveTo((float) (ex - len * Math.cos(ang - spread)), (float) (ey - len * Math.sin(ang - spread)));
                head.lineTo(ex, ey);
                head.lineTo((float) (ex - len * Math.cos(ang + spread)), (float) (ey - len * Math.sin(ang + spread)));
                c.drawPath(head, arrow);
            }
        }

        // a small picture of what holding opens, under the label
        if (t.preview != 0) floor = drawPreview(c, t, labelX, floor, labelW) + 12 * dp;

        // the list (e.g. the three modes), under the labels
        if (!t.items.isEmpty()) {
            float y = Math.max(floor + 10 * dp, lit.bottom + 24 * dp);
            int w = (int) (getWidth() - 2 * margin);
            if (t.listHeading != null) {
                StaticLayout lh = lay(t.listHeading, small, w);
                c.save(); c.translate(margin, y); lh.draw(c); c.restore();
                y += lh.getHeight() + 10 * dp;
            }
            float iconSize = 22 * dp, textX = margin + iconSize + 12 * dp;
            int tw = (int) (getWidth() - margin - textX);
            for (Item it : t.items) {
                Drawable d = getContext().getDrawable(it.icon);
                if (d != null) {
                    d = d.mutate();
                    d.setTint(0xFFC8BEFF);
                    d.setBounds((int) margin, (int) (y + 1 * dp), (int) (margin + iconSize), (int) (y + 1 * dp + iconSize));
                    d.draw(c);
                }
                TextPaint tp = new TextPaint(title); tp.setTextSize(title.getTextSize() * 0.88f);
                StaticLayout a = lay(it.title, tp, tw), b = lay(it.sub, body, tw);
                c.save(); c.translate(textX, y); a.draw(c); c.translate(0, a.getHeight()); b.draw(c); c.restore();
                y += a.getHeight() + b.getHeight() + 12 * dp;
            }
        }

        // Next / Got it
        String g = L.t(at == lastShown() ? "Got it" : "Next");
        float gw = ok.measureText(g) + 56 * dp, gh = 44 * dp;
        RectF gr = new RectF((getWidth() - gw) / 2f, getHeight() - 56 * dp - gh, (getWidth() + gw) / 2f, getHeight() - 56 * dp);
        c.drawRoundRect(gr, gh / 2f, gh / 2f, pill);
        Paint.FontMetrics fm = ok.getFontMetrics();
        c.drawText(g, gr.centerX() - ok.measureText(g) / 2f, gr.centerY() - (fm.ascent + fm.descent) / 2f, ok);
    }

    private int lastShown() {
        int last = tips.size() - 1;
        while (last > at && !tips.get(last).lit.isShown()) last--;
        return last;
    }
}
