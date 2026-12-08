package com.freeflow.bubble;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The heart of YaVoz. Being an Accessibility service means Android itself keeps it
 * running (no battery-killer games), lets it draw the bubble over any app without extra
 * permissions, and lets it type into the focused field — so you keep Gboard as your keyboard.
 */
public class FlowService extends AccessibilityService implements Mic.Listener, AskBubble.Host {
    static FlowService instance;

    private enum Mode { DICTATE, EDIT, ASK }

    /** The always-on instant translator / ask bubble (null when switched off). */
    private AskBubble ask;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Prefs prefs;
    private WindowManager wm;

    private LinearLayout bubble;
    private BubbleButton mic, tr, edit;
    /** The button showing the current recording (mic for dictation, ✨ for voice edits). */
    private BubbleButton active;
    private WindowManager.LayoutParams lp;
    private boolean shown;

    private View popup;
    private long recStartedAt;
    private long boxStartedAt;
    /** Set when this dictation pushed recording time past the "ask for support" mark. */
    private View cancelChip;
    /** Bumped on every cancel, so late results from a cancelled dictation are thrown away. */
    private int job;
    private long popupClosedAt;
    private View undoChip;
    private TextTarget undoTarget;
    private String undoText;

    private TextTarget target;
    private Mode mode = Mode.DICTATE;
    private String editSource;
    private boolean recording, busy, triedTrampoline;

    // ───────── lifecycle ─────────

    @Override
    protected void onServiceConnected() {
        // a crash here would make Android switch the bubble off: log it and carry on instead
        try { startUp(); } catch (Throwable t) { Diag.error("start", t); }
    }

    private void startUp() {
        instance = this;
        prefs = new Prefs(this);
        Diag.init(this);
        Diag.log("service started");
        BubbleWatch.serviceStarted(this);
        Remote.refresh(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        Mic.setListener(this);
        buildBubble();
        builtSig = settingsSig();
        refresh();
        updateAsk();
        try {
            registerReceiver(screenOff, new android.content.IntentFilter(Intent.ACTION_SCREEN_OFF));
        } catch (Exception ignored) { }
        // one-time: proofread the words saved before mistakes were caught
        if (!prefs.ctx().getSharedPreferences("ask_history", MODE_PRIVATE).getBoolean("cleaned_v1", false)) Cleanup.run(this, null);
        // first run with backups: write the words you already have
        if (!getSharedPreferences("backup", MODE_PRIVATE).contains("uri") && !AskHistory.all(this).isEmpty()) Backup.soon(this);
    }

    /** Phone goes to standby → stop recording (no accidental hour-long recordings). */
    private final android.content.BroadcastReceiver screenOff = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context ctx, Intent i) {
            if (!recording) return;
            Diag.log("screen off → stop recording");
            h.post(() -> { if (recording) stopRecording(); });
        }
    };

    /** Keep the ask bubble right above the 3-button bubble. */
    private void dockAsk() {
        if (ask == null || bubble == null) return;
        int bw = bubble.getWidth() > 0 ? bubble.getWidth() : dp(prefs.bubbleBtnDp() + 8);
        ask.dockTo(lp.gravity, lp.x, lp.y, bw);
    }

    /** Create / remove the ask bubble to match the setting. */
    private void updateAsk() {
        if (ask != null) { ask.remove(); ask = null; }
        if (prefs.askBubble()) {
            ask = new AskBubble(this, wm, prefs, theme, this);
            ask.show();
            if (shown) dockAsk();
            followBubble();
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        // never let a bug here crash the service (Android would quietly switch the bubble off)
        try { handleEvent(e); } catch (Throwable t) { Diag.error("event", t); }
    }

    private void handleEvent(AccessibilityEvent e) {
        int type = e.getEventType();
        if (type == AccessibilityEvent.TYPE_VIEW_FOCUSED || type == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            // you just tapped into something: if it's a text box, show the bubble now — don't wait for the keyboard
            AccessibilityNodeInfo src = e.getSource();
            if (src != null) Diag.log((type == AccessibilityEvent.TYPE_VIEW_FOCUSED ? "focus " : "tap ") + e.getPackageName()
                    + " " + src.getClassName() + (src.isEditable() ? " [text box]" : "") + (recording ? " rec" : "") + (busy ? " busy" : ""));
            if (src != null && src.isEditable() && !src.isPassword() && !recording && !busy) {
                target = new TextTarget(src);
                focusGraceUntil = android.os.SystemClock.uptimeMillis() + 1500;
                h.removeCallbacks(refreshTask);
                h.removeCallbacks(hideCheck);
                setShown(true);
                h.postDelayed(refreshTask, 1550);   // re-check once the keyboard has had time to open
                return;
            }
        }
        h.removeCallbacks(refreshTask);
        h.postDelayed(refreshTask, 60);
    }

    /** Right after you tap a text box we show the bubble before the keyboard is up; don't hide it again meanwhile. */
    private long focusGraceUntil;

    @Override public void onInterrupt() { }

    @Override
    public void onDestroy() {
        removeAll();
        try { unregisterReceiver(screenOff); } catch (Exception ignored) { }
        closeMainMenu();
        if (ask != null) { ask.remove(); ask = null; }
        if (Mic.isRunning()) Mic.cancel();
        RecorderService.stop(this);
        instance = null;
        super.onDestroy();
    }

    /** The service's own mic listener, to hand the mic back after the lessons used it. */
    static Mic.Listener micListener() { return instance; }

    /** Called by the settings screen after changing bubble options. */
    static void reload() {
        FlowService s = instance;
        if (s == null) return;
        s.removeAll();
        s.buildBubble();
        s.builtSig = s.settingsSig();
        s.refresh();
        s.updateAsk();
    }

    /** What the bubbles were last built from. If settings say something else (e.g. after an update), rebuild. */
    private String builtSig;

    private String settingsSig() {
        return prefs.featDictate() + "," + prefs.featImprove() + "," + prefs.translateEnabled() + "," + prefs.bubbleSize()
                + "," + prefs.theme() + "," + prefs.bubbleLeft() + "," + prefs.askBubble();
    }

    /** Settings screen opened / resumed: make sure what's on screen matches it. */
    static void syncWithSettings() {
        FlowService s = instance;
        if (s != null) s.h.post(s.refreshTask);
    }

    private final Runnable refreshTask = () -> { try { refresh(); } catch (Throwable t) { Diag.error("refresh", t); } };

    private void refresh() {
        if (recording || busy) { Diag.log("check skipped: " + (recording ? "recording" : "busy")); return; }   // never yank the bubble away mid-dictation
        if (builtSig != null && !settingsSig().equals(builtSig)) {
            Diag.log("bubbles didn't match settings → rebuilt");
            builtSig = settingsSig();
            removeAll();
            buildBubble();
            updateAsk();
        }
        if (ask != null) ask.syncMode();
        if (ask != null && ask.typing()) {
            // typing a question to the smart bubble: no writing bubble (the box has its own mic)
            h.removeCallbacks(hideCheck);
            if (shown) { Diag.log("smart-bubble type box → hide writing bubble"); setShown(false); closePopup(); }
            return;
        }
        boolean waitingForKeyboard = android.os.SystemClock.uptimeMillis() < focusGraceUntil;
        boolean kbd = keyboardVisible();
        // the usual case (no keyboard, bubble hidden): nothing to show, so skip searching the screen and logging
        if (prefs.onlyWithKeyboard() && !kbd && !waitingForKeyboard && !shown) { missRetries = 0; return; }
        AccessibilityNodeInfo f = focusedEditable();
        // our own "type it" box for the smart bubble isn't a place for the writing bubble
        if (f != null && f.getPackageName() != null && getPackageName().contentEquals(f.getPackageName()) && ask != null && ask.typing()) f = null;
        boolean show = f != null && !f.isPassword() && (!prefs.onlyWithKeyboard() || waitingForKeyboard || kbd)
                && bubble != null && bubble.getChildCount() > 0;   // every feature switched off → no bubble
        if (f == null && kbd) {
            Diag.log("MISS? keyboard is up but no text box found — " + lastFocusInfo);
            // usually a screen still sliding in (e.g. a new app opening): look again shortly, a few times
            if (missRetries < 3) {
                missRetries++;
                h.removeCallbacks(refreshTask);
                h.postDelayed(refreshTask, missRetries == 1 ? 250 : missRetries == 2 ? 600 : 1200);
            }
        } else missRetries = 0;
        Diag.log("check: box=" + (f == null ? "none" : f.getPackageName() + "/" + f.getClassName()) + " keyboard=" + (kbd ? "up" : "down")
                + (waitingForKeyboard ? " (waiting for keyboard)" : "") + " → " + (show ? "show" : "hide")
                + " [on screen=" + (shown && attachedView == bubble) + "]");
        if (f != null && !f.isPassword()) target = new TextTarget(f);
        if (show) {
            h.removeCallbacks(hideCheck);   // a hide was pending (e.g. the box blinked out while sending): cancel it
            setShown(true);
            if (!prefs.bubbleHintShown()) { h.removeCallbacks(hintTask); h.postDelayed(hintTask, 800); }
            Remote.refresh(this);              // both rate-limited
            Updates.checkInBackground(this, a -> h.post(() -> maybeShowUpdateCard(a)));
            Updates.Available pending = Updates.pending(this);
            if (pending != null) h.postDelayed(() -> maybeShowUpdateCard(pending), 1200);
        } else if (shown) {
            h.removeCallbacks(hideCheck);
            if (prefs.onlyWithKeyboard() && !kbd && !waitingForKeyboard) {
                // the keyboard closed: that's a clear "done typing" — hide right away
                Diag.log("keyboard closed → hide now");
                setShown(false);
                closePopup();
            } else {
                // keyboard still up but the box blinked (apps clear and refocus it when you send):
                // only hide if it's still gone a moment later, so the bubble doesn't flicker
                h.postDelayed(hideCheck, 300);
            }
        }
    }

    private final Runnable hideCheck = () -> { try { hideCheckNow(); } catch (Throwable t) { Diag.error("hide", t); } };

    private void hideCheckNow() {
        if (recording || busy) return;
        if (ask != null && ask.typing()) { setShown(false); closePopup(); return; }
        AccessibilityNodeInfo f = focusedEditable();
        // our own "type it" box for the smart bubble isn't a place for the writing bubble
        if (f != null && f.getPackageName() != null && getPackageName().contentEquals(f.getPackageName()) && ask != null && ask.typing()) f = null;
        boolean waitingForKeyboard = android.os.SystemClock.uptimeMillis() < focusGraceUntil;
        boolean show = f != null && !f.isPassword() && (!prefs.onlyWithKeyboard() || waitingForKeyboard || keyboardVisible());
        Diag.log("hide check → " + (show ? "keep" : "hide"));
        if (!show) { setShown(false); closePopup(); }
    }

    /** What the last search for a text box found (for Diagnostics when the bubble doesn't show). */
    private String lastFocusInfo = "";
    private int missRetries;

    private AccessibilityNodeInfo focusedEditable() {
        lastFocusInfo = "";
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) {
                AccessibilityNodeInfo n = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
                AccessibilityNodeInfo e = editableAround(n);
                if (e != null) return e;
                lastFocusInfo = "active=" + root.getPackageName() + " focus=" + (n == null ? "none" : n.getClassName() + (n.isEditable() ? "" : " (not editable)"));
            } else lastFocusInfo = "active=unreadable";
            List<AccessibilityWindowInfo> ws = getWindows();
            for (AccessibilityWindowInfo w : ws) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo r = w.getRoot();
                if (r == null) continue;
                AccessibilityNodeInfo n = r.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
                AccessibilityNodeInfo e = editableAround(n);
                if (e != null) return e;
            }
        } catch (Exception ex) { lastFocusInfo = "error " + ex.getClass().getSimpleName(); }
        return null;
    }

    /**
     * Some apps (web pages, Jetpack Compose, React Native) put input focus on a wrapper around the real text box,
     * or on something inside it. Look a few levels up and down for the editable one.
     */
    private static AccessibilityNodeInfo editableAround(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if (n.isEditable()) return n;
        AccessibilityNodeInfo p = n.getParent();
        for (int i = 0; i < 3 && p != null; i++, p = p.getParent()) if (p.isEditable() && p.isFocused()) return p;
        return editableBelow(n, 0);
    }

    private static AccessibilityNodeInfo editableBelow(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 3) return null;
        for (int i = 0; i < Math.min(n.getChildCount(), 12); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null) continue;
            if (c.isEditable() && (c.isFocused() || c.isAccessibilityFocused() || n.isFocused())) return c;
            AccessibilityNodeInfo d = editableBelow(c, depth + 1);
            if (d != null) return d;
        }
        return null;
    }

    /** True if {@code t} is still the field that has input focus (you haven't moved to another field or app). */
    private boolean stillFocused(TextTarget t) {
        if (t == null || !t.alive()) return false;
        AccessibilityNodeInfo now = focusedEditable();
        return now != null && now.equals(t.node);
    }

    private void copyToClipboard(String s) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("YaVoz", s));
        } catch (Exception ignored) { }
    }

    private boolean keyboardVisible() {
        try {
            for (AccessibilityWindowInfo w : getWindows())
                if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return true;
        } catch (Exception ignored) { }
        return false;
    }

    // ───────── bubble UI ─────────

    private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    private DisplayMetrics screen() { return getResources().getDisplayMetrics(); }

    private Theme theme;

    private void buildBubble() {
        theme = Theme.byId(prefs.theme());
        int btn = dp(prefs.bubbleBtnDp());   // every button the same size → slim capsule
        bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setGravity(Gravity.CENTER_HORIZONTAL);
        bubble.setPadding(dp(4), dp(5), dp(4), dp(5));
        bubble.setClipChildren(false);
        bubble.setClipToPadding(false);
        GradientDrawable capsule = new GradientDrawable();
        capsule.setColor(theme.capsule);
        capsule.setCornerRadius(theme.cornerDp < 0 ? dp(40) : dp(theme.cornerDp));
        capsule.setStroke(Math.max(1, dp(1)), theme.stroke);   // same thin border as the smart bubble
        bubble.setBackground(theme.mini ? MiniFx.frost(screen().density, false, 40) : theme.matrix ? new MatrixFx.PixelDrawable(theme.capsule, theme.stroke, Math.max(1, dp(1)), dp(2.5f)) : capsule);
        bubble.setElevation(theme.mini ? 0 : dp(12));   // Mini icons: flat frosted pill, no shadow

        edit = new BubbleButton(this, BubbleButton.Kind.EDIT, theme);
        tr = new BubbleButton(this, BubbleButton.Kind.TRANSLATE, theme);
        mic = new BubbleButton(this, BubbleButton.Kind.MIC, theme);
        // only the features you switched on get a button
        java.util.List<View> on = new java.util.ArrayList<>();
        if (prefs.featImprove()) on.add(edit);
        if (prefs.translateEnabled()) on.add(tr);
        if (prefs.featDictate()) on.add(mic);
        for (int i = 0; i < on.size(); i++) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(btn, btn);
            if (i < on.size() - 1) blp.bottomMargin = dp(5);
            bubble.addView(on.get(i), blp);
        }

        // tap = action · drag = move · long-press anywhere = settings
        mic.setOnTouchListener(new Toucher(this::micTap));
        tr.setOnTouchListener(new Toucher(this::translateTap));
        edit.setOnTouchListener(new Toucher(this::editTap));
        bubble.setOnTouchListener(new Toucher(() -> { }));
        active = mic;

        lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | (prefs.bubbleLeft() ? Gravity.LEFT : Gravity.RIGHT);
        lp.x = dp(2);
        lp.y = prefs.bubbleY((int) (screen().heightPixels * 0.28f));
    }

    private android.animation.ValueAnimator slideAnim;
    /** The bubble view currently added to the window manager (null = none). */
    private View attachedView;

    /** Slides in from (and back out to) the screen edge the bubble sits on. */
    private void setShown(boolean show) {
        try {
            // (also self-heals if the bubble window got lost while we thought it was shown)
            if (show && (!shown || attachedView != bubble)) {
                if (slideAnim != null) slideAnim.cancel();
                // track attachment ourselves: after removeView the view still reports a parent for a moment
                if (attachedView != bubble) {
                    if (attachedView != null) { try { wm.removeViewImmediate(attachedView); } catch (Exception ignored) { } }
                    wm.addView(bubble, lp);
                    attachedView = bubble;
                    Diag.log("bubble added to screen");
                }
                shown = true;
                slide(true);
                if (ask != null) dockAsk();
                h.removeCallbacks(visCheck); h.postDelayed(visCheck, 600);
                if (!prefs.bubbleHintShown()) { h.removeCallbacks(hintTask); h.postDelayed(hintTask, 800); }
            } else if (!show && shown) {
                shown = false;
                closePopup();
                hideCopyChip(false);
                slide(false);
                if (ask != null) ask.undock();
            }
        } catch (Exception ex) { Diag.error("show/hide", ex); }
    }

    /** After showing: make sure the bubble really is on screen. If Android lost it, put it back. */
    private final Runnable visCheck = () -> {
        if (!shown || bubble == null) return;
        boolean attached = bubble.isAttachedToWindow();
        int vis = bubble.getWindowVisibility();
        float tx = bubble.getTranslationX();
        int[] loc = new int[2];
        try { bubble.getLocationOnScreen(loc); } catch (Exception ignored) { }
        String state = "attached=" + attached + " visible=" + (vis == View.VISIBLE) + " slide=" + (int) tx
                + " size=" + bubble.getWidth() + "x" + bubble.getHeight() + " at=" + loc[0] + "," + loc[1];
        if (!attached || vis != View.VISIBLE || Math.abs(tx) > 2 || bubble.getWidth() == 0) {
            Diag.log("BUBBLE NOT VISIBLE (" + state + ") → putting it back");
            try {
                if (slideAnim != null) slideAnim.cancel();
                if (attachedView != null) { try { wm.removeViewImmediate(attachedView); } catch (Exception ignored) { } }
                bubble.setTranslationX(0);
                wm.addView(bubble, lp);
                attachedView = bubble;
            } catch (Exception ex) { Diag.error("re-add bubble", ex); }
        } else Diag.log("bubble visible (" + state + ")");
    };

    private float offEdge() {
        float w = bubble.getWidth() > 0 ? bubble.getWidth() : dp(56);
        return (prefs.bubbleLeft() ? -1 : 1) * (w + dp(8));
    }

    private void slide(boolean in) {
        if (slideAnim != null) slideAnim.cancel();
        final View v = bubble;   // reload() may swap in a new bubble while this one slides out
        float from = in ? (bubble.getTranslationX() != 0 ? bubble.getTranslationX() : offEdge()) : bubble.getTranslationX();
        float to = in ? 0 : offEdge();
        bubble.setTranslationX(from);
        slideAnim = android.animation.ValueAnimator.ofFloat(from, to);
        slideAnim.setDuration(in ? 200 : 120);
        slideAnim.setInterpolator(in ? new android.view.animation.DecelerateInterpolator(2f) : new android.view.animation.AccelerateInterpolator(1.5f));
        slideAnim.addUpdateListener(a -> v.setTranslationX((float) a.getAnimatedValue()));
        slideAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            boolean cancelled;
            @Override public void onAnimationCancel(android.animation.Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (in || cancelled || (shown && v == bubble)) return;
                if (attachedView == v) {
                    try { wm.removeViewImmediate(v); } catch (Exception ignored) { }
                    attachedView = null;
                }
                v.setTranslationX(0);
            }
        });
        slideAnim.start();
    }

    private void removeAll() {
        hideCancel();
        closePopup();
        hideUndo();
        closeUpdateCard();
        h.removeCallbacks(hideCheck);
        stopDance();
        removeFx();
        // no animation here: the bubble is being torn down or rebuilt
        if (slideAnim != null) slideAnim.cancel();
        if (attachedView != null) { try { wm.removeViewImmediate(attachedView); } catch (Exception ignored) { } attachedView = null; }
        if (bubble != null) bubble.setTranslationX(0);
        shown = false;
    }

    /** Tap / hold / drag handling shared by both buttons. Drag moves the bubble; release snaps it to the nearest edge. */
    /** Tap / drag / long-press handling. Drag moves the bubble (snaps to the nearest edge); long-press opens settings. */
    private class Toucher implements View.OnTouchListener {
        final Runnable tap;
        float downX, downY;
        int startY, startX;
        boolean dragging, longPressed;
        final int slop = ViewConfiguration.get(FlowService.this).getScaledTouchSlop();
        final Runnable longTask = new Runnable() {
            @Override public void run() {
                longPressed = true;
                if (holdView != null) { holdView.cancelHold(); holdView = null; }
                if (prefs.haptics() && bubble != null) bubble.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                closePopup();
                showMainMenu();
            }
        };

        BubbleButton holdView;   // Mini icons: the icon that dips while held

        Toucher(Runnable tap) { this.tap = tap; }

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = e.getRawY(); startY = lp.y;
                    startX = bubbleLeftX();
                    dragging = false; longPressed = false;
                    if (snapAnim != null) snapAnim.cancel();
                    h.postDelayed(longTask, 600);
                    if (theme.mini && v instanceof BubbleButton) { holdView = (BubbleButton) v; holdView.startHold(600); }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    if (!dragging && !longPressed && (Math.abs(dy) > slop * 1.5f || Math.abs(dx) > slop * 1.5f)) {
                        dragging = true;
                        h.removeCallbacks(longTask);
                        if (holdView != null) { holdView.cancelHold(); holdView = null; }
                        closePopup();
                        hideUndo();
                        // measure from the left edge while dragging so the bubble can follow the finger anywhere
                        lp.gravity = Gravity.TOP | Gravity.LEFT;
                        lp.x = startX;
                    }
                    if (dragging) {
                        int maxY = screen().heightPixels - bubble.getHeight() - dp(24);
                        int maxX = screenWidth() - bubble.getWidth();
                        lp.y = Math.max(dp(24), Math.min(maxY, (int) (startY + dy)));
                        lp.x = Math.max(0, Math.min(maxX, (int) (startX + dx)));
                        try { wm.updateViewLayout(bubble, lp); } catch (Exception ignored) { }
                        if (shown) dockAsk();   // the ask bubble rides along, same frame
                        followBubble();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(longTask);
                    if (holdView != null) { holdView.cancelHold(); holdView = null; }
                    if (dragging) {
                        snapToEdge();
                    } else if (!longPressed && e.getActionMasked() == MotionEvent.ACTION_UP) {
                        tap.run();
                    }
                    return true;
            }
            return false;
        }
    }

    private android.animation.ValueAnimator snapAnim;

    private int screenWidth() {
        try { return wm.getCurrentWindowMetrics().getBounds().width(); }
        catch (Throwable t) { return screen().widthPixels; }
    }

    /** Current distance of the bubble's left side from the screen's left edge, whatever its gravity. */
    private int bubbleLeftX() {
        boolean right = (lp.gravity & Gravity.RIGHT) == Gravity.RIGHT;
        return right ? screenWidth() - bubble.getWidth() - lp.x : lp.x;
    }

    /** Glide to whichever side is closer, easing out, then pin to that edge. */
    private void snapToEdge() {
        int w = bubble.getWidth(), sw = screenWidth();
        boolean left = lp.x + w / 2f < sw / 2f;
        int margin = dp(2);
        int target = left ? margin : sw - w - margin;
        snapAnim = android.animation.ValueAnimator.ofInt(lp.x, target);
        snapAnim.setDuration(Math.min(320, 140 + Math.abs(target - lp.x) / 4));
        snapAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f));
        snapAnim.addUpdateListener(a -> {
            lp.x = (int) a.getAnimatedValue();
            try { wm.updateViewLayout(bubble, lp); } catch (Exception ignored) { }
            if (shown) dockAsk();
        });
        snapAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            boolean cancelled;
            @Override public void onAnimationCancel(android.animation.Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (cancelled) return;
                // pin to the edge (so it stays put if the screen size changes)
                lp.gravity = Gravity.TOP | (left ? Gravity.LEFT : Gravity.RIGHT);
                lp.x = margin;
                try { wm.updateViewLayout(bubble, lp); } catch (Exception ignored) { }
                prefs.bubblePos(lp.y, left);
                if (shown) dockAsk();
            }
        });
        snapAnim.start();
    }

    private void haptic(View v) {
        if (prefs.haptics()) v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
    }

    private void flash(BubbleButton b, BubbleButton.State s, long ms) {
        b.setState(s);
        h.postDelayed(() -> { if (b.state() == s) b.setState(BubbleButton.State.IDLE); }, ms);
    }

    private void error(String msg) {
        if (mic != null) mic.clearProgress();
        if (edit != null) edit.clearProgress();
        flash(active != null ? active : mic, BubbleButton.State.ERROR, 1400);
        Toast.makeText(this, L.t(msg), Toast.LENGTH_LONG).show();
    }

    // ───────── dictation ─────────

    private boolean holdMode;

    private void micTap() {
        if (busy) return;
        closePopup();
        if (recording) { holdMode = false; stopRecording(); }
        else { holdMode = false; startRecording(Mode.DICTATE); }
    }

    private void editTap() {
        if (busy) return;
        closePopup();
        if (recording) { holdMode = false; stopRecording(); return; }
        holdMode = false;
        startRecording(Mode.EDIT);
    }

    private void editHoldStart() { holdMode = true; startRecording(Mode.EDIT); }

    private void micHoldStart() { holdMode = true; startRecording(Mode.DICTATE); }

    private void micHoldEnd() { if (recording && holdMode) stopRecording(); holdMode = false; }

    private boolean ready() { return ready(true); }

    private boolean ready(boolean needTextBox) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            openApp();
            error("Allow the microphone in the YaVoz app");
            return false;
        }
        if (prefs.groqKey().isEmpty()) {
            openApp();
            error("Add your Groq API key in the YaVoz app");
            return false;
        }
        if (needTextBox && (target == null || !target.alive())) {
            AccessibilityNodeInfo f = focusedEditable();
            if (f == null) { error("Tap a text field first"); return false; }
            target = new TextTarget(f);
        }
        return true;
    }

    private void startRecording(Mode m) {
        if (recording || !ready(m != Mode.ASK)) return;
        mode = m;
        editSource = m == Mode.EDIT ? target.selectedOrAll() : null;
        recording = true;
        grabAudio();
        hideCopyChip(false);
        recStartedAt = android.os.SystemClock.elapsedRealtime();
        if (m != Mode.ASK || theme.arc) startFx(m == Mode.ASK && ask != null ? ask.btn : m == Mode.EDIT ? edit : mic, m == Mode.EDIT);
        triedTrampoline = false;
        askHeardAt = 0;
        active = m == Mode.ASK ? ask.btn : m == Mode.EDIT ? edit : mic;
        active.setState(m == Mode.EDIT ? BubbleButton.State.EDIT_RECORDING : BubbleButton.State.RECORDING);
        haptic(active);
        if (m == Mode.ASK) { ask.dismissCard(); ask.wake(); ask.showStrip(); h.postDelayed(askLimit, 20_000); }
        else showCancel();
        try {
            startForegroundService(new Intent(this, RecorderService.class));
        } catch (Exception e) {
            trampoline();
        }
        h.postDelayed(micCheck, 900);
    }

    /** If Android silently feeds us silence (mic blocked for "background" apps), retry through the trampoline. */
    private final Runnable micCheck = () -> {
        if (!recording || triedTrampoline) return;
        if (!Mic.isRunning() || Mic.maxAbs() == 0) {
            Mic.cancel();
            RecorderService.stop(this);
            trampoline();
        }
    };

    private void trampoline() {
        triedTrampoline = true;
        Diag.log("MIC FALLBACK: Android gave silence/blocked the mic — opening the invisible helper screen");
        try {
            Intent i = new Intent(this, TrampolineActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(i);
        } catch (Exception e) {
            onMicFailed("Android blocked the microphone");
        }
    }

    /** RecorderService couldn't get the mic. */
    void onMicBlocked() {
        if (boxRec) { boxFail("Android blocked the microphone — open YaVoz once and try again"); return; }
        if (!recording) return;
        if (!triedTrampoline) trampoline();
        else onMicFailed("Android blocked the microphone — open YaVoz once and try again");
    }

    void onMicFailed(String why) {
        if (mode == Mode.ASK && ask != null) { ask.hideStrip(); ask.dismissCard(); ask.btn.setState(BubbleButton.State.IDLE); ask.sleep(true); }
        recording = false;
        releaseAudio();
        holdMode = false;
        if (Mic.isRunning()) Mic.cancel();
        RecorderService.stop(this);
        hideCancel();
        stopDance();
        removeFx();
        error(why);
    }

    /** Ask bubble: stop by itself ~1.2 s after you stop talking. */
    private long askHeardAt;
    private final Runnable askLimit = () -> { if (recording && mode == Mode.ASK) stopRecording(); };

    @Override public void onLevel(float level) {
        if (boxRec) { if (ask != null) ask.boxLevel(level); return; }
        if (!recording) return;
        if (mode == Mode.ASK) {
            if (ask != null) ask.level(level);
            long now = android.os.SystemClock.elapsedRealtime();
            if (level > 0.18f) askHeardAt = now;
            else if (askHeardAt > 0 && now - askHeardAt > 1200) { h.post(this::stopRecording); askHeardAt = 0; }
        }
        active.setLevel(level);
        if (strip != null) strip.push(level);
        if (fx != null) fx.setLevel(level);
        fxLevel = fxLevel * 0.7f + level * 0.3f;
    }
    @Override public void onStarted() { }
    @Override public void onFailed(String why) { if (boxRec) boxFail(why); else if (recording) onMicFailed(why); }

    private void stopRecording() {
        if (!recording) return;
        recording = false;
        releaseAudio();
        h.removeCallbacks(micCheck);
        File wav = Mic.stop(getCacheDir());
        float peak = Mic.peak();
        stopDance();
        if (fx != null) fx.stopSpawning();
        Support.add(prefs, android.os.SystemClock.elapsedRealtime() - recStartedAt);
        RecorderService.stop(this);
        final BubbleButton b = active;
        haptic(b);
        if (mode == Mode.ASK) { askProcess(wav, peak); return; }
        if (wav == null || peak < 0.15f) {
            hideCancel(false, false);
            removeFxSoon();
            if (wav != null) wav.delete();
            flash(b, BubbleButton.State.ERROR, 900);
            Toast.makeText(this, L.t("No speech detected"), Toast.LENGTH_SHORT).show();
            return;
        }
        busy = true;
        b.setState(BubbleButton.State.BUSY);
        {
            // rough guess of how long it'll take: grows with how long you talked, more when the AI rewrites
            long talked = android.os.SystemClock.elapsedRealtime() - recStartedAt;
            long est = 700 + talked / 8 + (mode == Mode.EDIT || prefs.aiCleanup() ? 1200 : 0);
            if (theme.matrix && strip != null) {
                // Matrix: the strip stays and turns into a terminal readout while it works
                strip.setDoneWord(mode == Mode.EDIT ? "PATCH APPLIED" : "ACCESS GRANTED");
                strip.setStatus(mode == Mode.EDIT ? "PATCHING" : "DECRYPTING");
                strip.startProgress(est);
            } else if (theme.mini && strip != null) strip.startProgress(est);   // Mini icons: the line stays, a green dash slides along it
            else hideCancel();
            if (b != null) b.startProgress(est);
        }
        final TextTarget t = target;
        final Mode m = mode;
        final String source = editSource;
        final int my = ++job;
        io.execute(() -> {
            try {
                String raw = Groq.transcribe(prefs, wav);
                if (my != job) return;
                if (raw.isEmpty()) { h.post(() -> { if (my != job) return; busy = false; hideCancel(false, false); removeFxSoon(); error("No speech detected"); }); return; }
                final String snip = m == Mode.EDIT ? null : Snippets.exact(prefs, raw);
                final String out = snip != null ? snip
                        : m == Mode.EDIT ? Vocabulary.apply(prefs, Groq.voiceEdit(prefs, raw, source))
                        : Snippets.inline(prefs, Vocabulary.apply(prefs,
                                prefs.aiCleanup() ? Groq.cleanup(prefs, Vocabulary.apply(prefs, raw)) : Vocabulary.apply(prefs, raw)));
                h.post(() -> {
                    if (my != job) return;   // cancelled with ✕
                    busy = false;
                    boolean ok;
                    if (!stillFocused(t)) {
                        // you switched field or app while it was transcribing: don't touch that field, hand you the text instead
                        hideCancel(false, false);
                        copyToClipboard(out);
                        removeFxSoon();
                        error("Field changed — text is on your clipboard");
                        refresh();
                        return;
                    }
                    if (m == Mode.EDIT) {
                        rememberUndo(t);
                        ok = replaceWithRetry(t, out);
                        if (ok) { showUndo(); showChangeChip(Groq.lastChange); }
                    } else { rememberUndo(t); ok = t.insert(this, out); }
                    hideCancel(false, ok);
                    if (ok && fx != null) { fx.burst(); fx.setOnIdle(this::removeFx); }
                    else removeFxSoon();
                    if (b != null) { if (ok) b.finishProgress(); else b.clearProgress(); }
                    if (ok) flash(b, BubbleButton.State.DONE, 700);
                    else error("This app didn't accept the text — it's on your clipboard");
                    if (m == Mode.DICTATE) { rememberSaid(out); h.postDelayed(() -> showCopyChip(out), 260); }
                    refresh();
                });
            } catch (Exception e) {
                h.post(() -> { if (my != job) return; busy = false; hideCancel(false, false); removeFxSoon(); error(e.getMessage() == null ? "Something went wrong" : e.getMessage()); refresh(); });
            } finally {
                wav.delete();
            }
        });
    }

    /**
     * Put rewritten / translated text back. Apps like WhatsApp refresh their box while the AI works, so the
     * box we remembered can go stale: if it's refused, find the box again and retry, then paste over it.
     */
    private boolean replaceWithRetry(TextTarget t, String out) {
        if (t.replaceSelectedOrAll(this, out)) return true;
        // a paste can report "failed" and still go through a moment later: look before trying again
        if (landed(t, out)) { Diag.log("replace: said no, but it's there — not pasting again"); return true; }
        Diag.log("replace refused — looking for the text box again");
        AccessibilityNodeInfo f = focusedEditable();
        if (f != null) {
            TextTarget fresh = new TextTarget(f);
            if (fresh.replaceSelectedOrAll(this, out)) { target = fresh; return true; }
            if (landed(fresh, out)) { target = fresh; return true; }
            if (fresh.pasteOverSelectionOrAll(this, out)) { target = fresh; Diag.log("replace: pasted (backup)"); return true; }
            if (landed(fresh, out)) { target = fresh; return true; }
        }
        if (landed(t, out)) return true;
        boolean ok = t.pasteOverSelectionOrAll(this, out);
        Diag.log("replace: last-chance paste " + (ok ? "worked" : "failed"));
        return ok;
    }

    /** Wait up to ~0.5 s for the box to show {@code out}. */
    private boolean landed(TextTarget t, String out) {
        for (int i = 0; i < 6; i++) {
            if (t.has(out)) return true;
            android.os.SystemClock.sleep(80);
        }
        return t.has(out);
    }

    // ───────── pause music / videos while you talk ─────────

    private android.media.AudioFocusRequest focusReq;

    private void grabAudio() {
        if (!prefs.pauseMedia() || focusReq != null) return;
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            focusReq = new android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setOnAudioFocusChangeListener(f -> { })
                    .build();
            am.requestAudioFocus(focusReq);
        } catch (Exception e) { focusReq = null; }
    }

    /** Hand the audio back so the video / song can carry on. */
    private void releaseAudio() {
        if (focusReq == null) return;
        try { ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocusRequest(focusReq); } catch (Exception ignored) { }
        focusReq = null;
    }

    // ───────── ask bubble ─────────

    // The answer on the card is only kept if you tap "Add to My List".
    private int pendingJob = -1;
    private String pendingQ, pendingA, pendingCtx, pendingLang;
    private boolean pendingSaved;

    private synchronized void setPending(int my, String q, String a, String ctx, String lang) {
        if (pendingJob != my) { pendingJob = my; pendingSaved = false; }
        boolean changed = pendingSaved && (!a.equals(pendingA) || !ctx.equals(pendingCtx));
        if (changed) AskHistory.deleteNewest(this, pendingQ, pendingA);
        pendingQ = q; pendingA = a; pendingCtx = ctx; pendingLang = lang;
        if (changed) AskHistory.save(this, q, a, ctx, true, lang);   // examples arrived after you added it: keep them too
    }

    @Override public synchronized boolean askSave(boolean add) {
        if (pendingJob != job || pendingQ == null) return false;
        if (add && !pendingSaved) { AskHistory.save(this, pendingQ, pendingA, pendingCtx, true, pendingLang); pendingSaved = true; }
        else if (!add && pendingSaved) { AskHistory.deleteNewest(this, pendingQ, pendingA); pendingSaved = false; }
        return pendingSaved;
    }

    /**
     * Throw the recording away with the quick "discarded" animation, then run {@code next}.
     * The mic stops right away; only what's on screen takes ~¼ s.
     */
    private void askDiscardThen(Runnable next) { askDiscardThen(next, true); }

    private void askDiscardThen(Runnable next, boolean sleepAsk) {
        boolean live = mode == Mode.ASK && (recording || busy) && ask != null;
        if (!live) { if (next != null) next.run(); return; }
        ask.discardThen(next);   // detaches the strip first, so cancelDictation() doesn't yank it; next runs after this
        cancelDictation(sleepAsk);
    }

    /** "Type it": stop listening and let you type the question instead. */
    @Override public void askTypeInstead() {
        askDiscardThen(() -> {
            if (ask != null) ask.showTypeBox();
            h.post(refreshTask);   // hide the writing bubble while the box is up
        }, false);
    }

    /** School button under the waveform: stop listening, open the lessons. */
    @Override public void askOpenLessons() {
        askDiscardThen(() -> {
            if (ask != null) { ask.hideStrip(); ask.sleep(true); }
            try {
                startActivity(new Intent(this, ReviewActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            } catch (Exception e) { Diag.error("open lessons", e); }
        });
    }

    // ───────── mic inside the "type it" box ─────────
    private boolean boxRec;
    private int boxJob;

    @Override public void askBoxMic() {
        if (ask == null || !ask.typing()) return;
        if (boxRec) { boxStop(); return; }
        if (recording || busy || !ready(false)) return;
        boxRec = true;
        boxStartedAt = android.os.SystemClock.elapsedRealtime();
        grabAudio();
        ask.paintBoxMic(AskBubble.BOX_REC);
        if (prefs.haptics() && bubble != null) bubble.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        try { startForegroundService(new Intent(this, RecorderService.class)); }
        catch (Exception e) { boxFail("Android blocked the microphone"); }
    }

    private void boxStop() {
        boxRec = false;
        releaseAudio();
        File wav = Mic.stop(getCacheDir());
        Support.add(prefs, android.os.SystemClock.elapsedRealtime() - boxStartedAt);
        float peak = Mic.peak();
        RecorderService.stop(this);
        if (wav == null || peak < 0.15f) {
            if (wav != null) wav.delete();
            if (ask != null) ask.paintBoxMic(AskBubble.BOX_IDLE);
            Toast.makeText(this, L.t("No speech detected"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (ask != null) ask.paintBoxMic(AskBubble.BOX_BUSY);
        final int my = ++boxJob;
        io.execute(() -> {
            try {
                String t = Vocabulary.apply(prefs, Groq.transcribe(prefs, wav)).trim();
                h.post(() -> {
                    if (my != boxJob || ask == null) return;
                    ask.paintBoxMic(AskBubble.BOX_IDLE);
                    if (t.isEmpty()) Toast.makeText(this, L.t("No speech detected"), Toast.LENGTH_SHORT).show();
                    else ask.boxInsert(t);
                });
            } catch (Exception e) {
                h.post(() -> { if (my == boxJob) boxFail(e.getMessage() == null ? "Something went wrong" : e.getMessage()); });
            } finally { wav.delete(); }
        });
    }

    private void boxFail(String why) {
        boxQuiet();
        if (ask != null) ask.paintBoxMic(AskBubble.BOX_IDLE);
        Toast.makeText(this, L.t(why), Toast.LENGTH_LONG).show();
    }

    /** Stop the box mic without keeping anything. */
    private void boxQuiet() {
        boxJob++;
        if (!boxRec) return;
        boxRec = false;
        releaseAudio();
        if (Mic.isRunning()) Mic.cancel();
        RecorderService.stop(this);
    }

    @Override public void askBoxClosed() {
        boxQuiet();
        h.post(refreshTask);   // the writing bubble can come back
    }

    @Override public void askText(String q) {
        final AskBubble a = ask;
        if (a == null || q == null || q.trim().isEmpty() || busy) return;
        busy = true;
        a.btn.setState(BubbleButton.State.BUSY);
        a.showCard(q);
        final int my = ++job;
        io.execute(() -> askAnswer(a, q.trim(), my, android.os.SystemClock.elapsedRealtime()));
    }

    @Override public void askCancel() { askDiscardThen(null); }

    @Override public void askTap() {
        if (ask == null) return;
        if (recording && mode == Mode.ASK) { stopRecording(); return; }
        if (busy || recording) return;
        ask.dismissCard();   // a new question replaces the last answer
        startRecording(Mode.ASK);
    }

    private void askProcess(File wav, float peak) {
        h.removeCallbacks(askLimit);
        final AskBubble a = ask;
        if (a == null) { if (wav != null) wav.delete(); return; }
        if (wav == null || peak < 0.15f) {
            if (wav != null) wav.delete();
            a.btn.setState(BubbleButton.State.IDLE);
            a.hideStrip();
            removeFxSoon();
            android.widget.Toast.makeText(this, L.t("No speech detected"), android.widget.Toast.LENGTH_SHORT).show();
            a.sleep(true);
            active = mic;
            return;
        }
        busy = true;
        a.btn.setState(BubbleButton.State.BUSY);
        a.showCard("…");
        final int my = ++job;
        io.execute(() -> {
            try {
                long t0 = android.os.SystemClock.elapsedRealtime();
                String q = Groq.transcribe(prefs, wav);
                if (my != job) return;
                if (q.trim().isEmpty()) throw new Groq.GroqException(L.t("No speech detected"));
                h.post(() -> { if (my == job) a.setQuestion(q); });
                askAnswer(a, q, my, t0);
            } catch (Exception e) {
                askFailed(a, my, e);
            } finally {
                wav.delete();
            }
        });
    }

    private void askFailed(AskBubble a, int my, Exception e) {
        h.post(() -> {
            if (my != job) return;
            busy = false;
            removeFxSoon();
            a.btn.setState(BubbleButton.State.IDLE);
            a.setError(e.getMessage() == null ? L.t("Something went wrong") : L.t(e.getMessage()));
            a.sleep(true);
            active = mic;
            refresh();
        });
    }

    /** Spoken or typed: get the answer, show it, and get it ready to add to My List. Runs off the main thread. */
    private void askAnswer(AskBubble a, String q, int my, long t0) {
        try {
            Groq.Quick r = Groq.askQuick(prefs, q);
            if (my != job) return;
            if (!r.error.isEmpty()) {   // a real mistake in your Spanish → it becomes a grammar note
                String said = r.error, fix = "", why = "";
                int arrow = said.indexOf("=>"), dc = said.indexOf("::");
                if (dc > 0) { why = said.substring(dc + 2).trim(); said = said.substring(0, dc); }
                if (arrow > 0) { fix = said.substring(arrow + 2).trim(); said = said.substring(0, arrow).trim(); }
                if (!fix.isEmpty() && !fix.equalsIgnoreCase(said)) Learn.addMistake(this, said, fix, why);
            }
            Diag.log("ask: answered in " + (android.os.SystemClock.elapsedRealtime() - t0) + " ms" + (r.translation ? " (translation)" : ""));
            final String stdLine = r.standard.isEmpty() ? "" : "= " + r.standard + "\n";
            // a clean pair ("carrots" → "zanahorias"), not the whole spoken question
            final String saveQ = r.translation && !r.source.isEmpty() ? r.source : q;
            if (r.translation) setPending(my, saveQ, r.text, stdLine, r.lang);
            h.post(() -> {
                if (my != job) return;
                busy = false;
                a.setAnswer(r.text, r.lang, r.translation, r.standard);
                if (fx != null) { fx.burst(); fx.setOnIdle(this::removeFx); }
                a.canSave(r.translation);
                if (r.translation) a.contextLoading();
                flash(a.btn, BubbleButton.State.DONE, 600);
                a.sleep(true);
                active = mic;
                refresh();
            });
            if (r.translation) {
                String ctx = null;
                try { ctx = Groq.askContext(prefs, q, r); } catch (Exception ce) { Diag.log("ask context: " + ce.getMessage()); }
                // the second look found a mistake in the answer? show (and keep) the corrected one
                String fixedA = r.text;
                if (ctx != null) for (String ln : ctx.split("\n"))
                    if (ln.trim().toUpperCase(java.util.Locale.ROOT).startsWith("FIX:")) { String f2 = ln.trim().substring(4).trim(); if (!f2.isEmpty()) fixedA = f2; }
                final String fc = ctx, fa = fixedA;
                h.post(() -> { if (my == job) { a.setContext(fc); if (!fa.equals(r.text)) a.setAnswer(fa, r.lang, true, r.standard); } });
                if (fc != null || !fa.equals(r.text)) setPending(my, saveQ, fa, stdLine + (fc == null ? "" : fc), r.lang);
            }
        } catch (Exception e) {
            askFailed(a, my, e);
        }
    }

    // ───────── ✕ cancel ─────────

    /** Throw away the current dictation (while recording or while it's being transcribed). */
    private void cancelDictation() { cancelDictation(true); }

    /** @param sleepAsk tuck the smart bubble away afterwards (not when the type box is about to open). */
    private void cancelDictation(boolean sleepAsk) {
        job++;
        if (mic != null) mic.clearProgress();
        if (edit != null) edit.clearProgress();
        stopDance();
        removeFx();
        h.removeCallbacks(micCheck);
        if (recording) {
            recording = false;
            releaseAudio();
            holdMode = false;
            Mic.cancel();
            RecorderService.stop(this);
        }
        busy = false;
        if (active != null) active.setState(BubbleButton.State.IDLE);
        if (mode == Mode.ASK && ask != null) { ask.hideStrip(); ask.dismissCard(); if (sleepAsk) ask.sleep(true); active = mic; }
        hideCancel(true);   // no vibration: the red-line animation says it was thrown away
        refresh();
    }

    private RecordingStrip strip;

    // ───────── theme effects (Bubblegum hearts) ─────────

    private HeartFx fx;
    private float fxLevel;

    private boolean fxAllowed() {
        if (!theme.hearts && !theme.matrix && !theme.arc) return false;   // Bubblegum hearts, Matrix code rain, Arc reactor sonar
        try {   // "Remove animations" (accessibility) or animations off in developer options → keep it calm
            if (android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return false;
        } catch (Exception ignored) { }
        return true;
    }

    /** Rough screen bounds of the text field we're writing into (for the Arc reactor lock), or null. */
    private android.graphics.Rect fieldBounds() {
        try {
            if (target == null || target.node == null) return null;
            android.graphics.Rect r = new android.graphics.Rect();
            target.node.getBoundsInScreen(r);
            return r.isEmpty() ? null : r;
        } catch (Exception e) { return null; }
    }

    /** anchor: the button the effect comes out of. lockText: Arc reactor also locks onto the text field (Voice edit). */
    private void startFx(View anchor, boolean lockText) {
        removeFx();
        if (!fxAllowed()) return;
        boolean saver = ((android.os.PowerManager) getSystemService(POWER_SERVICE)).isPowerSaveMode();
        boolean full = prefs.effectsFull() && theme.fullFx && !saver;
        if (theme.arc && !full) return;   // Arc reactor: sonar only as a full-screen effect; off = calm, no overlay at all
        HeartFx f = theme.matrix ? new MatrixRainFx(this, full) : theme.arc ? new ArcSonarFx(this, full) : new HeartFx(this, full);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        try {
            wm.addView(f, p);
            fx = f;
            if (anchor == null) anchor = active != null ? active : mic;
            int[] l = new int[2];
            anchor.getLocationOnScreen(l);
            f.setOrigin(l[0] + anchor.getWidth() / 2f, l[1] + anchor.getHeight() / 2f);
            f.start();
            if (lockText && f instanceof ArcSonarFx) ((ArcSonarFx) f).lockField(fieldBounds(), 600);
            if (f instanceof MatrixRainFx && bubble != null) {
                // the dark veil and the rain leave the writing bubble clear, so it stays readable on top
                int[] b = new int[2];
                bubble.getLocationOnScreen(b);
                ((MatrixRainFx) f).keepClear(new android.graphics.RectF(b[0] - dp(4), b[1] - dp(4), b[0] + bubble.getWidth() + dp(4), b[1] + bubble.getHeight() + dp(4)));
            }
            if (theme.hearts) startDance();   // only Bubblegum dances
        } catch (Exception e) { Diag.error("hearts", e); fx = null; }
    }

    private void removeFx() {
        if (fx == null) return;
        try { wm.removeView(fx); } catch (Exception ignored) { }
        fx = null;
    }

    private void removeFxSoon() {
        final HeartFx f = fx;
        if (f == null) return;
        f.stopSpawning();
        f.setOnIdle(() -> { if (fx == f) removeFx(); });
    }

    /** While recording with Bubblegum hearts: the bubble bobs and sways, the button pumps with your voice. */
    private final Runnable dance = new Runnable() {
        @Override public void run() {
            if (!recording || fx == null || bubble == null) return;
            float t = android.os.SystemClock.uptimeMillis() / 1000f;
            bubble.setTranslationY((float) Math.sin(t * 3.2) * dp(4));
            bubble.setRotation((float) Math.sin(t * 2.3) * 3.5f);
            if (active != null) {
                float s = 1f + fxLevel * 0.22f;
                active.setScaleX(s);
                active.setScaleY(s);
                active.setRotation((float) Math.sin(t * 6) * 10f * fxLevel);
            }
            h.postDelayed(this, 16);
        }
    };

    private void startDance() { h.removeCallbacks(dance); h.post(dance); }

    private void stopDance() {
        h.removeCallbacks(dance);
        if (bubble != null) { bubble.animate().translationY(0).rotation(0).setDuration(180).start(); }
        for (View v : new View[]{mic, edit}) {
            if (v != null) v.animate().scaleX(1).scaleY(1).rotation(0).setDuration(180).start();
        }
    }

    /** The live-voice strip (waveform / Matrix glyphs + timer + ✕) beside the bubble. */
    private void showCancel() {
        hideCancel();
        RecordingStrip st = new RecordingStrip(this, theme, this::cancelDictation);
        st.setMiniScale(prefs.bubbleBtnDp() / 40f);
        st.setElevation(dp(10));
        // same height as a bubble button → the ✕ is exactly the size of the stop circle
        int hgt = dp(prefs.bubbleBtnDp()) + RecordingStrip.extraHeight(theme, getResources().getDisplayMetrics().density);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(dp(STRIP_W), hgt,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = lp.gravity;
        p.x = lp.x + (bubble.getWidth() > 0 ? bubble.getWidth() : dp(52)) + dp(6);
        // centre the strip on the button you're using (mic, or ✨ for voice edits) — every theme
        final View anchor = active != null ? active : mic;
        p.y = lp.y + anchorCenterInBubble(anchor) - hgt / 2;
        final WindowManager.LayoutParams fp = p;
        stripLp = p; stripAnchor = anchor;
        try { wm.addView(st, p); strip = st; cancelChip = st; } catch (Exception ignored) { }
        // grow out of the button, from the bubble's side
        boolean bubbleRight = (lp.gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.RIGHT;
        st.setSide(bubbleRight);   // Mini icons: the wave starts by the icon, the × sits at the far end
        st.setPivotX(bubbleRight ? p.width : 0);
        st.setPivotY(hgt / 2f);
        st.setScaleX(0.15f); st.setAlpha(0f);
        st.animate().scaleX(1f).alpha(1f).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        // once drawn, measure where both really are on screen and nudge the strip so the centres match
        st.post(() -> {
            if (cancelChip != st || !st.isAttachedToWindow() || !anchor.isAttachedToWindow()) return;
            int[] a = new int[2], b = new int[2];
            anchor.getLocationOnScreen(a);
            st.getLocationOnScreen(b);
            int off = (a[1] + anchor.getHeight() / 2) - (b[1] + st.getHeight() / 2);
            if (Math.abs(off) > 1) {
                fp.y += off;
                try { wm.updateViewLayout(st, fp); } catch (Exception ignored) { }
            }
        });
    }

    /** Vertical centre of a bubble button, measured from the top of the bubble window. */
    private int anchorCenterInBubble(View v) {
        if (v.getHeight() == 0) return dp(130);
        int y = v.getHeight() / 2;
        View cur = v;
        while (cur != null && cur != bubble) {
            y += cur.getTop();
            cur = cur.getParent() instanceof View ? (View) cur.getParent() : null;
        }
        return y;
    }

    /** Every waveform strip (dictation and smart bubble) has exactly this width. */
    static final int STRIP_W = 140;
    private WindowManager.LayoutParams stripLp;
    private View stripAnchor;

    /** While you drag the bubble, the waveform strip (and copy chip) move with it. */
    private void followBubble() {
        if (bubble == null) return;
        int bw = bubble.getWidth() > 0 ? bubble.getWidth() : dp(52);
        int sw = getResources().getDisplayMetrics().widthPixels;
        // where the bubble really is (from the left edge), whichever side it's anchored to
        boolean anchoredRight = (lp.gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.RIGHT;
        int left = anchoredRight ? sw - lp.x - bw : lp.x;
        boolean onRightHalf = left + bw / 2 > sw / 2;
        if (cancelChip != null && stripLp != null && stripAnchor != null) place(cancelChip, stripLp, left, bw, onRightHalf, anchorCenterInBubble(stripAnchor));
        if (copyChip != null && copyLp != null) place(copyChip, copyLp, left, bw, onRightHalf, anchorCenterInBubble(mic));
        if (undoMini != null && undoMiniLp != null) place(undoMini, undoMiniLp, left, bw, onRightHalf, anchorCenterInBubble(mic) - copyLp.height - dp(6));
    }

    /** Put a side window on the inner side of the bubble, centred on one of its buttons. */
    private void place(View v, WindowManager.LayoutParams p, int bubbleLeft, int bw, boolean bubbleOnRight, int centerY) {
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = bubbleOnRight ? bubbleLeft - p.width - dp(6) : bubbleLeft + bw + dp(6);
        p.y = lp.y + centerY - p.height / 2;
        try { wm.updateViewLayout(v, p); } catch (Exception ignored) { }
    }

    private void hideCancel() { hideCancel(false); }

    private void hideCancel(boolean discarded) { hideCancel(discarded, null); }

    /**
     * @param discarded thrown away (✕): flatten into the red line first, instead of finishing the green outline.
     * @param ok Matrix only: true → the readout says ACCESS GRANTED, false → SIGNAL LOST (held a moment); null → just tuck away.
     */
    private void hideCancel(boolean discarded, Boolean ok) {
        strip = null;
        if (cancelChip == null) return;
        final View v = cancelChip;
        cancelChip = null;
        // kept: finish the green outline, then tuck back into the button. Discarded: red line, then tuck back.
        long delay = 0;
        if (v instanceof RecordingStrip) {
            RecordingStrip rs = (RecordingStrip) v;
            if (discarded) { rs.discard(); delay = 90; }
            else if (theme.matrix && ok != null) {
                if (ok) { rs.finishProgress(); rs.granted(); } else rs.fail();
                delay = 650;   // long enough to read ACCESS GRANTED / SIGNAL LOST
            }
            else { rs.finishProgress(); delay = 160; }
        }
        v.animate().cancel();
        v.animate().setStartDelay(delay).scaleX(discarded ? 0.06f : 0.15f).alpha(0f).setDuration(150)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> { try { wm.removeView(v); } catch (Exception ignored) { } })
                .start();
    }

    // ───────── copy chip: the last thing you said, for 5 seconds ─────────

    private View copyChip, undoMini;
    private WindowManager.LayoutParams copyLp, undoMiniLp;
    private final Runnable copyFade = () -> hideCopyChip(true);

    private void showCopyChip(String said) {
        hideCopyChip(false);
        if (said == null || said.trim().isEmpty() || bubble == null || !shown) return;
        View chip = new View(this) {
            final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas cv) {
                float w = getWidth(), hh = getHeight(), d = getResources().getDisplayMetrics().density;
                pt.setStyle(android.graphics.Paint.Style.FILL);
                pt.setColor(0xFF1E1E28);   // solid, easy to see on any background
                cv.drawCircle(w / 2, hh / 2, Math.min(w, hh) / 2, pt);
                pt.setStyle(android.graphics.Paint.Style.STROKE);
                pt.setStrokeWidth(1f * d);
                pt.setColor(0xB3FFFFFF);
                cv.drawCircle(w / 2, hh / 2, Math.min(w, hh) / 2 - 0.5f * d, pt);
                pt.setStyle(android.graphics.Paint.Style.FILL);
                pt.setStyle(android.graphics.Paint.Style.STROKE);
                pt.setStrokeWidth(1.6f * d);
                pt.setColor(0xFF4ADE80);   // green
                float s = 7f * d, cx = w / 2, cy = hh / 2;
                cv.drawRoundRect(new RectF(cx - s * 0.55f, cy - s * 0.35f, cx + s * 0.75f, cy + s * 0.95f), 2 * d, 2 * d, pt);
                pt.setColor(0xAA4ADE80);
                cv.drawRoundRect(new RectF(cx - s * 0.95f, cy - s * 0.95f, cx + s * 0.35f, cy + s * 0.35f), 2 * d, 2 * d, pt);
            }
        };
        chip.setOnClickListener(v -> {
            copyToClipboard(said);
            haptic(v);
            android.widget.Toast.makeText(this, L.t("Copied"), android.widget.Toast.LENGTH_SHORT).show();
            hideCopyChip(true);
        });
        int sz = dp(32);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(sz, sz,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = lp.gravity;
        p.x = lp.x + (bubble.getWidth() > 0 ? bubble.getWidth() : dp(52)) + dp(6);   // beside the mic, on the inner side
        p.y = lp.y + anchorCenterInBubble(mic) - sz / 2;
        chip.setAlpha(0f);
        try { wm.addView(chip, p); copyChip = chip; } catch (Exception ignored) { return; }
        // undo, right above it
        View un = new View(this) {
            final android.graphics.drawable.Drawable ic = Icons.get(FlowService.this, R.drawable.ic_undo, 18, 0xFFFFFFFF);
            final android.graphics.Paint bgp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas cv) {
                bgp.setStyle(android.graphics.Paint.Style.FILL);
                bgp.setColor(0xFF1E1E28);
                cv.drawCircle(getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / 2f, bgp);
                bgp.setStyle(android.graphics.Paint.Style.STROKE);
                bgp.setStrokeWidth(dp(1));
                bgp.setColor(0xB3FFFFFF);
                cv.drawCircle(getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / 2f - dp(1) / 2f, bgp);
                int s2 = dp(18), l = (getWidth() - s2) / 2, t2 = (getHeight() - s2) / 2;
                ic.setBounds(l, t2, l + s2, t2 + s2);
                ic.draw(cv);
            }
        };
        un.setOnClickListener(v -> {
            haptic(v);
            if (undoText != null && undoTarget != null && stillFocused(undoTarget)) undoTarget.setText(undoText, undoText.length());
            hideCopyChip(true);
        });
        WindowManager.LayoutParams up = new WindowManager.LayoutParams(sz, sz,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        up.gravity = p.gravity;
        up.x = p.x;
        up.y = p.y - sz - dp(6);
        un.setAlpha(0f);
        try { wm.addView(un, up); undoMini = un; undoMiniLp = up; un.animate().alpha(1f).setDuration(160).start(); } catch (Exception ignored) { }
        chip.animate().alpha(1f).setDuration(160).start();
        copyLp = p;
        h.postDelayed(copyFade, 4000);
    }

    private void hideCopyChip(boolean fade) {
        h.removeCallbacks(copyFade);
        if (undoMini != null) {
            final View u = undoMini;
            undoMini = null;
            if (!fade) { try { wm.removeView(u); } catch (Exception ignored) { } }
            else u.animate().alpha(0f).setDuration(450).withEndAction(() -> { try { wm.removeView(u); } catch (Exception ignored) { } }).start();
        }
        if (copyChip == null) return;
        final View v = copyChip;
        copyChip = null;
        if (!fade) { try { wm.removeView(v); } catch (Exception ignored) { } return; }
        v.animate().alpha(0f).setDuration(450)
                .withEndAction(() -> { try { wm.removeView(v); } catch (Exception ignored) { } }).start();
    }

    // ───────── translate menu ─────────

    private void translateTap() {
        if (busy || recording) return;
        if (popup != null) { closePopup(); return; }
        if (System.currentTimeMillis() - popupClosedAt < 350) return;   // this tap just closed it (outside-touch)
        if (!ready()) return;
        haptic(tr);
        // leave out the language you're typing in (on-device detection, only when it's confident)
        final String text = target == null ? "" : String.valueOf(target.selectedOrAll());
        io.execute(() -> {
            String base = detectLanguage(text);
            h.post(() -> { typedBase = base; showMenu(false); });
        });
    }

    /** The box's language ("en", "es"…) or null if unsure / too short. */
    private String typedBase;

    private String detectLanguage(String text) {
        try {
            String t = text == null ? "" : text.trim();
            if (t.length() < 12) return null;
            android.view.textclassifier.TextClassificationManager tcm = getSystemService(android.view.textclassifier.TextClassificationManager.class);
            if (tcm == null) return null;
            android.view.textclassifier.TextLanguage tl = tcm.getTextClassifier().detectLanguage(
                    new android.view.textclassifier.TextLanguage.Request.Builder(t.length() > 600 ? t.substring(0, 600) : t).build());
            if (tl.getLocaleHypothesisCount() == 0) return null;
            android.icu.util.ULocale loc = tl.getLocale(0);
            float conf = tl.getConfidenceScore(loc);
            Diag.log("typed language: " + loc.getLanguage() + " (" + Math.round(conf * 100) + "%)");
            return conf >= 0.7f ? loc.getLanguage() : null;
        } catch (Throwable e) { return null; }
    }

    private void showMenu(boolean all) {
        closePopup();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(8), dp(7), dp(8), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(28, 28, 34));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0xB3FFFFFF);   // thin white border on pop-ups
        card.setBackground(theme.matrix ? new MatrixFx.PixelDrawable(0xF6000800, 0xD200FF41, dp(1.5f), dp(3)) : bg);
        card.setElevation(dp(10));

        TextView title = new TextView(this);
        title.setText(theme.matrix ? "> SELECT TARGET_" : all ? "All languages" : "Translate to");
        boolean stack = !all;                  // quick menu: one vertical column in every theme (no 2×2 grid)
        title.setTextColor(theme.matrix ? MatrixFx.DIM : Color.argb(170, 255, 255, 255));
        if (theme.matrix) title.setTypeface(Typeface.MONOSPACE);
        title.setTextSize(11);
        title.setPadding(dp(4), 0, 0, dp(4));
        if (!(stack && theme.mini)) card.addView(title);   // Mini icons: no title

        if (all) {
            ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            for (Langs.Lang l : Langs.ALL) list.addView(tile(theme.matrix || theme.mini ? l.label : l.chip(), () -> translate(l)), full());
            sv.addView(list);
            card.addView(sv, new LinearLayout.LayoutParams(dp(192), Math.min(dp(340), (int) (screen().heightPixels * 0.45f))));
        } else {
            LinearLayout row = null;
            int n = 0;
            java.util.List<String> ids = new java.util.ArrayList<>(java.util.Arrays.asList(prefs.quickLangs()));
            java.util.List<String> keep = new java.util.ArrayList<>();
            for (String id : ids) if (typedBase == null || !id.split("-")[0].equals(typedBase)) keep.add(id);
            if (!keep.isEmpty()) ids = keep;   // never leave the menu empty
            for (String id : ids) {
                Langs.Lang l = Langs.byId(id);
                if (l == null) continue;
                if (stack) { card.addView(tile(theme.matrix || theme.mini ? matrixName(l, ids) : l.flag + "  " + shortName(l), () -> translate(l)), slim()); n++; continue; }
                if (n % 2 == 0) { row = new LinearLayout(this); card.addView(row); }
                row.addView(tile(theme.matrix ? matrixName(l, ids) : theme.mini ? shortName(l) : l.flag + "  " + shortName(l), () -> translate(l)), half());
                n++;
            }
            // "Other" is just one more tile in the grid
            TextView other = tile(L.t("Other"), () -> showMenu(true));
            if (stack) { if (!theme.mini) Icons.lead(other, R.drawable.ic_globe, 16); card.addView(other, slim()); }   // Mini icons: names only, no globe
            else {
                if (n % 2 == 0) { row = new LinearLayout(this); card.addView(row); }
                if (!theme.mini) Icons.lead(other, R.drawable.ic_globe, 16);
                row.addView(other, half());
            }
        }

        FrameLayout root = new FrameLayout(this);
        root.addView(card);
        root.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { closePopup(); return true; }
            return false;
        });

        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        p.gravity = lp.gravity;
        p.x = lp.x + (bubble.getWidth() > 0 ? bubble.getWidth() : dp(70)) + dp(4);
        p.y = Math.max(dp(24), lp.y - dp(10));
        p.windowAnimations = 0;   // no slow fade: gone the moment you pick
        try { wm.addView(root, p); popup = root; } catch (Exception ignored) { }
    }

    /** Matrix: no flag emojis — plain name, plus the region code when two quick tiles would read the same ("Español CO"). */
    private static String matrixName(Langs.Lang l, java.util.List<String> ids) {
        String n = shortName(l);
        int same = 0;
        for (String id : ids) { Langs.Lang o = Langs.byId(id); if (o != null && shortName(o).equals(n)) same++; }
        String[] p = l.id.split("-");
        return same > 1 && p.length > 1 ? n + " " + p[1].toUpperCase(java.util.Locale.ROOT) : n;
    }

    private static String shortName(Langs.Lang l) {
        // "Español (Colombia)" → "Español" on the quick tiles (the flag already says Colombia)
        int i = l.label.indexOf(" (");
        return i > 0 ? l.label.substring(0, i) : l.label;
    }

    private LinearLayout.LayoutParams half() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(92), dp(36));
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        return p;
    }

    /** Quick Translate menu: one narrow column of languages (every theme). */
    private LinearLayout.LayoutParams slim() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(132), dp(34));
        p.setMargins(dp(2), dp(1), dp(2), dp(1));
        return p;
    }

    private LinearLayout.LayoutParams full() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(188), dp(38));
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        return p;
    }

    private TextView tile(String label, Runnable onTap) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(9), 0, dp(6), 0);
        t.setSingleLine(true);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.rgb(48, 48, 58));
        g.setCornerRadius(dp(12));
        final MatrixFx.PixelDrawable pg = theme.matrix ? new MatrixFx.PixelDrawable(0xFF002806, 0x9900FF41, dp(1), dp(2)) : null;
        if (pg != null) { t.setTypeface(Typeface.MONOSPACE); t.setTextColor(MatrixFx.GREEN); t.setBackground(pg); }
        else t.setBackground(g);
        final boolean[] fired = {false};
        t.setOnClickListener(v -> {
            if (fired[0]) return;
            fired[0] = true;
            haptic(v);
            if (pg != null) { pg.setFill(MatrixFx.GREEN); t.setTextColor(0xFF000800); }
            g.setColor(0xFF7C4DFF);          // light up the choice for a split second…
            t.setScaleX(0.96f); t.setScaleY(0.96f);
            h.postDelayed(onTap, 110);       // …then the menu vanishes at once
        });
        return t;
    }

    private final Runnable hintTask = () -> { try { showFirstHint(); } catch (Throwable t) { Diag.error("tip", t); } };

    private View updateCard;

    /** "YaVoz vX is ready · Update / Later" at the top of whatever app you're in. */
    private void maybeShowUpdateCard(Updates.Available a) {
        if (a == null || updateCard != null || recording || busy || popup != null || !shown) return;
        if (!Updates.shouldShowCard(this, a)) return;
        Updates.cardShown(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(16), dp(10), dp(10), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(28, 28, 34));
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0xB3FFFFFF);   // thin white border on pop-ups
        card.setBackground(bg);
        card.setElevation(dp(12));
        TextView t = new TextView(this);
        t.setText("🆕  " + L.t("YaVoz update ready") + " · v" + a.version);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        card.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView later = tile(L.t("Later"), () -> { Updates.later(this); closeUpdateCard(); });
        later.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(-2, dp(38));
        lpL.leftMargin = dp(6);
        card.addView(later, lpL);
        TextView go = tile(L.t("Update"), () -> {
            closeUpdateCard();
            startActivity(new Intent(this, MainActivity.class).putExtra("install_update", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        });
        go.setGravity(Gravity.CENTER);
        ((GradientDrawable) go.getBackground()).setColor(Color.rgb(124, 77, 255));
        card.addView(go, lpL);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                Math.min(dp(380), screen().widthPixels - dp(24)), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.y = dp(40);
        try {
            wm.addView(card, p);
            updateCard = card;
            Diag.log("showing update card v" + a.version);
            final View mine = card;
            h.postDelayed(() -> { if (updateCard == mine) closeUpdateCard(); }, 15000);   // ignored → it comes back later
        } catch (Exception e) { Diag.error("update card", e); }
    }

    private void closeUpdateCard() {
        if (updateCard == null) return;
        try { wm.removeView(updateCard); } catch (Exception ignored) { }
        updateCard = null;
    }

    // setup's "Meet your bubbles" step: tips may show before onboarding ends; the callback moves setup on when they're done
    private static Runnable tourDone;
    private static boolean tourOn;

    /** Setup's tour step: allow the tips now (cb = when they finish), or turn that off (null). */
    static void tour(Runnable cb) { tourOn = cb != null; tourDone = cb; }

    /** The tour box got focus: try the tips shortly (the bubble may already be on screen, so no new show event comes). */
    static void startTourSoon() {
        FlowService s = instance;
        if (s == null || !tourOn) return;
        s.h.removeCallbacks(s.hintTask);
        s.h.postDelayed(s.hintTask, 900);
    }

    /** The first-run tips: one screen per button, then the two "hold me" tips. */
    private void showFirstHint() {
        if (prefs.bubbleHintShown()) return;
        if (!prefs.onboarded() && !tourOn) return;   // never in the middle of setup, except on its tour step
        if (!shown || recording || busy || popup != null) {
            Diag.log("tip waiting (" + (!shown ? "bubble hidden" : recording ? "recording" : busy ? "busy" : "menu open") + ")");
            return;   // the next time the bubble shows, it tries again
        }
        Diag.log("showing first-run tips");
        prefs.bubbleHintShown(true);
        String learning = L.t(Dialects.byId(prefs.learnDialect()).baseName);
        java.util.List<TipOverlay.Tip> tips = new java.util.ArrayList<>();

        // 1–3 · one writing-bubble button per screen: Dictate, Translate, Improve (only the ones switched on)
        String wh = L.t("Your writing bubble"), ws = L.t("It shows up whenever you're typing.");
        if (mic != null && mic.isShown()) tips.add(new TipOverlay.Tip(mic, wh, ws)
                .point(mic, L.t("AI dictation"), L.t("Talk naturally. AI writes it clean, with punctuation and no ums."))
                .preview(TipOverlay.PREVIEW_WAVE));
        if (tr != null && tr.isShown()) {
            java.util.List<String> two = new java.util.ArrayList<>();
            for (String id : prefs.quickLangs()) { Langs.Lang lg = Langs.byId(id); if (lg != null && two.size() < 2) two.add(lg.flag + "  " + L.t(lg.label)); }
            tips.add(new TipOverlay.Tip(tr, wh, ws).point(tr, L.t("Translate"), L.t("Into another language"))
                    .preview(TipOverlay.PREVIEW_LANGS, two.toArray(new String[0])));
        }
        if (edit != null && edit.isShown()) tips.add(new TipOverlay.Tip(edit, wh, ws).point(edit, L.t("Improve"), L.t("Tap it to polish, or say:"))
                .preview(TipOverlay.PREVIEW_SAY, "“" + L.t("Make it more polite") + "”", "“" + L.t("Fix my grammar") + "”"));

        // 4 · the multi-use smart bubble and its modes   5 · its three buttons while it listens
        boolean hasAsk = ask != null && ask.view() != null && ask.view().isShown();
        if (hasAsk) {
            String mode = prefs.askMode();
            tips.add(new TipOverlay.Tip(ask.view(), L.t("Multi-use smart bubble"), L.t("Always available"))
                    .list(true,
                            new TipOverlay.Item(R.drawable.ic_mode_translate, L.t("Translate"), L.t("Say anything, get it in") + " " + learning),
                            new TipOverlay.Item(R.drawable.ic_mode_lean, L.t("Mostly translate"), L.t("Translates, and answers word questions")),
                            new TipOverlay.Item(R.drawable.ic_mode_general, L.t("Assistant"), L.t("Quick answers to anything")))
                    .onShow(() -> { if (ask != null) ask.peek(); }));
            tips.add(new TipOverlay.Tip(ask.view(), L.t("While it listens"), L.t("Three buttons under the waveform"))
                    .buttons(Icons.face(mode),
                            new TipOverlay.Item(R.drawable.ic_keyboard, L.t("Type it"), L.t("Write instead of talking")),
                            new TipOverlay.Item(R.drawable.ic_school, L.t("Lessons"), L.t("Your daily practice")),
                            new TipOverlay.Item(Icons.face(mode), L.t("Mode"), L.t("Translate, Mostly translate or Assistant")))
                    .onShow(() -> { if (ask != null) ask.peek(); }));
        }

        // 6 · hold the writing bubble   7 · hold the smart bubble
        tips.add(new TipOverlay.Tip(bubble, L.t("Press and hold"), null)
                .point(bubble, L.t("Hold me"), L.t("Last dictations"))
                .preview(TipOverlay.PREVIEW_MENU, L.t("See you at 7 at the café"), L.t("Can you send me the file?"))
                .onShow(() -> { if (ask != null) ask.unpeek(); }));
        if (hasAsk) tips.add(new TipOverlay.Tip(ask.view(), L.t("Press and hold"), null)
                .point(ask.view(), L.t("Hold me"), L.t("Opens Settings"))
                .onShow(() -> { if (ask != null) ask.peek(); }));

        TipOverlay ov = new TipOverlay(this, tips, () -> {
            if (ask != null) ask.unpeek();
            closePopup();
            Runnable done = tourDone;
            tour(null);
            if (done != null) done.run();
        });
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        ov.setFaded(bubble, ask != null ? ask.view() : null);
        ov.setStripDp(prefs.bubbleBtnDp());
        try { wm.addView(ov, p); popup = ov; }
        catch (Exception e) { Diag.error("tips", e); }
    }

    private View popup2;

    /** Dark card, thin white ring, a hand icon, the text and "Got it". */
    private View tipCard(String msg) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF51E1E28);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0xB3FFFFFF);
        card.setBackground(bg);
        card.setElevation(dp(10));
        TextView head = new TextView(this);
        head.setText(L.t("Press and hold"));
        head.setTextColor(0xFFC8BEFF);
        head.setTextSize(13);
        head.setTypeface(null, android.graphics.Typeface.BOLD);
        Icons.lead(head, R.drawable.ic_touch, 18);
        card.addView(head);
        TextView t = new TextView(this);
        t.setText(msg);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setLineSpacing(dp(2), 1f);
        t.setPadding(0, dp(6), 0, 0);
        card.addView(t, new LinearLayout.LayoutParams(dp(212), -2));
        TextView ok = new TextView(this);
        ok.setText(L.t("Got it"));
        ok.setTextColor(0xFF4ADE80);
        ok.setTextSize(14);
        ok.setTypeface(null, android.graphics.Typeface.BOLD);
        ok.setPadding(0, dp(10), 0, 0);
        card.addView(ok);
        FrameLayout root = new FrameLayout(this);
        root.addView(card);
        root.setOnClickListener(v -> closePopup());
        root.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { closePopup(); return true; }
            return false;
        });
        return root;
    }

    /** Put a tip beside a bubble — on its inner side, so it stays on screen. */
    private View placeTip(View tip, View anchor) {
        int[] at = new int[2];
        anchor.getLocationOnScreen(at);
        int sw = getResources().getDisplayMetrics().widthPixels;
        int aw = anchor.getWidth() > 0 ? anchor.getWidth() : dp(60);
        int tw = dp(240);
        boolean anchorOnRight = at[0] + aw / 2 > sw / 2;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = anchorOnRight ? Math.max(dp(8), at[0] - tw - dp(8)) : Math.min(sw - tw - dp(8), at[0] + aw + dp(8));
        p.y = Math.max(dp(24), at[1] - dp(8));
        try { wm.addView(tip, p); return tip; } catch (Exception e) { return null; }
    }

    private void closePopup() {
        if (popup2 != null) { try { wm.removeView(popup2); } catch (Exception ignored) { } popup2 = null; }
        if (popup == null) return;
        try { wm.removeView(popup); } catch (Exception ignored) { }
        popup = null;
        popupClosedAt = System.currentTimeMillis();
    }

    private void translate(Langs.Lang lang) {
        closePopup();
        if (target == null || !target.alive()) { error("Tap a text field first"); return; }
        final TextTarget t = target;
        final String src = t.selectedOrAll();
        if (src.trim().isEmpty()) { error("Nothing to translate yet"); return; }
        busy = true;
        tr.setState(BubbleButton.State.BUSY);
        if (theme.arc) {   // Arc reactor: one radar sweep finds the text, locks on, shockwave when the translation lands
            startFx(tr, false);
            if (fx instanceof ArcSonarFx) { fx.stopSpawning(); ((ArcSonarFx) fx).startSweep(fieldBounds()); }
        }
        io.execute(() -> {
            try {
                String out = Groq.translate(prefs, src, lang);
                h.post(() -> {
                    busy = false;
                    if (!stillFocused(t)) { removeFxSoon(); tr.setState(BubbleButton.State.IDLE); copyToClipboard(out); error("Field changed — translation is on your clipboard"); return; }
                    rememberUndo(t);
                    if (replaceWithRetry(t, out)) { flash(tr, BubbleButton.State.DONE, 900); showUndo(); if (fx != null) { fx.burst(); fx.setOnIdle(this::removeFx); } }
                    else { removeFxSoon(); tr.setState(BubbleButton.State.IDLE); error("This app didn't accept the translation"); }
                });
            } catch (Exception e) {
                h.post(() -> { busy = false; removeFxSoon(); tr.setState(BubbleButton.State.IDLE); error(e.getMessage() == null ? "Translation failed" : e.getMessage()); });
            }
        });
    }


    // ───────── undo ─────────

    private void rememberUndo(TextTarget t) {
        undoTarget = t;
        undoText = t.text();
    }

    private final Runnable hideUndoTask = this::hideUndo;

    private void showUndo() {
        hideUndo();
        TextView chip = new TextView(this);
        chip.setText(L.t("Undo"));
        Icons.lead(chip, R.drawable.ic_undo, 16);
        chip.setTextColor(Color.WHITE);
        chip.setTextSize(14);
        chip.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.rgb(28, 28, 34));
        g.setCornerRadius(dp(20));
        chip.setBackground(g);
        chip.setElevation(dp(8));
        chip.setOnClickListener(v -> {
            haptic(v);
            if (undoText != null && stillFocused(undoTarget)) undoTarget.setText(undoText, undoText.length());
            hideUndo();
        });
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = lp.gravity;
        p.x = lp.x + (bubble.getWidth() > 0 ? bubble.getWidth() : dp(70)) + dp(4);
        p.y = lp.y + (bubble.getHeight() > 0 ? bubble.getHeight() : dp(120)) - dp(44);
        try { wm.addView(chip, p); undoChip = chip; } catch (Exception ignored) { }
        h.postDelayed(hideUndoTask, 6000);
    }

    private View changeChip;

    /** Above the Undo chip after Improve: what changed, in a few words ("More formal"). */
    private void showChangeChip(String what) {
        if (changeChip != null) { try { wm.removeView(changeChip); } catch (Exception ignored) { } changeChip = null; }
        if (what == null || what.trim().isEmpty() || undoChip == null) return;
        TextView chip = new TextView(this);
        chip.setText(what.trim());
        Icons.lead(chip, R.drawable.ic_improve, 15);
        chip.setTextColor(Color.WHITE);
        chip.setTextSize(13);
        chip.setPadding(dp(12), dp(6), dp(14), dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xF21E1E28);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), 0xB3FFFFFF);
        chip.setBackground(g);
        chip.setElevation(dp(8));
        WindowManager.LayoutParams up = (WindowManager.LayoutParams) undoChip.getLayoutParams();
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);
        p.gravity = up.gravity;
        p.x = up.x;
        p.y = up.y - dp(40);
        try { wm.addView(chip, p); changeChip = chip; } catch (Exception ignored) { }
    }

    private void hideUndo() {
        if (changeChip != null) { try { wm.removeView(changeChip); } catch (Exception ignored) { } changeChip = null; }
        h.removeCallbacks(hideUndoTask);
        if (undoChip == null) return;
        try { wm.removeView(undoChip); } catch (Exception ignored) { }
        undoChip = null;
    }

    // ───────── long-press menu: your last two dictations, settings, close ─────────

    private final java.util.LinkedList<String> recentSaid = new java.util.LinkedList<>();
    private View mainMenu;

    private void rememberSaid(String s) {
        if (s == null || s.trim().isEmpty()) return;
        if (recentSaid.isEmpty()) loadRecent();
        recentSaid.remove(s);
        recentSaid.addFirst(s);
        while (recentSaid.size() > 2) recentSaid.removeLast();
        prefs.ctx().getSharedPreferences("recent", MODE_PRIVATE).edit()
                .putString("r0", recentSaid.size() > 0 ? recentSaid.get(0) : "")
                .putString("r1", recentSaid.size() > 1 ? recentSaid.get(1) : "").apply();
    }

    private void loadRecent() {
        android.content.SharedPreferences sp = prefs.ctx().getSharedPreferences("recent", MODE_PRIVATE);
        for (String k : new String[]{"r0", "r1"}) { String v = sp.getString(k, ""); if (!v.isEmpty() && !recentSaid.contains(v)) recentSaid.add(v); }
    }

    private void closeMainMenu() {
        if (mainMenu == null) return;
        try { wm.removeView(mainMenu); } catch (Exception ignored) { }
        mainMenu = null;
    }

    private void showMainMenu() {
        closeMainMenu();
        if (recentSaid.isEmpty()) loadRecent();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(28, 28, 34));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0xB3FFFFFF);   // thin white border on pop-ups
        box.setBackground(bg);
        box.setElevation(dp(10));
        TextView head = new TextView(this);
        head.setText(L.t("Last dictations"));
        head.setTextColor(0x99FFFFFF);
        head.setTextSize(11);
        head.setPadding(dp(6), 0, 0, dp(4));
        box.addView(head);
        if (recentSaid.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(L.t("Nothing yet"));
            none.setTextColor(0xCCFFFFFF);
            none.setTextSize(13);
            none.setPadding(dp(6), dp(4), dp(6), dp(6));
            box.addView(none);
        }
        for (String said : recentSaid) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(6), dp(6), dp(6));
            GradientDrawable rg = new GradientDrawable();
            rg.setCornerRadius(dp(11));
            rg.setColor(Color.rgb(48, 48, 58));
            row.setBackground(rg);
            TextView t = new TextView(this);
            t.setText(said);
            t.setTextColor(Color.WHITE);
            t.setTextSize(13);
            t.setMaxLines(2);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            android.widget.ImageView cp = Icons.view(this, R.drawable.ic_copy, 20, 0xFF4ADE80);
            cp.setPadding(dp(10), dp(2), dp(4), dp(2));
            cp.setOnClickListener(v -> {
                copyToClipboard(said);
                Toast.makeText(this, L.t("Copied"), Toast.LENGTH_SHORT).show();
                closeMainMenu();
            });
            row.addView(cp);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(dp(230), -2);
            rl.setMargins(0, dp(2), 0, dp(2));
            box.addView(row, rl);
        }
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView cog = new TextView(this);
        cog.setTextColor(0xCCFFFFFF);
        Icons.only(cog, R.drawable.ic_settings, 20);
        cog.setOnClickListener(v -> { closeMainMenu(); openApp(); });
        bar.addView(cog, new LinearLayout.LayoutParams(dp(38), dp(34)));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView shut = new TextView(this);
        shut.setTextColor(0xCCFFFFFF);
        Icons.only(shut, R.drawable.ic_close, 20);
        shut.setOnClickListener(v -> closeMainMenu());
        bar.addView(shut, new LinearLayout.LayoutParams(dp(38), dp(34)));
        box.addView(bar, new LinearLayout.LayoutParams(dp(230), -2));
        box.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { closeMainMenu(); return true; }
            return false;
        });
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        p.gravity = lp.gravity;
        p.x = lp.x + (bubble != null && bubble.getWidth() > 0 ? bubble.getWidth() : dp(52)) + dp(8);
        p.y = Math.max(dp(24), lp.y - dp(10));
        p.windowAnimations = 0;
        try { wm.addView(box, p); mainMenu = box; } catch (Exception ignored) { }
    }

    private void openApp() {
        try {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) { }
    }
}
