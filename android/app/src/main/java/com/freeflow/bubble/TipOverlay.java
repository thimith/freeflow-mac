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

    /** One line of a list (icon, name, what it does). */
    public static final class Item {
        final int icon; final String title, sub;
        public Item(int icon, String title, String sub) { this.icon = icon; this.title = title; this.sub = sub; }
    }

    public static final class Tip {
        final View lit;                     // the bubble (or button) that stays lit, with a ring
        final String heading, headingSub;
        final List<Pointer> pointers = new ArrayList<>();
        final List<Item> items = new ArrayList<>();
        boolean listTop;                    // list right under the heading (instead of under the bubble)
        Runnable onShow;
        int preview, previewIcon;           // a small drawn picture under the label (PREVIEW_*)
        String[] lines = new String[0];     // its texts (languages, things to say, example dictations)
        public Tip(View lit, String heading, String headingSub) { this.lit = lit; this.heading = heading; this.headingSub = headingSub; }
        public Tip point(View anchor, String title, String sub) { pointers.add(new Pointer(anchor, title, sub)); return this; }
        public Tip list(boolean top, Item... its) { listTop = top; for (Item i : its) items.add(i); return this; }
        public Tip onShow(Runnable r) { onShow = r; return this; }
        public Tip preview(int kind, String... texts) { preview = kind; lines = texts; return this; }
        public Tip buttons(int faceIcon, Item... its) { preview = PREVIEW_BUTTONS; previewIcon = faceIcon; for (Item i : its) items.add(i); return this; }
    }

    /** MENU: the hold menu (example dictations + copy icons, settings / close) · WAVE: a voice strip ·
     *  LANGS: a little language menu · SAY: speech bubbles · BUTTONS: the smart bubble's strip + 3 buttons, one arrow each. */
    public static final int PREVIEW_MENU = 1, PREVIEW_BUTTONS = 2, PREVIEW_WAVE = 3, PREVIEW_LANGS = 4, PREVIEW_SAY = 5;

    private final List<Tip> tips;
    private final Runnable onDone;
    private final float dp, sp;
    private int at = 0;
    private float progress = 0f;
    private ValueAnimator anim;
    private final List<View> faded = new ArrayList<>();
    private int stripDp = 40;

    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG), veil = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
            arrow = new Paint(Paint.ANTI_ALIAS_FLAG), pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint h1 = new TextPaint(Paint.ANTI_ALIAS_FLAG), h1sub = new TextPaint(Paint.ANTI_ALIAS_FLAG),
            title = new TextPaint(Paint.ANTI_ALIAS_FLAG), body = new TextPaint(Paint.ANTI_ALIAS_FLAG),
            small = new TextPaint(Paint.ANTI_ALIAS_FLAG), ok = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public TipOverlay(Context c, List<Tip> tips, Runnable onDone) {
        super(c);
        this.tips = tips; this.onDone = onDone;
        dp = c.getResources().getDisplayMetrics().density;
        sp = c.getResources().getDisplayMetrics().scaledDensity;
        dim.setColor(0xFF0A0A10);    // solid: nothing of the app behind shows
        veil.setColor(0xA60A0A10);   // the bubbles show through faded (~35%), so you see where each button sits
        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(3 * dp); ring.setColor(0xFFC8BEFF);
        arrow.setStyle(Paint.Style.STROKE); arrow.setStrokeWidth(2.4f * dp); arrow.setColor(0xFFC8BEFF);
        arrow.setStrokeCap(Paint.Cap.ROUND); arrow.setStrokeJoin(Paint.Join.ROUND);
        pill.setColor(0xFF4ADE80);
        h1.setColor(Color.WHITE); h1.setTextSize(22 * sp); h1.setFakeBoldText(true);
        h1sub.setColor(0xBFFFFFFF); h1sub.setTextSize(14 * sp);
        title.setColor(Color.WHITE); title.setTextSize(17 * sp); title.setFakeBoldText(true);
        body.setColor(0xCCFFFFFF); body.setTextSize(13 * sp);
        small.setColor(0x99FFFFFF); small.setTextSize(13 * sp);
        ok.setColor(0xFF0B3B1E); ok.setTextSize(15 * sp); ok.setFakeBoldText(true);
        for (TextPaint p : new TextPaint[]{h1, h1sub, title, body, small}) p.setShadowLayer(6 * dp, 0, 1 * dp, 0xE6000000);
        setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_UP) next();
            return true;
        });
        while (at < tips.size() && !tips.get(at).lit.isShown()) at++;
        show();
    }

    /** Views shown faded through the solid background on every tip (both whole bubbles). */
    public void setFaded(View... vs) { faded.clear(); for (View v : vs) if (v != null) faded.add(v); invalidate(); }

    /** The smart bubble's strip height (= the bubble button size), to draw its buttons like the app. */
    public void setStripDp(int d) { stripDp = d; }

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

    private RectF rectOf(View v, int[] me) {
        int[] a = new int[2];
        v.getLocationOnScreen(a);
        float tx = v.getTranslationX();   // a bubble sliding out: count its final position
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

    private void icon(Canvas c, int res, float cx, float cy, float size, int tint) {
        Drawable d = res == 0 ? null : getContext().getDrawable(res);
        if (d == null) return;
        d = d.mutate(); d.setTint(tint);
        d.setBounds((int) (cx - size / 2), (int) (cy - size / 2), (int) (cx + size / 2), (int) (cy + size / 2));
        d.draw(c);
    }

    /** A curve that draws itself in; the head follows the line's last direction. */
    private void drawArrow(Canvas c, float sx, float sy, float cx, float cy, float ex, float ey) {
        Path path = new Path();
        path.moveTo(sx, sy);
        path.quadTo(cx, cy, ex, ey);
        PathMeasure pm = new PathMeasure(path, false);
        Path part = new Path();
        pm.getSegment(0, pm.getLength() * progress, part, true);
        c.drawPath(part, arrow);
        if (progress < 0.98f) return;
        double ang = Math.atan2(ey - cy, ex - cx);
        float len = 9 * dp; double spread = Math.toRadians(32);
        Path head = new Path();
        head.moveTo((float) (ex - len * Math.cos(ang - spread)), (float) (ey - len * Math.sin(ang - spread)));
        head.lineTo(ex, ey);
        head.lineTo((float) (ex - len * Math.cos(ang + spread)), (float) (ey - len * Math.sin(ang + spread)));
        c.drawPath(head, arrow);
    }

    private TextPaint plain(float sizeSp, int color, boolean bold) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(sizeSp * sp); p.setColor(color); p.setFakeBoldText(bold);
        return p;
    }

    /** A voice strip like the bubble's: dark capsule, thin edge, white bars. */
    private void strip(Canvas c, RectF r) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.argb(240, 18, 18, 24));
        edge.setStyle(Paint.Style.STROKE); edge.setStrokeWidth(1 * dp); edge.setColor(0x4DFFFFFF);
        bar.setColor(Color.WHITE);
        float rr = r.height() / 2;
        c.drawRoundRect(r, rr, rr, bg);
        c.drawRoundRect(r, rr, rr, edge);
        float inner = r.width() - 2 * rr;
        int n = Math.max(6, (int) (inner / (5 * dp)));
        float gap = inner / n;
        for (int i = 0; i < n; i++) {
            float bh = (float) (0.2 + 0.6 * Math.abs(Math.sin(i * 0.9))) * r.height();
            float bx = r.left + rr + i * gap + gap / 2;
            c.drawRoundRect(new RectF(bx - 1.2f * dp, r.centerY() - bh / 2, bx + 1.2f * dp, r.centerY() + bh / 2), 1.2f * dp, 1.2f * dp, bar);
        }
    }

    /** The picture under a label. Returns its bottom. */
    private float drawPreview(Canvas c, Tip t, float x, float y, int w) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), row = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE); edge.setStrokeWidth(1 * dp); edge.setColor(0xB3FFFFFF);
        fill.setColor(Color.rgb(28, 28, 34));
        row.setColor(Color.rgb(48, 48, 58));
        switch (t.preview) {
            case PREVIEW_WAVE: {
                RectF r = new RectF(x, y, x + w * 0.8f, y + 28 * dp);
                strip(c, r);
                return r.bottom;
            }
            case PREVIEW_SAY: {
                // speech bubbles, stacked tight
                TextPaint tp = plain(12, Color.WHITE, false);
                Paint b = new Paint(Paint.ANTI_ALIAS_FLAG); b.setColor(0xFF2A2340);
                float yy = y;
                for (String s : t.lines) {
                    float tw = Math.min(w, tp.measureText(s) + 20 * dp), h = 24 * dp;
                    RectF r = new RectF(x, yy, x + tw, yy + h);
                    Path p = new Path();
                    float rr = 11 * dp;
                    p.addRoundRect(r, new float[]{rr, rr, rr, rr, rr, rr, 2 * dp, 2 * dp}, Path.Direction.CW);
                    c.drawPath(p, b);
                    Paint.FontMetrics fm = tp.getFontMetrics();
                    c.drawText(s, x + 10 * dp, r.centerY() - (fm.ascent + fm.descent) / 2, tp);
                    yy = r.bottom + 3 * dp;
                }
                return yy - 3 * dp;
            }
            case PREVIEW_LANGS: {
                // a little menu like the Translate one: the first row highlighted
                TextPaint tp = plain(12, Color.WHITE, false);
                float rh = 26 * dp, pad = 4 * dp, bw = w * 0.8f;
                RectF card = new RectF(x, y, x + bw, y + pad * 2 + rh * t.lines.length);
                c.drawRoundRect(card, 12 * dp, 12 * dp, fill);
                c.drawRoundRect(card, 12 * dp, 12 * dp, edge);
                Paint.FontMetrics fm = tp.getFontMetrics();
                for (int i = 0; i < t.lines.length; i++) {
                    RectF r = new RectF(card.left + pad, card.top + pad + i * rh, card.right - pad, card.top + pad + (i + 1) * rh);
                    if (i == 0) c.drawRoundRect(r, 9 * dp, 9 * dp, row);
                    c.drawText(t.lines[i], r.left + 9 * dp, r.centerY() - (fm.ascent + fm.descent) / 2, tp);
                }
                return card.bottom;
            }
            case PREVIEW_MENU: {
                // the real hold menu: "Last dictations", rows with a green copy icon, settings + close at the bottom
                TextPaint hp = plain(10, 0x99FFFFFF, false), tp = plain(12, Color.WHITE, false);
                float pad = 6 * dp, rh = 30 * dp;
                float hH = 16 * dp, fH = 28 * dp;
                RectF card = new RectF(x, y, x + w, y + pad + hH + t.lines.length * (rh + 3 * dp) + fH);
                c.drawRoundRect(card, 14 * dp, 14 * dp, fill);
                c.drawRoundRect(card, 14 * dp, 14 * dp, edge);
                c.drawText(L.t("Last dictations"), card.left + pad + 5 * dp, card.top + pad + 10 * dp, hp);
                Paint.FontMetrics fm = tp.getFontMetrics();
                float yy = card.top + pad + hH;
                for (String s : t.lines) {
                    RectF r = new RectF(card.left + pad, yy, card.right - pad, yy + rh);
                    c.drawRoundRect(r, 10 * dp, 10 * dp, row);
                    float maxW = r.width() - 40 * dp;
                    String shown = android.text.TextUtils.ellipsize(s, tp, maxW, android.text.TextUtils.TruncateAt.END).toString();
                    c.drawText(shown, r.left + 9 * dp, r.centerY() - (fm.ascent + fm.descent) / 2, tp);
                    icon(c, R.drawable.ic_copy, r.right - 14 * dp, r.centerY(), 16 * dp, 0xFF4ADE80);
                    yy = r.bottom + 3 * dp;
                }
                float fy = card.bottom - fH / 2;
                icon(c, R.drawable.ic_settings, card.left + pad + 12 * dp, fy, 16 * dp, 0xCCFFFFFF);
                icon(c, R.drawable.ic_close, card.right - pad - 12 * dp, fy, 16 * dp, 0xCCFFFFFF);
                return card.bottom;
            }
        }
        return y;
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
        Path litPath = new Path();
        litPath.addRoundRect(lit, rad, rad, Path.Direction.CW);

        // solid background with holes: the lit one fully, the whole bubbles faded
        Path hole = new Path();
        hole.setFillType(Path.FillType.EVEN_ODD);
        hole.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        Path fadePath = new Path();
        for (View v : faded) {
            if (!v.isShown()) continue;
            RectF r = rectOf(v, me);
            r.inset(-1 * dp, -1 * dp);
            float fr = Math.min(r.width(), r.height()) / 2f;
            fadePath.addRoundRect(r, fr, fr, Path.Direction.CW);
        }
        Path holes = new Path(fadePath);
        holes.op(litPath, Path.Op.UNION);
        Path veilAll = new Path();
        veilAll.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        veilAll.op(holes, Path.Op.DIFFERENCE);
        c.drawPath(veilAll, dim);
        Path fadeOnly = new Path(fadePath);
        fadeOnly.op(litPath, Path.Op.DIFFERENCE);
        c.drawPath(fadeOnly, veil);
        c.drawRoundRect(lit, rad, rad, ring);

        boolean onRight = lit.centerX() > getWidth() / 2f;
        float margin = 24 * dp;
        int labelW = (int) Math.min(180 * dp, getWidth() * 0.5f);
        float labelX = onRight ? margin : getWidth() - margin - labelW;

        // heading, above the bubble (or at the top if the bubble is high up)
        int hw = (int) (getWidth() - 2 * margin);
        StaticLayout hl = lay(t.heading, h1, hw), hs = t.headingSub == null ? null : lay(t.headingSub, h1sub, hw);
        float headH = hl.getHeight() + (hs == null ? 0 : 4 * dp + hs.getHeight());
        float headY = lit.top - 40 * dp - headH;
        if (headY < 48 * dp) headY = 48 * dp;
        c.save(); c.translate(margin, headY); hl.draw(c);
        if (hs != null) { c.translate(0, hl.getHeight() + 4 * dp); hs.draw(c); }
        c.restore();
        float floor = headY + headH + 20 * dp;

        // the list right under the heading (e.g. the smart bubble's modes), kept clear of the bubble
        if (t.listTop && !t.items.isEmpty()) floor = drawList(c, t.items, margin, floor, (int) (getWidth() - 2 * margin - 64 * dp)) + 12 * dp;

        // labels level with their buttons; arrows from the label to the button
        for (Pointer p : t.pointers) {
            RectF r = rectOf(p.anchor, me);
            StaticLayout tl = lay(p.title, title, labelW), sl = p.sub == null ? null : lay(p.sub, body, labelW);
            float h = tl.getHeight() + (sl == null ? 0 : 1 * dp + sl.getHeight());
            float y = Math.max(floor, r.centerY() - tl.getHeight() / 2f);
            c.save(); c.translate(labelX, y); tl.draw(c);
            if (sl != null) { c.translate(0, tl.getHeight() + 1 * dp); sl.draw(c); }
            c.restore();
            floor = y + h + 10 * dp;

            float sx = onRight ? labelX + Math.min(labelW, widest(tl)) + 10 * dp : labelX - 10 * dp;
            float sy = y + tl.getHeight() / 2f;
            float ex = onRight ? r.left - 12 * dp : r.right + 12 * dp;
            float ey = r.centerY();
            if (Math.abs(ex - sx) < 24 * dp) continue;   // no room for an arrow: the label is enough
            drawArrow(c, sx, sy, sx + (ex - sx) * 0.6f, sy, ex, ey);
        }

        // a small picture under the label
        if (t.preview != 0 && t.preview != PREVIEW_BUTTONS) floor = drawPreview(c, t, labelX, floor, labelW) + 12 * dp;

        // the smart bubble's strip + 3 buttons, drawn where the app puts them, each with its own label + arrow
        if (t.preview == PREVIEW_BUTTONS) {
            float sh = stripDp * dp, sw = 140 * dp;
            RectF bub = rectOf(t.lit, me);
            RectF st = onRight ? new RectF(bub.left - 6 * dp - sw, bub.centerY() - sh / 2, bub.left - 6 * dp, bub.centerY() + sh / 2)
                    : new RectF(bub.right + 6 * dp, bub.centerY() - sh / 2, bub.right + 6 * dp + sw, bub.centerY() + sh / 2);
            strip(c, st);
            float rb = (stripDp - 4) * dp, by = st.bottom + 8 * dp + rb / 2;
            float[] xs = {st.left + rb / 2, st.centerX(), st.right - rb / 2};
            Paint b = new Paint(Paint.ANTI_ALIAS_FLAG); b.setColor(0xF01E1E28);
            Paint be = new Paint(Paint.ANTI_ALIAS_FLAG); be.setStyle(Paint.Style.STROKE); be.setStrokeWidth(1 * dp); be.setColor(0xB3FFFFFF);
            for (int i = 0; i < 3 && i < t.items.size(); i++) {
                c.drawCircle(xs[i], by, rb / 2, b);
                c.drawCircle(xs[i], by, rb / 2, be);
                icon(c, t.items.get(i).icon, xs[i], by, 20 * dp, Color.WHITE);
            }
            float y = Math.max(floor, by + rb / 2 + 28 * dp);
            int lw = (int) (getWidth() - 2 * margin);
            for (int i = 0; i < 3 && i < t.items.size(); i++) {
                Item it = t.items.get(i);
                StaticLayout tl = lay(it.title, title, lw), sl = lay(it.sub, body, (int) (lw * 0.6f));
                float lx = onRight ? margin : getWidth() - margin - Math.max(widest(tl), widest(sl));
                c.save(); c.translate(lx, y); tl.draw(c); c.translate(0, tl.getHeight() + 1 * dp); sl.draw(c); c.restore();
                float sx = onRight ? lx + widest(tl) + 10 * dp : lx - 10 * dp, sy = y + tl.getHeight() / 2f;
                float ex = xs[i], ey = by + rb / 2 + 8 * dp;
                drawArrow(c, sx, sy, ex, sy, ex, ey);
                y += tl.getHeight() + sl.getHeight() + 16 * dp;
            }
        }

        // a list under the bubble
        if (!t.listTop && t.preview != PREVIEW_BUTTONS && !t.items.isEmpty())
            drawList(c, t.items, margin, Math.max(floor + 10 * dp, lit.bottom + 24 * dp), (int) (getWidth() - 2 * margin));

        // Next / Got it
        String g = L.t(at == lastShown() ? "Got it" : "Next");
        float gw = ok.measureText(g) + 56 * dp, gh = 44 * dp;
        RectF gr = new RectF((getWidth() - gw) / 2f, getHeight() - 56 * dp - gh, (getWidth() + gw) / 2f, getHeight() - 56 * dp);
        c.drawRoundRect(gr, gh / 2f, gh / 2f, pill);
        Paint.FontMetrics fm = ok.getFontMetrics();
        c.drawText(g, gr.centerX() - ok.measureText(g) / 2f, gr.centerY() - (fm.ascent + fm.descent) / 2f, ok);
    }

    /** Icon + name + one line, for each item. Returns the bottom. */
    private float drawList(Canvas c, List<Item> items, float x, float y, int w) {
        float iconSize = 22 * dp, textX = x + iconSize + 12 * dp;
        int tw = (int) (x + w - textX);
        TextPaint tp = new TextPaint(title); tp.setTextSize(title.getTextSize() * 0.88f);
        for (Item it : items) {
            icon(c, it.icon, x + iconSize / 2, y + 1 * dp + iconSize / 2, iconSize, 0xFFC8BEFF);
            StaticLayout a = lay(it.title, tp, tw), b = lay(it.sub, body, tw);
            c.save(); c.translate(textX, y); a.draw(c); c.translate(0, a.getHeight()); b.draw(c); c.restore();
            y += a.getHeight() + b.getHeight() + 12 * dp;
        }
        return y - 12 * dp;
    }

    private int lastShown() {
        int last = tips.size() - 1;
        while (last > at && !tips.get(last).lit.isShown()) last--;
        return last;
    }
}
