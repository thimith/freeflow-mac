package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "Review Spanish": quiz yourself on saved translations (both directions), or glance at 10 random ones. */
final class ReviewCard {
    private final Context c;
    private final WindowManager wm;
    private final Prefs prefs;
    private final float dp;
    private final Random rnd = new Random();

    private LinearLayout box, body;
    private TextView tabQuiz, tabList;
    private List<Word> words = new ArrayList<>();
    private int at;

    static final class Word {
        final long at;
        final String source, target, neutral, examples;
        Word(long at, String s, String t, String n, String e) { this.at = at; source = s; target = t; neutral = n; examples = e; }
    }

    ReviewCard(Context c, WindowManager wm, Prefs prefs) {
        this.c = c; this.wm = wm; this.prefs = prefs;
        dp = c.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) { return Math.round(v * dp); }

    boolean shown() { return box != null; }

    void show(int gravity, int x, int y) {
        close();
        words = load();
        Collections.shuffle(words, rnd);
        at = 0;

        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(26, 26, 34));
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), Color.argb(70, 160, 140, 255));
        box.setBackground(bg);
        box.setElevation(dp(16));

        // header: tabs + close
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        tabQuiz = tab(L.t("Quiz"), v -> showQuiz());
        tabList = tab(L.t("List"), v -> showList());
        head.addView(tabQuiz);
        head.addView(tabList);
        View sp = new View(c);
        head.addView(sp, new LinearLayout.LayoutParams(0, 1, 1));
        TextView closeX = text("✕", 18, false, 0xAAFFFFFF);
        closeX.setPadding(dp(10), dp(2), dp(2), dp(2));
        closeX.setOnClickListener(v -> close());
        head.addView(closeX);
        box.addView(head);

        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(10), 0, 0);
        box.addView(body);

        box.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { close(); return true; }
            return false;
        });

        int w = Math.min(c.getResources().getDisplayMetrics().widthPixels - dp(24), dp(360));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        p.gravity = gravity;
        p.x = x;
        p.y = Math.max(dp(30), y);
        try { wm.addView(box, p); } catch (Exception e) { Diag.error("review", e); box = null; return; }
        showQuiz();
    }

    void close() {
        if (box == null) return;
        try { wm.removeView(box); } catch (Exception ignored) { }
        box = null;
    }

    // ───────── quiz: one word, answer hidden until you tap ─────────

    private void showQuiz() {
        selectTab(true);
        body.removeAllViews();
        if (words.isEmpty()) { empty(); return; }
        Word wd = words.get(at % words.size());
        boolean forward = rnd.nextBoolean();   // both directions, at random
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        String target = d.baseName;

        TextView dir = text(forward ? L.t("Say it in") + " " + L.t(target) : L.t("What does it mean?"), 12, false, 0x99FFFFFF);
        body.addView(dir);
        TextView prompt = text(forward ? wd.source : wd.target, 26, true, Color.WHITE);
        prompt.setPadding(0, dp(4), 0, dp(10));
        body.addView(prompt);

        TextView mask = text(L.t("Tap to reveal"), 15, true, 0xCCFFFFFF);
        mask.setGravity(Gravity.CENTER);
        mask.setPadding(dp(12), dp(14), dp(12), dp(14));
        GradientDrawable mg = new GradientDrawable();
        mg.setColor(Color.rgb(60, 54, 92));
        mg.setCornerRadius(dp(14));
        mask.setBackground(mg);
        body.addView(mask, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout extra = new LinearLayout(c);
        extra.setOrientation(LinearLayout.VERTICAL);
        extra.setVisibility(View.GONE);
        if (!wd.neutral.isEmpty() && forward) extra.addView(text(L.t("Neutral") + ": " + wd.neutral, 14, false, 0xFFC8BEFF));
        if (!wd.examples.isEmpty()) {
            TextView ex = text(wd.examples, 14, false, 0xD0FFFFFF);
            ex.setPadding(0, dp(6), 0, 0);
            ex.setLineSpacing(dp(2), 1f);
            extra.addView(ex);
        }
        body.addView(extra);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, 0);
        // never again: deletes it from your saved translations too
        TextView drop = text(L.t("Don't show again"), 13, false, 0x99FFFFFF);
        drop.setPadding(0, dp(6), dp(10), dp(6));
        drop.setOnClickListener(v -> {
            AskHistory.delete(c, wd.at);
            words.remove(wd);
            showQuiz();
        });
        row.addView(drop);
        View gap = new View(c);
        row.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
        TextView next = pillBtn(L.t("Next") + " →", true, v -> { at++; showQuiz(); });
        row.addView(next);
        body.addView(row);

        mask.setOnClickListener(v -> {
            mask.setText(forward ? wd.target : wd.source);
            mask.setTextColor(Color.WHITE);
            mask.setTextSize(22);
            mg.setColor(0x334ADE80);
            mg.setStroke(dp(1), 0xFF4ADE80);
            extra.setVisibility(View.VISIBLE);   // examples only once you've answered
        });
    }

    // ───────── list: 10 random words side by side ─────────

    private void showList() {
        selectTab(false);
        body.removeAllViews();
        if (words.isEmpty()) { empty(); return; }
        List<Word> pick = new ArrayList<>(words);
        Collections.shuffle(pick, rnd);
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        LinearLayout head = row2(L.t("You said"), L.t(d.baseName), true);
        body.addView(head);
        for (int i = 0; i < Math.min(10, pick.size()); i++) body.addView(row2(pick.get(i).source, pick.get(i).target, false));
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.END);
        r.setPadding(0, dp(10), 0, 0);
        r.addView(pillBtn("🔀  " + L.t("Shuffle"), false, v -> showList()));
        body.addView(r);
    }

    private LinearLayout row2(String a, String b, boolean head) {
        LinearLayout r = new LinearLayout(c);
        r.setPadding(0, dp(head ? 0 : 7), 0, dp(head ? 6 : 7));
        int col = head ? 0x99FFFFFF : Color.WHITE;
        TextView ta = text(a, head ? 12 : 15, !head, col);
        TextView tb = text(b, head ? 12 : 15, !head, head ? 0x99FFFFFF : 0xFFC8BEFF);
        ta.setPadding(0, 0, dp(10), 0);
        r.addView(ta, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(tb, new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    private void empty() {
        TextView t = text(L.t("No saved words yet. Tap the smart bubble and ask “how do you say … in Spanish?” — every answer is saved here."),
                14, false, 0xCCFFFFFF);
        t.setLineSpacing(dp(2), 1f);
        body.addView(t);
    }

    // ───────── data ─────────

    private List<Word> load() {
        List<Word> out = new ArrayList<>();
        for (AskHistory.Item it : AskHistory.all(c)) {
            if (!it.translation || it.answer.trim().isEmpty()) continue;
            String neutral = "", ex = it.context;
            if (ex.startsWith("= ")) {
                int nl = ex.indexOf('\n');
                neutral = (nl > 0 ? ex.substring(2, nl) : ex.substring(2)).trim();
                ex = nl > 0 ? ex.substring(nl + 1) : "";
            }
            out.add(new Word(it.at, sourceOf(it.question), it.answer.trim(), neutral, ex.trim()));
        }
        return out;
    }

    private static final Pattern[] ASK = {
            Pattern.compile("(?i)^\\s*how (?:do|would|can) (?:you|i|we) say\\s+(.+?)\\s+in\\s+\\p{L}+\\s*[?.!]*$"),
            Pattern.compile("(?i)^\\s*how (?:do|would|can) (?:you|i|we) say\\s+(.+?)\\s*[?.!]*$"),
            Pattern.compile("(?i)^\\s*what(?:'s| is| does)\\s+(.+?)\\s+(?:in\\s+\\p{L}+|mean)\\s*[?.!]*$"),
            Pattern.compile("(?i)^\\s*translate\\s+(.+?)(?:\\s+(?:to|into|in)\\s+\\p{L}+)?\\s*[?.!]*$"),
            Pattern.compile("(?i)^\\s*¿?\\s*c[oó]mo se dice\\s+(.+?)(?:\\s+en\\s+\\p{L}+)?\\s*[?.!]*$"),
            Pattern.compile("(?i)^\\s*¿?\\s*qu[eé] significa\\s+(.+?)\\s*[?.!]*$"),
            Pattern.compile("(?i)^\\s*comment (?:on )?(?:dit-on|dire|dit on)\\s+(.+?)(?:\\s+en\\s+\\p{L}+)?\\s*[?.!]*$"),
    };

    /** "How do you say judgment in Spanish?" → "judgment" */
    static String sourceOf(String q) {
        String s = q == null ? "" : q.trim();
        for (Pattern p : ASK) {
            Matcher m = p.matcher(s);
            if (m.matches()) { s = m.group(1); break; }
        }
        s = s.replaceAll("^[\"“'‘]+|[\"”'’?.!]+$", "").trim();
        return s.isEmpty() ? q : s;
    }

    // ───────── little views ─────────

    private TextView text(String s, float size, boolean bold, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        return t;
    }

    private TextView tab(String s, View.OnClickListener l) {
        TextView t = text(s, 13, true, Color.WHITE);
        t.setPadding(dp(12), dp(5), dp(12), dp(5));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(dp(6));
        t.setLayoutParams(lp);
        return t;
    }

    private void selectTab(boolean quiz) {
        style(tabQuiz, quiz);
        style(tabList, !quiz);
    }

    private void style(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor(on ? 0xFF7C4DFF : Color.rgb(48, 48, 58));
        t.setBackground(g);
    }

    private TextView pillBtn(String s, boolean primary, View.OnClickListener l) {
        TextView t = text(s, 14, true, Color.WHITE);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(18));
        g.setColor(primary ? 0xFF7C4DFF : Color.rgb(48, 48, 58));
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }
}
