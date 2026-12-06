package com.freeflow.bubble;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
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

/** "Review Spanish": a full-screen page to quiz yourself on saved translations (both directions), or glance at 10 random ones. */
public class ReviewActivity extends Activity {
    private Context c;
    private Prefs prefs;
    private float dp;
    private final Random rnd = new Random();

    private LinearLayout box, body, bottom;
    private TextView tabQuiz, tabList;
    private List<Word> words = new ArrayList<>();
    private int at;

    static final class Word {
        final long at;
        final String source, target, neutral, examples;
        final boolean targetLearning;   // true: you asked in your language → guess the Spanish
        double weight;
        Word(long at, String s, String t, String n, String e, double w, boolean tl) {
            this.at = at; source = s; target = t; neutral = n; examples = e; weight = w; targetLearning = tl;
        }
    }

    private Word current;
    private TextView countTv;

    private void updateCount() {
        if (countTv != null) countTv.setText(words.size() + " " + L.t(words.size() == 1 ? "word" : "words"));
    }

    /** Weighted random pick: words you asked to see less come up less (never the same word twice in a row). */
    private Word pickNext() {
        if (words.isEmpty()) return null;
        if (words.size() == 1) return words.get(0);
        double total = 0;
        for (Word w : words) if (w != current) total += w.weight;
        double r = rnd.nextDouble() * total;
        for (Word w : words) {
            if (w == current) continue;
            r -= w.weight;
            if (r <= 0) return w;
        }
        for (Word w : words) if (w != current) return w;
        return words.get(0);
    }

    private int dp(float v) { return Math.round(v * dp); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        c = this;
        prefs = new Prefs(this);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(0xFF0E0E14);
        getWindow().setNavigationBarColor(0xFF0E0E14);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        words = load();
        Collections.shuffle(words, rnd);
        at = 0;

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0E0E14);
        box.setFitsSystemWindows(true);

        // top: back arrow, title, tabs
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(8), dp(10), dp(16), dp(6));
        TextView back = text("", 24, false, Color.WHITE);
        Icons.only(back, R.drawable.ic_back, 24);
        back.setPadding(dp(10), dp(4), dp(14), dp(4));
        back.setOnClickListener(v -> finish());
        head.addView(back);
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        head.addView(text(L.t("Review") + " " + L.t(d.baseName), 20, true, Color.WHITE), new LinearLayout.LayoutParams(0, -2, 1));
        countTv = text("", 13, false, 0x99FFFFFF);
        head.addView(countTv);
        TextView close = text("", 22, false, Color.WHITE);
        Icons.only(close, R.drawable.ic_close, 24);
        close.setPadding(dp(14), dp(4), dp(6), dp(4));
        close.setContentDescription(L.t("Close"));
        close.setOnClickListener(v -> finish());
        head.addView(close);
        box.addView(head);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(dp(18), dp(4), dp(18), dp(4));
        tabQuiz = tab(L.t("Quiz"), v -> showQuiz());
        tabList = tab(L.t("List"), v -> showList());
        tabs.addView(tabQuiz);
        tabs.addView(tabList);
        box.addView(tabs);

        // middle: scrolls if it's long
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(24), dp(22), dp(24));
        sv.addView(body);
        box.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        // bottom bar: always in the same place
        bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(18), dp(12), dp(18), dp(16));
        bottom.setBackgroundColor(0xFF15151E);
        box.addView(bottom, new LinearLayout.LayoutParams(-1, -2));

        setContentView(box);
        showQuiz();
    }

    // ───────── quiz: one word, answer hidden until you tap ─────────

    private void showQuiz() {
        selectTab(true);
        updateCount();
        body.removeAllViews();
        bottom.removeAllViews();
        if (words.isEmpty()) { empty(); return; }
        if (current == null || !words.contains(current)) current = pickNext();
        final Word wd = current;
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        // same direction you asked in: you see what you said, you guess what it became
        boolean targetIsLearning = wd.targetLearning;
        boolean regional = !d.region.isEmpty();
        String flag = regional ? d.flag + "  " : "";
        String shown = targetIsLearning ? wd.source : flag + wd.source;
        String hidden = targetIsLearning ? flag + wd.target : wd.target;

        TextView dir = text(targetIsLearning ? L.t("Say it in") + " " + L.t(d.baseName) : L.t("What does it mean?"), 14, false, 0x99FFFFFF);
        body.addView(dir);
        TextView prompt = text(shown, 24, true, Color.WHITE);
        prompt.setPadding(0, dp(4), 0, dp(14));
        body.addView(prompt);

        TextView mask = text(L.t("Tap to reveal"), 15, true, 0xCCFFFFFF);
        mask.setGravity(Gravity.CENTER);
        mask.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable mg = new GradientDrawable();
        mg.setColor(Color.rgb(60, 54, 92));
        mg.setCornerRadius(dp(14));
        mask.setBackground(mg);
        body.addView(mask, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout extra = new LinearLayout(c);
        extra.setOrientation(LinearLayout.VERTICAL);
        extra.setVisibility(View.GONE);
        if (!wd.neutral.isEmpty() && targetIsLearning) {
            TextView nt = text(L.t("Neutral") + ":  " + wd.neutral, 15, true, 0xFFC8BEFF);
            nt.setPadding(0, dp(10), 0, 0);
            extra.addView(nt);
        }
        Extras x = Extras.parse(wd.examples);
        if (!x.meaning.isEmpty()) {
            extra.addView(section(L.t("Meaning")));
            TextView m = text(x.meaning, 15, false, 0xE6FFFFFF);
            m.setLineSpacing(dp(2), 1f);
            extra.addView(m);
        }
        if (!x.examples.isEmpty()) {
            extra.addView(section(L.t("Examples")));
            for (String[] e : x.examples) extra.addView(exampleCard(e[0], e[1]));
        }
        if (!x.tip.isEmpty()) {
            TextView tp = text(x.tip, 14, false, 0xFFFFF3C4);
            tp.setPadding(dp(12), dp(10), dp(12), dp(10));
            tp.setLineSpacing(dp(2), 1f);
            GradientDrawable tg = new GradientDrawable();
            tg.setCornerRadius(dp(12));
            tg.setColor(0x26FFD54F);
            tp.setBackground(tg);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
            tl.topMargin = dp(14);
            extra.addView(tp, tl);
        }
        body.addView(extra);

        // big Reveal button right above the actions — easy with one thumb
        TextView reveal = pillBtn(L.t("Tap to reveal"), true, null);
        reveal.setGravity(Gravity.CENTER);
        reveal.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams rvl = new LinearLayout.LayoutParams(-1, -2);
        rvl.bottomMargin = dp(10);
        bottom.addView(reveal, rvl);
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        // never again: deletes it from your saved translations too
        TextView drop = text(L.t("Delete"), 14, false, 0xB3FFFFFF);
        Icons.lead(drop, R.drawable.ic_delete, 18);
        drop.setPadding(0, dp(6), dp(10), dp(6));
        drop.setOnClickListener(v -> {
            AskHistory.delete(c, wd.at);
            words.remove(wd);
            current = pickNext();
            showQuiz();
        });
        row.addView(drop);
        View gap = new View(c);
        row.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
        // show less: halves how often it comes up, every tap
        TextView less = pillBtn(L.t("Show less"), false, v -> {
            wd.weight = Math.max(0.02, wd.weight * 0.5);
            AskHistory.setWeight(c, wd.at, wd.weight);
            current = pickNext();
            showQuiz();
        });
        row.addView(less);
        View gap2 = new View(c);
        row.addView(gap2, new LinearLayout.LayoutParams(dp(10), 1));
        TextView next = pillBtn(L.t("Next"), true, v -> { current = pickNext(); showQuiz(); });
        Icons.trail(next, R.drawable.ic_forward, 18);
        row.addView(next);

        mask.setOnClickListener(v -> {
            mask.setText(hidden);
            mask.setTextColor(Color.WHITE);
            mask.setTextSize(18);
            mg.setColor(0x334ADE80);
            mg.setStroke(dp(1), 0xFF4ADE80);
            extra.setVisibility(View.VISIBLE);   // examples only once you've answered
            reveal.setVisibility(View.GONE);     // thumb goes straight to Next
        });
        reveal.setOnClickListener(v -> mask.performClick());
    }

    // ───────── list: 10 random words side by side ─────────

    private void showList() {
        selectTab(false);
        body.removeAllViews();
        bottom.removeAllViews();
        if (words.isEmpty()) { empty(); return; }
        List<Word> pick = new ArrayList<>(words);
        Collections.shuffle(pick, rnd);
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        LinearLayout head = row2(L.t("You said"), L.t(d.baseName), true);
        body.addView(head);
        for (int i = 0; i < Math.min(10, pick.size()); i++) body.addView(row2(pick.get(i).source, pick.get(i).target, false));
        LinearLayout lrow = new LinearLayout(c);
        lrow.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        TextView sh = pillBtn(L.t("Shuffle"), true, v -> showList());
        Icons.lead(sh, R.drawable.ic_shuffle, 18);
        lrow.addView(sh);
        bottom.addView(lrow, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private LinearLayout row2(String a, String b, boolean head) {
        LinearLayout r = new LinearLayout(c);
        r.setPadding(0, dp(head ? 0 : 7), 0, dp(head ? 6 : 7));
        int col = head ? 0x99FFFFFF : Color.WHITE;
        TextView ta = text(a, head ? 13 : 17, !head, col);
        TextView tb = text(b, head ? 13 : 17, !head, head ? 0x99FFFFFF : 0xFFC8BEFF);
        ta.setPadding(0, 0, dp(10), 0);
        r.addView(ta, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(tb, new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    private void empty() {
        bottom.removeAllViews();
        TextView t = text(L.t("No saved words yet. Tap the smart bubble and ask “how do you say … in Spanish?” — every answer is saved here."),
                14, false, 0xCCFFFFFF);
        t.setLineSpacing(dp(2), 1f);
        body.addView(t);
    }

    // ───────── data ─────────

    private List<Word> load() {
        List<Word> out = new ArrayList<>();
        // one pair only: your language ↔ the one you're learning (older words have no language tag and stay in)
        String learn = Dialects.byId(prefs.learnDialect()).base, mine = prefs.primaryLanguage();
        for (AskHistory.Item it : AskHistory.all(c)) {
            if (!it.translation || it.answer.trim().isEmpty()) continue;
            if (!it.lang.isEmpty() && !it.lang.equals(learn) && !it.lang.equals(mine)) continue;
            String neutral = "", ex = it.context;
            if (ex.startsWith("= ")) {
                int nl = ex.indexOf('\n');
                neutral = (nl > 0 ? ex.substring(2, nl) : ex.substring(2)).trim();
                ex = nl > 0 ? ex.substring(nl + 1) : "";
            }
            String src = sourceOf(it.question), tgt = it.answer.trim();
            boolean tl = !it.lang.isEmpty() ? it.lang.equals(learn) : looksLearning(tgt, learn) >= looksLearning(src, learn);
            out.add(new Word(it.at, src, tgt, neutral, ex.trim(), it.weight, tl));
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

    /** Older words have no language tag: guess which side is Spanish (accents, ñ, ¿¡, common words). */
    private static int looksLearning(String t, String base) {
        if (t == null) return 0;
        String s = " " + t.toLowerCase(java.util.Locale.ROOT) + " ";
        int score = 0;
        if (base.equals("es")) {
            for (char ch : s.toCharArray()) if ("áéíóúñ¿¡".indexOf(ch) >= 0) score += 2;
            for (String w : new String[]{" el ", " la ", " los ", " las ", " de ", " que ", " no ", " te ", " es ", " un ", " una ", " y ", " con ", " por ", " para ", " se ", " me "})
                if (s.contains(w)) score++;
            for (String w : new String[]{" the ", " you ", " is ", " and ", " to ", " of ", " it ", " i ", " a "}) if (s.contains(w)) score--;
        } else if (base.equals("fr")) {
            for (char ch : s.toCharArray()) if ("éèêàçùâîô".indexOf(ch) >= 0) score += 2;
            for (String w : new String[]{" le ", " la ", " les ", " de ", " que ", " ne ", " pas ", " est ", " un ", " une ", " et "}) if (s.contains(w)) score++;
        }
        return score;
    }

    // ───────── little views ─────────

    private TextView section(String s) {
        TextView t = text(s.toUpperCase(java.util.Locale.ROOT), 11, true, 0x80FFFFFF);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(18), 0, dp(6));
        return t;
    }

    private View exampleCard(String sentence, String translation) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(12));
        g.setColor(Color.rgb(32, 32, 44));
        card.setBackground(g);
        card.addView(text(sentence, 16, true, Color.WHITE));
        if (!translation.isEmpty()) {
            TextView tr = text(translation, 14, false, 0x99FFFFFF);
            tr.setPadding(0, dp(3), 0, 0);
            card.addView(tr);
        }
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.bottomMargin = dp(8);
        card.setLayoutParams(l);
        return card;
    }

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
