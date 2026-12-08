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
    interface Host {
        void askTap(); void askCancel();
        /** Add (true) or take back (false) the answer on the card; returns whether it's now in My List. */
        boolean askSave(boolean add);
        void askTypeInstead();
        void askOpenLessons();
        void askText(String q);
        /** Mic inside the "type it" box: start, or stop and type what you said into the box. */
        void askBoxMic();
        /** The "type it" box went away (stop its mic if it's on). */
        void askBoxClosed();
    }

    private final Context c;
    private final WindowManager wm;
    private final Prefs prefs;
    private final Host host;
    private final float dp;
    private final Theme theme;
    private RecordingStrip strip;

    private FrameLayout root;
    private android.widget.ImageView face;
    /** Where the bubble lives on its own (vs. docked above the dictation bubble / moved out from under the card). */
    private boolean docked;
    private int dockY, dockX, dockGravity;
    final BubbleButton btn;
    private WindowManager.LayoutParams lp;
    private boolean added, awake;
    private final int size;

    private View card;
    private TextView mainTv, ctxTv, headTv, stdTv;
    private String lastAnswer = "", lastLang = "";
    private TextToSpeech tts;
    private boolean ttsReady;

    AskBubble(Context c, WindowManager wm, Prefs prefs, Theme theme, Host host) {
        this.c = c; this.wm = wm; this.prefs = prefs; this.host = host; this.theme = theme;
        dp = c.getResources().getDisplayMetrics().density;
        size = dp(prefs.bubbleBtnDp() + 6);   // 40 / 46 / 52 dp, follows Bubble size
        btn = new BubbleButton(c, BubbleButton.Kind.TRANSLATE, theme);
        root = new FrameLayout(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(theme.capsule);
        g.setStroke(Math.max(1, dp(1)), theme.stroke);
        root.setBackground(theme.mini ? MiniFx.frost(dp, true, 0) : theme.matrix ? new MatrixFx.PixelDrawable(theme.capsule, theme.stroke, Math.max(1, dp(1)), dp(2.5f)) : g);
        root.setPadding(dp(3), dp(3), dp(3), dp(3));
        root.addView(btn, new FrameLayout.LayoutParams(size - dp(6), size - dp(6)));
        // icon in the theme's own icon colour: white on dark bubbles, dark on the light themes (Glass, Bubblegum)
        face = Icons.view(c, Icons.face(prefs.askMode()), 32, theme.iconChip);
        face.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        face.setPadding(dp(3), dp(3), dp(3), dp(3));
        root.addView(face, new FrameLayout.LayoutParams(size - dp(6), size - dp(6), Gravity.CENTER));
        btn.onStateChange = this::syncFace;
        syncFace();
        root.setElevation(theme.mini ? 0 : dp(8));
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

    /** Smiley while idle; the live button (waveform / spinner) while it's working. */
    private void syncFace() {
        if (theme.mini) {   // Mini icons: the button always shows (bare white mode icon, check, wave in the strip)
            face.setVisibility(View.GONE);
            btn.setVisibility(View.VISIBLE);
            miniFace();
            return;
        }
        boolean idle = btn.state() == BubbleButton.State.IDLE;
        face.setVisibility(idle ? View.VISIBLE : View.GONE);
        btn.setVisibility(idle ? View.INVISIBLE : View.VISIBLE);
    }

    /** Sit just above the 3-button dictation bubble (same gravity/x, centred), following it as it moves. */
    void dockTo(int gravity, int x, int y, int bubbleWidth) {
        if (homeAnim != null && !docked) homeAnim.cancel();
        docked = true;
        dockGravity = gravity;
        dockX = Math.max(0, x + (bubbleWidth - size) / 2);
        dockY = Math.max(dp(24), y - size - dp(8));
        place();
    }

    private android.animation.ValueAnimator homeAnim;

    /** Dictation bubble gone: glide back to your spot, then tuck half away. */
    void undock() {
        if (!docked) return;
        docked = false;
        if (!added) return;
        if (homeAnim != null) homeAnim.cancel();
        int sw = screen().widthPixels;
        boolean homeLeft = prefs.askBubbleLeft();
        // where it is now, measured from the home side's edge
        boolean nowLeft = (lp.gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT;
        int leftX = nowLeft ? lp.x : sw - size - lp.x;
        int fromX = homeLeft ? leftX : sw - size - leftX;
        int fromY = lp.y;
        int toY = prefs.askBubbleY((int) (screen().heightPixels * 0.55f));
        lp.gravity = Gravity.TOP | (homeLeft ? Gravity.LEFT : Gravity.RIGHT);
        lp.x = fromX;
        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) { }
        homeAnim = android.animation.ValueAnimator.ofFloat(0f, 1f);
        homeAnim.setDuration(380);
        homeAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        homeAnim.addUpdateListener(a -> {
            if (docked) { a.cancel(); return; }
            float f = (float) a.getAnimatedValue();
            lp.x = Math.round(fromX * (1 - f));
            lp.y = Math.round(fromY + (toY - fromY) * f);
            try { wm.updateViewLayout(root, lp); } catch (Exception ignored) { }
        });
        homeAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            boolean cancelled;
            @Override public void onAnimationCancel(android.animation.Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(android.animation.Animator a) { if (!cancelled && !docked && !awake) sleep(true); }
        });
        homeAnim.start();
    }

    private boolean onLeft() {
        return docked ? (dockGravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT : prefs.askBubbleLeft();
    }

    /** Put the window where it belongs right now — and never under the answer card. */
    private void place() {
        if (!added) return;
        if (docked) { lp.gravity = dockGravity; lp.x = dockX; lp.y = dockY; }
        else {
            lp.gravity = Gravity.TOP | (prefs.askBubbleLeft() ? Gravity.LEFT : Gravity.RIGHT);
            lp.x = 0;
            lp.y = prefs.askBubbleY((int) (screen().heightPixels * 0.55f));
        }
        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) { }
        if (!awake) sleep(false);
    }

    void show() {
        if (added) return;
        try { wm.addView(root, lp); added = true; sleep(false); } catch (Exception e) { Diag.error("ask bubble", e); }
    }

    /** The bubble on screen (for the first-run tip to point at). */
    View view() { return root; }

    /** Match the face to the mode in settings (in case it was changed elsewhere). */
    void syncMode() {
        try { face.setImageResource(Icons.face(prefs.askMode())); } catch (Exception ignored) { }
        if (theme.mini) miniFace();
    }

    /** Mini icons: the smart bubble is just its mode's icon (globe / smile / sparkles), white. */
    private void miniFace() {
        try { btn.setMiniIcon(c.getDrawable(Icons.face(prefs.askMode()))); } catch (Exception ignored) { }
    }

    void remove() {
        alive(false);
        closeModeMenu();
        dismissCard();
        hideStrip();
        hideTypeBox();
        if (added) { try { wm.removeViewImmediate(root); } catch (Exception ignored) { } }
        added = false;
        if (tts != null) { try { tts.shutdown(); } catch (Exception ignored) { } tts = null; ttsReady = false; }
    }

    /** Idle: half behind the edge and see-through. */
    void sleep(boolean animate) {
        awake = false;
        // next to the keyboard's 3 buttons it's a full extra bubble; on its own it tucks away
        float tx = docked ? 0 : (onLeft() ? -1 : 1) * size * (theme.mini ? 0.25f : 0.5f);   // Mini: the small icon stays whole
        float a = docked ? 1f : theme.mini ? 0.8f : 0.45f;
        if (animate) root.animate().translationX(tx).alpha(a).setDuration(220).start();
        else { root.setTranslationX(tx); root.setAlpha(a); }
        alive(docked);   // tucked half away → still; fully visible → alive
    }

    // ───────── alive when fully out: the face gently breathes and wobbles ─────────

    private android.animation.ValueAnimator life;

    private void alive(boolean on) {
        on = false;   // the face stays still (animation removed on request)
        if (face == null) return;
        if (!on) {
            if (life != null) { life.cancel(); life = null; }
            face.animate().scaleX(1f).scaleY(1f).rotation(0).translationY(0).setDuration(200).start();
            return;
        }
        if (life != null) return;
        life = android.animation.ValueAnimator.ofFloat(0f, (float) (2 * Math.PI));
        life.setDuration(2600);
        life.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        life.setInterpolator(new android.view.animation.LinearInterpolator());
        life.addUpdateListener(an -> {
            float t = (float) an.getAnimatedValue();
            float s = 1f + 0.06f * (float) Math.sin(t);                 // breathe
            face.setScaleX(s); face.setScaleY(s);
            face.setRotation(7f * (float) Math.sin(t * 2 + 0.6f) * (float) Math.max(0, Math.sin(t)));   // a little wiggle on each breath
            face.setTranslationY(-dp(1.5f) * (float) Math.sin(t));
        });
        life.start();
    }

    // ───────── waveform + stop while listening ─────────

    void showStrip() {
        hideStrip();
        holdScreen(true);
        RecordingStrip st = new RecordingStrip(c, theme, host::askCancel);
        st.setMiniScale(prefs.bubbleBtnDp() / 40f);
        st.setElevation(theme.mini ? 0 : dp(10));
        int sh = dp(prefs.bubbleBtnDp()) + RecordingStrip.extraHeight(theme, dp);   // same size as the dictation strip
        st.setSide(!onLeft());   // Mini icons: the wave starts by the icon, the × at the far end
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(dp(FlowService.STRIP_W), sh,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | (onLeft() ? Gravity.LEFT : Gravity.RIGHT);
        p.x = lp.x + size + dp(6);
        p.y = lp.y + (size - sh) / 2;
        try { wm.addView(st, p); strip = st; } catch (Exception e) { Diag.error("ask strip", e); }
        showModeTag();
        showTypeButton();
    }

    void level(float l) { if (strip != null) strip.push(l); }

    /**
     * The recording was thrown away: the waveform drops flat into a red line (~90 ms), then the strip
     * shrinks back into the bubble while the label and buttons fade (~150 ms). Then {@code next} runs.
     * Call it before the host tears the recording down: the strip is detached here, so hideStrip() leaves it alone.
     */
    void discardThen(Runnable next) {
        final RecordingStrip st = strip;
        final View tag = modeTag, row = typeBtn;
        if (st == null || st.discarding()) { if (next != null) root.post(next); return; }   // still after the host's teardown
        strip = null; modeTag = null; typeBtn = null;
        if (row instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) row;
            for (int i = 0; i < g.getChildCount(); i++) g.getChildAt(i).setClickable(false);   // no double taps on the way out
        }
        st.discard();
        for (View v : new View[]{tag, row}) if (v != null) v.animate().alpha(0f).setDuration(160).start();
        st.setPivotX(onLeft() ? 0 : st.getWidth());   // shrink toward the bubble
        st.setPivotY(st.getHeight() / 2f);
        st.animate().scaleX(0.06f).alpha(0f).setStartDelay(90).setDuration(150)
                .setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f))
                .withEndAction(() -> {
                    for (View v : new View[]{st, tag, row}) if (v != null) try { wm.removeView(v); } catch (Exception ignored) { }
                    if (strip == null && card == null) holdScreen(false);
                    if (next != null) next.run();
                }).start();
    }

    private View modeTag;

    private void showModeTag() {
        hideModeTag();
        String m = prefs.askMode();
        TextView t = new TextView(c);
        t.setText(L.t("translate".equals(m) ? "Translate only" : "general".equals(m) ? "Assistant" : "Mostly translate"));
        t.setTextSize(13);
        t.setTypeface(Fonts.body(c, true));
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(10), dp(3), dp(10), dp(3));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        g.setColor(0xCC1E1E28);
        if (theme.mini) {   // Mini icons: small white words on a slim frosted chip (no mode colours)
            t.setTextSize(11);
            t.setTextColor(0xFFF2F4F7);
            t.setPadding(dp(8), dp(2), dp(8), dp(2));
            t.setBackground(MiniFx.frost(dp, false, 9));
        } else t.setBackground(g);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | (onLeft() ? Gravity.LEFT : Gravity.RIGHT);
        int sh = dp(prefs.bubbleBtnDp());
        p.x = lp.x + size + dp(6);                              // lined up with the waveform…
        p.y = Math.max(0, lp.y + (size - sh) / 2 - dp(30));     // …just above it
        try { wm.addView(t, p); modeTag = t; } catch (Exception ignored) { }
    }

    private void hideModeTag() {
        if (modeTag == null) return;
        try { wm.removeView(modeTag); } catch (Exception ignored) { }
        modeTag = null;
    }

    void stripStatus(String s) { if (strip != null) strip.setStatus(s); }

    void hideStrip() {
        hideModeTag();
        hideTypeButton();
        if (strip == null) return;
        if (card == null) holdScreen(false);
        try { wm.removeView(strip); } catch (Exception ignored) { }
        strip = null;
    }

    /** In use: fully out, solid. */
    /** Slide fully out for a moment (first-run tips) without changing whether it's "awake". */
    void peek() { root.animate().cancel(); root.animate().translationX(0).alpha(1f).setDuration(180).start(); alive(true); }

    /** Back to how it was before peek(). */
    void unpeek() { if (!awake) sleep(true); }

    void wake() {
        awake = true;
        alive(true);
        root.animate().translationX(0).alpha(1f).setDuration(140).start();
    }

    // ───────── answer card ─────────

    // keep the screen awake while you read — even on the lock screen, where Samsung dims after a few seconds
    private android.os.PowerManager.WakeLock awakeLock;

    @SuppressWarnings("deprecation")
    private void holdScreen(boolean on) {
        try {
            if (on) {
                if (awakeLock == null) {
                    android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
                    awakeLock = pm.newWakeLock(android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                            | android.os.PowerManager.ON_AFTER_RELEASE, "YaVoz:askCard");
                    awakeLock.setReferenceCounted(false);
                }
                awakeLock.acquire(60_000);   // a minute at most, released as soon as the card closes
            } else if (awakeLock != null && awakeLock.isHeld()) awakeLock.release();
        } catch (Exception ignored) { }
    }

    void showCard(String question) {
        dismissCard();
        holdScreen(true);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(26, 26, 34));
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), 0xB3FFFFFF);   // thin white border on pop-ups
        box.setBackground(theme.matrix ? new MatrixFx.PixelDrawable(0xF6000800, 0xD200FF41, dp(1.5f), dp(3)) : bg);
        box.setElevation(dp(16));

        if (theme.matrix) {
            TextView tx = new TextView(c);
            tx.setText("> INCOMING TRANSMISSION_");
            tx.setTextColor(MatrixFx.DIM);
            tx.setTextSize(10);
            tx.setTypeface(Typeface.MONOSPACE);
            tx.setPadding(0, 0, 0, dp(4));
            box.addView(tx);
        }

        headTv = new TextView(c);
        headTv.setText(question);
        headTv.setTextColor(theme.matrix ? 0xFF9DFFB4 : Color.argb(150, 255, 255, 255));
        if (theme.matrix) headTv.setTypeface(Typeface.MONOSPACE);
        headTv.setTextSize(13);
        headTv.setMaxLines(2);
        headTv.setEllipsize(TextUtils.TruncateAt.END);
        box.addView(headTv);

        mainTv = new TextView(c);
        mainTv.setText("…");
        mainTv.setTextColor(Color.WHITE);
        mainTv.setTextSize(26);
        mainTv.setTypeface(Fonts.title(c));
        if (theme.matrix) { mainTv.setText("DECRYPTING…"); mainTv.setTextSize(18); mainTv.setTextColor(MatrixFx.GREEN); mainTv.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); }
        mainTv.setPadding(0, dp(4), 0, dp(2));
        mainTv.setTextIsSelectable(false);
        box.addView(mainTv);

        stdTv = new TextView(c);
        stdTv.setTextColor(Color.argb(200, 200, 190, 255));
        stdTv.setTextSize(15);
        stdTv.setVisibility(View.GONE);
        box.addView(stdTv);

        ctxTv = new TextView(c);
        ctxTv.setTextColor(Color.argb(210, 255, 255, 255));
        ctxTv.setTextSize(14);
        ctxTv.setLineSpacing(dp(2), 1f);
        if (theme.matrix) { ctxTv.setTypeface(Typeface.MONOSPACE); ctxTv.setTextColor(0xFFB8FFC8); stdTv.setTypeface(Typeface.MONOSPACE); stdTv.setTextColor(MatrixFx.DIM); }
        ctxTv.setVisibility(View.GONE);
        box.addView(ctxTv);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, 0);
        if (theme.mini) {   // Mini icons: words instead of icons
            row.addView(miniAction(L.t("Listen"), v -> speak()));
            row.addView(miniAction(L.t("Copy"), v -> copy()));
        } else {
            row.addView(action(R.drawable.ic_volume, v -> speak()));
            row.addView(action(R.drawable.ic_copy, v -> copy()));
        }
        row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        // only kept if you ask: "+ Add to My List" (turns into "✓ In My List"; tap again to take it back)
        saveBtn = new TextView(c);
        saveBtn.setTextColor(Color.WHITE);
        saveBtn.setTextSize(12);
        saveBtn.setPadding(dp(10), dp(5), dp(10), dp(5));
        saveBtn.setVisibility(View.GONE);
        paintSave(false);
        saveBtn.setOnClickListener(v -> paintSave(host.askSave(!saved)));
        row.addView(saveBtn);
        TextView close = new TextView(c);
        close.setText(L.t("Close"));
        close.setTextColor(Color.WHITE);
        close.setTextSize(12);
        close.setPadding(dp(12), dp(5), dp(12), dp(5));
        GradientDrawable cgd = new GradientDrawable();
        cgd.setCornerRadius(dp(12));
        cgd.setColor(0xFF7C4DFF);
        if (theme.matrix) {
            close.setBackground(new MatrixFx.PixelDrawable(MatrixFx.GREEN, 0, 0, dp(2)));
            close.setTextColor(0xFF000800);
            close.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        } else if (theme.mini) close.setTextColor(0xB3FFFFFF);   // plain text button
        else close.setBackground(cgd);
        close.setOnClickListener(v -> dismissCard());
        LinearLayout.LayoutParams cl2 = new LinearLayout.LayoutParams(-2, -2);
        cl2.setMarginStart(dp(8));
        row.addView(close, cl2);
        box.addView(row);

        box.setOnClickListener(v -> dismissCard());

        hideStrip();
        int w = Math.min(screen().widthPixels - lp.x - size - dp(24), dp(380));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        // pops out beside the bubble (to its left when it sits on the right edge) — never on top of it
        p.gravity = Gravity.TOP | (onLeft() ? Gravity.LEFT : Gravity.RIGHT);
        p.x = lp.x + size + dp(8);
        p.y = Math.max(dp(30), lp.y - dp(6));
        final WindowManager.LayoutParams cp = p;
        p.windowAnimations = android.R.style.Animation_Toast;
        box.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { dismissCard(); return true; }
            return false;
        });
        try { wm.addView(box, p); card = box; } catch (Exception e) { Diag.error("ask card", e); }
        // as it grows (context arriving), keep it on screen: slide up if it would run off the bottom
        box.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (card != v) return;
            int maxBottom = screen().heightPixels - dp(40);
            int want = Math.max(dp(30), Math.min(Math.max(dp(30), lp.y - dp(6)), maxBottom - v.getHeight()));
            if (want != cp.y) { cp.y = want; try { wm.updateViewLayout(v, cp); } catch (Exception ignored) { } }
        });
    }

    private View miniAction(String label, View.OnClickListener l) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(12);
        t.setTextColor(0xB3FFFFFF);
        t.setPadding(dp(2), dp(5), dp(14), dp(5));
        t.setOnClickListener(l);
        return t;
    }

    private View action(int icon, View.OnClickListener l) {
        android.widget.ImageView v = Icons.view(c, icon, 20, 0xDDFFFFFF);
        v.setPadding(dp(4), dp(4), dp(14), dp(4));
        v.setOnClickListener(l);
        return v;
    }

    boolean cardShown() { return card != null; }

    private TextView saveBtn;
    private boolean saved;

    private void paintSave(boolean in) {
        saved = in;
        if (saveBtn == null) return;
        saveBtn.setText(in ? "✓  " + L.t("My List") : "+  " + L.t("My List"));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(12));
        g.setColor(in ? 0x334ADE80 : Color.rgb(60, 54, 80));
        if (in) g.setStroke(dp(1), 0xFF4ADE80);
        if (theme.matrix) {
            saveBtn.setBackground(new MatrixFx.PixelDrawable(in ? 0xFF002806 : 0xFF003A0C, 0xCC00FF41, dp(1), dp(2)));
            saveBtn.setTextColor(MatrixFx.GREEN);
            saveBtn.setTypeface(Typeface.MONOSPACE);
            return;
        }
        if (theme.mini) {   // plain text: teal "+ My List", green "✓ My List"
            saveBtn.setBackground(null);
            saveBtn.setTextColor(in ? MiniFx.GREEN : MiniFx.TEAL);
            return;
        }
        saveBtn.setBackground(g);
        saveBtn.setTextColor(in ? 0xFF4ADE80 : Color.WHITE);
    }

    /** Translations can go into My List; other answers just get Close. */
    void canSave(boolean yes) {
        if (saveBtn == null) return;
        paintSave(false);
        saveBtn.setVisibility(yes ? View.VISIBLE : View.GONE);
    }

    // ───────── "Type it": a text box instead of speaking ─────────

    private View typeBtn, typeBox;

    boolean typing() { return typeBox != null; }

    /** Under the waveform: Lessons · Type · Mode (three round icon buttons). */
    private void showTypeButton() {
        hideTypeButton();
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (theme.mini) { miniWords(row); return; }
        row.addView(roundBtn(R.drawable.ic_keyboard, L.t("Type it"), v -> host.askTypeInstead()));
        row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        row.addView(roundBtn(R.drawable.ic_school, L.t("Lessons"), v -> host.askOpenLessons()));
        row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        final android.widget.ImageView modeBtn = roundBtn(Icons.face(prefs.askMode()), L.t("Mode"), null);
        modeBtn.setOnClickListener(v -> {
            String m = prefs.askMode();
            String next = "translate".equals(m) ? "lean" : "lean".equals(m) ? "general" : "translate";
            prefs.askMode(next);
            modeBtn.setImageResource(Icons.face(next));
            syncMode();
            showModeTag();   // the little label flashes the new name
            if (modeTag != null) {
                modeTag.setScaleX(1.25f); modeTag.setScaleY(1.25f);
                modeTag.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
            }
        });
        row.addView(modeBtn);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(dp(FlowService.STRIP_W), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        int sh = dp(prefs.bubbleBtnDp());
        p.gravity = Gravity.TOP | (onLeft() ? Gravity.LEFT : Gravity.RIGHT);
        p.x = lp.x + size + dp(6);                    // same x and width as the waveform strip
        p.y = lp.y + (size - sh) / 2 + sh + dp(8);   // just under it
        try { wm.addView(row, p); typeBtn = row; } catch (Exception ignored) { }
    }

    /** Mini icons: Type it · Lessons · Mode as small words under the icon. */
    private void miniWords(LinearLayout row) {
        row.setGravity(Gravity.CENTER_VERTICAL | (onLeft() ? Gravity.LEFT : Gravity.RIGHT));
        row.setBackground(MiniFx.frost(dp, false, 12));   // slim frosted chip so white words read on any app
        row.setPadding(dp(4), 0, dp(4), 0);
        row.addView(word(L.t("Type it"), v -> host.askTypeInstead()));
        row.addView(word("·", null));
        row.addView(word(L.t("Lessons"), v -> host.askOpenLessons()));
        row.addView(word("·", null));
        row.addView(word(L.t("Mode"), v -> {
            String m = prefs.askMode();
            String next = "translate".equals(m) ? "lean" : "lean".equals(m) ? "general" : "translate";
            prefs.askMode(next);
            syncMode();
            showModeTag();   // the little label shows the new name (in its colour)
        }));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        int sh = dp(prefs.bubbleBtnDp());
        p.gravity = Gravity.TOP | (onLeft() ? Gravity.LEFT : Gravity.RIGHT);
        p.x = lp.x;                                   // right under the ring, running inward
        p.y = lp.y + (size - sh) / 2 + sh;
        try { wm.addView(row, p); typeBtn = row; } catch (Exception ignored) { }
    }

    private TextView word(String s, View.OnClickListener l) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(12);
        t.setTypeface(Fonts.body(c, true));
        t.setTextColor(0xE6FFFFFF);   // sits on the frosted chip
        t.setPadding(l == null ? dp(1) : dp(6), dp(6), l == null ? dp(1) : dp(6), dp(6));   // ~30 dp tall touch area
        if (l != null) t.setOnClickListener(l);
        return t;
    }

    private android.widget.ImageView roundBtn(int icon, String label, View.OnClickListener l) {
        android.widget.ImageView v = Icons.view(c, icon, 20, Color.WHITE);
        int rb = prefs.bubbleBtnDp() - 4;            // 30 / 36 / 42 dp
        int pad = (rb - 20) / 2;
        v.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xF01E1E28);
        g.setStroke(dp(1), 0xB3FFFFFF);
        v.setBackground(g);
        v.setContentDescription(label);
        v.setOnClickListener(l);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(rb), dp(rb)));
        return v;
    }

    private void hideTypeButton() {
        if (typeBtn == null) return;
        try { wm.removeView(typeBtn); } catch (Exception ignored) { }
        typeBtn = null;
    }

    void showTypeBox() {
        hideStrip();
        hideTypeBox();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(26, 26, 34));
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), 0xB3FFFFFF);
        box.setBackground(bg);
        box.setElevation(dp(16));
        TextView head = new TextView(c);
        head.setText(L.t("Type your question"));
        head.setTextColor(0x99FFFFFF);
        head.setTextSize(13);
        box.addView(head);
        android.widget.EditText in = new android.widget.EditText(c);
        in.setTextColor(Color.WHITE);
        in.setHintTextColor(0x66FFFFFF);
        in.setHint(L.t("e.g. how do you say “I'm running late”?"));
        in.setTextSize(17);
        in.setMaxLines(4);
        in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        in.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        GradientDrawable ig = new GradientDrawable();
        ig.setCornerRadius(dp(14));
        ig.setColor(Color.rgb(36, 36, 48));
        in.setBackground(null);
        in.setPadding(dp(12), dp(10), dp(4), dp(10));
        // the field and its mic share one rounded background: mic on the right, like a chat app
        LinearLayout field = new LinearLayout(c);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(ig);
        field.addView(in, new LinearLayout.LayoutParams(0, -2, 1));
        android.widget.ImageView micV = Icons.view(c, R.drawable.ic_mic, 20, Color.WHITE);
        micV.setPadding(dp(8), dp(8), dp(8), dp(8));
        micV.setContentDescription(L.t("Dictate"));
        micV.setOnClickListener(v -> host.askBoxMic());
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(dp(36), dp(36));
        ml.setMarginEnd(dp(4));
        field.addView(micV, ml);
        boxIn = in; boxMic = micV;
        paintBoxMic(BOX_IDLE);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-1, -2);
        il.topMargin = dp(8);
        box.addView(field, il);
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        row.setPadding(0, dp(10), 0, 0);
        TextView cancel = new TextView(c);
        cancel.setText(L.t("Close"));
        cancel.setTextColor(0xCCFFFFFF);
        cancel.setTextSize(13);
        cancel.setPadding(dp(12), dp(7), dp(12), dp(7));
        cancel.setOnClickListener(v -> { hideTypeBox(); sleep(true); });
        row.addView(cancel);
        TextView send = new TextView(c);
        send.setText(L.t("Ask"));
        send.setTextColor(Color.WHITE);
        send.setTextSize(13);
        send.setTypeface(Typeface.DEFAULT_BOLD);
        send.setPadding(dp(16), dp(7), dp(16), dp(7));
        GradientDrawable sg = new GradientDrawable();
        sg.setCornerRadius(dp(14));
        sg.setColor(0xFF7C4DFF);
        send.setBackground(sg);
        Runnable go = () -> {
            String q = in.getText().toString().trim();
            if (q.isEmpty()) return;
            hideTypeBox();
            host.askText(q);
        };
        send.setOnClickListener(v -> go.run());
        in.setOnEditorActionListener((v, id, ev) -> { go.run(); return true; });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.setMarginStart(dp(6));
        row.addView(send, sl);
        box.addView(row);

        int w = Math.min(screen().widthPixels - dp(32), dp(380));
        // focusable (so the keyboard can type into it), shown near the top so the keyboard doesn't cover it
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.y = dp(90);
        p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        box.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { hideTypeBox(); sleep(true); return true; }
            return false;
        });
        try {
            wm.addView(box, p);
            typeBox = box;
            wake();
            in.requestFocus();
            in.postDelayed(() -> {
                android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (im != null) im.showSoftInput(in, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }, 150);
        } catch (Exception e) { Diag.error("type box", e); }
    }

    void hideTypeBox() {
        if (typeBox == null) return;
        try {
            android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.hideSoftInputFromWindow(typeBox.getWindowToken(), 0);
        } catch (Exception ignored) { }
        try { wm.removeView(typeBox); } catch (Exception ignored) { }
        typeBox = null;
        boxIn = null; boxMic = null;
        host.askBoxClosed();
    }

    // ───────── mic inside the "type it" box ─────────

    static final int BOX_IDLE = 0, BOX_REC = 1, BOX_BUSY = 2;
    private android.widget.EditText boxIn;
    private android.widget.ImageView boxMic;
    private int boxState;

    /** Idle: plain mic. Listening: red dot that swells with your voice. Busy: dimmed while it's transcribed. */
    void paintBoxMic(int state) {
        boxState = state;
        if (boxMic == null) return;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(state == BOX_REC ? 0xFFEF4444 : 0x00000000);
        boxMic.setBackground(g);
        boxMic.setImageResource(state == BOX_REC ? R.drawable.ic_stop : R.drawable.ic_mic);
        boxMic.setAlpha(state == BOX_BUSY ? 0.4f : 1f);
        boxMic.setEnabled(state != BOX_BUSY);
        boxMic.animate().cancel();
        boxMic.setScaleX(1f); boxMic.setScaleY(1f);
    }

    void boxLevel(float l) {
        if (boxMic == null || boxState != BOX_REC) return;
        float s = 1f + Math.min(1f, l) * 0.22f;
        boxMic.animate().scaleX(s).scaleY(s).setDuration(60).start();
    }

    /** Put what you said where the cursor is (a space before it if needed). */
    void boxInsert(String text) {
        if (boxIn == null || text == null || text.trim().isEmpty()) return;
        android.text.Editable e = boxIn.getText();
        int a = Math.max(0, boxIn.getSelectionStart()), b = Math.max(0, boxIn.getSelectionEnd());
        int st = Math.min(a, b), en = Math.max(a, b);
        String t = text.trim();
        if (st > 0 && !Character.isWhitespace(e.charAt(st - 1))) t = " " + t;
        e.replace(st, en, t);
        boxIn.setSelection(Math.min(e.length(), st + t.length()));
    }

    void setQuestion(String q) { if (headTv != null) headTv.setText(q); }

    void setAnswer(String text, String lang, boolean translation, String standard) {
        if (mainTv == null) return;
        lastAnswer = text; lastLang = lang == null ? "" : lang;
        mainTv.setText(text);
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        if (translation && !theme.matrix && !d.region.isEmpty() && lastLang.equals(d.base)) mainTv.setText(d.flag + "  " + text);
        if (translation && standard != null && !standard.isEmpty() && stdTv != null) {
            String name = d.baseName.equals("Spanish") ? L.t("Neutral Spanish") : d.baseName.equals("French") ? L.t("Standard French") : L.t("Standard") + " " + d.baseName;
            stdTv.setText(name + ":  " + standard);
            stdTv.setVisibility(View.VISIBLE);
        }
        if (!translation) mainTv.setTextSize(text.length() > 60 ? 17 : 21);
        if (theme.matrix) typeOut(mainTv, mainTv.getText().toString());
    }

    private int typeJob;

    /** Matrix: the answer types itself out, a couple of letters at a time. */
    private void typeOut(final TextView tv, final String full) {
        final int my = ++typeJob;
        tv.setText("");
        final int step = Math.max(1, full.length() / 40);   // long answers still finish in about a second
        tv.post(new Runnable() {
            int n = 0;
            @Override public void run() {
                if (my != typeJob || tv != mainTv) return;   // a newer answer (or the card closed) took over
                n = Math.min(full.length(), n + step);
                tv.setText(full.substring(0, n));
                if (n < full.length()) tv.postDelayed(this, 28);
            }
        });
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
        ctxTv.setText(Extras.parse(text).plain());
    }

    void setError(String msg) {
        if (mainTv == null) return;
        mainTv.setTextSize(17);
        mainTv.setText(msg);
        if (ctxTv != null) ctxTv.setVisibility(View.GONE);
    }

    void dismissCard() {
        if (card == null) return;
        holdScreen(false);
        try { wm.removeView(card); } catch (Exception ignored) { }
        card = null; mainTv = null; ctxTv = null; headTv = null; stdTv = null;

    }

    private void copy() {
        if (lastAnswer.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("YaVoz", lastAnswer));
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
            Dialects.D d = Dialects.byId(prefs.learnDialect());
            if (!lastLang.isEmpty()) tts.setLanguage(lastLang.equals(d.base) ? Dialects.locale(d) : new Locale(lastLang));
            tts.speak(lastAnswer, TextToSpeech.QUEUE_FLUSH, null, "ask");
        } catch (Exception ignored) { }
    }

    // ───────── press and hold: pick the mode ─────────

    private View modeMenu;

    private void showModeMenu() {
        closeModeMenu();
        dismissCard();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(6), dp(6), dp(6), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(28, 28, 34));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0xB3FFFFFF);   // thin white border on pop-ups
        box.setBackground(bg);
        box.setElevation(dp(10));
        String cur = prefs.askMode();
        String[][] M = {{"translate", L.t("Translate only")}, {"lean", L.t("Mostly translate")}, {"general", L.t("Assistant")}};
        for (String[] m : M) {
            TextView t = new TextView(c);
            t.setText(m[1]);
            t.setTextColor(Color.WHITE);
            t.setTextSize(14);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(dp(12), 0, dp(14), 0);
            Icons.lead(t, Icons.face(m[0]), 18);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(11));
            g.setColor(m[0].equals(cur) ? 0xFF7C4DFF : Color.rgb(48, 48, 58));
            t.setBackground(g);
            t.setOnClickListener(v -> {
                prefs.askMode(m[0]);
                face.setImageResource(Icons.face(m[0]));
                g.setColor(0xFF7C4DFF);
                root.postDelayed(this::closeModeMenu, 110);
            });
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(dp(190), dp(38));
            tl.setMargins(0, dp(2), 0, dp(2));
            box.addView(t, tl);
        }
        // review the words you've collected
        Dialects.D d = Dialects.byId(prefs.learnDialect());
        TextView rv = new TextView(c);
        rv.setText(L.t("Review") + " " + L.t(d.baseName));
        rv.setTextColor(Color.WHITE);
        rv.setTextSize(14);
        rv.setGravity(Gravity.CENTER_VERTICAL);
        rv.setPadding(dp(12), 0, dp(14), 0);
        Icons.lead(rv, R.drawable.ic_review, 18);
        GradientDrawable rg = new GradientDrawable();
        rg.setCornerRadius(dp(11));
        rg.setColor(Color.rgb(36, 70, 60));
        rv.setBackground(rg);
        rv.setOnClickListener(v -> {
            closeModeMenu();
            try {
                c.startActivity(new android.content.Intent(c, ReviewActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP));
            } catch (Exception ex) { Diag.error("open review", ex); }
        });
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(dp(190), dp(38));
        rl.setMargins(0, dp(8), 0, dp(2));
        box.addView(rv, rl);
        // settings
        TextView cog = new TextView(c);
        cog.setTextColor(0xCCFFFFFF);
        Icons.only(cog, R.drawable.ic_settings, 20);
        cog.setContentDescription(L.t("Settings"));
        cog.setOnClickListener(v -> {
            closeModeMenu();
            try {
                c.startActivity(new android.content.Intent(c, MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ex) { Diag.error("open settings", ex); }
        });
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(cog, new LinearLayout.LayoutParams(dp(38), dp(34)));
        bar.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
        TextView shut = new TextView(c);
        shut.setTextColor(0xCCFFFFFF);
        Icons.only(shut, R.drawable.ic_close, 20);
        shut.setContentDescription(L.t("Close"));
        shut.setOnClickListener(v -> closeModeMenu());
        bar.addView(shut, new LinearLayout.LayoutParams(dp(38), dp(34)));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(190), -2);
        bl.topMargin = dp(4);
        box.addView(bar, bl);
        box.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { closeModeMenu(); return true; }
            return false;
        });
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | (onLeft() ? Gravity.LEFT : Gravity.RIGHT);
        p.x = lp.x + size + dp(8);
        p.y = Math.max(dp(24), lp.y - dp(40));
        p.windowAnimations = 0;
        if (!awake) { root.setTranslationX(0); root.setAlpha(1f); }
        try { wm.addView(box, p); modeMenu = box; } catch (Exception ex) { Diag.error("mode menu", ex); }
    }

    private void closeModeMenu() {
        if (modeMenu == null) return;
        try { wm.removeView(modeMenu); } catch (Exception ignored) { }
        modeMenu = null;
        if (!awake) sleep(true);
    }

    // ───────── tap / drag ─────────


    /** YaVoz settings, scrolled to the Smart bubble section. */
    private void openSettings() {
        try {
            c.startActivity(new android.content.Intent(c, MainActivity.class).putExtra("open_smart_bubble", true)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (Exception e) { Diag.error("open settings", e); }
    }

    private class Drag implements View.OnTouchListener {
        float downX, downY; int startY; boolean dragging, held;
        // a finger wobbles while it holds: only a real move (~16 dp) counts as a drag
        final int slop = Math.max(ViewConfiguration.get(c).getScaledTouchSlop(), dp(16));
        final Runnable hold = () -> {
            if (dragging) return;
            held = true;
            btn.cancelHold();
            root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            openSettings();   // hold = straight to settings (modes and lessons are under the waveform now)
        };

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = e.getRawY(); startY = lp.y; dragging = false; held = false;
                    root.removeCallbacks(hold);
                    root.postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                    btn.startHold(ViewConfiguration.getLongPressTimeout());   // Mini icons only: the icon dips while you hold
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging && (Math.abs(e.getRawY() - downY) > slop || Math.abs(e.getRawX() - downX) > slop)) {
                        dragging = true;
                        root.removeCallbacks(hold);
                        btn.cancelHold();
                        root.animate().cancel();
                        root.setTranslationX(0); root.setAlpha(1f);
                    }
                    if (dragging) {
                        lp.y = Math.max(dp(40), Math.min(screen().heightPixels - dp(120), startY + (int) (e.getRawY() - downY)));
                        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) { }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    root.removeCallbacks(hold);
                    btn.cancelHold();
                    if (held) return true;   // the long-press opened the mode menu
                    if (dragging) {
                        boolean left = e.getRawX() < screen().widthPixels / 2f;
                        docked = false;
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
                    root.removeCallbacks(hold);
                    btn.cancelHold();
                    if (dragging && !awake) sleep(true);
                    return true;
            }
            return false;
        }
    }
}
