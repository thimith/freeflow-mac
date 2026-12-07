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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The full-screen learning page.
 *   Quiz  → My List (your saved translations) | Discover (10 new words a day, then quiz them)
 *   List  → your words side by side
 *   Grammar → verbs: pick the tenses, multiple-choice conjugation
 */
public class ReviewActivity extends Activity {
    private Context c;
    private Prefs prefs;
    private float dp;
    private final Random rnd = new Random();

    private LinearLayout box, body, bottom, subBar;
    private android.widget.ScrollView sv;
    private TextView tabQuiz, tabList, tabGrammar, segMine, segDiscover;
    private List<Word> words = new ArrayList<>();
    /** 0 = My List, 1 = Discover (inside the Quiz tab). */
    private int quizSub = 0;
    /** What the phone's back gesture does on this screen (null = leave). */
    private Runnable back;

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
    private int lastCount = -1;

    /** "My List · 124" top right — ticks up (green pulse) the moment you add one. */
    private void updateCount() {
        int n = words.size();
        if (lastCount >= 0 && n > lastCount) confirm("✓  " + L.t("Added to My List") + "  ·  " + n, 0xFF4ADE80);
        else if (lastCount >= 0 && n < lastCount && !screen.equals("list")) confirm(L.t("Removed from My List"), 0xFFFF8A8A);
        lastCount = n;
        if (countTv == null) return;
        countTv.setText(L.t("My List") + " · " + n);
        if (lastCount >= 0 && n != lastCount) {
            countTv.setTextColor(n > lastCount ? 0xFF4ADE80 : 0xFFFF8A8A);
            countTv.animate().cancel();
            countTv.setScaleX(1.25f); countTv.setScaleY(1.25f);
            countTv.animate().scaleX(1f).scaleY(1f).setDuration(350).start();
            countTv.postDelayed(() -> countTv.setTextColor(0x99FFFFFF), 900);
        }
        lastCount = n;
    }

    private void reloadWords() {
        long cur = current == null ? -1 : current.at;
        words = load();
        current = null;
        for (Word w : words) if (w.at == cur) current = w;
        updateCount();
    }

    /** Weighted random pick: words you asked to see less come up less (never the same word twice in a row). */
    private Word pickNext() {
        List<Word> pool = new ArrayList<>();
        for (Word w : words) if (w.weight > 0) pool.add(w);   // "Learned" words sit out
        if (pool.isEmpty()) return null;
        if (pool.size() == 1) return pool.get(0);
        double total = 0;
        for (Word w : pool) if (w != current) total += w.weight;
        double r = rnd.nextDouble() * total;
        for (Word w : pool) {
            if (w == current) continue;
            r -= w.weight;
            if (r <= 0) return w;
        }
        for (Word w : pool) if (w != current) return w;
        return pool.get(0);
    }

    /** 0–4 from how many times you tapped Show less; 5 = Learned. */
    static int level(double weight) {
        if (weight <= 0) return 5;
        int taps = (int) Math.round(Math.log(1.0 / weight) / Math.log(2));
        return Math.max(0, Math.min(4, taps));
    }

    /** Five little blocks: empty → yellow → lime → green. */
    private View scoreBar(double weight) {
        int lv = level(weight);
        int on = lv >= 5 ? 0xFF4ADE80 : lv >= 3 ? 0xFFA3E635 : 0xFFFFC857;
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 5; i++) {
            View seg = new View(c);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(2));
            g.setColor(i < lv ? on : 0x26FFFFFF);
            seg.setBackground(g);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(5), dp(10));
            if (i < 4) l.setMarginEnd(dp(2));
            bar.addView(seg, l);
        }
        bar.setContentDescription(lv + " / 5");
        return bar;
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
        Learn.clearOldPool(this);

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0E0E14);
        box.setFitsSystemWindows(true);

        // top: title, word count, close
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(12), dp(10), dp(6));
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        homeBtn = text(L.t("Home"), 15, true, Color.WHITE);
        Icons.lead(homeBtn, R.drawable.ic_back, 22);
        homeBtn.setPadding(0, dp(6), dp(12), dp(6));
        homeBtn.setOnClickListener(v -> showHome());   // pauses: your place is kept, the home page offers "Continue"
        head.addView(homeBtn);
        titleTv = text(L.t("Review") + " " + L.t(d.baseName), 20, true, Color.WHITE);
        head.addView(titleTv);
        head.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        countTv = null;   // no permanent counter: a chip confirms each add / remove
        TextView close = text("", 22, false, Color.WHITE);
        Icons.only(close, R.drawable.ic_close, 24);
        close.setPadding(dp(14), dp(4), dp(8), dp(4));
        close.setContentDescription(L.t("Close"));
        close.setOnClickListener(v -> finish());
        endBtn = text(L.t("End"), 15, true, 0xFFFF8A8A);
        endBtn.setPadding(dp(14), dp(6), dp(10), dp(6));
        endBtn.setOnClickListener(v -> confirmEnd());
        endBtn.setVisibility(View.GONE);
        head.addView(endBtn);
        closeBtn = close;
        head.addView(close);
        box.addView(head);
        updateCount();

        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(dp(18), dp(4), dp(18), dp(4));
        tabQuiz = tab(L.t("Quiz"), v -> showQuiz());
        tabList = tab(L.t("List"), v -> showList());
        tabGrammar = tab(L.t("Grammar"), v -> showGrammar());
        tabs.addView(tabQuiz);
        tabs.addView(tabList);
        tabs.addView(tabGrammar);

        // inside Quiz: My List | Discover
        subBar = new LinearLayout(this);
        subBar.setPadding(dp(18), dp(8), dp(18), dp(0));
        LinearLayout seg = new LinearLayout(this);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        GradientDrawable sg = new GradientDrawable();
        sg.setCornerRadius(dp(12));
        sg.setColor(Color.rgb(28, 28, 38));
        seg.setBackground(sg);
        segMine = segBtn(L.t("My List"), v -> { quizSub = 0; showQuiz(); });
        segDiscover = segBtn(L.t("Discover"), v -> { quizSub = 1; showQuiz(); });
        seg.addView(segMine, new LinearLayout.LayoutParams(0, dp(36), 1));
        seg.addView(segDiscover, new LinearLayout.LayoutParams(0, dp(36), 1));
        subBar.addView(seg, new LinearLayout.LayoutParams(-1, -2));

        // middle: scrolls if it's long
        sv = new android.widget.ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(20), dp(22), dp(24));
        sv.addView(body);
        box.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        // bottom bar: always in the same place
        bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(18), dp(12), dp(18), dp(16));
        bottom.setBackgroundColor(0xFF15151E);
        box.addView(bottom, new LinearLayout.LayoutParams(-1, -2));

        root = new android.widget.FrameLayout(this);
        root.addView(box, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        showHome();
    }

    private TextView homeBtn, titleTv;
    private android.widget.FrameLayout root;
    private TextView chip;

    /** A small floating confirmation ("✓ Added to My List · 125") that fades after ~2 s. */
    private void confirm(String msg, int color) {
        if (root == null) return;
        if (chip != null) root.removeView(chip);
        chip = text(msg, 14, true, Color.WHITE);
        chip.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20));
        g.setColor(0xF01E1E28);
        g.setStroke(dp(1), color);
        chip.setBackground(g);
        chip.setElevation(dp(8));
        android.widget.FrameLayout.LayoutParams l = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        l.bottomMargin = dp(150);
        root.addView(chip, l);
        final TextView mine = chip;
        mine.setAlpha(0f);
        mine.setTranslationY(dp(10));
        mine.animate().alpha(1f).translationY(0).setDuration(180).start();
        mine.postDelayed(() -> mine.animate().alpha(0f).setDuration(250).withEndAction(() -> { root.removeView(mine); if (chip == mine) chip = null; }).start(), 2000);
    }
    /** home · mine · discover · grammar · list · mistakes */
    private String screen = "home";

    private void enter(String name) {
        screen = name;
        boolean home = name.equals("home");
        homeBtn.setVisibility(home ? View.GONE : View.VISIBLE);
        titleTv.setVisibility(home ? View.VISIBLE : View.GONE);
        // in an exercise: ← Home (pause) on the left, End (throw it away) on the right instead of the page's ✕
        boolean ex = inExercise();
        if (ex) paused.add(name);
        if (endBtn != null) endBtn.setVisibility(ex ? View.VISIBLE : View.GONE);
        if (closeBtn != null) closeBtn.setVisibility(ex ? View.GONE : View.VISIBLE);
    }

    private TextView endBtn;
    private View closeBtn;
    /** Exercises you left for the home page without ending them (they show "Continue"). */
    private final java.util.Set<String> paused = new java.util.HashSet<>();

    private boolean inExercise() {
        if (screen.equals("mine") || screen.equals("grammar")) return true;
        if (screen.equals("discover")) { Learn.DailySet ds = Learn.dailySet(c); return ds != null && ds.round < 5; }
        return false;
    }

    /** "End this lesson?" — Keep going / End (throws the exercise in progress away and goes home). */
    private void confirmEnd() {
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("End this lesson?"))
                .setMessage(L.t(screen.equals("discover") ? "Today's words will start again from round 1. Words you added to My List stay." : "Your score for this session won't be kept."))
                .setNegativeButton(L.t("Keep going"), null)
                .setPositiveButton(L.t("End"), (d, w) -> {
                    if (screen.equals("discover")) Learn.restartSet(c);
                    if (screen.equals("grammar")) { gRight = 0; gTotal = 0; }
                    current = null;
                    paused.remove(screen);
                    showHome();
                })
                .show();
    }

    // ───────── Home: four tiles ─────────

    private void showHome() {
        enter("home");
        clear();
        gPickerOpen = false; gSel = null;
        bottom.setVisibility(View.GONE);
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        java.util.Locale loc = new java.util.Locale(d.base);

        // date + streak
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        String date = new java.text.SimpleDateFormat(d.base.equals("es") ? "EEEE d 'de' MMMM" : "EEEE d MMMM", loc).format(new java.util.Date());
        date = date.isEmpty() ? date : Character.toUpperCase(date.charAt(0)) + date.substring(1);
        top.addView(text(date, 13, false, 0x8CFFFFFF), new LinearLayout.LayoutParams(0, -2, 1));
        int streak = Learn.streak(c);
        if (streak > 0) {
            TextView st = text(String.valueOf(streak), 13, true, 0xFFFFB454);
            Icons.lead(st, R.drawable.ic_flame, 16);
            st.setPadding(dp(10), dp(4), dp(10), dp(4));
            GradientDrawable sg = new GradientDrawable();
            sg.setCornerRadius(dp(12));
            sg.setColor(0x26FFB454);
            st.setBackground(sg);
            st.setContentDescription(streak + " " + L.t("days in a row"));
            top.addView(st);
        }
        body.addView(top);

        // greeting, in the language you're learning
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        String hi;
        switch (d.base) {
            case "es": hi = hour < 12 ? "Buenos días" : hour < 19 ? "Buenas tardes" : "Buenas noches"; break;
            case "fr": hi = hour < 18 ? "Bonjour" : "Bonsoir"; break;
            case "pt": hi = hour < 12 ? "Bom dia" : hour < 18 ? "Boa tarde" : "Boa noite"; break;
            case "it": hi = hour < 18 ? "Buongiorno" : "Buonasera"; break;
            case "de": hi = hour < 11 ? "Guten Morgen" : hour < 18 ? "Guten Tag" : "Guten Abend"; break;
            default: hi = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        }
        TextView greet = text(hi, 32, true, Color.WHITE);
        greet.setPadding(0, dp(6), 0, dp(18));
        body.addView(greet);

        // the one big card: carry on with today's words / start them / (done) quiz your list
        int n = words.size();
        int known = 0;
        for (Word w : words) if (level(w.weight) >= 3) known++;
        int pct = n == 0 ? 0 : Math.round(100f * known / n);
        Learn.DailySet ds = Learn.dailySet(c);
        String kicker, title, sub, cta;
        int segDone = -1;
        Runnable go;
        if (ds != null && ds.round < 5) {
            boolean started = ds.round > 1 || ds.queue.size() < ds.active().size();
            kicker = L.t(started ? "Continue" : "Today") + "  ·  " + L.t("Daily words");
            title = L.t(ROUND_NAMES[ds.round]);
            sub = L.t("Round") + " " + ds.round + " / 4  ·  " + ds.queue.size() + " " + L.t("left");
            cta = L.t(started ? "Keep going" : "Start");
            segDone = ds.round;
            go = this::showDiscover;
        } else if (ds == null) {
            kicker = L.t("Today") + "  ·  " + L.t("Daily words");
            title = L.t("6 new words");
            sub = L.t("4 rounds · about 5 minutes");
            cta = L.t("Start");
            segDone = 0;
            go = this::showDiscover;
        } else {
            kicker = L.t("Done today") + "  ✓";
            title = L.t("Quiz my list");
            sub = n + " " + L.t(n == 1 ? "word" : "words") + "  ·  " + pct + "% " + L.t("known");
            cta = L.t("Start quiz");
            go = () -> { quizSub = 0; showQuiz(); };
        }
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(12), dp(14), dp(14));
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF2E2266, 0xFF1C1838});
        cg.setCornerRadius(dp(24));
        cg.setStroke(dp(1), 0x669D7BFF);
        card.setBackground(cg);
        // title + line on the left, a round ▶ on the right
        LinearLayout crow = new LinearLayout(c);
        crow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout ccol = new LinearLayout(c);
        ccol.setOrientation(LinearLayout.VERTICAL);
        ccol.addView(text(kicker.toUpperCase(java.util.Locale.ROOT), 11, true, 0xFFC8BEFF));
        TextView ct = text(title, 20, true, Color.WHITE);
        ct.setPadding(0, dp(2), 0, dp(1));
        ccol.addView(ct);
        ccol.addView(text(sub, 13, false, 0xB3FFFFFF));
        crow.addView(ccol, new LinearLayout.LayoutParams(0, -2, 1));
        android.widget.ImageView play = Icons.view(c, R.drawable.ic_forward, 22, Color.WHITE);
        play.setPadding(dp(11), dp(11), dp(11), dp(11));
        GradientDrawable pg = new GradientDrawable();
        pg.setShape(GradientDrawable.OVAL);
        pg.setColor(0xFF7C4DFF);
        play.setBackground(pg);
        play.setContentDescription(cta);
        play.setOnClickListener(v -> go.run());
        crow.addView(play, new LinearLayout.LayoutParams(dp(44), dp(44)));
        card.addView(crow);
        if (segDone >= 0) {
            LinearLayout segs = new LinearLayout(c);
            segs.setPadding(0, dp(10), 0, 0);
            for (int i = 1; i <= 4; i++) {
                View sgv = new View(c);
                GradientDrawable g = new GradientDrawable();
                g.setCornerRadius(dp(3));
                g.setColor(i < segDone ? 0xFF4ADE80 : i == segDone ? 0xFF9D7BFF : 0x26FFFFFF);
                sgv.setBackground(g);
                LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, dp(4), 1);
                if (i < 4) sl.setMarginEnd(dp(4));
                segs.addView(sgv, sl);
            }
            card.addView(segs);
        }
        card.setOnClickListener(v -> go.run());
        body.addView(card, new LinearLayout.LayoutParams(-1, -2));

        // practise: a calm list
        TextView ph = text(L.t("Practise").toUpperCase(java.util.Locale.ROOT), 12, true, 0x8CFFFFFF);
        ph.setPadding(0, dp(24), 0, dp(4));
        body.addView(ph);
        if (ds != null && ds.round >= 5) {}   // Daily words already done: the card above is the quiz
        else body.addView(homeRow(paused.contains("mine"), R.drawable.ic_review, 0xFF4ADE80, L.t("Quiz my list"),
                n == 0 ? L.t("No saved words yet") : n + " " + L.t(n == 1 ? "word" : "words") + "  ·  " + pct + "% " + L.t("known"),
                v -> { quizSub = 0; showQuiz(); }));
        if (ds != null && ds.round >= 5) body.addView(homeRow(R.drawable.ic_rocket, 0xFFC8BEFF, L.t("Daily words"), L.t("Set done") + "  ✓  ·  " + L.t("Another set"), v -> generate()));
        body.addView(homeRow(paused.contains("grammar"), R.drawable.ic_school, 0xFFFFB454, L.t("Verbs"),
                paused.contains("grammar") && gTotal > 0 ? L.t("Continue") + "  ·  " + gRight + " / " + gTotal : tenseSummary(), v -> showGrammar()));
        List<Word> newest = new ArrayList<>(words);
        newest.sort((p, q) -> Long.compare(q.at, p.at));
        body.addView(homeRow(R.drawable.ic_list, 0xCCFFFFFF, L.t("My List"),
                newest.isEmpty() ? L.t("Add your first word") : L.t("Newest") + ": " + newest.get(0).target, v -> showList()));
        body.addView(homeRow(R.drawable.ic_add, 0xCCFFFFFF, L.t("Add a word"), L.t("Type it in either language"), v -> showAdd(this::showHome)));
        int nm = Learn.mistakes(c).size();
        if (nm > 0) body.addView(homeRow(R.drawable.ic_warning, 0xFFFF8A8A, L.t("Your mistakes"), nm + " " + L.t("from your speaking"), v -> showMistakes(this::showHome)));
    }

    /** One calm row on the home page: tinted icon, title, one line, chevron. */
    private View homeRow(int icon, int tint, String title, String sub, View.OnClickListener l) { return homeRow(false, icon, tint, title, sub, l); }

    /** resume = you left this exercise half-way: a "▶ Continue" chip instead of the arrow. */
    private View homeRow(boolean resume, int icon, int tint, String title, String sub, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(12), 0, dp(12));
        android.widget.ImageView ic = Icons.view(c, icon, 26, tint);
        ic.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        ic.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable ig = new GradientDrawable();
        ig.setCornerRadius(dp(14));
        ig.setColor((tint & 0x00FFFFFF) | 0x26000000);
        ic.setBackground(ig);
        r.addView(ic, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), 0, dp(8), 0);
        col.addView(text(title, 16, true, Color.WHITE));
        TextView st = text(sub, 13, false, 0x8CFFFFFF);
        st.setSingleLine(true);
        st.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(st);
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        if (resume) {
            TextView go = text(L.t("Continue"), 13, true, Color.WHITE);
            Icons.lead(go, R.drawable.ic_forward, 16);
            go.setPadding(dp(10), dp(5), dp(12), dp(5));
            GradientDrawable gg = new GradientDrawable();
            gg.setCornerRadius(dp(14));
            gg.setColor(0xFF7C4DFF);
            go.setBackground(gg);
            r.addView(go);
        } else {
            TextView ch = text("", 14, false, 0x66FFFFFF);
            Icons.only(ch, R.drawable.ic_forward, 18);
            r.addView(ch);
        }
        r.setOnClickListener(l);
        View line = new View(c);
        line.setBackgroundColor(0x12FFFFFF);
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(r);
        wrap.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        return wrap;
    }

    private View tile(int icon, String title, String sub, View.OnClickListener l) {
        LinearLayout t = new LinearLayout(c);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(16), dp(18), dp(12), dp(18));
        t.setBackground(optBg(Color.rgb(28, 28, 38), 0x33FFFFFF));
        TextView ic = text("", 14, false, 0xFFC8BEFF);
        Icons.only(ic, icon, 28);
        ic.setPadding(0, 0, dp(14), 0);
        t.addView(ic);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(title, 18, true, Color.WHITE));
        TextView st = text(sub, 13, false, 0x99FFFFFF);
        st.setPadding(0, dp(2), 0, 0);
        col.addView(st);
        t.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        TextView chev = text("", 14, false, 0x80FFFFFF);
        Icons.only(chev, R.drawable.ic_forward, 20);
        t.addView(chev);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        t.setLayoutParams(lp);
        return t;
    }

    /** "Pretérito, Imperfecto · Irregular only" */
    private String tenseSummary() {
        List<String> ts = Learn.tenses(c);
        if (ts.isEmpty()) return L.t("Pick your tenses");
        StringBuilder names = new StringBuilder();
        for (String id : ts) names.append(names.length() > 0 ? ", " : "").append(Learn.tenseName(id, spanishNames()));
        if (Learn.irregularOnly(c)) names.append("  ·  ").append(L.t("Irregular only"));
        return names.toString();
    }

    @Override
    public void onBackPressed() {
        if (back != null) { Runnable r = back; back = null; r.run(); }
        else if (!screen.equals("home")) showHome();
        else super.onBackPressed();
    }

    private void clear() {
        body.removeAllViews();
        bottom.removeAllViews();
        bottom.setVisibility(View.VISIBLE);
        back = null;
        sv.scrollTo(0, 0);
    }

    // ───────── Quiz tab ─────────

    private void showQuiz() {
        enter(quizSub == 1 ? "discover" : "mine");
        if (quizSub == 1) { showDiscover(); return; }
        showMine();
    }

    /** My List: one of your saved words, answer hidden until you tap. */
    private void showMine() {
        clear();
        if (words.isEmpty()) { empty(); return; }
        if (current == null || !words.contains(current) || current.weight <= 0) current = pickNext();
        if (current == null) {
            TextView t = text(L.t("You've learned all your words. Add new ones from Discover or the smart bubble."), 15, false, 0xCCFFFFFF);
            t.setLineSpacing(dp(2), 1f);
            body.addView(t);
            return;
        }
        final Word wd = current;
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        // same direction you asked in: you see what you said, you guess what it became
        boolean targetIsLearning = wd.targetLearning;
        String flag = d.region.isEmpty() ? "" : d.flag + "  ";
        String shown = targetIsLearning ? wd.source : flag + wd.source;
        String hidden = targetIsLearning ? flag + wd.target : wd.target;

        body.addView(text(targetIsLearning ? L.t("Say it in") + " " + L.t(d.baseName) : L.t("What does it mean?"), 14, false, 0x99FFFFFF));
        TextView prompt = text(shown, 24, true, Color.WHITE);
        prompt.setPadding(0, dp(4), 0, dp(14));
        body.addView(prompt);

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

        LinearLayout row = revealAndRow(hidden, wd.target, extra);
        // Learned: full score, sits out of the quiz, stays in your list
        final View promptView = prompt;
        TextView learned = pillBtn(L.t("Learned"), false, null);
        learned.setTextColor(0xFF4ADE80);
        Icons.lead(learned, R.drawable.ic_savings, 18);
        GradientDrawable lg = new GradientDrawable();
        lg.setCornerRadius(dp(18));
        lg.setColor(0x224ADE80);
        lg.setStroke(dp(1), 0xFF4ADE80);
        learned.setBackground(lg);
        learned.setOnClickListener(v -> {
            Learn.practiced(c);
            wd.weight = 0;
            AskHistory.setWeight(c, wd.at, 0);
            v.setEnabled(false);
            flyIntoBank(wd.target, promptView, learned, () -> { current = pickNext(); showMine(); });
        });
        // show less: halves how often it comes up, and fills its score one step
        TextView less = pillBtn(L.t("Show less"), false, v -> {
            wd.weight = Math.max(0.02, wd.weight * 0.5);
            AskHistory.setWeight(c, wd.at, wd.weight);
            current = pickNext();
            showMine();
        });
        TextView next = pillBtn(L.t("Next"), true, v -> { Learn.practiced(c); current = pickNext(); showMine(); });
        Icons.trail(next, R.drawable.ic_forward, 18);
        equalRow(row, learned, less, next);
    }

    /** Confetti burst from near the top, in the app's colours. */
    private void celebrate() {
        try {
            nl.dionsegijn.konfetti.xml.KonfettiView kv = new nl.dionsegijn.konfetti.xml.KonfettiView(c);
            root.addView(kv, new android.widget.FrameLayout.LayoutParams(-1, -1));
            nl.dionsegijn.konfetti.core.Party party = new nl.dionsegijn.konfetti.core.PartyFactory(
                    new nl.dionsegijn.konfetti.core.emitter.Emitter(300L, java.util.concurrent.TimeUnit.MILLISECONDS).max(140))
                    .spread(360)
                    .colors(java.util.Arrays.asList(0xFF7C4DFF, 0xFF4ADE80, 0xFFC8BEFF, 0xFFFFC857, 0xFFFFFFFF))
                    .position(new nl.dionsegijn.konfetti.core.Position.Relative(0.5, 0.25))
                    .build();
            kv.start(party);
            kv.postDelayed(() -> root.removeView(kv), 4000);
        } catch (Throwable e) { Diag.error("confetti", e); }
    }

    /** The word shrinks and flies into the Learned (piggy-bank) button, which bounces with a "+1". */
    private void flyIntoBank(String word, View from, View bank, Runnable then) {
        int[] r = new int[2], a = new int[2], b = new int[2];
        root.getLocationInWindow(r);
        from.getLocationInWindow(a);
        bank.getLocationInWindow(b);
        TextView fly = text(word, 24, true, 0xFF4ADE80);
        fly.setElevation(dp(12));
        root.addView(fly, new android.widget.FrameLayout.LayoutParams(-2, -2));
        fly.setX(a[0] - r[0]);
        fly.setY(a[1] - r[1]);
        fly.measure(0, 0);
        float tx = b[0] - r[0] + bank.getWidth() / 2f - fly.getMeasuredWidth() / 2f;
        float ty = b[1] - r[1] + bank.getHeight() / 2f - fly.getMeasuredHeight() / 2f;
        fly.animate().x(tx).y(ty).scaleX(0.15f).scaleY(0.15f).alpha(0.2f).setDuration(520)
                .setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f))
                .withEndAction(() -> {
                    root.removeView(fly);
                    bank.animate().scaleX(1.18f).scaleY(1.18f).setDuration(110).withEndAction(() ->
                            bank.animate().scaleX(1f).scaleY(1f).setDuration(160).start()).start();
                    TextView plus = text("+1", 18, true, 0xFF4ADE80);
                    root.addView(plus, new android.widget.FrameLayout.LayoutParams(-2, -2));
                    plus.setX(b[0] - r[0] + bank.getWidth() / 2f - dp(10));
                    plus.setY(b[1] - r[1] - dp(6));
                    plus.animate().translationYBy(-dp(40)).alpha(0f).setDuration(650).withEndAction(() -> root.removeView(plus)).start();
                    bank.postDelayed(then, 420);
                }).start();
    }

    /** Three buttons, same width, small gaps. */
    private void equalRow(LinearLayout row, TextView... bs) {
        for (int i = 0; i < bs.length; i++) {
            bs[i].setGravity(Gravity.CENTER);
            bs[i].setPadding(dp(6), dp(8), dp(6), dp(8));
            bs[i].setSingleLine(true);
            bs[i].setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
            if (i < bs.length - 1) l.setMarginEnd(dp(8));
            row.addView(bs[i], l);
        }
    }

    /**
     * The hidden-answer box + extras (added to body) and the bottom bar: a big Reveal button,
     * then an empty action row that the caller fills. Returns that row.
     */
    private LinearLayout revealAndRow(String hidden, String plain, LinearLayout extra) {
        // under the word: the answer, blurred. Hold it and it slowly comes into focus (10 s of holding = clear);
        // let go and it stays as blurry as it was. The button below still shows it at once.
        LinearLayout hintBox = new LinearLayout(c);
        hintBox.setOrientation(LinearLayout.VERTICAL);
        hintBox.setGravity(Gravity.CENTER);
        hintBox.setPadding(dp(12), dp(12), dp(12), dp(10));
        GradientDrawable mg = new GradientDrawable();
        mg.setColor(Color.rgb(60, 54, 92));
        mg.setCornerRadius(dp(14));
        hintBox.setBackground(mg);
        TextView mask = text(hidden, 20, true, Color.WHITE);
        mask.setGravity(Gravity.CENTER);
        mask.setPadding(dp(10), dp(8), dp(10), dp(8));   // room for the ripples to spread
        hintBox.addView(mask, new LinearLayout.LayoutParams(-1, -2));
        Prism pr = Prism.supported() ? new Prism(hintBox) : null;   // the whole card goes under the water
        final Prism prism = pr != null && pr.ok() ? pr : null;
        if (prism == null) mask.setLayerType(View.LAYER_TYPE_SOFTWARE, null);   // the fallback blur needs software drawing
        TextView holdLbl = text(L.t("Hold to unblur"), 12, false, 0x99FFFFFF);
        holdLbl.setGravity(Gravity.CENTER);
        holdLbl.setPadding(0, dp(4), 0, 0);
        hintBox.addView(holdLbl, new LinearLayout.LayoutParams(-1, -2));
        body.addView(hintBox, new LinearLayout.LayoutParams(-1, -2));
        body.addView(extra);
        final float maxBlur = dp(14);
        float[] clear = {0f};          // 0 = unreadable … 1 = sharp
        boolean[] revealed = {false}, holding = {false};
        Runnable applyBlur = () -> {
            if (prism != null) { prism.amount(1f - clear[0]); return; }   // flowing prism shader (Android 13+)
            float r = maxBlur * (1f - clear[0]);
            mask.getPaint().setMaskFilter(r < 0.5f ? null : new android.graphics.BlurMaskFilter(r, android.graphics.BlurMaskFilter.Blur.NORMAL));
            mask.invalidate();
        };
        applyBlur.run();
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (!holding[0] || revealed[0]) return;
                clear[0] = Math.min(1f, clear[0] + 0.05f / 5f);    // every 50 ms → 5 s to clear
                applyBlur.run();
                if (clear[0] < 1f) mask.postDelayed(this, 50);
            }
        };
        hintBox.setOnTouchListener((v, e) -> {
            if (revealed[0]) return false;
            int act = e.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                holding[0] = true;
                mg.setStroke(dp(1), 0xFFC8BEFF);
                mask.removeCallbacks(tick);
                mask.post(tick);
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                holding[0] = false;
                mg.setStroke(0, 0);
                mask.removeCallbacks(tick);
            }
            return true;
        });

        TextView reveal = pillBtn(L.t("Tap to reveal"), true, null);
        reveal.setGravity(Gravity.CENTER);
        reveal.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams rvl = new LinearLayout.LayoutParams(-1, -2);
        rvl.bottomMargin = dp(10);
        bottom.addView(reveal, rvl);
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(44)));
        reveal.setOnClickListener(v -> {
            revealed[0] = true;
            holding[0] = false;
            clear[0] = 1f;
            applyBlur.run();
            holdLbl.setVisibility(View.GONE);
            mg.setColor(0x334ADE80);
            mg.setStroke(dp(1), 0xFF4ADE80);
            extra.setVisibility(View.VISIBLE);   // examples only once you've answered
            reveal.setVisibility(View.GONE);     // thumb goes straight to Next
        });
        return row;
    }

    /** "el carro" → "e _   c _ _ _ _   (7)" : first letter, a dash per letter, how many letters. */
    static String hintOf(String ans) {
        String a = ans == null ? "" : ans.trim();
        StringBuilder b = new StringBuilder();
        int letters = 0;
        boolean first = true;
        for (int i = 0; i < a.length(); i++) {
            char ch = a.charAt(i);
            if (Character.isLetter(ch)) {
                b.append(first ? ch : '_').append(' ');
                first = false;
                letters++;
            } else if (Character.isWhitespace(ch)) {
                b.append("  ");
            } else b.append(ch).append(' ');
        }
        return b.toString().trim() + "   (" + letters + ")";
    }

    private void empty() {
        TextView t = text(L.t("No saved words yet. Tap the smart bubble and ask “how do you say … in Spanish?” — every answer is saved here."),
                14, false, 0xCCFFFFFF);
        t.setLineSpacing(dp(2), 1f);
        body.addView(t);
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        r.addView(pillBtn(L.t("Daily words"), true, v -> showDiscover()));
        bottom.addView(r, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    // ───────── List tab: your words side by side ─────────

    private void showList() { showList(false); }

    private void showList(boolean keepScroll) {
        int y = sv.getScrollY();
        enter("list");
        selectTab(1);
        subBar.setVisibility(View.GONE);
        clear();
        bottom.setVisibility(View.GONE);
        if (words.isEmpty()) { bottom.setVisibility(View.VISIBLE); empty(); return; }
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView addBtn = pillBtn("+ " + L.t("Add a word"), true, v -> showAdd(() -> showList(false)));
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        top.addView(addBtn, new LinearLayout.LayoutParams(0, -2, 1));
        // export, restore and "check my words" live in the settings' word list
        TextView more = pillBtn("⋯", false, v -> startActivity(new android.content.Intent(c, MainActivity.class)
                .putExtra("open_translations", true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)));
        more.setGravity(Gravity.CENTER);
        more.setContentDescription(L.t("Export, restore, check"));
        more.setPadding(dp(16), dp(11), dp(16), dp(11));
        LinearLayout.LayoutParams mol = new LinearLayout.LayoutParams(-2, -2);
        mol.setMarginStart(dp(8));
        top.addView(more, mol);
        LinearLayout.LayoutParams abl = new LinearLayout.LayoutParams(-1, -2);
        abl.bottomMargin = dp(14);
        body.addView(top, abl);
        LinearLayout head = row2(L.t("You said"), L.t(d.baseName), true);
        TextView sk = text(L.t("Known"), 13, false, 0x99FFFFFF);
        sk.setPadding(dp(6), 0, dp(34), 0);
        head.addView(sk);
        body.addView(head);
        // hide learned words (remembered)
        boolean hide = getSharedPreferences("learn", MODE_PRIVATE).getBoolean("hideLearned", false);
        int nLearned = 0;
        for (Word w : words) if (w.weight <= 0) nLearned++;
        if (nLearned > 0) {
            LinearLayout hr = new LinearLayout(c);
            hr.setGravity(Gravity.CENTER_VERTICAL);
            hr.setPadding(0, 0, 0, dp(10));
            hr.addView(text(L.t("Hide learned words") + "  (" + nLearned + ")", 14, false, 0xCCFFFFFF), new LinearLayout.LayoutParams(0, -2, 1));
            android.widget.Switch sw = new android.widget.Switch(c);
            sw.setChecked(hide);
            sw.setOnCheckedChangeListener((bt, on) -> {
                getSharedPreferences("learn", MODE_PRIVATE).edit().putBoolean("hideLearned", on).apply();
                showList(true);
            });
            hr.addView(sw);
            body.addView(hr, 1);
        }
        List<Word> sorted = new ArrayList<>(words);
        sorted.sort((p, q) -> Long.compare(q.at, p.at));   // newest on top
        for (Word w : sorted) {
            if (hide && w.weight <= 0) continue;
            LinearLayout r = row2(w.source, w.target, false);
            if (w.weight <= 0) {
                TextView tag = text(L.t("Learned"), 11, true, 0xFF4ADE80);
                tag.setPadding(dp(7), dp(2), dp(7), dp(2));
                GradientDrawable tg = new GradientDrawable();
                tg.setCornerRadius(dp(8));
                tg.setColor(0x224ADE80);
                tag.setBackground(tg);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
                tl.setMarginStart(dp(6));
                r.addView(tag, tl);
            }
            View bar = scoreBar(w.weight);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
            bl.setMarginStart(dp(6));
            r.addView(bar, bl);
            TextView x = text("", 14, false, 0x80FFFFFF);
            Icons.only(x, R.drawable.ic_close, 18);
            x.setPadding(dp(12), dp(6), dp(4), dp(6));
            x.setContentDescription(L.t("Remove"));
            x.setOnClickListener(v -> removeWord(w));
            r.addView(x);
            r.setOnClickListener(v -> { listY = sv.getScrollY(); showWord(w); });
            body.addView(r);
        }
        if (keepScroll) sv.post(() -> sv.scrollTo(0, y));
    }

    private int undoToken;
    private int listY;

    // ───────── One word: everything about it ─────────

    private void showWord(Word w0) {
        enter("word");
        clear();
        Word w = w0;
        for (Word x : words) if (x.at == w0.at) w = x;
        final Word wd = w;
        back = this::backToList;
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        TextView big = text((d.region.isEmpty() ? "" : d.flag + "  ") + wd.target, 28, true, Color.WHITE);
        body.addView(big);
        if (!wd.neutral.isEmpty()) {
            TextView nt = text(L.t("Neutral") + ":  " + wd.neutral, 15, true, 0xFFC8BEFF);
            nt.setPadding(0, dp(6), 0, 0);
            body.addView(nt);
        }
        LinearLayout sr = new LinearLayout(c);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        sr.setPadding(0, dp(8), 0, 0);
        TextView said = text(L.t("You said") + ":  " + wd.source, 14, false, 0x99FFFFFF);
        sr.addView(said, new LinearLayout.LayoutParams(0, -2, 1));
        sr.addView(scoreBar(wd.weight));
        body.addView(sr);

        Extras x = Extras.parse(wd.examples);
        if (x.meaning.isEmpty() && x.examples.isEmpty() && x.tip.isEmpty()) {
            TextView none = text(L.t("No examples saved for this word yet."), 14, false, 0x99FFFFFF);
            none.setPadding(0, dp(18), 0, dp(10));
            body.addView(none);
            TextView get = pillBtn(L.t("Get examples"), true, null);
            get.setOnClickListener(v -> {
                get.setText(L.t("Loading…"));
                get.setEnabled(false);
                new Thread(() -> {
                    String got = null, err = null;
                    try { got = Learn.examplesFor(c, prefs, wd.source, wd.target); } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                    final String fg = got, fe = err;
                    runOnUiThread(() -> {
                        if (isFinishing() || !screen.equals("word")) return;
                        if (fg == null) { get.setText(L.t("Try again")); get.setEnabled(true); none.setText(fe); return; }
                        String ctx = (wd.neutral.isEmpty() ? "" : "= " + wd.neutral + "\n") + fg;
                        AskHistory.setContext(c, wd.at, ctx);
                        reloadWords();
                        showWord(wd);
                    });
                }).start();
            });
            LinearLayout gr = new LinearLayout(c);
            gr.addView(get);
            body.addView(gr);
        } else {
            if (!x.meaning.isEmpty()) {
                body.addView(section(L.t("Meaning")));
                TextView m = text(x.meaning, 15, false, 0xE6FFFFFF);
                m.setLineSpacing(dp(2), 1f);
                body.addView(m);
            }
            if (!x.examples.isEmpty()) {
                body.addView(section(L.t("Examples")));
                for (String[] e : x.examples) body.addView(exampleCard(e[0], e[1]));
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
                body.addView(tp, tl);
            }
        }

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(44)));
        boolean isLearned = wd.weight <= 0;
        TextView learned = pillBtn(L.t("Learned"), isLearned, v -> {
            wd.weight = wd.weight <= 0 ? 0.0625 : 0;   // tap again to put it back in the quiz (score stays high)
            AskHistory.setWeight(c, wd.at, wd.weight);
            showWord(wd);
        });
        Icons.lead(learned, R.drawable.ic_check, 18);
        TextView less = pillBtn(L.t("Show less"), false, v -> {
            if (wd.weight <= 0) return;
            wd.weight = Math.max(0.02, wd.weight * 0.5);
            AskHistory.setWeight(c, wd.at, wd.weight);
            showWord(wd);
        });
        if (isLearned) less.setAlpha(0.4f);
        TextView hear = pillBtn("", false, v -> say(wd.target));
        Icons.only(hear, R.drawable.ic_volume, 20);
        hear.setContentDescription(L.t("Listen"));
        equalRow(row, learned, less, hear);
    }

    private void backToList() {
        showList(false);
        sv.post(() -> sv.scrollTo(0, listY));
    }

    private android.speech.tts.TextToSpeech tts;
    private boolean ttsReady;
    private String toSay;

    private void say(String t) {
        toSay = t;
        if (tts == null) {
            tts = new android.speech.tts.TextToSpeech(c, st -> {
                ttsReady = st == android.speech.tts.TextToSpeech.SUCCESS;
                if (ttsReady) {
                    tts.setLanguage(java.util.Locale.forLanguageTag(prefs.learnDialect()));
                    tts.speak(toSay, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "word");
                }
            });
        } else if (ttsReady) tts.speak(t, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "word");
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    // ───────── Add a word: type it, check the suggestion, save ─────────

    private EditText field(String hint, String value, int size) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(size);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0x66FFFFFF);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setBackground(optBg(Color.rgb(32, 32, 44), 0x40FFFFFF));
        return e;
    }

    private void showAdd(Runnable ret) {
        enter("add");
        clear();
        back = ret;
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        body.addView(text(L.t("Add a word"), 20, true, Color.WHITE));
        TextView sub = text(L.t("Type a word or short phrase, in your language or in") + " " + L.t(d.baseName) + ".", 14, false, 0x99FFFFFF);
        sub.setPadding(0, dp(4), 0, dp(12));
        body.addView(sub);
        EditText in = field(L.t("e.g. avocado"), "", 18);
        in.setSingleLine(true);
        in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        body.addView(in, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout result = new LinearLayout(c);
        result.setOrientation(LinearLayout.VERTICAL);
        body.addView(result);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(44)));
        TextView cancel = pillBtn(L.t("Cancel"), false, v -> ret.run());
        TextView go = pillBtn(L.t("Translate"), true, null);
        equalRow(row, cancel, go);

        Runnable ask = () -> {
            String typed = in.getText().toString().trim();
            if (typed.isEmpty()) return;
            hideKeyboard(in);
            result.removeAllViews();
            TextView wait = text(L.t("Translating…"), 15, false, 0xCCFFFFFF);
            wait.setPadding(0, dp(16), 0, 0);
            result.addView(wait);
            go.setEnabled(false);
            go.setAlpha(0.5f);
            new Thread(() -> {
                Learn.Suggestion g = null; String err = null;
                try { g = Learn.suggest(c, prefs, typed); } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final Learn.Suggestion fg = g; final String fe = err;
                runOnUiThread(() -> {
                    if (isFinishing() || !screen.equals("add")) return;
                    go.setEnabled(true);
                    go.setAlpha(1f);
                    if (fg == null) { wait.setText(L.t("Couldn't translate it right now. Check your connection and try again.") + "\n" + fe); return; }
                    showSuggestion(result, go, fg, ret);
                });
            }).start();
        };
        go.setOnClickListener(v -> ask.run());
        in.setOnEditorActionListener((v, id, ev) -> { ask.run(); return true; });
        in.requestFocus();
        in.postDelayed(() -> {
            android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(in, 0);
        }, 200);
    }

    /** The suggestion, both sides editable; the bottom button becomes Add (or says it's already there). */
    private void showSuggestion(LinearLayout result, TextView go, Learn.Suggestion g, Runnable ret) {
        result.removeAllViews();
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        result.addView(section(L.t(d.baseName)));
        EditText local = field("", g.local, 20);
        local.setTypeface(Typeface.DEFAULT_BOLD);
        result.addView(local, new LinearLayout.LayoutParams(-1, -2));
        EditText neutral = null;
        if (!g.neutral.isEmpty()) {
            result.addView(section(L.t("Neutral")));
            neutral = field("", g.neutral, 16);
            result.addView(neutral, new LinearLayout.LayoutParams(-1, -2));
        }
        result.addView(section(L.t("Meaning")));
        EditText meaning = field("", g.meaning, 16);
        result.addView(meaning, new LinearLayout.LayoutParams(-1, -2));
        if (!g.example.isEmpty()) {
            result.addView(section(L.t("Examples")));
            result.addView(exampleCard(g.example, g.exampleTr));
        }
        TextView hint = text(L.t("You can fix either side before adding."), 13, false, 0x80FFFFFF);
        hint.setPadding(0, dp(12), 0, 0);
        result.addView(hint);

        final EditText fn = neutral;
        Runnable state = () -> {
            boolean have = false;
            String k = Learn.key(local.getText().toString());
            for (Word w : words) if (Learn.key(w.target).equals(k)) have = true;
            go.setText(have ? L.t("Already in My List") : L.t("Add"));
            go.setAlpha(have ? 0.5f : 1f);
            go.setTag(have ? null : "add");
            if (!have) Icons.lead(go, R.drawable.ic_check, 18); else go.setCompoundDrawablesRelative(null, null, null, null);
        };
        state.run();
        local.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
            public void onTextChanged(CharSequence s, int a, int b, int c2) { }
            public void afterTextChanged(android.text.Editable s) { state.run(); }
        });
        go.setOnClickListener(v -> {
            if (go.getTag() == null) return;
            String l = local.getText().toString().trim();
            if (l.isEmpty()) return;
            Learn.addWord(c, prefs, l, fn == null ? "" : fn.getText().toString().trim(), meaning.getText().toString().trim(), g);
            reloadWords();
            Toast.makeText(c, L.t("Added to My List"), Toast.LENGTH_SHORT).show();
            showAdd(ret);   // ready for the next one
        });
    }

    private void hideKeyboard(View v) {
        android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }


    /** ✕ in the list: gone everywhere, with a few seconds to undo. */
    private void removeWord(Word w) {
        org.json.JSONObject saved = AskHistory.raw(c, w.at);
        AskHistory.delete(c, w.at);
        reloadWords();
        showList(true);
        if (saved == null) return;
        int tok = ++undoToken;
        bottom.removeAllViews();
        bottom.setVisibility(View.VISIBLE);
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView msg = text(L.t("Removed") + ": " + w.target, 14, false, 0xCCFFFFFF);
        msg.setSingleLine(true);
        msg.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(msg, new LinearLayout.LayoutParams(0, -2, 1));
        TextView undo = pillBtn(L.t("Undo"), true, v -> {
            AskHistory.merge(c, new org.json.JSONArray().put(saved));
            reloadWords();
            showList(true);
        });
        Icons.lead(undo, R.drawable.ic_undo, 18);
        r.addView(undo);
        bottom.addView(r, new LinearLayout.LayoutParams(-1, dp(44)));
        bottom.postDelayed(() -> {
            if (tok == undoToken && screen.equals("list")) { bottom.removeAllViews(); bottom.setVisibility(View.GONE); }
        }, 5000);
    }

    /** Same order every time you open the list (all day, all week) until you tap Shuffle. */
    private List<Word> listInOrder(boolean reshuffle) {
        List<Long> order = reshuffle ? new ArrayList<>() : Learn.listOrder(c);
        java.util.Map<Long, Word> byAt = new java.util.HashMap<>();
        for (Word w : words) byAt.put(w.at, w);
        List<Word> out = new ArrayList<>();
        for (Long a : order) { Word w = byAt.remove(a); if (w != null) out.add(w); }
        List<Word> rest = new ArrayList<>(byAt.values());
        Collections.shuffle(rest, rnd);
        out.addAll(rest);
        if (reshuffle || !rest.isEmpty() || out.size() != order.size()) {
            List<Long> save = new ArrayList<>();
            for (Word w : out) save.add(w.at);
            Learn.listOrder(c, save);
        }
        return out;
    }

    private LinearLayout row2(String a, String b, boolean head) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(head ? 0 : 7), 0, dp(head ? 6 : 7));
        int col = head ? 0x99FFFFFF : Color.WHITE;
        TextView ta = text(a, head ? 13 : 17, !head, col);
        TextView tb = text(b, head ? 13 : 17, !head, head ? 0x99FFFFFF : 0xFFC8BEFF);
        ta.setPadding(0, 0, dp(10), 0);
        r.addView(ta, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(tb, new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    // ───────── Daily words: 6 new words, 4 rounds (Meet → Recognise → Recall → Say it) → results ─────────

    private static final String[] ROUND_NAMES = {"", "Meet", "Recognise", "Recall", "Match"};
    private static final String[] ROUND_HELP = {"",
            "Meet your new words.", "Pick what it means.", "Pick the Spanish.", "Link each word to its meaning."};
    private Learn.DailySet set;
    private int flowToken;   // a pending auto-advance only fires on the screen it was made for

    private void showDiscover() {
        enter("discover");
        clear();
        set = Learn.dailySet(c);
        if (set == null) { generate(); return; }
        if (set.round >= 5) { showResults(); return; }
        if (set.queue.isEmpty()) { advanceRound(); return; }
        int idx = set.queue.get(0);
        Learn.NewWord w = set.words.get(idx);
        roundHeader();
        switch (set.round) {
            case 1: meet(idx, w); break;
            case 2: choose(idx, w, false); break;
            case 3: choose(idx, w, true); break;
            default: match(); break;
        }
    }

    /** Four dots (done = green, now = purple) + "Recognise · 4 left". */
    private void roundHeader() {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 1; i <= 4; i++) {
            View dot = new View(c);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(4));
            g.setColor(i < set.round ? 0xFF4ADE80 : i == set.round ? 0xFF7C4DFF : 0x33FFFFFF);
            dot.setBackground(g);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(i == set.round ? 22 : 8), dp(8));
            l.setMarginEnd(dp(5));
            r.addView(dot, l);
        }
        TextView t = text("  " + L.t(ROUND_NAMES[set.round]) + "  ·  " + set.queue.size() + " " + L.t("left"), 13, true, 0x99FFFFFF);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(muteIcon());   // sound on/off, top right, out of the way
        body.addView(r);
        TextView help = text(L.t(ROUND_HELP[set.round]), 13, false, 0x66FFFFFF);
        help.setPadding(0, dp(4), 0, dp(14));
        body.addView(help);
    }

    private void advanceRound() {
        set.nextRound();
        Learn.saveSet(c, set);
        if (set.round <= 4) confirm(L.t("Round") + " " + set.round + ": " + L.t(ROUND_NAMES[set.round]), 0xFF7C4DFF);
        showDiscover();
    }

    /** Right → off the queue. Wrong → back to the end of this round. */
    private void answered(int idx, boolean right) {
        Learn.practiced(c);
        if (!set.queue.isEmpty() && set.queue.get(0) == idx) set.queue.remove(0);
        if (!right) { set.miss[idx]++; set.queue.add(idx); }
        Learn.saveSet(c, set);
        if (set.queue.isEmpty()) advanceRound(); else showDiscover();
    }

    private String flag() {
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        return d.region.isEmpty() ? "" : d.flag + "  ";
    }

    // Round 1 — Meet: the word, what it means, an example, and you hear it.
    private void meet(int idx, Learn.NewWord w) {
        body.addView(wordLine(flag() + w.local, 30, w.local));
        if (!w.neutral.isEmpty()) {
            TextView nt = text(L.t("Neutral") + ":  " + w.neutral, 15, true, 0xFFC8BEFF);
            nt.setPadding(0, dp(6), 0, 0);
            body.addView(nt);
        }
        TextView mean = text(w.meaning, 19, false, 0xE6FFFFFF);
        mean.setPadding(0, dp(12), 0, 0);
        body.addView(mean);
        if (!w.example.isEmpty()) { body.addView(section(L.t("Examples"))); body.addView(exampleCard(w.example, w.exampleTr)); }
        autoSay(w.local);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(44)));
        TextView know = pillBtn(L.t("I know this"), false, v -> {
            Learn.markKnown(c, w);
            set.dropped.add(idx);
            set.queue.remove(Integer.valueOf(idx));
            Learn.saveSet(c, set);
            if (set.queue.isEmpty()) advanceRound(); else showDiscover();
        });
        TextView next = pillBtn(L.t("Next"), true, v -> answered(idx, true));
        Icons.trail(next, R.drawable.ic_forward, 18);
        equalRow(row, know, myListBtn(w), next);
    }

    // Rounds 2 & 3 — four choices; the wrong ones are the other words of the set.
    private void choose(int idx, Learn.NewWord w, boolean pickSpanish) {
        View prompt = pickSpanish ? text(w.meaning, 26, true, Color.WHITE) : wordLine(flag() + w.local, 26, w.local);
        prompt.setPadding(0, 0, 0, dp(18));
        body.addView(prompt);
        if (!pickSpanish) autoSay(w.local);
        List<Integer> others = new ArrayList<>();
        for (int i = 0; i < set.words.size(); i++) if (i != idx) others.add(i);
        Collections.shuffle(others, rnd);
        List<Integer> opts = new ArrayList<>();
        opts.add(idx);
        for (int i : others) { if (opts.size() >= 4) break; opts.add(i); }
        Collections.shuffle(opts, rnd);
        List<TextView> btns = new ArrayList<>();
        boolean[] done = {false};
        int tok = ++flowToken;
        for (int oi : opts) {
            Learn.NewWord o = set.words.get(oi);
            TextView b = text(pickSpanish ? o.local : o.meaning, 17, true, Color.WHITE);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(12), dp(14), dp(12), dp(14));
            b.setBackground(optBg(Color.rgb(32, 32, 44), 0x40FFFFFF));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
            l.bottomMargin = dp(8);
            body.addView(b, l);
            btns.add(b);
            b.setOnClickListener(v -> {
                if (done[0]) return;
                done[0] = true;
                boolean right = oi == idx;
                for (int k = 0; k < btns.size(); k++) {
                    TextView bt = btns.get(k);
                    if (opts.get(k) == idx) bt.setBackground(optBg(0x334ADE80, 0xFF4ADE80));
                    else if (bt == b) { bt.setBackground(optBg(0x33FF5A5A, 0xFFFF8A8A)); bt.setTextColor(0xFFFF8A8A); }
                    else bt.setAlpha(0.4f);
                }
                if (pickSpanish) autoSay(w.local);
                body.postDelayed(() -> { if (tok == flowToken && screen.equals("discover")) answered(idx, right); }, right ? 800 : 1800);
            });
        }
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(44)));
        TextView skip = pillBtn(L.t("I don't know"), false, v -> {
            if (done[0]) return;
            done[0] = true;
            for (int k = 0; k < btns.size(); k++) if (opts.get(k) == idx) btns.get(k).setBackground(optBg(0x334ADE80, 0xFF4ADE80));
            body.postDelayed(() -> { if (tok == flowToken && screen.equals("discover")) answered(idx, false); }, 1600);
        });
        TextView blank = text("", 14, false, 0);
        equalRow(row, skip, myListBtn(w), blank);
        blank.setBackground(null);
    }

    /** The word with a small speaker right after it — tap to hear it again. */
    private LinearLayout wordLine(String shown, int size, String spoken) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(shown, size, true, Color.WHITE);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView sp = text("", 14, false, 0xFFC8BEFF);
        Icons.only(sp, R.drawable.ic_volume, 26);
        sp.setPadding(dp(12), dp(6), dp(4), dp(6));
        sp.setContentDescription(L.t("Listen"));
        sp.setOnClickListener(v -> say(spoken));
        r.addView(sp);
        return r;
    }

    private boolean muted() { return getSharedPreferences("learn", MODE_PRIVATE).getBoolean("dwMute", false); }

    /** Plays by itself unless you muted it (the 🔊 next to a word always plays). */
    private void autoSay(String t) { if (!muted()) say(t); }

    /** Speaker / speaker-off as a small icon (round header, top right). */
    private TextView muteIcon() {
        TextView m = text("", 14, false, 0xCCFFFFFF);
        m.setPadding(dp(10), dp(4), dp(2), dp(4));
        Runnable paint = () -> {
            Icons.only(m, muted() ? R.drawable.ic_volume_off : R.drawable.ic_volume, 22);
            m.setContentDescription(L.t(muted() ? "Sound off" : "Sound on"));
        };
        paint.run();
        m.setOnClickListener(v -> {
            boolean now = !muted();
            getSharedPreferences("learn", MODE_PRIVATE).edit().putBoolean("dwMute", now).apply();
            if (now && tts != null) tts.stop();
            paint.run();
            confirm(L.t(now ? "Sound off" : "Sound on"), 0xFF7C4DFF);
        });
        return m;
    }

    /** "+ My List" ↔ "✓ My List" for a Daily word: adds it / takes it back, stays on the card. */
    private TextView myListBtn(Learn.NewWord w) {
        TextView b = pillBtn("", false, null);
        Runnable paint = () -> {
            boolean in = Learn.inMyWords(c, w);
            b.setText((in ? "✓  " : "+  ") + L.t("My List"));
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(18));
            g.setColor(in ? 0x224ADE80 : Color.rgb(48, 48, 58));
            g.setStroke(dp(1), in ? 0xFF4ADE80 : 0x40FFFFFF);
            b.setBackground(g);
            b.setTextColor(in ? 0xFF4ADE80 : Color.WHITE);
        };
        paint.run();
        b.setOnClickListener(v -> {
            if (Learn.inMyWords(c, w)) Learn.removeFromMyWords(c, w); else Learn.keep(c, prefs, w);
            reloadWords();
            paint.run();
        });
        return b;
    }

    /** Speaker / speaker-off, centred in the bottom bar. */
    private TextView muteBtn() {
        TextView m = pillBtn("", false, null);
        Runnable paint = () -> {
            Icons.only(m, muted() ? R.drawable.ic_volume_off : R.drawable.ic_volume, 22);
            m.setContentDescription(L.t(muted() ? "Sound off" : "Sound on"));
        };
        paint.run();
        m.setOnClickListener(v -> {
            boolean now = !muted();
            getSharedPreferences("learn", MODE_PRIVATE).edit().putBoolean("dwMute", now).apply();
            if (now && tts != null) tts.stop();
            paint.run();
            confirm(L.t(now ? "Sound off" : "Sound on"), 0xFF7C4DFF);
        });
        return m;
    }

    // Round 4 — Match: drag a line from each word to its meaning.
    private void match() {
        List<Integer> items = new ArrayList<>(set.queue);
        List<String> left = new ArrayList<>(), right = new ArrayList<>();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) order.add(i);
        Collections.shuffle(order, rnd);
        int[] answer = new int[items.size()];
        for (int i = 0; i < items.size(); i++) left.add(set.words.get(items.get(i)).local);
        for (int k = 0; k < order.size(); k++) {
            right.add(set.words.get(items.get(order.get(k))).meaning);
            answer[order.get(k)] = k;
        }
        MatchView mv = new MatchView(c, left, right, answer, new MatchView.Listener() {
            public void onRight(int l) {
                autoSay(set.words.get(items.get(l)).local);
                set.queue.remove(items.get(l));
                Learn.saveSet(c, set);
            }
            public void onWrong(int l) {
                set.miss[items.get(l)]++;
                Learn.saveSet(c, set);
            }
            public void onAllDone() {
                if (!screen.equals("discover")) return;
                set.queue.clear();
                advanceRound();
            }
        });
        body.addView(mv, new LinearLayout.LayoutParams(-1, -2));
        bottom.setVisibility(View.GONE);
    }

    // Results — how each word went, and a + on each to add it to My List right away.
    private void showResults() {
        boolean perfect = !set.active().isEmpty();
        for (int i : set.active()) if (set.miss[i] > 0) perfect = false;
        if (perfect && !set.saved) { celebrate(); set.saved = true; Learn.saveSet(c, set); }   // once per set
        body.addView(text(L.t(perfect ? "Perfect set!" : "Set done!"), 24, true, Color.WHITE));
        TextView sub = text(L.t("Tap + to add a word to My List."), 14, false, 0x99FFFFFF);
        sub.setPadding(0, dp(4), 0, dp(14));
        body.addView(sub);
        List<Runnable> paints = new ArrayList<>();
        for (int i = 0; i < set.words.size(); i++) {
            Learn.NewWord w = set.words.get(i);
            boolean known = set.dropped.contains(i);
            LinearLayout r = new LinearLayout(c);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(12), dp(10), dp(10), dp(10));
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(text(w.local, 17, true, Color.WHITE));
            col.addView(text(w.meaning, 13, false, 0x99FFFFFF));
            r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            // ✓✓✓ = right every time; one less per miss
            int stars = known ? 3 : Math.max(0, 3 - set.miss[i]);
            TextView st = text(known ? L.t("Known") : "", 13, true, 0x80FFFFFF);
            if (!known) {
                StringBuilder sb = new StringBuilder();
                for (int k = 0; k < 3; k++) sb.append(k < stars ? "✓" : "·");
                st.setText(sb.toString());
                st.setTextColor(stars == 3 ? 0xFF4ADE80 : stars >= 1 ? 0xFFFFC857 : 0xFFFF8A8A);
            }
            st.setPadding(dp(8), 0, dp(10), 0);
            r.addView(st);
            TextView plus = text("", 14, false, Color.WHITE);
            plus.setPadding(dp(8), dp(8), dp(8), dp(8));
            Runnable paint = () -> {
                boolean in = Learn.inMyWords(c, w);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(in ? 0x334ADE80 : 0xFF7C4DFF);
                g.setStroke(dp(1), in ? 0xFF4ADE80 : 0x00000000);
                plus.setBackground(g);
                plus.setTextColor(in ? 0xFF4ADE80 : Color.WHITE);
                Icons.only(plus, in ? R.drawable.ic_check : R.drawable.ic_add, 22);
                plus.setContentDescription(L.t(in ? "In My List" : "Add to My List"));
            };
            paint.run();
            paints.add(paint);
            plus.setOnClickListener(v -> {
                if (Learn.inMyWords(c, w)) Learn.removeFromMyWords(c, w); else Learn.keep(c, prefs, w);
                reloadWords();
                paint.run();
            });
            r.addView(plus);
            r.setBackground(optBg(Color.rgb(28, 28, 38), 0x00000000));
            if (known) r.setAlpha(0.6f);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
            rl.bottomMargin = dp(8);
            body.addView(r, rl);
        }
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(44)));
        TextView again = pillBtn(L.t("Another set"), false, v -> generate());
        TextView all = pillBtn(L.t("Done"), true, v -> showHome());
        Icons.lead(all, R.drawable.ic_check, 18);
        equalRow(row, again, all);
    }

    private void generate() {
        enter("discover");
        clear();
        body.addView(text(L.t("Preparing your words…"), 16, false, 0xCCFFFFFF));
        new Thread(() -> {
            String err = null;
            try { Learn.generatePack(c, prefs); } catch (Exception e) { err = String.valueOf(e.getMessage()); Diag.error("discover", e); }
            final String fe = err;
            runOnUiThread(() -> {
                if (isFinishing() || !screen.equals("discover")) return;
                if (fe != null) {
                    body.removeAllViews();
                    body.addView(text(L.t("Couldn't get new words right now. Check your connection and try again."), 15, false, 0xCCFFFFFF));
                    TextView why = text(fe, 12, false, 0x66FFFFFF);
                    why.setPadding(0, dp(8), 0, 0);
                    body.addView(why);
                    LinearLayout r = new LinearLayout(c);
                    r.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
                    r.addView(pillBtn(L.t("Try again"), true, v -> generate()));
                    bottom.addView(r, new LinearLayout.LayoutParams(-1, dp(48)));
                } else showDiscover();
            });
        }).start();
    }

    // ───────── Grammar: verbs — pick tenses, multiple choice, then the full table ─────────

    private int gRight, gTotal;
    private boolean gLoading;

    private boolean spanishNames() { return Dialects.byId(prefs.learnDialect()).base.equals("es"); }

    private void showGrammar() {
        enter("grammar");
        selectTab(2);
        subBar.setVisibility(View.GONE);
        clear();
        List<String> ts = Learn.tenses(c);
        boolean open = gPickerOpen || ts.isEmpty();
        if (open && gSel == null) gSel = new java.util.LinkedHashSet<>(ts);
        body.addView(tensePanel(ts, open));
        if (open) {
            // choosing tenses: the question waits until you tap Done
            back = ts.isEmpty() ? null : () -> { gPickerOpen = false; gSel = null; showGrammar(); };
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
            int nm = Learn.mistakes(c).size();
            if (nm > 0) {
                TextView ms = text(L.t("Your mistakes") + " (" + nm + ")", 14, false, 0xB3FFFFFF);
                ms.setPadding(0, dp(6), dp(10), dp(6));
                ms.setOnClickListener(v -> showMistakes(this::showGrammar));
                row.addView(ms);
            }
            row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
            TextView done = pillBtn(L.t(ts.isEmpty() ? "Start" : "Done"), true, v -> applyTenses());
            if (gSel.isEmpty()) done.setAlpha(0.4f);
            gDoneBtn = done;
            row.addView(done);
            return;
        }

        Learn.VerbQ q = Learn.verbQ(c);
        if (q == null) {
            TextView wait = text(L.t("Preparing your questions…"), 16, false, 0xCCFFFFFF);
            wait.setPadding(0, dp(18), 0, 0);
            body.addView(wait);
            gWaiting = true;
            loadVerbs(1);   // one question first, so you're not kept waiting
            return;
        }
        gWaiting = false;
        loadMoreIfLow();

        LinearLayout vr = new LinearLayout(c);
        vr.setGravity(Gravity.BOTTOM);
        vr.setPadding(0, dp(18), 0, 0);
        vr.addView(text(q.verb, 26, true, 0xFFC8BEFF));
        if (!q.meaning.isEmpty()) {
            TextView mn = text("  —  " + q.meaning, 16, false, 0xB3C8BEFF);
            mn.setPadding(0, 0, 0, dp(3));
            vr.addView(mn);
        }
        body.addView(vr);
        body.addView(text(q.tense + (q.person.isEmpty() ? "" : "  ·  " + q.person), 13, false, 0x99FFFFFF));
        TextView sentence = text(q.sentence, 22, true, Color.WHITE);
        sentence.setPadding(0, dp(14), 0, dp(2));
        sentence.setLineSpacing(dp(2), 1f);
        body.addView(sentence);
        if (!q.sentenceTr.isEmpty()) {
            TextView st = text(q.sentenceTr, 14, false, 0x99FFFFFF);
            st.setPadding(0, 0, 0, dp(14));
            body.addView(st);
        }

        LinearLayout answer = new LinearLayout(c);
        answer.setOrientation(LinearLayout.VERTICAL);
        answer.setVisibility(View.GONE);
        List<TextView> opts = new ArrayList<>();
        boolean[] done = {false};
        LinearLayout gridRow = null;
        for (int oi = 0; oi < q.options.size(); oi++) {
            final String o = q.options.get(oi);
            if (oi % 2 == 0) {   // two per row
                gridRow = new LinearLayout(c);
                LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
                gl.bottomMargin = dp(8);
                body.addView(gridRow, gl);
            }
            TextView b = text(o, 17, true, Color.WHITE);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(8), dp(14), dp(8), dp(14));
            b.setBackground(optBg(Color.rgb(32, 32, 44), 0x40FFFFFF));
            LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(0, -1, 1);
            if (oi % 2 == 0) ol.setMarginEnd(dp(8));
            gridRow.addView(b, ol);
            opts.add(b);
            b.setOnClickListener(v -> {
                if (done[0]) return;
                done[0] = true;
                boolean right = o.equalsIgnoreCase(q.correct);
                gTotal++;
                Learn.practiced(c);
                if (right) gRight++;
                for (TextView ot : opts) {
                    boolean isCorrect = ot.getText().toString().equalsIgnoreCase(q.correct);
                    if (isCorrect) ot.setBackground(optBg(0x334ADE80, 0xFF4ADE80));
                    else if (ot == b) { ot.setBackground(optBg(0x33FF5A5A, 0xFFFF8A8A)); ot.setTextColor(0xFFFF8A8A); }
                    else ot.setAlpha(0.4f);
                }
                sentence.setText(q.sentence.replace("___", q.correct));
                answer.setVisibility(View.VISIBLE);
                updateScore();
            });
        }

        // after answering: the whole table (this question's row lit up) + one example
        if (!q.table.isEmpty()) {
            answer.addView(section(q.verb + "  ·  " + q.tense));
            LinearLayout tb = new LinearLayout(c);
            tb.setOrientation(LinearLayout.VERTICAL);
            tb.setPadding(dp(14), dp(6), dp(14), dp(6));
            GradientDrawable tg = new GradientDrawable();
            tg.setCornerRadius(dp(12));
            tg.setColor(Color.rgb(32, 32, 44));
            tb.setBackground(tg);
            for (String[] r : q.table) {
                LinearLayout rr = new LinearLayout(c);
                rr.setPadding(0, dp(6), 0, dp(6));
                boolean hit = r[1].equalsIgnoreCase(q.correct);
                TextView p = text(r[0], 15, false, hit ? 0xFF4ADE80 : 0x99FFFFFF);
                TextView f = text(r[1], 16, true, hit ? 0xFF4ADE80 : Color.WHITE);
                rr.addView(p, new LinearLayout.LayoutParams(0, -2, 1));
                rr.addView(f, new LinearLayout.LayoutParams(0, -2, 1));
                tb.addView(rr);
            }
            answer.addView(tb, new LinearLayout.LayoutParams(-1, -2));
        }
        if (!q.example.isEmpty()) {
            answer.addView(section(L.t("Example")));
            answer.addView(exampleCard(q.example, q.exampleTr));
        }
        body.addView(answer);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        scoreTv = text("", 14, false, 0xB3FFFFFF);
        row.addView(scoreTv, new LinearLayout.LayoutParams(0, -2, 1));
        updateScore();
        TextView next = pillBtn(L.t("Next"), true, v -> { Learn.nextVerbQ(c); showGrammar(); });
        Icons.trail(next, R.drawable.ic_forward, 18);
        row.addView(next);
    }

    private TextView scoreTv;
    private boolean gWaiting;

    /** Keep a few questions ready: when 2 or fewer are left, fetch the next batch in the background. */
    private void loadMoreIfLow() {
        if (Learn.verbQsLeft(c) <= 2) loadVerbs(7);
    }

    private void loadVerbs(int n) {
        if (gLoading) return;
        gLoading = true;
        new Thread(() -> {
            String err = null;
            try { Learn.generateVerbQs(c, prefs, n); } catch (Exception e) { err = String.valueOf(e.getMessage()); Diag.error("verbs", e); }
            final String fe = err;
            runOnUiThread(() -> {
                gLoading = false;
                if (isFinishing()) return;
                boolean showing = gWaiting && screen.equals("grammar") && !gPickerOpen;
                if (fe != null) {
                    if (!showing) return;   // a background top-up failed: you'll only see it if you run out
                    body.removeAllViews();
                    body.addView(text(L.t("Couldn't get questions right now. Check your connection and try again."), 15, false, 0xCCFFFFFF));
                    TextView why = text(fe, 12, false, 0x66FFFFFF);
                    why.setPadding(0, dp(8), 0, 0);
                    body.addView(why);
                    LinearLayout r = new LinearLayout(c);
                    r.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
                    r.addView(pillBtn(L.t("Try again"), true, v -> showGrammar()));
                    bottom.removeAllViews();
                    bottom.addView(r, new LinearLayout.LayoutParams(-1, dp(48)));
                } else if (showing) showGrammar();
                else if (Learn.verbQ(c) != null) loadMoreIfLow();
            });
        }).start();
    }

    private void updateScore() {
        if (scoreTv != null) scoreTv.setText(gTotal == 0 ? "" : L.t("Score") + "  " + gRight + " / " + gTotal);
    }

    private GradientDrawable optBg(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor(fill);
        g.setStroke(dp(1), stroke);
        return g;
    }

    private boolean gPickerOpen;
    private java.util.Set<String> gSel;
    private TextView gDoneBtn;

    private void applyTenses() {
        if (gSel == null || gSel.isEmpty()) return;
        List<String> now = new ArrayList<>(gSel);
        if (!now.equals(Learn.tenses(c))) { gRight = 0; gTotal = 0; }
        Learn.setTenses(c, now);
        gPickerOpen = false;
        gSel = null;
        showGrammar();
    }

    /** "Tenses: Pretérito, Imperfecto ⌄" — tap to open the list, tick one or more, Done. */
    private View tensePanel(List<String> ts, boolean open) {
        boolean es = spanishNames();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(optBg(Color.rgb(28, 28, 38), 0x33FFFFFF));
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(14), dp(10), dp(10), dp(10));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(L.t("Tenses"), 11, true, 0x80FFFFFF));
        col.addView(text(ts.isEmpty() ? L.t("Pick one or more.") : tenseSummary(), 15, true, Color.WHITE));
        head.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        TextView chev = text("", 14, false, 0xCCFFFFFF);
        Icons.only(chev, R.drawable.ic_forward, 22);
        chev.setRotation(open ? -90 : 90);
        head.addView(chev);
        head.setOnClickListener(v -> {
            if (open) { if (Learn.tenses(c).isEmpty()) return; gPickerOpen = false; gSel = null; }
            else { gPickerOpen = true; gSel = null; }
            showGrammar();
        });
        card.addView(head);
        if (open) {
            View sw = verbKindToggle();
            sw.setPadding(dp(12), 0, dp(12), dp(6));
            card.addView(sw);
            for (String[] t : Learn.TENSES) {
                LinearLayout r = new LinearLayout(c);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(14), dp(7), dp(14), dp(7));
                TextView nm = text(es ? t[1] : t[2], 15, true, Color.WHITE);
                nm.setPadding(0, 0, dp(10), 0);
                r.addView(nm);
                TextView hn = text(L.t(t[3]), 12, false, 0x80FFFFFF);
                hn.setSingleLine(true);
                hn.setEllipsize(android.text.TextUtils.TruncateAt.END);
                r.addView(hn, new LinearLayout.LayoutParams(0, -2, 1));
                TextView ck = text("", 14, false, 0xFF4ADE80);
                Icons.only(ck, R.drawable.ic_check, 22);
                r.addView(ck);
                Runnable paint = () -> {
                    boolean on = gSel.contains(t[0]);
                    r.setBackgroundColor(on ? 0x1A4ADE80 : 0x00000000);
                    ck.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
                };
                paint.run();
                r.setOnClickListener(v -> {
                    if (!gSel.remove(t[0])) gSel.add(t[0]);
                    paint.run();
                    if (gDoneBtn != null) gDoneBtn.setAlpha(gSel.isEmpty() ? 0.4f : 1f);
                });
                card.addView(r);
            }
            View pad = new View(c);
            card.addView(pad, new LinearLayout.LayoutParams(-1, dp(6)));
        }
        return card;
    }

    /** All verbs | Irregular only — the highlight slides across. */
    private View verbKindToggle() {
        LinearLayout wrap = new LinearLayout(c);
        android.widget.FrameLayout track = new android.widget.FrameLayout(c);
        GradientDrawable sg = new GradientDrawable();
        sg.setCornerRadius(dp(12));
        sg.setColor(Color.rgb(40, 40, 52));
        track.setBackground(sg);
        track.setPadding(dp(3), dp(3), dp(3), dp(3));
        View thumb = new View(c);
        GradientDrawable tg = new GradientDrawable();
        tg.setCornerRadius(dp(10));
        tg.setColor(0xFF7C4DFF);
        thumb.setBackground(tg);
        track.addView(thumb, new android.widget.FrameLayout.LayoutParams(0, -1));
        LinearLayout labels = new LinearLayout(c);
        TextView all = segBtn(L.t("All verbs"), null);
        TextView ir = segBtn(L.t("Irregular only"), null);
        labels.addView(all, new LinearLayout.LayoutParams(0, -1, 1));
        labels.addView(ir, new LinearLayout.LayoutParams(0, -1, 1));
        track.addView(labels, new android.widget.FrameLayout.LayoutParams(-1, -1));
        boolean[] irr = {Learn.irregularOnly(c)};
        Runnable colors = () -> {
            all.setTextColor(irr[0] ? 0x99FFFFFF : Color.WHITE);
            ir.setTextColor(irr[0] ? Color.WHITE : 0x99FFFFFF);
        };
        colors.run();
        track.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> {
            int half = (r - l - dp(6)) / 2;
            if (thumb.getLayoutParams().width != half) {
                thumb.getLayoutParams().width = half;
                thumb.requestLayout();
                thumb.setTranslationX(irr[0] ? half : 0);
            }
        });
        View.OnClickListener pick = v -> {
            boolean want = v == ir;
            if (want == irr[0]) return;
            irr[0] = want;
            Learn.irregularOnly(c, want);
            thumb.animate().translationX(want ? thumb.getWidth() : 0).setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            colors.run();
        };
        all.setOnClickListener(pick);
        ir.setOnClickListener(pick);
        wrap.addView(track, new LinearLayout.LayoutParams(-1, dp(38)));
        return wrap;
    }

    /** The real grammar slips you made speaking to the smart bubble. Long-press one to delete it. */
    private void showMistakes(Runnable ret) {
        enter("mistakes");
        clear();
        back = ret;
        body.addView(text(L.t("Your mistakes"), 20, true, Color.WHITE));
        TextView hint = text(L.t("When you speak Spanish to the smart bubble and get the grammar wrong, the fix shows up here."), 14, false, 0x99FFFFFF);
        hint.setPadding(0, dp(4), 0, dp(12));
        hint.setLineSpacing(dp(2), 1f);
        body.addView(hint);
        for (String[] m : Learn.mistakes(c)) {
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(10), dp(14), dp(10));
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(12));
            g.setColor(Color.rgb(32, 32, 44));
            card.setBackground(g);
            TextView said = text(m[0], 14, false, 0xFFFF8A8A);
            said.setPaintFlags(said.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            card.addView(said);
            card.addView(text(m[1], 16, true, 0xFF4ADE80));
            if (!m[2].isEmpty()) {
                TextView why = text(m[2], 13, false, 0xB3FFFFFF);
                why.setPadding(0, dp(3), 0, 0);
                card.addView(why);
            }
            final long at = Long.parseLong(m[3]);
            card.setOnLongClickListener(v -> { Learn.deleteMistake(c, at); showMistakes(ret); return true; });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.bottomMargin = dp(8);
            body.addView(card, cl);
        }
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        row.addView(pillBtn(L.t("Back"), false, v -> ret.run()));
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
        Fonts.apply(t, size, bold);   // Fraunces for big titles, Nunito for the rest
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

    private void selectTab(int i) {
        style(tabQuiz, i == 0);
        style(tabList, i == 1);
        style(tabGrammar, i == 2);
        tabGrammar.setTag(i == 2 ? "on" : null);
    }

    private TextView segBtn(String s, View.OnClickListener l) {
        TextView t = text(s, 14, true, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        return t;
    }

    private void styleSeg(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(10));
        g.setColor(on ? 0xFF7C4DFF : 0x00000000);
        t.setBackground(g);
        t.setTextColor(on ? Color.WHITE : 0x99FFFFFF);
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
