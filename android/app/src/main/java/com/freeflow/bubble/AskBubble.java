package com.freeflow.bubble;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.speech.tts.TextToSpeech;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * The always-on instant translator / ask bubble: half tucked behind the screen edge and see-through
 * while idle; tap it, ask out loud, and an answer card pops up (tap it to dismiss).
 */
final class AskBubble {
    interface Host { void askTap(); }

    private final Context c;
    private final WindowManager wm;
    private final Prefs prefs;
    private final Host host;
    private final float dp;

    private FrameLayout root;
    final BubbleButton btn;
    private WindowManager.LayoutParams lp;
    private boolean added, awake;
    private final int size;

    private View card;
    private TextView mainTv, ctxTv, headTv;
    private String lastAnswer = "", lastLang = "";
    private TextToSpeech tts;
    private boolean ttsReady;

    AskBubble(Context c, WindowManager wm, Prefs prefs, Theme theme, Host host) {
        this.c = c; this.wm = wm; this.prefs = prefs; this.host = host;
        dp = c.getResources().getDisplayMetrics().density;
        size = dp(46);
        btn = new BubbleButton(c, BubbleButton.Kind.TRANSLATE, theme);
        root = new FrameLayout(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(theme.capsule);
        g.setStroke(Math.max(1, dp(1)), theme.stroke);
        root.setBackground(g);
        root.setPadding(dp(3), dp(3), dp(3), dp(3));
        root.addView(btn, new FrameLayout.LayoutParams(size - dp(6), size - dp(6)));
        root.setElevation(dp(8));
        root.setOnTouchListener(new Drag());

        lp = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | (prefs.askBubbleLeft() ? Gravity.LEFT : Gravity.RIGHT);
        lp.x = 0;
        lp.y = prefs.askBubbleY((int) (screen().heightPixels * 0.55f));
    }

    private int dp(float v) { return Math.round(v * dp); }
    private DisplayMetrics screen() { return c.getResources().getDisplayMetrics(); }

    void show() {
        if (added) return;
        try { wm.addView(root, lp); added = true; sleep(false); } catch (Exception e) { Diag.error("ask bubble", e); }
    }

    void remove() {
        dismissCard();
        if (added) { try { wm.removeViewImmediate(root); } catch (Exception ignored) { } }
        added = false;
        if (tts != null) { try { tts.shutdown(); } catch (Exception ignored) { } tts = null; ttsReady = false; }
    }

    /** Idle: half behind the edge and see-through. */
    void sleep(boolean animate) {
        awake = false;
        float tx = (prefs.askBubbleLeft() ? -1 : 1) * size * 0.5f;
        if (animate) root.animate().translationX(tx).alpha(0.45f).setDuration(220).start();
        else { root.setTranslationX(tx); root.setAlpha(0.45f); }
    }

    /** In use: fully out, solid. */
    void wake() {
        awake = true;
        root.animate().translationX(0).alpha(1f).setDuration(140).start();
    }

    // ───────── answer card ─────────

    void showCard(String question) {
        dismissCard();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(26, 26, 34));
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), Color.argb(70, 160, 140, 255));
        box.setBackground(bg);
        box.setElevation(dp(16));

        headTv = new TextView(c);
        headTv.setText(question);
        headTv.setTextColor(Color.argb(150, 255, 255, 255));
        headTv.setTextSize(13);
        headTv.setMaxLines(2);
        headTv.setEllipsize(TextUtils.TruncateAt.END);
        box.addView(headTv);

        mainTv = new TextView(c);
        mainTv.setText("…");
        mainTv.setTextColor(Color.WHITE);
        mainTv.setTextSize(26);
        mainTv.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        mainTv.setPadding(0, dp(4), 0, dp(2));
        mainTv.setTextIsSelectable(false);
        box.addView(mainTv);

        ctxTv = new TextView(c);
        ctxTv.setTextColor(Color.argb(210, 255, 255, 255));
        ctxTv.setTextSize(14);
        ctxTv.setLineSpacing(dp(2), 1f);
        ctxTv.setVisibility(View.GONE);
        box.addView(ctxTv);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, 0);
        row.addView(action("🔊", v -> speak()));
        row.addView(action("📋", v -> copy()));
        TextView hint = new TextView(c);
        hint.setText(L.t("Tap to close"));
        hint.setTextColor(Color.argb(110, 255, 255, 255));
        hint.setTextSize(12);
        hint.setGravity(Gravity.END);
        row.addView(hint, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(row);

        box.setOnClickListener(v -> dismissCard());

        int w = Math.min(screen().widthPixels - dp(32), dp(420));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.y = (int) (screen().heightPixels * 0.14f);
        p.windowAnimations = android.R.style.Animation_Toast;
        box.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { dismissCard(); return true; }
            return false;
        });
        try { wm.addView(box, p); card = box; } catch (Exception e) { Diag.error("ask card", e); }
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(18);
        t.setPadding(dp(4), dp(2), dp(14), dp(2));
        t.setOnClickListener(l);
        return t;
    }

    boolean cardShown() { return card != null; }

    void setQuestion(String q) { if (headTv != null) headTv.setText(q); }

    void setAnswer(String text, String lang, boolean translation) {
        if (mainTv == null) return;
        lastAnswer = text; lastLang = lang == null ? "" : lang;
        mainTv.setText(text);
        if (!translation) mainTv.setTextSize(text.length() > 60 ? 17 : 21);
    }

    void contextLoading() {
        if (ctxTv == null) return;
        ctxTv.setVisibility(View.VISIBLE);
        ctxTv.setText("· · ·");
    }

    void setContext(String text) {
        if (ctxTv == null) return;
        if (text == null || text.trim().isEmpty()) { ctxTv.setVisibility(View.GONE); return; }
        ctxTv.setVisibility(View.VISIBLE);
        ctxTv.setText(text.trim());
    }

    void setError(String msg) {
        if (mainTv == null) return;
        mainTv.setTextSize(17);
        mainTv.setText(msg);
        if (ctxTv != null) ctxTv.setVisibility(View.GONE);
    }

    void dismissCard() {
        if (card == null) return;
        try { wm.removeView(card); } catch (Exception ignored) { }
        card = null; mainTv = null; ctxTv = null; headTv = null;
    }

    private void copy() {
        if (lastAnswer.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("VoxFlow", lastAnswer));
        android.widget.Toast.makeText(c, L.t("Copied"), android.widget.Toast.LENGTH_SHORT).show();
    }

    private void speak() {
        if (lastAnswer.isEmpty()) return;
        if (tts == null) {
            tts = new TextToSpeech(c, st -> { ttsReady = st == TextToSpeech.SUCCESS; if (ttsReady) say(); });
        } else if (ttsReady) say();
    }

    private void say() {
        try {
            if (!lastLang.isEmpty()) tts.setLanguage(lastLang.equals("es") ? new Locale("es", "CO") : new Locale(lastLang));
            tts.speak(lastAnswer, TextToSpeech.QUEUE_FLUSH, null, "ask");
        } catch (Exception ignored) { }
    }

    // ───────── tap / drag ─────────

    private class Drag implements View.OnTouchListener {
        float downX, downY; int startY; boolean dragging;
        final int slop = ViewConfiguration.get(c).getScaledTouchSlop();

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = e.getRawY(); startY = lp.y; dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging && (Math.abs(e.getRawY() - downY) > slop || Math.abs(e.getRawX() - downX) > slop)) {
                        dragging = true;
                        root.animate().cancel();
                        root.setTranslationX(0); root.setAlpha(1f);
                    }
                    if (dragging) {
                        lp.y = Math.max(dp(40), Math.min(screen().heightPixels - dp(120), startY + (int) (e.getRawY() - downY)));
                        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) { }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) {
                        boolean left = e.getRawX() < screen().widthPixels / 2f;
                        prefs.setAskBubbleY(lp.y);
                        if (left != prefs.askBubbleLeft()) {
                            prefs.askBubbleLeft(left);
                            lp.gravity = Gravity.TOP | (left ? Gravity.LEFT : Gravity.RIGHT);
                            try { wm.updateViewLayout(root, lp); } catch (Exception ignored) { }
                        }
                        if (!awake) sleep(true);
                    } else host.askTap();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging && !awake) sleep(true);
                    return true;
            }
            return false;
        }
    }
}
