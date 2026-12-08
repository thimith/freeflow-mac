package com.freeflow.bubble;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Setup checklist + settings, in the same dark/gradient look as the bubble. */
public class MainActivity extends Activity {
    // palette
    static final int BG = 0xFF0E0E14, CARD = 0xFF1A1A24, CARD2 = 0xFF242432, LINE = 0x22FFFFFF;
    static final int TEXT = 0xFFFFFFFF, MUTED = 0xFF9A9AB2;
    static final int PURPLE = 0xFF7C4DFF, BLUE = 0xFF286EFF, PINK = 0xFFEC4899, GREEN = 0xFF30C759, ORANGE = 0xFFFF9F0A;

    private Prefs prefs;
    private LinearLayout checklist, langSlots, myLangChips, themeList, legend;
    private EditText dict;
    /** First-run setup: -1 = showing settings, otherwise the step on screen. */
    private int wizardStep = -1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        RecorderService.ensureChannel(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        // people who set things up before this version don't need the wizard
        if (!prefs.onboarded() && !prefs.groqKey().isEmpty() && accessibilityOn()) prefs.onboarded(true);
        if (!prefs.onboarded()) { obFresh(); wizardStep = 0; showWizard(); }
        else showMain();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
    }

    /** Arrivals from the update card, the installer, or the quick-settings report tile. */
    private void handleIntent(Intent i) {
        if (i == null) return;
        if (i.getBooleanExtra("open_smart_bubble", false)) {
            i.removeExtra("open_smart_bubble");
            h.postDelayed(() -> scrollToView(akCard), 250);
        }
        if (i.getBooleanExtra("install_update", false)) {
            i.removeExtra("install_update");
            Updates.Available a = Updates.pending(this);
            if (a != null) h.postDelayed(() -> installHere(a), 300);
            else Updates.check(this, x -> h.post(() -> { if (x != null) { Updates.remember(this, x); installHere(x); } else toast("You're up to date"); }));
        }
        if (i.getBooleanExtra("open_translations", false)) {
            i.removeExtra("open_translations");
            h.postDelayed(this::showAskHistory, 300);
        }
        if (i.getBooleanExtra("report_bug", false)) {
            i.removeExtra("report_bug");
            h.postDelayed(this::reportBug, 300);
        }
        String blocked = i.getStringExtra("update_blocked");
        if (blocked != null) {
            i.removeExtra("update_blocked");
            Diag.log("update blocked: " + blocked);
            h.postDelayed(this::showUpdateBlocked, 300);
        }
    }

    private void showUpdateBlocked() {
        boolean samsung = InstallHelp.isSamsung();
        AlertDialog.Builder d = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("The update failed"))
                .setMessage(InstallHelp.steps() + "\n\n" + L.t("Then come back and tap Install again."))
                .setNegativeButton(L.t("Later"), null);
        if (samsung) d.setPositiveButton(L.t("OK"), null);   // Samsung has no reliable link to Auto Blocker: the steps above say where
        else d.setPositiveButton(L.t("Open settings"), (x, w) -> {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))); } catch (Exception e) { appInfo(); }
        });
        d.show();
    }

    /** Samsung has no official link to Auto Blocker: try its own screens, else open Security and privacy (one tap away). */
    private void openAutoBlocker() {
        Intent[] tries = {
                new Intent("com.samsung.android.settings.action.AUTO_BLOCKER_SETTINGS"),
                new Intent().setClassName("com.android.settings", "com.samsung.android.settings.privacy.AutoBlockerActivity"),
                new Intent().setClassName("com.android.settings", "com.android.settings.Settings$AutoBlockerSettingsActivity"),
                new Intent(Settings.ACTION_SECURITY_SETTINGS),
                new Intent(Settings.ACTION_SETTINGS),
        };
        for (Intent t : tries) {
            try { startActivity(t.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); Diag.log("auto blocker link: " + t); return; }
            catch (Exception ignored) { }
        }
    }

    private ScrollView mainScroll;
    private View voiceCard, akCard, stickRow;
    private TextView modeInfo;
    private final java.util.List<TextView> modePills = new java.util.ArrayList<>();
    private final java.util.List<View> dictCards = new java.util.ArrayList<>();
    private final java.util.List<android.widget.ImageView> faces = new java.util.ArrayList<>();
    private final java.util.Map<String, View> featIcons = new java.util.HashMap<>();

    /** "Spanish 🇨🇴" — the flag stands for the region, so it fits on one line. */
    private String shortDialect(Dialects.D d) { return L.t(d.baseName) + (d.flag.isEmpty() ? "" : "  " + d.flag); }

    private String modeText() {
        return prefs.askMode().equals("translate") ? "Only translates — whatever you say gets translated, no questions answered."
                : prefs.askMode().equals("general") ? "A quick assistant for anything, and still a great translator."
                : "Translation first, and quick answers when you ask something else.";
    }

    private void stylePill(TextView p, boolean primary) {
        GradientDrawable g = primary
                ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PURPLE, BLUE})
                : new GradientDrawable();
        if (!primary) { g.setColor(CARD2); g.setStroke(dp(1), 0x33FFFFFF); }
        g.setCornerRadius(dp(20));
        p.setBackground(g);
    }

    /** Show / hide whole sections to match the feature switches — in place, nothing redraws. */
    private void applySections() {
        boolean dict = prefs.featDictate(), trn = prefs.translateEnabled(), ask = prefs.askBubble();
        if (voiceCard != null) voiceCard.setVisibility(dict || trn || ask ? View.VISIBLE : View.GONE);
        if (stickRow != null) stickRow.setVisibility(dict || ask ? View.VISIBLE : View.GONE);
        if (akCard != null) akCard.setVisibility(ask ? View.VISIBLE : View.GONE);
        for (View v : dictCards) v.setVisibility(dict ? View.VISIBLE : View.GONE);
        buildSlots();
        fade("ask", ask); fade("improve", prefs.featImprove()); fade("translate", trn); fade("dictate", dict);
    }

    private void fade(String key, boolean on) { View v = featIcons.get(key); if (v != null) v.animate().alpha(on ? 1f : 0.3f).setDuration(150).start(); }

    private void showMain() {
        faces.clear();
        final int keepY = (wizardStep == -1 && mainScroll != null) ? mainScroll.getScrollY() : 0;
        wizardStep = -1;
        ScrollView sv = new ScrollView(this);
        mainScroll = sv;
        if (keepY > 0) sv.post(() -> sv.scrollTo(0, keepY));   // tapping a setting never jumps you back to the top
        sv.setBackgroundColor(BG);
        sv.setFitsSystemWindows(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(40));
        sv.addView(root);
        setContentView(sv);

        root.addView(hero());
        Remote.refresh(this);

        // ── update banner (filled in when GitHub has a newer version)
        updHolder = new LinearLayout(this);
        updHolder.setOrientation(LinearLayout.VERTICAL);
        root.addView(updHolder);
        checkUpdatesNow(false);

        // ── setup (only when something is missing)
        checklist = null;
        if (!setupComplete()) {
            LinearLayout setup = card(root, "🚀", "Finish setup", "Something still needs your OK");
            checklist = new LinearLayout(this);
            checklist.setOrientation(LinearLayout.VERTICAL);
            setup.addView(checklist);
        }

        // ── features: what YaVoz does for you (everything below follows these)
        LinearLayout feat = card(root, "🎛️", "Features", "Switch off what you don't use — its button and settings disappear");
        feat.addView(featurePanel());

        // ── languages: the ones you speak are also the ones you translate between
        LinearLayout voice = card(root,
                iconOf(BubbleButton.Kind.TRANSLATE), "Languages", "The languages you speak — YaVoz follows you between them, and translates between them");
        voice.addView(label("Languages I speak"));
        myLangChips = hrow();
        myLangChips.setTag("settings");   // compact: only your languages + a "+" button
        voice.addView(scroll(myLangChips));
        stickRow = toggle("Stick to these languages when I speak",
                "Never writes in another language — stops it “hearing” Mandarin when you mumble. Turn off to dictate in any language.",
                prefs.limitToMyLanguages(), PURPLE, prefs::limitToMyLanguages);
        quietTitle(stickRow);
        voice.addView(stickRow);
        langSlots = new LinearLayout(this);
        langSlots.setOrientation(LinearLayout.VERTICAL);
        voice.addView(langSlots);
        info(voice, "The translate button offers these languages first. Every other language stays one tap away under “Other”.");
        buildMyLangs();
        voiceCard = (View) voice.getParent();

        // ── ask bubble (instant translator + quick questions)
        LinearLayout ak = card(root, smileIcon(), "Smart bubble", "Translate only: say anything, get it in the language you're learning.\nMostly translate: translates, and answers if you ask about a word.\nAssistant: quick answers to any question.");
        ak.addView(label("What the bubble does"));
        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.VERTICAL);
        modes.setPadding(0, dp(6), 0, 0);
        String[][] M = {{"translate", "Translate only"}, {"lean", "Mostly translate"}, {"general", "Assistant"}};
        modePills.clear();
        for (String[] m : M) {
            TextView mp = pill(m[1], m[0].equals(prefs.askMode()), null);
            mp.setTextSize(14);
            mp.setTag(m[0]);
            Icons.lead(mp, Icons.face(m[0]), 18);
            mp.setOnClickListener(v -> {
                prefs.askMode(m[0]);
                FlowService.reload();
                for (TextView o : modePills) stylePill(o, m[0].equals(o.getTag()));
                if (modeInfo != null) modeInfo.setText(L.t(modeText()));
                for (android.widget.ImageView f : faces) f.setImageResource(Icons.face(m[0]));
            });
            LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2);
            ml.bottomMargin = dp(8);
            modes.addView(mp, ml);
            modePills.add(mp);
        }
        ak.addView(modes);
        modeInfo = null;

        akCard = (View) ak.getParent();
        View divider = new View(this);
        divider.setBackgroundColor(LINE);
        LinearLayout.LayoutParams dvl = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
        dvl.topMargin = dp(10);
        dvl.bottomMargin = dp(4);
        ak.addView(divider, dvl);
        ak.addView(label("Lessons"));
        LinearLayout ml = hrow();
        ml.setGravity(Gravity.CENTER_VERTICAL);
        ml.setPadding(0, dp(6), 0, 0);
        ml.addView(text(L.t("My language"), 14, false, MUTED), new LinearLayout.LayoutParams(dp(120), -2));
        TextView mainPill = pill(Langs.spokenName(prefs.primaryLanguage()) + "  ▾", false, null);
        mainPill.setOnClickListener(v -> pickMainLanguage(mainPill));
        ml.addView(mainPill);
        ak.addView(ml);
        LinearLayout dl = hrow();
        dl.setGravity(Gravity.CENTER_VERTICAL);
        dl.setPadding(0, dp(6), 0, 0);
        dl.addView(text(L.t("I'm learning"), 14, false, MUTED), new LinearLayout.LayoutParams(dp(120), -2));
        TextView dialectPill = pill(shortDialect(Dialects.byId(prefs.learnDialect())) + "  ▾", true, null);
        dialectPill.setOnClickListener(v -> pickDialect(dialectPill));
        dl.addView(dialectPill);
        ak.addView(dl);
        // level + how much of the quiz is your own words
        LinearLayout lv = hrow();
        lv.setGravity(Gravity.CENTER_VERTICAL);
        lv.setPadding(0, dp(6), 0, 0);
        LinearLayout lvOuter = hrow();   // the label stays put; only the levels scroll sideways
        lvOuter.setGravity(Gravity.CENTER_VERTICAL);
        lvOuter.setPadding(0, dp(6), 0, 0);
        lvOuter.addView(text(L.t("My level"), 14, false, MUTED), new LinearLayout.LayoutParams(dp(120), -2));
        lv.setPadding(0, 0, 0, 0);
        java.util.List<TextView> lvPills = new java.util.ArrayList<>();
        for (String lvl : Learn.LEVELS) {
            TextView lp2 = pill(lvl, lvl.equals(prefs.learnLevel()), null);
            lp2.setPadding(dp(10), dp(6), dp(10), dp(6));
            lp2.setTag(lvl);
            lp2.setOnClickListener(v -> { prefs.learnLevel(lvl); for (TextView o : lvPills) stylePill(o, lvl.equals(o.getTag())); });
            lvPills.add(lp2);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
            ll.setMarginEnd(dp(4));
            lv.addView(lp2, ll);
        }
        lvOuter.addView(scroll(lv), new LinearLayout.LayoutParams(0, -2, 1));
        ak.addView(lvOuter);
        LinearLayout mx = hrow();
        mx.setGravity(Gravity.CENTER_VERTICAL);
        mx.setPadding(0, dp(6), 0, 0);
        mx.addView(text(L.t("Quiz mix"), 14, false, MUTED), new LinearLayout.LayoutParams(dp(120), -2));
        java.util.List<TextView> mxPills = new java.util.ArrayList<>();
        int[] MIX = {100, 70, 50};
        for (int mv : MIX) {
            String lab = mv == 100 ? L.t("Only mine") : mv + "% " + L.t("mine");
            TextView mp2 = pill(lab, mv == prefs.mixMine(), null);
            mp2.setPadding(dp(10), dp(6), dp(10), dp(6));
            mp2.setTag(mv);
            mp2.setOnClickListener(v -> { prefs.mixMine(mv); for (TextView o : mxPills) stylePill(o, Integer.valueOf(mv).equals(o.getTag())); });
            mxPills.add(mp2);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
            ll.setMarginEnd(dp(4));
            mx.addView(mp2, ll);
        }
        // (quiz mix hidden for now: Discover keeps its own quiz, so the main quiz is just your list)
        LinearLayout akr = hrow();
        akr.setPadding(0, dp(10), 0, 0);
        TextView mt = pill(L.t("Review") + " " + L.t(Dialects.byId(prefs.learnDialect()).baseName), true, v ->
                startActivity(new Intent(this, ReviewActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)));
        Icons.lead(mt, R.drawable.ic_review, 18);
        akr.setGravity(Gravity.CENTER_HORIZONTAL);
        ((LinearLayout.LayoutParams) mt.getLayoutParams()).rightMargin = 0;
        akr.addView(mt);
        ak.addView(akr);

        // ── bubble
        LinearLayout bub = card(root, "🫧", "Writing bubble", null);
        bub.addView(toggle("Only while typing", "Show the bubble only when the keyboard is open", prefs.onlyWithKeyboard(), BLUE,
                v -> { prefs.onlyWithKeyboard(v); FlowService.reload(); }));
        bub.addView(sizeSlider());

        // ── theme
        LinearLayout th = card(root, "🎨", "Theme", null);
        themeList = new LinearLayout(this);
        themeList.setOrientation(LinearLayout.VERTICAL);
        th.addView(themeList);
        buildThemes();
        fxHolder = new LinearLayout(this);
        fxHolder.setOrientation(LinearLayout.VERTICAL);
        th.addView(fxHolder);
        buildFxToggle();

        // ── key
        LinearLayout key = card(root, "🔑", "Groq API key", "Free — powers voice, translation and ✨ edits");
        EditText keyField = field("gsk_…", prefs.groqKey(), true);
        keyField.addTextChangedListener(new Watcher(s -> { prefs.groqKey(s); buildChecklist(); }));
        key.addView(keyField);
        LinearLayout keyBtns = hrow();
        keyBtns.setPadding(0, dp(10), 0, 0);
        keyBtns.addView(pill("Paste", true, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) keyField.setText(clip.getItemAt(0).coerceToText(this).toString().trim());
        }));
        keyBtns.addView(pill("Test", false, v -> testKey(false)));
        keyBtns.addView(pill("Get a free key", false, v -> open("https://console.groq.com/keys")));
        key.addView(scroll(keyBtns));

        // ── try it
        LinearLayout tryCard = card(root, "✍️", "Try it", null);
        EditText tryIt = field("Say something…", "", false);
        tryIt.setMinLines(3);
        tryIt.setGravity(Gravity.TOP | Gravity.START);
        tryCard.addView(tryIt);

        // ── share
        LinearLayout shr = card(root, "💌", "Share YaVoz", null);
        shr.addView(note(L.t("Know someone who'd like it? Send them the download page.")));
        LinearLayout shRow = hrow();
        shRow.setPadding(0, dp(10), 0, 0);
        TextView shareBtn = pill(L.t("Share with a friend"), true, v -> shareApp());
        Icons.lead(shareBtn, R.drawable.ic_share, 18);
        GradientDrawable sbg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PINK, ORANGE});
        sbg.setCornerRadius(dp(20));
        shareBtn.setBackground(sbg);
        shRow.addView(shareBtn);
        shr.addView(shRow);

        // ── advanced (collapsed)
        LinearLayout adv = new LinearLayout(this);
        adv.setOrientation(LinearLayout.VERTICAL);
        adv.setVisibility(View.GONE);
        LinearLayout advRow = hrow();
        advRow.setGravity(Gravity.CENTER);
        advRow.setPadding(0, dp(18), 0, 0);
        TextView advBtn = pill(L.t("Advanced settings") + "  ▾", false, null);
        advBtn.setOnClickListener(v -> {
            boolean open = adv.getVisibility() != View.VISIBLE;
            adv.setVisibility(open ? View.VISIBLE : View.GONE);
            advBtn.setText(L.t("Advanced settings") + (open ? "  ▴" : "  ▾"));
        });
        advRow.addView(advBtn);
        root.addView(advRow);
        root.addView(adv);

        LinearLayout dictOnly = adv;
        LinearLayout ai = card(dictOnly, iconOf(BubbleButton.Kind.EDIT), "AI cleanup", null);
        ai.addView(toggle("AI cleanup", "Removes ums, applies self-corrections (“3pm, no actually 4pm” → 4pm), fixes punctuation",
                prefs.aiCleanup(), PURPLE, prefs::aiCleanup));

        LinearLayout words = card(dictOnly, iconOf(BubbleButton.Kind.MIC), "My List", "Names and places, spelled your way");
        dictCards.clear();
        dictCards.add((View) ai.getParent());
        dictCards.add((View) words.getParent());
        dict = field("Envigado\nDr. Restrepo\nin Vigado -> Envigado", prefs.dictionary(), false);
        dict.setHintTextColor(0xFF9C9CB8);
        dict.setSingleLine(false);
        dict.setMinLines(3);
        dict.setGravity(Gravity.TOP | Gravity.START);
        dict.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        dict.addTextChangedListener(new Watcher(prefs::dictionary));
        words.addView(dict);
        info(words, "Words YaVoz should spell your way. One per line.\nExample: Envigado\nIf it keeps mishearing one, write what it hears -> what you want.\nExample: in Vigado -> Envigado\nTip: select a wrong word in any text box and tap “Add to YaVoz words”.");

        LinearLayout codes = card(dictOnly, iconOf(BubbleButton.Kind.MIC), "Code words", "Say a phrase, get your text");
        dictCards.add((View) codes.getParent());
        EditText snip = field("my email => you@example.com\nhome address | my address => Calle 10 #5-20, Medellín\nsign off => Talk soon,\\nThierry", prefs.snippets(), false);
        snip.setHintTextColor(0xFF9C9CB8);
        snip.setSingleLine(false);
        snip.setMinLines(3);
        snip.setGravity(Gravity.TOP | Gravity.START);
        snip.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        snip.addTextChangedListener(new Watcher(prefs::snippets));
        codes.addView(snip);
        info(codes, "Say a short phrase and YaVoz types the full text. One per line: phrase => text.\nExample: my email => you@example.com\nSeveral ways to say it? Separate them with |.\nExample: my email | email address => you@example.com\n\\n starts a new line. {date} {time} {day} {tomorrow} {year} fill in today's values.\nExample: today => {date}");

        LinearLayout more = card(adv, "⚙️", "More bubble options", null);
        more.addView(toggle("Vibrate on tap", null, prefs.haptics(), BLUE, prefs::haptics));
        more.addView(toggle("Alert me if the bubble gets switched off", "A quiet notification with a shortcut to turn it back on.",
                prefs.offAlert(), BLUE, v -> { prefs.offAlert(v); if (!v) BubbleWatch.cancel(this); }));
        more.addView(toggle("Pause music and videos while I talk", "YouTube, Spotify and others pause while you record, then carry on.", prefs.pauseMedia(), BLUE, prefs::pauseMedia));
        LinearLayout r = hrow();
        r.setPadding(0, dp(6), 0, 0);
        r.addView(pill("Reset bubble position", false, v -> { prefs.resetBubble(); FlowService.reload(); toast(L.t("Bubble moved back to the right edge")); }));
        more.addView(r);

        LinearLayout dg = card(adv, "🩺", "Diagnostics", "If the bubble misbehaves: reproduce it, then copy this and send it over");
        TextView log = note("");
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(11);
        log.setTextIsSelectable(true);
        Runnable load = () -> {
            String d = Diag.read(this);
            String[] ls = d.isEmpty() ? new String[0] : d.split("\n");
            int from = Math.max(0, ls.length - 25);
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < ls.length; i++) sb.append(ls[i]).append('\n');
            log.setText(ls.length == 0 ? L.t("Nothing yet.") : sb.toString().trim());
        };
        load.run();
        dg.addView(log);
        LinearLayout dgb = hrow();
        dgb.setPadding(0, dp(8), 0, 0);
        dgb.addView(pill("Copy", true, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("YaVoz diagnostics", "YaVoz v" + versionName() + "\n" + Diag.read(this)));
            toast(L.t("Copied"));
        }));
        dgb.addView(pill("Report a bug", false, v -> reportBug()));
        dgb.addView(pill("Add report tile", false, v -> addReportTile()));
        dgb.addView(pill("Refresh", false, v -> load.run()));
        dgb.addView(pill("Clear", false, v -> { Diag.clear(this); load.run(); }));
        dg.addView(scroll(dgb));

        // three buttons don't fit side by side on a phone: stack them, centred
        LinearLayout again = new LinearLayout(this);
        again.setOrientation(LinearLayout.VERTICAL);
        again.setGravity(Gravity.CENTER_HORIZONTAL);
        again.setPadding(0, dp(18), 0, 0);
        for (View pv : new View[]{
                pill("Check for updates", false, v -> checkUpdatesNow(true)),
                pill("Report a bug", false, v -> reportBug()),
                pill("Run setup again", false, v -> restartAsNew())}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = dp(8);
            again.addView(pv, lp);
        }
        root.addView(again);

        applySections();
        TextView ver = note("YaVoz v" + versionName() + (prefs.betaUpdates() ? "  ·  beta updates on" : ""));
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(20), 0, dp(8));
        // hidden admin switch: tap the version 7 times → also receive test builds
        final int[] taps = {0};
        final long[] firstTap = {0};
        ver.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (now - firstTap[0] > 4000) { taps[0] = 0; firstTap[0] = now; }
            if (++taps[0] >= 7) {
                taps[0] = 0;
                boolean on = !prefs.betaUpdates();
                prefs.betaUpdates(on);
                Updates.clearPending(this);
                Diag.log("beta updates " + (on ? "on" : "off"));
                toast(on ? "Beta updates on — this phone will get test builds" : "Beta updates off");
                if (on) checkUpdatesNow(true);
                showMain();
            }
        });
        root.addView(ver);

        // after an update: show what's new (never the setup again)
        if (WhatsNew.pending(prefs)) h.post(this::showWhatsNew);
        else h.postDelayed(this::maybeAnnouncement, 600);
    }

    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());

    private TextView updStatus;
    private android.widget.ProgressBar updBar;

    /** Glide up to the update card so you can watch it install. */
    private void scrollToView(View target) {
        if (mainScroll == null || target == null) return;
        mainScroll.post(() -> {
            int y = 0;
            View v = target;
            while (v != null && v != mainScroll) { y += v.getTop(); v = v.getParent() instanceof View ? (View) v.getParent() : null; }
            mainScroll.smoothScrollTo(0, Math.max(0, y - dp(12)));
        });
    }

    private void scrollToUpdate() {
        if (mainScroll == null || updHolder == null) return;
        mainScroll.post(() -> {
            int y = 0;
            View v = updHolder;
            while (v != null && v != mainScroll) { y += v.getTop(); v = v.getParent() instanceof View ? (View) v.getParent() : null; }
            mainScroll.smoothScrollTo(0, Math.max(0, y - dp(12)));
        });
    }

    private void showUpdate(LinearLayout holder, Updates.Available a) {
        holder.removeAllViews();
        LinearLayout c = card(holder, "🆕", L.t("Update available") + " · v" + a.version
                + (a.size > 0 ? " · " + Updates.mb(a.size) : ""), "Install takes a few seconds — your settings stay");
        TextView status = note("");
        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(PURPLE));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x33FFFFFF));
        bar.setVisibility(View.GONE);
        LinearLayout r = hrow();
        r.setPadding(0, dp(8), 0, 0);
        r.addView(pill("Install", true, v -> startInstall(a, status, bar)));
        updStatus = status; updBar = bar;
        c.addView(r);
        c.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(10)));
        c.addView(status);
        TextView fail = text(L.t("If the update fails"), 14, true, 0xFFFF5A5A);
        fail.setPadding(0, dp(10), 0, 0);
        c.addView(fail);
        TextView how = note(InstallHelp.steps());
        how.setTextColor(0xFFFF8A8A);
        c.addView(how);
    }

    private void startInstall(Updates.Available a, TextView status) { startInstall(a, status, null); }

    private void startInstall(Updates.Available a, TextView status, android.widget.ProgressBar bar) {
        if (!getPackageManager().canRequestPackageInstalls()) {
            // one time only: let YaVoz install its own updates
            toast("Allow YaVoz, then come back and tap Install again");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            } catch (Exception e) { appInfo(); }
            return;
        }
        if (status == null && a.size > 0) toast(L.t("Downloading…") + " " + Updates.mb(a.size));
        Updates.install(this, a, new Updates.Progress() {
            @Override public void step(String msg) {
                h.post(() -> {
                    if (bar != null && msg == null) bar.setVisibility(View.GONE);
                    if (status != null) {
                        if (msg == null) status.setText("");
                        else if (!msg.equals(L.t("Downloading…"))) { status.setText(L.t(msg)); if (bar != null) bar.setVisibility(View.GONE); }
                    } else if (msg != null && !msg.equals(L.t("Downloading…"))) toast(msg);
                });
            }
            @Override public void bytes(long done, long total) {
                if (status == null) return;
                h.post(() -> {
                    String t = L.t("Downloading…") + " " + Updates.mb(done);
                    if (total > 0) {
                        int pct = (int) Math.min(100, done * 100 / total);
                        t += " / " + Updates.mb(total) + "  (" + pct + "%)";
                        if (bar != null) { bar.setVisibility(View.VISIBLE); bar.setIndeterminate(false); bar.setProgress((int) Math.min(1000, done * 1000 / total)); }
                    } else if (bar != null) { bar.setVisibility(View.VISIBLE); bar.setIndeterminate(true); }
                    status.setText(t);
                });
            }
        });
    }

    private LinearLayout updHolder;
    private long lastUpdateCheck;

    /** From the update pop-up: show the card, slide to it, and install there with its progress bar. */
    private void installHere(Updates.Available a) {
        if (updHolder == null || wizardStep >= 0) { startInstall(a, null); return; }
        showUpdate(updHolder, a);
        scrollToUpdate();
        startInstall(a, updStatus, updBar);
    }

    private void checkUpdatesNow(boolean tellIfNone) {
        lastUpdateCheck = System.currentTimeMillis();
        Updates.check(this, a -> h.post(() -> {
            if (isFinishing() || updHolder == null) return;
            if (a != null) { Updates.remember(this, a); showUpdate(updHolder, a); if (tellIfNone) scrollToUpdate(); }
            else { updHolder.removeAllViews(); if (tellIfNone) toast("You're up to date"); }
        }));
    }

    /** A one-time message Thierry can post remotely ("announcement": {"id": 2, "text": {...}}). */
    private void maybeAnnouncement() {
        try {
            org.json.JSONObject j = new org.json.JSONObject(getSharedPreferences("remote", MODE_PRIVATE).getString("json", "{}"));
            org.json.JSONObject an = j.optJSONObject("announcement");
            if (an == null) return;
            int id = an.optInt("id", 0);
            Object tv = an.opt("text");
            String text = "";
            if (tv instanceof String) text = (String) tv;
            else if (tv instanceof org.json.JSONObject) {
                org.json.JSONObject o = (org.json.JSONObject) tv;
                text = o.optString(java.util.Locale.getDefault().getLanguage(), o.optString("en", ""));
            }
            if (id <= 0 || text.isEmpty()) return;
            android.content.SharedPreferences sp = getSharedPreferences("remote", MODE_PRIVATE);
            if (sp.getInt("announcementSeen", 0) >= id) return;
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("YaVoz")
                    .setMessage(text)
                    .setPositiveButton(L.t("Got it"), (d, w) -> sp.edit().putInt("announcementSeen", id).apply())
                    .setOnCancelListener(d -> sp.edit().putInt("announcementSeen", id).apply())
                    .show();
        } catch (Exception ignored) { }
    }

    private void showWhatsNew() {
        StringBuilder sb = new StringBuilder();
        for (String line : WhatsNew.latest()) sb.append("•  ").append(L.t(line)).append("\n\n");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("What's new") + " · v" + versionName())
                .setMessage(sb.toString().trim())
                .setPositiveButton(L.t("Got it"), (d, w) -> WhatsNew.markSeen(prefs))
                .setOnCancelListener(d -> WhatsNew.markSeen(prefs))
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        FlowService.syncWithSettings();   // bubbles on screen always match these settings
        try { BubbleWatch.check(this); } catch (Throwable t) { Diag.error("watch", t); }
        if (usedLine != null) usedLine.setText(usedText());
        // coming back to YaVoz: look for updates again (at most every 15 min)
        if (wizardStep < 0 && updHolder != null && System.currentTimeMillis() - lastUpdateCheck > 15 * 60_000L) checkUpdatesNow(false);
        if (wizardStep >= 0) {
            // came back from Settings: move on by itself if that step is now done
            if (wizardStep >= 6 && wizardStep <= 9 && stepDone(wizardStep)) wizardStep++;
            showWizard();
            return;
        }
        buildChecklist();
        // "Add to YaVoz words" from another app may have changed the list
        if (dict != null && !dict.getText().toString().equals(prefs.dictionary())) dict.setText(prefs.dictionary());
    }

    // ───────── hero ─────────

    private View hero() { return hero(true); }

    private void pickDialect(TextView pillView) {
        String[] names = new String[Dialects.ALL.length];
        int cur = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = Dialects.ALL[i].chip();
            if (Dialects.ALL[i].id.equals(prefs.learnDialect())) cur = i;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(L.t("Language I'm learning"))
                .setSingleChoiceItems(names, cur, (d, w) -> {
                    prefs.learnDialect(Dialects.ALL[w].id);
                    pillView.setText(shortDialect(Dialects.ALL[w]) + "  ▾");
                    d.dismiss();
                })
                .setNegativeButton(L.t("Cancel"), null)
                .show();
    }

    private void pickMainLanguage(TextView pillView) {
        String[] codes = new String[Langs.WHISPER.length];
        String[] names = new String[codes.length];
        int cur = 0;
        for (int i = 0; i < codes.length; i++) {
            codes[i] = Langs.WHISPER[i][0];
            names[i] = Langs.WHISPER[i][1];
            if (codes[i].equals(prefs.primaryLanguage())) cur = i;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(L.t("My language"))
                .setSingleChoiceItems(names, cur, (d, w) -> {
                    prefs.primaryLanguage(codes[w]);
                    pillView.setText(names[w] + "  ▾");
                    d.dismiss();
                })
                .setNegativeButton(L.t("Cancel"), null).show();
    }

    private static final int PICK_BACKUP = 7101;

    private void pickBackup() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream"});
        try { startActivityForResult(i, PICK_BACKUP); } catch (Exception e) { toast("Couldn't open files"); }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_BACKUP || res != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri u = data.getData();
        new Thread(() -> {
            String msg;
            try {
                int n = Backup.restore(this, u);
                msg = n == 0 ? L.t("Nothing new in that file") : n + " " + L.t("words restored");
            } catch (Exception e) {
                Diag.error("restore", e);
                msg = L.t("Couldn't read that file");
            }
            final String m = msg;
            h.post(() -> android.widget.Toast.makeText(this, m, android.widget.Toast.LENGTH_LONG).show());
        }).start();
    }

    /** Regular weight, a little smaller — for a switch that shouldn't shout. */
    private void quietTitle(View row) {
        TextView t = firstText(row);
        if (t == null) return;
        t.setTypeface(android.graphics.Typeface.DEFAULT);
        t.setTextSize(14);
    }

    private TextView firstText(View v) {
        if (v instanceof TextView) return (TextView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { TextView t = firstText(g.getChildAt(i)); if (t != null) return t; }
        }
        return null;
    }

    private void copyText(String t) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("YaVoz", t));
        toast("Copied");
    }

    /** Saves a CSV (opens in Google Sheets / Excel / Numbers) to Downloads and offers to share it. */
    private void exportTranslations(java.util.List<AskHistory.Item> items) {
        StringBuilder b = new StringBuilder("\uFEFF");   // BOM so Excel reads accents and ñ correctly
        b.append(csv(L.t("What I said"))).append(',').append(csv(L.t("Translation"))).append(',').append(csv(L.t("Neutral version"))).append("\r\n");
        for (AskHistory.Item it : items) {
            String neutral = "";
            if (it.context.startsWith("= ")) {
                int nl = it.context.indexOf('\n');
                neutral = (nl > 0 ? it.context.substring(2, nl) : it.context.substring(2)).trim();
            }
            b.append(csv(it.question)).append(',').append(csv(it.answer)).append(',').append(csv(neutral)).append("\r\n");
        }
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            String name = "YaVoz translations " + new java.text.SimpleDateFormat("yyyy-MM-dd HHmm", java.util.Locale.US).format(new java.util.Date()) + ".csv";
            cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/csv");
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
            android.net.Uri uri = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new java.io.IOException("no file");
            try (java.io.OutputStream o = getContentResolver().openOutputStream(uri)) {
                o.write(b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            toast(L.t("Saved to Downloads"));
            Intent share = new Intent(Intent.ACTION_SEND).setType("text/csv")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_SUBJECT, "YaVoz translations")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, L.t("Export")));
        } catch (Exception e) {
            Diag.error("export", e);
            toast("Couldn't export");
        }
    }

    private static String csv(String v) {
        if (v == null) v = "";
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    /** Every word and question asked to the ask bubble, newest first. */
    private void showAskHistory() {
        java.util.List<AskHistory.Item> items = AskHistory.all(this);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(18), dp(6), dp(18), dp(6));
        sv.addView(list);
        final android.app.AlertDialog[] dlg = new android.app.AlertDialog[1];
        if (items.isEmpty()) list.addView(note("Nothing yet. Turn on the ask bubble, tap it and ask “how do you say… in Spanish?”"));
        LinearLayout tools = hrow();
        tools.setPadding(0, 0, 0, dp(6));
        if (!items.isEmpty()) {
            TextView ex = pill(L.t("Export"), true, v -> exportTranslations(items));
            Icons.lead(ex, R.drawable.ic_download, 18);
            tools.addView(ex);
            View g = new View(this);
            tools.addView(g, new LinearLayout.LayoutParams(dp(8), 1));
        }
        if (!items.isEmpty()) {
            TextView chk = pill(L.t("Check my words"), false, null);
            Icons.lead(chk, R.drawable.ic_clean, 18);
            tools.addView(chk);
            chk.setOnClickListener(v -> {
                toast(L.t("Checking your words…"));
                Cleanup.run(this, n -> h.post(() -> android.widget.Toast.makeText(this,
                        n < 0 ? L.t("Couldn't check right now") : n == 0 ? L.t("No mistakes found") : n + " " + L.t("words fixed"),
                        android.widget.Toast.LENGTH_LONG).show()));
            });
            View g2 = new View(this);
            tools.addView(g2, new LinearLayout.LayoutParams(dp(8), 1));
        }
        TextView rs = pill(L.t("Restore from backup"), false, v -> {
            if (dlg[0] != null) dlg[0].dismiss();
            pickBackup();
        });
        Icons.lead(rs, R.drawable.ic_upload, 18);
        tools.addView(rs);
        list.addView(scroll(tools));
        list.addView(note(L.t("Your words are also saved to Downloads/VoxFlow, so they survive uninstalling.")));
        java.text.DateFormat df = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
        for (AskHistory.Item it : items) {
            LinearLayout row = hrow();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));
            LinearLayout txt = new LinearLayout(this);
            txt.setOrientation(LinearLayout.VERTICAL);
            txt.addView(text(it.question, 13, false, MUTED));
            TextView ans = text(it.answer, 18, true, TEXT);
            if (!it.translation) Icons.lead(ans, R.drawable.ic_chat, 16);
            txt.addView(ans);
            if (!it.context.isEmpty()) {
                TextView cx = text(Extras.parse(it.context).plain(), 13, false, TEXT);
                cx.setVisibility(View.GONE);
                txt.addView(cx);
                txt.setOnClickListener(v -> cx.setVisibility(cx.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
            }
            txt.setOnLongClickListener(v -> { copyText(it.answer); return true; });
            row.addView(txt, new LinearLayout.LayoutParams(0, -2, 1));
            TextView del = text("", 18, false, MUTED);
            Icons.only(del, R.drawable.ic_close, 20);
            del.setPadding(dp(8), dp(6), dp(4), dp(6));
            del.setOnClickListener(v -> { AskHistory.delete(this, it.at); list.removeView(row); });
            row.addView(del);
            list.addView(row);
        }
        dlg[0] = new android.app.AlertDialog.Builder(this)
                .setTitle(L.t("My translations") + " (" + items.size() + ")")
                .setView(sv)
                .setPositiveButton(L.t("Close"), null)
                .setNeutralButton(items.isEmpty() ? null : L.t("Clear all"), (d, w) -> new android.app.AlertDialog.Builder(this)
                        .setMessage(L.t("Delete every saved translation?"))
                        .setPositiveButton(L.t("Delete"), (d2, w2) -> AskHistory.clear(this))
                        .setNegativeButton(L.t("Cancel"), null).show())
                .create();
        dlg[0].show();
        if (!items.isEmpty()) toast("Tap one to see examples · long-press to copy");
    }

    static final String SHARE_PAGE = "https://thimith.github.io/voxflow/";

    private void shareApp() {
        String msg = L.t("Try YaVoz — talk instead of typing, in any app. Free. Get it here:") + "\n" + SHARE_PAGE;
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg);
        Diag.log("share app");
        try { startActivity(Intent.createChooser(i, L.t("Share with a friend"))); } catch (Exception e) { toast("Couldn't open sharing"); }
    }

    private TextView usedLine;
    private String usedText() { return Support.format(prefs.recordedMs()) + " " + L.t("transcribed so far"); }

    /** Compact header: icon + name + transcription time (+ a Share button), then the three buttons in one row. */
    private View hero(boolean withSupport) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setPadding(dp(14), dp(12), dp(12), dp(12));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{PURPLE, BLUE});
        g.setCornerRadius(dp(22));
        h.setBackground(g);

        LinearLayout top = hrow();
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        icon.setClipToOutline(true);
        GradientDrawable round = new GradientDrawable();
        round.setCornerRadius(dp(10));
        icon.setBackground(round);
        top.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView name = text("YaVoz", 19, true, TEXT);
        name.setPadding(dp(10), 0, 0, 0);
        top.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        if (withSupport) {
            TextView share = text(L.t("Share with a friend"), 13, true, TEXT);
            Icons.lead(share, R.drawable.ic_share, 16);
            share.setGravity(Gravity.CENTER);
            share.setPadding(dp(12), dp(7), dp(12), dp(7));
            GradientDrawable shb = new GradientDrawable();
            shb.setCornerRadius(dp(18));
            shb.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            shb.setColors(new int[]{PINK, ORANGE});
            share.setBackground(shb);
            share.setElevation(dp(4));
            share.setOnClickListener(v -> shareApp());
            top.addView(share);
        }
        h.addView(top);
        if (withSupport) {
            usedLine = text(usedText(), 13, false, 0xDDFFFFFF);
            usedLine.setPadding(dp(2), dp(8), 0, 0);
            h.addView(usedLine);
        }

        legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.setPadding(0, dp(10), 0, 0);
        buildLegend();   // kept for the setup wizard; not shown in the header any more
        return h;
    }

    /** The three buttons exactly as the bubble draws them, in the theme you picked — side by side. */
    private void buildLegend() {
        legend.removeAllViews();
        Theme t = Theme.byId(prefs.theme());
        legend.addView(legendRow(t, BubbleButton.Kind.EDIT, "Improve"), new LinearLayout.LayoutParams(0, -2, 1));
        if (prefs.translateEnabled()) legend.addView(legendRow(t, BubbleButton.Kind.TRANSLATE, "Translate"), new LinearLayout.LayoutParams(0, -2, 1));
        legend.addView(legendRow(t, BubbleButton.Kind.MIC, "Talk"), new LinearLayout.LayoutParams(0, -2, 1));
    }

    private View legendRow(Theme t, BubbleButton.Kind kind, String what) {
        LinearLayout r = hrow();
        r.setGravity(Gravity.CENTER_VERTICAL);
        // the button sits on a little piece of the bubble's capsule, like on screen
        android.widget.FrameLayout pad = new android.widget.FrameLayout(this);
        GradientDrawable cap = new GradientDrawable();
        cap.setColor(t.capsule);
        cap.setCornerRadius(t.cornerDp < 0 ? dp(40) : dp(t.cornerDp));
        cap.setStroke(Math.max(1, dp(t.strokeDp)), t.stroke);
        pad.setBackground(cap);
        pad.setPadding(dp(2), dp(2), dp(2), dp(2));
        pad.addView(new BubbleButton(this, kind, t), new android.widget.FrameLayout.LayoutParams(dp(28), dp(28)));
        r.addView(pad, new LinearLayout.LayoutParams(-2, -2));
        TextView l = text(what, 13, false, TEXT);
        l.setPadding(dp(7), 0, 0, 0);
        r.addView(l);
        return r;
    }

    // ───────── setup checklist ─────────

    private void buildChecklist() {
        if (checklist == null) return;
        checklist.removeAllViews();
        boolean a11y = accessibilityOn();
        boolean micOk = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean notifOk = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean battery = ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
        boolean keyOk = !prefs.groqKey().isEmpty();

        checklist.addView(step(micOk && notifOk, "Microphone & notifications", "Allow", v -> askMicAndNotifications()));
        checklist.addView(step(a11y, "Turn on YaVoz in Accessibility", "Open", v -> openAccessibility()));
        if (!a11y) checklist.addView(accessibilityHelp());
        checklist.addView(step(battery, "Run in the background", "Allow", v -> askBattery()));
        checklist.addView(step(keyOk, "Groq key added", null, null));

    }

    private View step(boolean done, String title, String action, View.OnClickListener l) {
        LinearLayout r = hrow();
        r.setPadding(dp(12), dp(10), dp(10), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor(done ? 0x2230C759 : 0x22FF9F0A);
        g.setStroke(dp(1), done ? 0x5530C759 : 0x55FF9F0A);
        r.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        r.setLayoutParams(lp);
        TextView badge = text(done ? "✓" : "!", 14, true, done ? GREEN : ORANGE);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(done ? 0x3330C759 : 0x33FF9F0A);
        badge.setBackground(bg);
        r.addView(badge, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView t = text(title, 15, false, done ? MUTED : TEXT);
        t.setPadding(dp(12), 0, dp(8), 0);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (!done && action != null) r.addView(pill(action, true, l));
        return r;
    }

    // ───────── themes ─────────

    private LinearLayout fxHolder;

    /** "Full-screen effects" only for themes that have one, described for that theme. */
    private void buildFxToggle() {
        if (fxHolder == null) return;
        fxHolder.removeAllViews();
        Theme t = Theme.byId(prefs.theme());
        if (t.fullFx) fxHolder.addView(toggle("Full-screen effects", t.fullFxBlurb(), prefs.effectsFull(), PURPLE, prefs::effectsFull));
    }

    private void buildThemes() {
        buildFxToggle();
        themeList.removeAllViews();
        String cur = prefs.theme();
        int perRow = 4;
        LinearLayout row = null;
        for (int i = 0; i < Theme.ALL.length; i++) {
            Theme t = Theme.ALL[i];
            if (i % perRow == 0) {
                row = hrow();
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.bottomMargin = dp(8);
                themeList.addView(row, rl);
            }
            boolean on = t.id.equals(cur);
            android.widget.FrameLayout cell = new android.widget.FrameLayout(this);
            cell.setPadding(dp(4), dp(8), dp(4), dp(8));
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(14));
            g.setColor(on ? 0x337C4DFF : CARD2);
            g.setStroke(dp(on ? 2 : 1), on ? PURPLE : LINE);
            cell.setBackground(g);
            cell.addView(miniBubble(t), new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            cell.setContentDescription(t.name);
            cell.setOnClickListener(v -> { prefs.theme(t.id); FlowService.reload(); buildThemes(); buildLegend(); refreshSizePreview(); });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1);
            if (i % perRow != perRow - 1) cl.setMarginEnd(dp(8));
            row.addView(cell, cl);
        }
        // keep the last row's cells the same width
        if (row != null) for (int k = row.getChildCount(); k < perRow; k++) {
            View sp = new View(this);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, 1, 1);
            if (k < perRow - 1) cl.setMarginEnd(dp(8));
            row.addView(sp, cl);
        }
    }

    /** The real bubble (same buttons, same capsule), just smaller — so the preview can't drift from the real thing. */
    private View miniBubble(Theme t) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(3), dp(4), dp(3), dp(4));
        GradientDrawable cap = new GradientDrawable();
        cap.setColor(t.capsule);
        cap.setCornerRadius(t.cornerDp < 0 ? dp(40) : dp(t.cornerDp));
        cap.setStroke(Math.max(1, dp(t.strokeDp)), t.stroke);
        b.setBackground(cap);
        int size = dp(26);
        BubbleButton.Kind[] kinds = prefs.translateEnabled()
                ? new BubbleButton.Kind[]{BubbleButton.Kind.EDIT, BubbleButton.Kind.TRANSLATE, BubbleButton.Kind.MIC}
                : new BubbleButton.Kind[]{BubbleButton.Kind.EDIT, BubbleButton.Kind.MIC};
        for (int i = 0; i < kinds.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
            if (i < kinds.length - 1) p.bottomMargin = dp(3);
            BubbleButton btn = new BubbleButton(this, kinds[i], t);
            btn.setClickable(false);
            b.addView(btn, p);
        }
        return b;
    }

    // ───────── spoken language chips ─────────

    private void stackIfVertical(View chip) {
        if (myLangChips.getOrientation() != LinearLayout.VERTICAL) return;
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.bottomMargin = dp(6);
        chip.setLayoutParams(l);
    }

    private void buildMyLangs() {
        myLangChips.removeAllViews();
        java.util.List<String> mine = prefs.myLanguages();
        if ("settings".equals(myLangChips.getTag())) {
            for (String code : mine) myLangChips.addView(chip(Langs.spokenName(code), true));
            TextView plus = chip("  +  ", false);
            plus.setContentDescription(L.t("Other"));
            plus.setOnClickListener(v -> pickMoreLanguages());
            myLangChips.addView(plus);
            return;
        }
        java.util.List<String> show = new java.util.ArrayList<>(java.util.Arrays.asList(Langs.COMMON));
        for (String c : mine) if (!show.contains(c)) show.add(c);   // anything picked under "More languages"
        for (String code : show) {
            boolean on = mine.contains(code);
            TextView chip = chip(Langs.spokenName(code), on);
            chip.setOnClickListener(v -> {
                java.util.List<String> m = prefs.myLanguages();
                if (m.contains(code)) { if (m.size() > 1) m.remove(code); } else m.add(code);
                prefs.myLanguages(m);
                buildMyLangs();
                FlowService.reload();
            });
            stackIfVertical(chip);
            myLangChips.addView(chip);
        }
        TextView more = chip("+  " + L.t("Other"), false);
        more.setOnClickListener(v -> pickMoreLanguages());
        stackIfVertical(more);
        myLangChips.addView(more);
        buildSlots();
    }

    /** Every language Whisper understands, ticked = one you speak. */
    private void pickMoreLanguages() {
        java.util.List<String> m = prefs.myLanguages();
        String[] names = new String[Langs.WHISPER.length];
        boolean[] checked = new boolean[Langs.WHISPER.length];
        for (int i = 0; i < Langs.WHISPER.length; i++) {
            String[] w = Langs.WHISPER[i];
            String en = Character.toUpperCase(w[2].charAt(0)) + w[2].substring(1);
            names[i] = w[1].equalsIgnoreCase(en) ? w[1] : w[1] + "  ·  " + en;
            checked[i] = m.contains(w[0]);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(L.t("Languages I speak"))
                .setMultiChoiceItems(names, checked, (d, i, on) -> checked[i] = on)
                .setPositiveButton(L.t("Done"), (d, w) -> {
                    java.util.List<String> out = new java.util.ArrayList<>();
                    for (int i = 0; i < checked.length; i++) if (checked[i]) out.add(Langs.WHISPER[i][0]);
                    if (out.isEmpty()) out.add("en");
                    prefs.myLanguages(out);
                    buildMyLangs();
                })
                .setNegativeButton(L.t("Cancel"), null)
                .show();
    }

    // ───────── translation slots ─────────

    /** "Translate to": its own list — tap one to change its regional version, ✕ to remove, + to add. */
    private void buildSlots() {
        if (langSlots == null) return;
        langSlots.removeAllViews();
        if (!prefs.translateEnabled()) return;
        langSlots.addView(label("Translate to"));
        java.util.List<String> ids = new java.util.ArrayList<>(java.util.Arrays.asList(prefs.quickLangs()));
        for (String id : ids) {
            Langs.Lang cur = Langs.byId(id);
            if (cur == null) continue;
            String base = id.split("-")[0];
            java.util.List<Langs.Lang> vars = variantsOf(base);
            LinearLayout row = hrow();
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView c = chip(cur.chip() + (vars.size() > 1 ? "  ▾" : ""), true);
            c.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
            if (vars.size() > 1) c.setOnClickListener(v -> pickVariant(base, vars, w -> {
                java.util.List<String> l = new java.util.ArrayList<>(java.util.Arrays.asList(prefs.quickLangs()));
                int at = l.indexOf(id);
                if (at >= 0 && !l.contains(w)) l.set(at, w);
                prefs.translateTo(l); buildSlots(); FlowService.reload();
            }));
            row.addView(c);
            TextView x = text("", 15, false, MUTED);
            Icons.only(x, R.drawable.ic_close, 18);
            x.setPadding(dp(12), dp(4), dp(12), dp(4));
            x.setOnClickListener(v -> {
                java.util.List<String> l = new java.util.ArrayList<>(java.util.Arrays.asList(prefs.quickLangs()));
                l.remove(id);
                prefs.translateTo(l); buildSlots(); FlowService.reload();
            });
            row.addView(x);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
            rl.bottomMargin = dp(6);
            langSlots.addView(row, rl);
        }
        TextView add = chip("  +  ", false);
        add.setContentDescription(L.t("Add a language"));
        add.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        add.setOnClickListener(v -> addTranslateLanguage());
        langSlots.addView(add);
    }

    private java.util.List<Langs.Lang> variantsOf(String base) {
        java.util.List<Langs.Lang> vars = new java.util.ArrayList<>();
        for (Langs.Lang l : Langs.ALL) if (l.id.equals(base) || l.id.startsWith(base + "-")) vars.add(l);
        return vars;
    }

    private interface Picked { void id(String id); }

    private void pickVariant(String base, java.util.List<Langs.Lang> vars, Picked done) {
        String[] names = new String[vars.size()];
        for (int i = 0; i < names.length; i++) names[i] = vars.get(i).chip();
        new android.app.AlertDialog.Builder(this)
                .setTitle(Langs.spokenName(base))
                .setItems(names, (d, w) -> done.id(vars.get(w).id))
                .setNegativeButton(L.t("Cancel"), null).show();
    }

    /** + : pick a language, then its regional version if it has more than one. */
    private void addTranslateLanguage() {
        java.util.List<String> bases = new java.util.ArrayList<>();
        for (Langs.Lang l : Langs.ALL) { String b = l.id.split("-")[0]; if (!bases.contains(b)) bases.add(b); }
        String[] names = new String[bases.size()];
        for (int i = 0; i < names.length; i++) {
            java.util.List<Langs.Lang> v = variantsOf(bases.get(i));
            names[i] = v.get(0).flag + "  " + Langs.spokenName(bases.get(i));
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(L.t("Add a language"))
                .setItems(names, (d, w) -> {
                    String base = bases.get(w);
                    java.util.List<Langs.Lang> vars = variantsOf(base);
                    Picked add = id -> {
                        java.util.List<String> l = new java.util.ArrayList<>(java.util.Arrays.asList(prefs.quickLangs()));
                        if (!l.contains(id)) l.add(id);
                        prefs.translateTo(l); buildSlots(); FlowService.reload();
                    };
                    if (vars.size() > 1) pickVariant(base, vars, add); else add.id(vars.get(0).id);
                })
                .setNegativeButton(L.t("Cancel"), null).show();
    }

    /** Keep filled slots at the top after a change. */
    private void compactSlots() {
        String[] q = prefs.quickLangs();
        int w = 0;
        for (String id : q) if (Langs.byId(id) != null) prefs.quickLang(w++, id);
        for (; w < 4; w++) prefs.quickLang(w, "");
    }

    private LinearLayout.LayoutParams slotLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        return lp;
    }

    private void pickLanguage(int slot) {
        String[] items = new String[Langs.ALL.length];
        for (int i = 0; i < items.length; i++) items[i] = Langs.ALL[i].flag + "   " + Langs.ALL[i].label;
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Translate to…")
                .setItems(items, (d, which) -> {
                    prefs.quickLang(slot, Langs.ALL[which].id);
                    compactSlots();
                    buildSlots();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Puts the "YaVoz report" tile in the quick-settings panel (Android 13+ asks; older: how to add it). */
    private void addReportTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                android.app.StatusBarManager sbm = getSystemService(android.app.StatusBarManager.class);
                sbm.requestAddTileService(new ComponentName(this, ReportTileService.class), L.t("YaVoz report"),
                        android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_dialog_email),
                        getMainExecutor(), r -> h.post(() -> toast(r == 1 || r == 2 ? "Added — pull down your quick settings to find it" : "Not added")));
                return;
            } catch (Exception e) { Diag.error("add tile", e); }
        }
        toast("Pull down quick settings → ✏️ edit → drag “YaVoz report” into your tiles");
    }

    // ───────── bug report ─────────

    static final String SUPPORT_EMAIL = "thierry.muller@gmail.com";

    /** Opens the person's email app with a pre-filled report: their words on top, phone details + diagnostics below. */
    private void reportBug() {
        String body = L.t("What happened? (what you did, what you expected, which app you were in)") + "\n\n\n\n"
                + "──────────\n"
                + "YaVoz v" + versionName() + "\n"
                + "Phone: " + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + "Language: " + java.util.Locale.getDefault() + "\n"
                + "Accessibility on: " + accessibilityOn() + " · Key set: " + keyOk() + " · Translate button: " + prefs.translateEnabled() + "\n\n"
                + "Diagnostics:\n" + lastLines(Diag.read(this), 150);
        String subject = "YaVoz bug report (v" + versionName() + ")";
        Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"));
        i.putExtra(Intent.EXTRA_EMAIL, new String[]{SUPPORT_EMAIL});
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, body);
        try {
            startActivity(i);   // throws if there is no email app
        } catch (Exception e) {
            // no email app: copy everything so it can be pasted anywhere
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("YaVoz bug report", SUPPORT_EMAIL + "\n" + subject + "\n\n" + body));
            toast(L.t("No email app found — the report is copied. Paste it in a message to ") + SUPPORT_EMAIL);
        }
    }

    private static String lastLines(String s, int n) {
        if (s == null || s.isEmpty()) return "(empty)";
        String[] ls = s.split("\n");
        StringBuilder b = new StringBuilder();
        for (int i = Math.max(0, ls.length - n); i < ls.length; i++) b.append(ls[i]).append('\n');
        return b.toString();
    }

    // ───────── first-run setup ─────────

    // 0 welcome · 1 main language · 2 learning: language · 3 variety · 4 level · 5 languages you speak · 6 mic · 7 accessibility
    // · 8 battery · 9 key · 10 meet your bubbles (tour, then try it)
    private static final int STEPS = 11;
    private static final int TOUR = 10;
    private static final int VARIETY = 3, LEVEL = 4;

    /** Whether a step applies now: the variety page only for languages with several; both learning pages only when learning. */
    private boolean obStepUsed(int s) {
        if (s == VARIETY) return obLearn != null && obVariants().size() > 1;
        if (s == LEVEL) return obLearn != null;
        return true;
    }
    private boolean obTourDone, obFocusTry;   // last step: tour finished/skipped → it turns into "You're set" + try box

    // what the language steps have picked so far (saved when leaving "languages you speak")
    private String obMain;
    private String obLearn;            // dialect id, or null = not learning right now
    private String obLevel = "A2";
    private final java.util.List<String> obSpeak = new java.util.ArrayList<>();
    private boolean obTranslate = true;
    // learning step: which questions are answered (answered ones fold into one line); obEdit = a folded one reopened (-1 none)
    private boolean obVarPicked, obLvlPicked;
    private int obEdit = -1;

    /** Start the language questions from scratch, guessing from the phone (like a brand-new install). */
    private void obFresh() {
        String phone = java.util.Locale.getDefault().getLanguage();
        obMain = "en";
        for (String[] l : Langs.SPOKEN) if (l[0].equals(phone)) obMain = phone;
        obLearn = null;
        obLevel = "A2";
        obSpeak.clear();
        obSpeak.add(obMain);
        obTranslate = true;
        obVarPicked = false; obLvlPicked = false; obEdit = -1;
        obTourDone = false; obFocusTry = false;
        prefs.theme(Theme.ALL[0].id);   // fresh setup (new install, restored backup, Run setup again): first theme in the list
    }

    /** "Spanish" + the phone's country if we have that variety (in Medellín → 🇨🇴), else the first one. */
    private String obDefaultDialect(String base) {
        String country = java.util.Locale.getDefault().getCountry();
        for (Dialects.D d : Dialects.ALL) if (d.base.equals(base) && d.id.endsWith("-" + country)) return d.id;
        for (Dialects.D d : Dialects.ALL) if (d.base.equals(base)) return d.id;
        return null;
    }

    /** The "translate to" list worked out from the answers: learning language first, then the others, your own last. */
    private java.util.List<String> obTranslateList() {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (obLearn != null) {
            String id = Langs.byId(obLearn) != null ? obLearn : prefs.variantFor(Dialects.byId(obLearn).base);
            if (Langs.byId(id) == null) id = Dialects.byId(obLearn).base;
            if (Langs.byId(id) != null) out.add(id);
        }
        java.util.List<String> order = new java.util.ArrayList<>(obSpeak);
        order.remove(obMain);
        order.add(obMain);
        for (String code : order) {
            if (obLearn != null && Dialects.byId(obLearn).base.equals(code)) continue;
            String id = prefs.variantFor(code);
            if (Langs.byId(id) == null) id = code;
            if (Langs.byId(id) != null && !out.contains(id)) out.add(id);
        }
        return out;
    }

    private void obSave() {
        prefs.primaryLanguage(obMain);
        java.util.List<String> speak = new java.util.ArrayList<>();
        speak.add(obMain);
        if (obLearn != null && !speak.contains(Dialects.byId(obLearn).base)) speak.add(Dialects.byId(obLearn).base);
        for (String c : obSpeak) if (!speak.contains(c)) speak.add(c);
        prefs.myLanguages(speak);
        if (obLearn != null) { prefs.learnDialect(obLearn); prefs.learnLevel(obLevel); }
        prefs.translateTo(obTranslateList());
        prefs.translateEnabled(obTranslate && !obTranslateList().isEmpty());
        FlowService.reload();
    }

    private static String nameOf(String code) {
        for (String[] l : Langs.SPOKEN) if (l[0].equals(code)) return l[1];
        return Langs.spokenName(code);
    }

    private boolean micAndNotifOk() {
        boolean mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean notif = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        return mic && notif;
    }
    private boolean batteryOk() { return ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName()); }
    private boolean keyOk() { return prefs.groqKey().trim().startsWith("gsk_") && prefs.groqKey().trim().length() > 20; }
    private boolean setupComplete() { return micAndNotifOk() && accessibilityOn() && batteryOk() && keyOk(); }

    private boolean stepDone(int i) {
        switch (i) {
            case 6: return micAndNotifOk();
            case 7: return accessibilityOn();
            case 8: return batteryOk();
            case 9: return keyOk();
            default: return false;
        }
    }

    private void askMicAndNotifications() {
        java.util.List<String> want = new java.util.ArrayList<>();
        want.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33) want.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(want.toArray(new String[0]), 1);
    }

    private void askBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) { appInfo(); }
    }

    /** Opens Accessibility settings, asking Android to scroll to / highlight YaVoz where it supports that. */
    private void openAccessibility() {
        Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        String comp = new ComponentName(this, FlowService.class).flattenToString();
        Bundle args = new Bundle();
        args.putString(":settings:fragment_args_key", comp);
        i.putExtra(":settings:fragment_args_key", comp);
        i.putExtra(":settings:show_fragment_args", args);
        try { startActivity(i); } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    /** "Can't find it?" — where each brand hides downloaded accessibility apps, plus the restricted-settings fix. */
    private View accessibilityHelp() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(4), 0, dp(4));
        String m = Build.MANUFACTURER.toLowerCase(java.util.Locale.ROOT);
        String where;
        if (m.contains("samsung")) where = "Accessibility → Installed apps (or “Installed services”) → YaVoz";
        else if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) where = "Settings → Additional settings → Accessibility → Downloaded apps → YaVoz";
        else if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus")) where = "Settings → Additional settings (or System settings) → Accessibility → Downloaded apps → YaVoz";
        else if (m.contains("huawei") || m.contains("honor")) where = "Settings → Accessibility features → Accessibility → YaVoz";
        else if (m.contains("motorola")) where = "Accessibility → scroll to “Downloaded apps” or “Installed services” → YaVoz";
        else where = "Accessibility → Downloaded apps (sometimes “Installed services”) → YaVoz";
        box.addView(text("Can't find YaVoz in the list?", 14, true, TEXT));
        box.addView(note(L.t("On your phone: ") + L.t(where) + L.t(". It's never in the main list — always under the downloaded / installed section, usually near the bottom.")));
        box.addView(text("Switch greyed out, or a “Restricted setting” message?", 14, true, TEXT));
        box.addView(note("Android does that for apps installed outside the Play Store. Tap App info below → ⋮ (top right) → “Allow restricted settings” "
                + "(you may need to confirm with your fingerprint or PIN), then come back and try again."));
        LinearLayout r = hrow();
        r.setPadding(0, dp(6), 0, 0);
        r.addView(pill("App info", false, v -> appInfo()));
        box.addView(r);
        return box;
    }

    private void showWizard() {
        if (wizardStep < 0) wizardStep = 0;
        if (wizardStep != TOUR) FlowService.tour(null);   // tips during setup only on the tour step
        if (!obStepUsed(wizardStep)) wizardStep++;                          // e.g. no variety page for Japanese
        if (obMoreStep != wizardStep) { obMore = false; obMoreStep = wizardStep; }   // "Other languages" closes on each new page
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setBackgroundColor(BG);
        frame.setFitsSystemWindows(true);
        setContentView(frame);

        // progress dots
        LinearLayout dots = hrow();
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(0, dp(14), 0, dp(2));
        for (int i = 0; i < STEPS; i++) {
            View d = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(5));
            g.setColor(i == wizardStep ? PURPLE : i < wizardStep ? 0xFF6A5ACD : LINE);
            d.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(i == wizardStep ? 20 : 7), dp(7));
            lp.rightMargin = dp(6);
            dots.addView(d, lp);
        }
        frame.addView(dots);

        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(10), dp(20), dp(16));
        sv.addView(root);
        frame.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        root.addView(body);

        LinearLayout nav = hrow();   // filled by each step, then turned into the fixed bottom bar below

        switch (wizardStep) {
            case 0: {
                LinearLayout w = new LinearLayout(this);
                w.setOrientation(LinearLayout.VERTICAL);
                w.setGravity(Gravity.CENTER);
                w.setPadding(0, 0, 0, dp(40));
                sv.setFillViewport(true);
                body.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1));
                ImageView icon = new ImageView(this);
                icon.setImageResource(R.mipmap.ic_launcher);
                icon.setClipToOutline(true);
                GradientDrawable round = new GradientDrawable();
                round.setCornerRadius(dp(24));
                icon.setBackground(round);
                w.addView(icon, new LinearLayout.LayoutParams(dp(72), dp(72)));
                TextView nm = text("YaVoz", 28, true, TEXT);
                nm.setPadding(0, dp(14), 0, dp(4));
                w.addView(nm);
                w.addView(text("A faster way to speak.", 17, false, TEXT));
                TextView tk = text("The setup takes 2 minutes.", 14, false, 0x99FFFFFF);
                tk.setPadding(0, dp(20), 0, 0);
                w.addView(tk);
                for (int k = 0; k < w.getChildCount(); k++) if (w.getChildAt(k) instanceof TextView) ((TextView) w.getChildAt(k)).setGravity(Gravity.CENTER_HORIZONTAL);
                body.addView(w, new LinearLayout.LayoutParams(-1, -1));
                nav.addView(pill("Get started", true, v -> next()));
                break;
            }
            case 1: {
                obMainStep(body, nav);
                break;
            }
            case 2: {
                obLearnStep(body, nav);
                break;
            }
            case VARIETY: {
                obVarietyStep(body, nav);
                break;
            }
            case LEVEL: {
                obLevelStep(body, nav);
                break;
            }
            case 5: {
                obSpeakStep(body, nav);
                break;
            }
            case 6: {
                titleIcon(body, R.drawable.ic_mic, "Microphone", "So YaVoz can hear you when you tap the mic. It only listens while the bubble shows it's recording.");
                if (micAndNotifOk()) { body.addView(ok("Allowed")); nav.addView(pill("Next", true, v -> next())); }
                else nav.addView(pill("Allow", true, v -> askMicAndNotifications()));
                break;
            }
            case 7: {
                titleIcon(body, R.drawable.ic_accessibility, "Turn on the bubble", "Turn on YaVoz in your phone's Accessibility settings, then come back here.");
                if (accessibilityOn()) { body.addView(ok("Turned on")); nav.addView(pill("Next", true, v -> next())); }
                else {
                    // everything else (what it means, where to find it, the greyed-out fix) is one tap away
                    LinearLayout info = new LinearLayout(this);
                    info.setOrientation(LinearLayout.VERTICAL);
                    info.setVisibility(View.GONE);
                    info.addView(disclosure());
                    TextView moreBtn = text(L.t("More info") + "  ▾", 14, true, 0xFFB9A6FF);
                    moreBtn.setPadding(0, dp(14), 0, dp(4));
                    moreBtn.setOnClickListener(v -> {
                        boolean open = info.getVisibility() != View.VISIBLE;
                        info.setVisibility(open ? View.VISIBLE : View.GONE);
                        moreBtn.setText(L.t("More info") + (open ? "  ▴" : "  ▾"));
                    });
                    body.addView(spaced(accessibilityHelp()));   // most people need this: always visible
                    body.addView(moreBtn);
                    body.addView(info);
                    nav.addView(pill("Agree & open settings", true, v -> openAccessibility()));
                    nav.addView(pill("Not now", false, v -> next()));
                }
                break;
            }
            case 8: {
                titleIcon(body, R.drawable.ic_battery, "Keep it running", "Stops your phone from putting the bubble to sleep. YaVoz uses almost no battery when you're not dictating.");
                if (batteryOk()) { body.addView(ok("Allowed")); nav.addView(pill("Next", true, v -> next())); }
                else {
                    nav.addView(pill("Allow", true, v -> askBattery()));
                    nav.addView(pill("Skip", false, v -> next()));
                }
                break;
            }
            case 9: {
                titleIcon(body, R.drawable.ic_key, "Your free voice key", "YaVoz uses Groq to turn your voice into text. It's free — you just need a key.");
                body.addView(note("1. Tap “Get a free key” and sign in (Google works).\n2. Tap “Create API Key”, give it any name, and copy it.\n3. Come back and tap “Paste”."));
                EditText kf = field("gsk_…", prefs.groqKey(), true);
                kf.addTextChangedListener(new Watcher(t -> { prefs.groqKey(t.trim()); }));
                body.addView(spaced(kf));
                LinearLayout kb = hrow();
                kb.setPadding(0, dp(10), 0, 0);
                kb.addView(pill("Get a free key", !keyOk(), v -> open("https://console.groq.com/keys")));
                kb.addView(pill("Paste", false, v -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    ClipData clip = cm.getPrimaryClip();
                    if (clip != null && clip.getItemCount() > 0) {
                        kf.setText(clip.getItemAt(0).coerceToText(this).toString().trim());
                        if (keyOk()) { testKey(true); next(); } else toast("That doesn't look like a Groq key (it starts with gsk_)");
                    } else toast("Copy the key first");
                }));
                body.addView(scroll(kb));
                if (keyOk()) { body.addView(ok("Key added")); nav.addView(pill("Next", true, v -> { testKey(true); next(); })); }
                else nav.addView(pill("Skip for now", false, v -> next()));
                break;
            }
            default: {
                // last step. With the bubbles on (accessibility), it starts as "Meet your bubbles": tapping the box brings up
                // the keyboard + bubbles and the tour runs over this page. After "Got it" the same page becomes "You're set"
                // with the keyboard kept on the box, to try it right away. Without accessibility: straight to "You're set".
                boolean touring = accessibilityOn() && !obTourDone;
                LinearLayout col = narrowCol(body);
                EditText box = field(touring ? "Tap here…" : "Tap here, then tap the mic and talk…", "", false);
                box.setMinLines(2);
                box.setGravity(Gravity.TOP | Gravity.START);
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (touring) {
                    titleIcon(col, R.drawable.ic_touch, "Meet your bubbles", "Tap the box below. Your bubbles appear next to the keyboard and we'll show you what each button does.");
                    prefs.bubbleHintShown(false);
                    FlowService.tour(() -> runOnUiThread(() -> { obTourDone = true; obFocusTry = true; if (wizardStep == TOUR) showWizard(); }));
                    box.setOnFocusChangeListener((v, has) -> { if (has) FlowService.startTourSoon(); });
                    col.addView(spaced(box));
                    nav.addView(pill("Start the tour", true, v -> { box.requestFocus(); imm.showSoftInput(box, 0); FlowService.startTourSoon(); }));
                    nav.addView(pill("Skip the tour", false, v -> {
                        FlowService.tour(null);
                        prefs.bubbleHintShown(true);   // skipped on purpose: don't pop the tips up on the try box
                        obTourDone = true;
                        showWizard();
                    }));
                } else {
                    FlowService.tour(null);
                    prefs.onboarded(true);
                    WhatsNew.markSeen(prefs);   // fresh install: no "what's new" on top of the welcome
                    titleIcon(col, R.drawable.ic_party, "You're set", setupComplete() ? "Now try it: tap the mic and talk."
                            : "Almost: a step was skipped. Open settings to finish it — the bubble needs every step to work.");
                    col.addView(spaced(box));
                    if (obFocusTry) { obFocusTry = false; box.post(() -> { box.requestFocus(); imm.showSoftInput(box, 0); }); }
                    nav.addView(pill("Done", true, v -> showMain()));
                }
                break;
            }
        }
        if (wizardStep > 0 && wizardStep < STEPS - 1) nav.addView(pill("Back", false, v -> {
            wizardStep--;
            while (wizardStep > 0 && !obStepUsed(wizardStep)) wizardStep--;
            showWizard();
        }));
        frame.addView(bottomBar(nav));
    }

    /** The step's buttons as a fixed bottom bar: the first one big and full width, the rest as text links under it. */
    private View bottomBar(LinearLayout nav) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(dp(20), dp(8), dp(20), dp(12));
        java.util.List<View> kids = new java.util.ArrayList<>();
        for (int i = 0; i < nav.getChildCount(); i++) kids.add(nav.getChildAt(i));
        nav.removeAllViews();
        LinearLayout links = hrow();
        links.setGravity(Gravity.CENTER);
        for (int i = 0; i < kids.size(); i++) {
            View k = kids.get(i);
            if (!(k instanceof TextView)) continue;
            TextView src = (TextView) k;
            if (i == 0) {
                TextView big = text(src.getText().toString(), 15, true, TEXT);
                big.setGravity(Gravity.CENTER);
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PURPLE, BLUE});
                g.setCornerRadius(dp(22));
                big.setBackground(g);
                big.setOnClickListener(v -> src.performClick());
                bar.addView(big, new LinearLayout.LayoutParams(-1, dp(44)));
            } else {
                TextView link = text(src.getText().toString(), 13, false, 0xB3FFFFFF);
                link.setPadding(dp(12), dp(8), dp(12), dp(2));
                link.setOnClickListener(v -> src.performClick());
                links.addView(link);
            }
        }
        if (links.getChildCount() > 0) bar.addView(links, new LinearLayout.LayoutParams(-1, -2));
        return bar;
    }

    private void next() {
        wizardStep = Math.min(STEPS - 1, wizardStep + 1);
        while (wizardStep < STEPS - 1 && !obStepUsed(wizardStep)) wizardStep++;
        showWizard();
    }

    /** "Run setup again": everything as on a brand-new install (your saved words and key stay). */
    private void restartAsNew() {
        prefs.onboarded(false);
        prefs.bubbleHintShown(false);   // the hold tips show again too
        obFresh();
        wizardStep = 0;
        showWizard();
    }

    // ───────── language steps ─────────

    private LinearLayout obRow(String label, String right, boolean on, View.OnClickListener l) {
        LinearLayout r = hrow();
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(2), dp(14), dp(2));
        r.setMinimumHeight(dp(40));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(12));
        g.setColor(on ? 0x244ADE80 : CARD);
        g.setStroke(dp(1), on ? 0xFF4ADE80 : LINE);
        r.setBackground(g);
        r.addView(text(label, 15, on, TEXT), new LinearLayout.LayoutParams(0, -2, 1));
        if (right != null) r.addView(text(right, 12, false, MUTED));
        if (on && right == null) {
            TextView ck = text("", 13, false, 0xFF4ADE80);
            Icons.only(ck, R.drawable.ic_check, 18);
            r.addView(ck);
        }
        if (l != null) r.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        r.setLayoutParams(lp);
        return r;
    }

    // the five languages shown first; the rest sit under "Other languages"
    private static final String[] OB_TOP = {"en", "es", "fr", "pt", "de", "it"};
    private boolean obMore;       // "Other languages" opened on this page
    private int obMoreStep = -1;

    /** "Other languages ▾": opens the rest of the list on the same page. */
    private View obOther() {
        LinearLayout r = obRow(L.t("Other languages") + "  ▾", null, false, v -> { obMore = true; showWizard(); });
        ((TextView) r.getChildAt(0)).setTextColor(0xFFB9A6FF);
        ((TextView) r.getChildAt(0)).setGravity(Gravity.CENTER);
        return r;
    }

    /** Up to five codes from OB_TOP (skipping `skip`), with `keep` ones always included; the rest A–Z by name. */
    private java.util.List<String>[] obSplit(java.util.List<String> all, java.util.Collection<String> skip, java.util.Collection<String> keep, java.util.function.Function<String, String> name) {
        java.util.List<String> top = new java.util.ArrayList<>(), rest = new java.util.ArrayList<>();
        for (String k : keep) if (all.contains(k) && !skip.contains(k) && !top.contains(k)) top.add(k);
        for (String k : OB_TOP) if (top.size() < 5 && all.contains(k) && !skip.contains(k) && !top.contains(k)) top.add(k);
        for (String k : all) if (!skip.contains(k) && !top.contains(k)) rest.add(k);
        java.text.Collator col = java.text.Collator.getInstance();
        java.util.Collections.sort(rest, (a, b) -> col.compare(name.apply(a), name.apply(b)));
        @SuppressWarnings("unchecked") java.util.List<String>[] out = new java.util.List[]{top, rest};
        return out;
    }

    private java.util.List<String> spokenCodes() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String[] l : Langs.SPOKEN) if (!l[0].equals("auto")) out.add(l[0]);
        return out;
    }

    private void obMainStep(LinearLayout body, LinearLayout nav) {
        if (obMain == null) obFresh();
        titleIcon(body, R.drawable.ic_globe, "What's your main language?", null);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, 0);
        java.util.List<String>[] sp = obSplit(spokenCodes(), java.util.Collections.emptyList(), java.util.Collections.singletonList(obMain), MainActivity::nameOf);
        java.util.List<String> shown = new java.util.ArrayList<>(sp[0]);
        if (obMore) shown.addAll(sp[1]);
        for (String code : shown) {
            list.addView(obRow(nameOf(code), null, code.equals(obMain), v -> {
                obSpeak.remove(obMain);
                obMain = code;
                if (!obSpeak.contains(obMain)) obSpeak.add(0, obMain);
                if (obLearn != null && Dialects.byId(obLearn).base.equals(obMain)) obLearn = null;
                showWizard();
            }));
        }
        if (!obMore && !sp[1].isEmpty()) list.addView(obOther());
        body.addView(list);
        nav.addView(pill("Next", true, v -> next()));
    }

    /** A big wizard chip (14 sp), purple when picked. */
    private TextView wchip(String label, boolean on, View.OnClickListener l) {
        TextView t = text(label, 14, on, TEXT);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(16));
        g.setColor(on ? PURPLE : CARD);
        g.setStroke(dp(1), on ? PURPLE : LINE);
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }

    private FlowLayout flow() {
        FlowLayout f = new FlowLayout(this, dp(6), dp(6));
        f.setPadding(0, dp(8), 0, dp(2));
        return f;
    }

    // level page: five options, each with a short description and its code
    private static final String[][] OB_LEVELS = {
            {"A1", "Just starting", "A few words and phrases"},
            {"A2", "I get by", "Simple everyday conversations"},
            {"B1", "Pretty good", "Most daily situations"},
            {"B2", "Comfortable", "Natural conversations, some slips"},
            {"C1", "Fluent", "Almost anything, polishing details"}};

    /** Page 1 of 3: which language (tap = on to the next page). */
    private void obLearnStep(LinearLayout body, LinearLayout nav) {
        titleIcon(body, R.drawable.ic_school, "Are you learning a language?", "Lessons and the smart bubble focus on it.");
        java.util.List<String> bases = new java.util.ArrayList<>();
        for (Dialects.D d : Dialects.ALL) if (!bases.contains(d.base)) bases.add(d.base);
        String curBase = obLearn == null ? null : Dialects.byId(obLearn).base;
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, 0);
        java.util.List<String>[] sp = obSplit(bases, java.util.Collections.singletonList(obMain),
                curBase == null ? java.util.Collections.emptyList() : java.util.Collections.singletonList(curBase), b -> L.t(baseName(b)));
        java.util.List<String> shown = new java.util.ArrayList<>(sp[0]);
        if (obMore) shown.addAll(sp[1]);
        for (String b : shown) {
            list.addView(obRow(L.t(baseName(b)), null, b.equals(curBase), v -> {
                if (!b.equals(curBase)) { obLearn = obDefaultDialect(b); obVarPicked = false; }
                next();
            }));
        }
        if (!obMore && !sp[1].isEmpty()) list.addView(obOther());
        body.addView(list);
        nav.addView(pill("Not right now", false, v -> { obLearn = null; next(); }));
    }

    /** The varieties of the language being learned: neutral first, then A–Z by the name shown. */
    private java.util.List<Dialects.D> obVariants() {
        java.util.List<Dialects.D> vars = new java.util.ArrayList<>();
        if (obLearn == null) return vars;
        String base = Dialects.byId(obLearn).base;
        for (Dialects.D d : Dialects.ALL) if (d.base.equals(base)) vars.add(d);
        java.text.Collator col = java.text.Collator.getInstance();
        java.util.Collections.sort(vars, (a, b) -> {
            boolean na = !a.id.contains("-"), nb = !b.id.contains("-");
            if (na != nb) return na ? -1 : 1;
            return col.compare(L.t(placeOf(a)), L.t(placeOf(b)));
        });
        return vars;
    }

    /** Page 2 of 3: which variety (skipped when there's only one). */
    private void obVarietyStep(LinearLayout body, LinearLayout nav) {
        String base = Dialects.byId(obLearn).base;
        titleIcon(body, R.drawable.ic_school, L.t("Which") + " " + L.t(baseName(base)) + "?", null);
        FlowLayout vr = flow();
        for (Dialects.D d : obVariants())
            vr.addView(wchip(d.flag + "  " + L.t(placeOf(d)), obVarPicked && d.id.equals(obLearn), v -> { obLearn = d.id; obVarPicked = true; next(); }));
        body.addView(vr);
        if (obVarPicked) nav.addView(pill("Next", true, v -> next()));
    }

    /** Page 3 of 3: level, five described options with their code. */
    private void obLevelStep(LinearLayout body, LinearLayout nav) {
        titleIcon(body, R.drawable.ic_school, "Your level", null);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, 0);
        for (String[] x : OB_LEVELS) {
            boolean on = obLvlPicked && x[0].equals(obLevel);
            LinearLayout r = obRow(L.t(x[1]), x[0], on, v -> { obLevel = x[0]; obLvlPicked = true; showWizard(); });
            TextView lbl = (TextView) r.getChildAt(0);
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(L.t(x[1]));
            int st = sb.length();
            sb.append("\n").append(L.t(x[2]));
            sb.setSpan(new android.text.style.RelativeSizeSpan(0.8f), st, sb.length(), 0);
            sb.setSpan(new android.text.style.ForegroundColorSpan(MUTED), st, sb.length(), 0);
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), st, sb.length(), 0);
            lbl.setText(sb);
            lbl.setPadding(0, dp(6), 0, dp(6));
            if (on) ((TextView) r.getChildAt(1)).setTextColor(0xFF4ADE80);
            list.addView(r);
        }
        body.addView(list);
        if (obLvlPicked) nav.addView(pill("Next", true, v -> next()));
    }

    private static String placeOf(Dialects.D d) {
        return d.label.contains("·") ? d.label.substring(d.label.indexOf('·') + 1).trim() : d.label;
    }

    private static String baseName(String base) {
        for (Dialects.D d : Dialects.ALL) if (d.base.equals(base)) return d.baseName;
        return base;
    }

    private void obSpeakStep(LinearLayout body, LinearLayout nav) {
        titleIcon(body, R.drawable.ic_mic, "Which languages will you speak to YaVoz?", "What do you want YaVoz to understand?");
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, 0);
        String learnBase = obLearn == null ? null : Dialects.byId(obLearn).base;
        list.addView(obRow(nameOf(obMain), L.t("main"), true, null));
        if (learnBase != null) list.addView(obRow(Dialects.byId(obLearn).flag + "  " + nameOf(learnBase), L.t("learning"), true, null));
        java.util.List<String> skip = new java.util.ArrayList<>();
        skip.add(obMain);
        if (learnBase != null) skip.add(learnBase);
        java.util.List<String>[] sp = obSplit(spokenCodes(), skip, obSpeak, MainActivity::nameOf);
        // the fixed two count toward the five
        java.util.List<String> top = new java.util.ArrayList<>(sp[0]), rest = new java.util.ArrayList<>(sp[1]);
        int room = Math.max(0, 5 - (learnBase != null ? 2 : 1));
        while (top.size() > room && !obSpeak.contains(top.get(top.size() - 1))) rest.add(0, top.remove(top.size() - 1));
        java.util.List<String> shown = new java.util.ArrayList<>(top);
        if (obMore) shown.addAll(rest);
        for (String code : shown) {
            list.addView(obRow(nameOf(code), null, obSpeak.contains(code), v -> {
                if (!obSpeak.remove(code)) obSpeak.add(code);
                showWizard();
            }));
        }
        if (!obMore && !rest.isEmpty()) list.addView(obOther());
        body.addView(list);
        nav.addView(pill("Next", true, v -> { obSave(); next(); }));
    }

    private void title(LinearLayout body, String emoji, String title, String sub) {
        TextView e = text(emoji, 40, false, TEXT);
        body.addView(e);
        TextView t = text(title, 26, true, TEXT);
        t.setPadding(0, dp(10), 0, dp(6));
        body.addView(t);
        TextView st = text(sub, 16, false, 0xFFCFCFE0);
        st.setLineSpacing(dp(3), 1f);
        body.addView(st);
    }

    /** Setup step header with a Material icon in a soft circle. */
    private void titleIcon(LinearLayout body, int icon, String title, String sub) {
        android.widget.ImageView e = Icons.view(this, icon, 24, TEXT);
        e.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x337C4DFF);
        e.setBackground(g);
        body.addView(e, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView t = text(title, 20, true, TEXT);
        t.setPadding(0, dp(8), 0, dp(4));
        body.addView(t);
        if (sub == null) return;
        TextView st = text(sub, 14, false, 0xFFCFCFE0);
        st.setLineSpacing(dp(2), 1f);
        body.addView(st);
    }

    /** A left-aligned column ~65% of the screen wide, so the writing bubble (right side) doesn't cover the text or the box. */
    private LinearLayout narrowCol(LinearLayout body) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        body.addView(col, new LinearLayout.LayoutParams((int) (getResources().getDisplayMetrics().widthPixels * 0.65f), -2));
        return col;
    }

    private View spaced(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        v.setLayoutParams(lp);
        return v;
    }

    private TextView ok(String s) {
        TextView t = text("✅  " + s, 14, true, GREEN);
        t.setPadding(0, dp(10), 0, 0);
        return t;
    }

    /** Plain-language disclosure shown before asking for Accessibility (also what Google Play requires). */
    private View disclosure() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(16));
        g.setColor(CARD);
        g.setStroke(dp(1), LINE);
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        c.setLayoutParams(lp);
        c.addView(text("YaVoz uses Accessibility only to:", 14, true, TEXT));
        c.addView(note("•  notice when you tap into a text box, so the bubble can appear\n"
                + "•  type the words you dictate into that box\n"
                + "•  read the text in that box only when you tap ✨ or 文A, to rewrite or translate it"));
        c.addView(text("It never:", 14, true, TEXT));
        c.addView(note("•  reads password fields\n•  collects anything while you're not using the bubble\n•  taps or acts in apps on its own"));
        c.addView(note("What you dictate (and the text you ask to rewrite or translate) is sent to Groq to process, and isn't stored by YaVoz."));
        return c;
    }

    // ───────── misc actions ─────────

    private boolean accessibilityOn() {
        if (FlowService.instance != null) return true;
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName me = new ComponentName(this, FlowService.class);
        return enabled.contains(me.flattenToString()) || enabled.contains(me.flattenToShortString());
    }

    private void appInfo() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private void openSamsungBattery() {
        String[][] targets = {
                {"com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"},
                {"com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"},
        };
        for (String[] t : targets) {
            try { startActivity(new Intent().setComponent(new ComponentName(t[0], t[1]))); return; } catch (Exception ignored) { }
        }
        try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception ignored) { }
    }

    /** quiet (setup): say nothing when the key works — the message would land on top of the next steps. */
    private void testKey(boolean quiet) {
        if (!quiet) toast("Testing…");
        new Thread(() -> {
            String msg;
            try {
                String out = Groq.translate(prefs, "Hello, how are you?", Langs.byId("es-CO"));
                msg = "✅ Key works (" + prefs.llmModel() + "): “" + out + "”";
            } catch (Exception e) {
                msg = "⚠ " + e.getMessage();
            }
            final String m = msg;
            if (quiet && m.startsWith("✅")) return;
            runOnUiThread(() -> Toast.makeText(this, m, Toast.LENGTH_LONG).show());
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (wizardStep >= 0) {
            if (wizardStep == 1 && stepDone(1)) wizardStep++;
            showWizard();
            return;
        }
        buildChecklist();
    }

    // ───────── UI kit ─────────

    private interface BoolCb { void on(boolean b); }
    private interface StrCb { void on(String s); }

    private static final class Watcher implements TextWatcher {
        final StrCb cb;
        Watcher(StrCb cb) { this.cb = cb; }
        public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        public void onTextChanged(CharSequence s, int a, int b, int c) { }
        public void afterTextChanged(Editable e) { cb.on(e.toString()); }
    }

    private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    private TextView text(String s, float size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(L.t(s));
        t.setTextSize(size);
        t.setTextColor(color);
        Fonts.apply(t, size, bold);   // Fraunces for big titles, Nunito for the rest
        return t;
    }

    private TextView label(String s) {
        TextView t = text(s, 13, true, MUTED);
        t.setAllCaps(true);
        t.setLetterSpacing(0.06f);
        t.setPadding(0, dp(4), 0, dp(8));
        return t;
    }

    private TextView note(String s) {
        TextView t = text(s, 13, false, MUTED);
        t.setPadding(0, dp(6), 0, dp(6));
        return t;
    }

    private LinearLayout hrow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private HorizontalScrollView scroll(View content) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(content);
        return h;
    }

    /** A card with an emoji badge, title and subtitle; returns the body to add content to. */
    private LinearLayout card(LinearLayout parent, String emoji, String title, String subtitle) {
        TextView badge = text(emoji, 18, false, TEXT);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x557C4DFF, 0x55286EFF});
        bg.setCornerRadius(dp(12));
        badge.setBackground(bg);
        return card(parent, badge, title, subtitle);
    }

    /** A bubble button, drawn in your theme, as a section / feature icon. */
    private View iconOf(BubbleButton.Kind kind) {
        Theme t = Theme.byId(prefs.theme());
        android.widget.FrameLayout f = new android.widget.FrameLayout(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(t.capsule);
        g.setCornerRadius(dp(12));
        g.setStroke(Math.max(1, dp(1)), t.stroke);
        f.setBackground(g);
        BubbleButton b = new BubbleButton(this, kind, t);
        b.setClickable(false);
        f.addView(b, new android.widget.FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        return f;
    }

    /** The smart bubble's face (globe in translate-only mode). */
    private View smileIcon() {
        Theme t = Theme.byId(prefs.theme());
        android.widget.ImageView f = Icons.view(this, Icons.face(prefs.askMode()), 22, TEXT);
        f.setPadding(dp(9), dp(9), dp(9), dp(9));
        faces.add(f);
        GradientDrawable g = new GradientDrawable();
        g.setColor(t.capsule);
        g.setCornerRadius(dp(12));
        g.setStroke(Math.max(1, dp(1)), t.stroke);
        f.setBackground(g);
        return f;
    }

    /** The bubble exactly as it looks, with each button's name and switch right beside it. */
    private View featurePanel() {
        Theme t = Theme.byId(prefs.theme());
        int b = dp(36), gap = dp(6);
        LinearLayout panel = hrow();
        panel.setGravity(Gravity.TOP);

        LinearLayout icons = new LinearLayout(this);
        icons.setOrientation(LinearLayout.VERTICAL);
        icons.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);

        // smart bubble sits on top of the capsule, like on screen
        featIcons.clear();
        View smile = new SparkleFace(this, t, Icons.face(prefs.askMode()));
        faces.add(((SparkleFace) smile).face);
        smile.setAlpha(prefs.askBubble() ? 1f : 0.3f);
        featIcons.put("ask", smile);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(b + dp(8), b + dp(8));
        sl.bottomMargin = gap;
        sl.gravity = Gravity.CENTER_HORIZONTAL;
        icons.addView(smile, sl);
        rows.addView(featRow("Smart bubble", prefs.askBubble(), v -> { prefs.askBubble(v); FlowService.reload(); applySections(); }), rowLp(b + dp(8), gap));

        LinearLayout capsule = new LinearLayout(this);
        capsule.setOrientation(LinearLayout.VERTICAL);
        capsule.setPadding(dp(4), dp(4), dp(4), dp(4));
        GradientDrawable cg = new GradientDrawable();
        cg.setColor(t.capsule);
        cg.setCornerRadius(t.cornerDp < 0 ? dp(30) : dp(t.cornerDp));
        cg.setStroke(Math.max(1, dp(1)), t.stroke);
        capsule.setBackground(cg);
        Object[][] F = {
                {BubbleButton.Kind.EDIT, "Text improvement", prefs.featImprove()},
                {BubbleButton.Kind.TRANSLATE, "Translation", prefs.translateEnabled()},
                {BubbleButton.Kind.MIC, "Dictation", prefs.featDictate()}};
        for (int i = 0; i < F.length; i++) {
            BubbleButton bb = new BubbleButton(this, (BubbleButton.Kind) F[i][0], t);
            bb.setClickable(false);
            bb.setAlpha((Boolean) F[i][2] ? 1f : 0.3f);
            featIcons.put(i == 0 ? "improve" : i == 1 ? "translate" : "dictate", bb);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(b, b);
            if (i < F.length - 1) bl.bottomMargin = gap;
            capsule.addView(bb, bl);
            final int k = i;
            // first row lines up with the capsule's padding
            LinearLayout.LayoutParams rl = rowLp(b, i < F.length - 1 ? gap : 0);
            if (i == 0) rl.topMargin = dp(4);
            rows.addView(featRow((String) F[i][1], (Boolean) F[i][2], v -> {
                if (k == 0) prefs.featImprove(v); else if (k == 1) prefs.translateEnabled(v); else prefs.featDictate(v);
                FlowService.reload(); applySections();
            }), rl);
        }
        LinearLayout.LayoutParams cpl = new LinearLayout.LayoutParams(-2, -2);
        cpl.gravity = Gravity.CENTER_HORIZONTAL;
        icons.addView(capsule, cpl);

        panel.addView(icons);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -2, 1);
        rp.setMarginStart(dp(14));
        panel.addView(rows, rp);
        return panel;
    }

    private LinearLayout.LayoutParams rowLp(int h, int gapBelow) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, h);
        l.bottomMargin = gapBelow;
        return l;
    }

    private View featRow(String title, boolean value, BoolCb cb) {
        LinearLayout r = (LinearLayout) toggle(title, null, value, PURPLE, cb);
        r.setPadding(0, 0, 0, 0);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    /** Icon on the left of a switch row. */
    private View withIcon(View icon, View row) {
        LinearLayout r = (LinearLayout) row;
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(40), dp(40));
        l.setMarginEnd(dp(12));
        l.gravity = Gravity.CENTER_VERTICAL;
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(icon, 0, l);
        return r;
    }

    private LinearLayout card(LinearLayout parent, View badge, String title, String subtitle) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(22));
        g.setColor(CARD);
        g.setStroke(dp(1), LINE);
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        parent.addView(c, lp);

        LinearLayout head = hrow();
        head.setPadding(0, 0, 0, dp(12));
        head.setGravity(Gravity.CENTER_VERTICAL);
        // titles stand on their own — no emoji / icon in front
        TextView ttl = text(title, 18, true, TEXT);
        ttl.setPadding(0, 0, 0, 0);
        head.addView(ttl, new LinearLayout.LayoutParams(0, -2, 1));
        // explanations stay folded away behind a small ⓘ — tap to read
        LinearLayout infoBox = new LinearLayout(this);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setVisibility(View.GONE);
        infoBox.setPadding(0, 0, 0, dp(10));
        TextView ib = infoButton(infoBox);
        head.addView(ib);
        c.addView(head);
        c.addView(infoBox);
        if (subtitle != null) infoBox.addView(text(subtitle, 13, false, MUTED));
        else ib.setVisibility(View.GONE);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setTag(infoBox);
        c.addView(body);
        return body;
    }

    private TextView infoButton(View target) {
        TextView i = text("", 17, false, MUTED);
        Icons.only(i, R.drawable.ic_info, 18);
        i.setPadding(dp(10), dp(4), dp(4), dp(4));
        i.setOnClickListener(v -> {
            boolean open = target.getVisibility() != View.VISIBLE;
            target.setVisibility(open ? View.VISIBLE : View.GONE);
            i.setTextColor(open ? PURPLE : MUTED);
            Icons.only(i, R.drawable.ic_info, 18);
        });
        return i;
    }

    /** Adds an explanation to a card's folded ⓘ area. */
    private void info(LinearLayout cardBody, String s) {
        Object tag = cardBody.getTag();
        if (!(tag instanceof LinearLayout)) { cardBody.addView(note(s)); return; }
        LinearLayout box = (LinearLayout) tag;
        TextView t = text(s, 13, false, MUTED);
        t.setPadding(0, dp(4), 0, 0);
        box.addView(t);
        // the card's ⓘ is the last view in its header row
        View head = ((android.view.ViewGroup) box.getParent()).getChildAt(0);
        if (head instanceof LinearLayout) {
            LinearLayout hd = (LinearLayout) head;
            hd.getChildAt(hd.getChildCount() - 1).setVisibility(View.VISIBLE);
        }
    }

    private TextView pill(String label, boolean primary, View.OnClickListener l) {
        TextView p = text(label, 14, true, TEXT);
        p.setGravity(Gravity.CENTER);
        p.setPadding(dp(16), dp(9), dp(16), dp(9));
        GradientDrawable g = primary
                ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PURPLE, BLUE})
                : new GradientDrawable();
        if (!primary) { g.setColor(CARD2); g.setStroke(dp(1), 0x33FFFFFF); }
        g.setCornerRadius(dp(20));
        p.setBackground(g);
        p.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(8);
        p.setLayoutParams(lp);
        return p;
    }

    private TextView chip(String label, boolean on) {
        TextView c = text(label, 12, on, on ? TEXT : 0xFFCFCFE0);
        c.setPadding(dp(10), dp(5), dp(10), dp(5));
        GradientDrawable g = on
                ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PURPLE, BLUE})
                : new GradientDrawable();
        if (!on) { g.setColor(CARD2); g.setStroke(dp(1), 0x22FFFFFF); }
        g.setCornerRadius(dp(18));
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(6);
        c.setLayoutParams(lp);
        return c;
    }

    private EditText field(String hint, String value, boolean secret) {
        EditText e = new EditText(this);
        e.setHint(L.t(hint));
        e.setText(value);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF6A6A80);
        e.setTextSize(15);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        if (secret) {
            e.setSingleLine(true);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor(0xFF12121A);
        g.setStroke(dp(1), 0x33FFFFFF);
        e.setBackground(g);
        e.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    /** Slider track with a dot at every stop; the filled part and the dots it reaches are in the accent colour. */
    static final class StepTrack extends android.graphics.drawable.Drawable {
        private final int stops, on, off;
        private final float line, r;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        StepTrack(int stops, int on, int off, float line, float dotRadius) { this.stops = stops; this.on = on; this.off = off; this.line = line; this.r = dotRadius; }
        @Override public void draw(android.graphics.Canvas cv) {
            android.graphics.Rect b = getBounds();
            float cy = b.exactCenterY(), frac = getLevel() / 10000f, xFill = b.left + b.width() * frac;
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeWidth(line);
            paint.setColor(off);
            cv.drawLine(b.left, cy, b.right, cy, paint);
            paint.setColor(on);
            if (xFill > b.left) cv.drawLine(b.left, cy, xFill, cy, paint);
            for (int i = 0; i < stops; i++) {
                float f = stops == 1 ? 0 : i / (float) (stops - 1);
                paint.setColor(f <= frac + 0.001f ? on : off);
                cv.drawCircle(b.left + b.width() * f, cy, r, paint);
            }
        }
        @Override protected boolean onLevelChange(int level) { invalidateSelf(); return true; }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Bubble size: a 3-stop slider (Small / Medium / Large), resizes the bubble straight away. */
    private View sizeSlider() {
        String[] names = {"Small", "Medium", "Large"};
        LinearLayout outer = hrow();
        outer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(10), 0, dp(6));
        // live preview: the real writing bubble at the chosen size, in your theme
        android.widget.FrameLayout preview = new android.widget.FrameLayout(this);
        preview.setMinimumHeight(dp(3 * 46 + 2 * 5 + 10));
        sizePreview = preview;
        refreshSizePreview();
        LinearLayout head = hrow();
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text("Bubble size", 16, true, TEXT), new LinearLayout.LayoutParams(0, -2, 1));
        TextView val = text(names[prefs.bubbleSize()], 14, false, MUTED);
        head.addView(val);
        box.addView(head);
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(2);
        sb.setProgress(prefs.bubbleSize());
        sb.setProgressDrawable(new StepTrack(3, BLUE, 0xFF55556A, dp(4), dp(4)));
        sb.setSplitTrack(false);
        sb.setThumbTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        sb.setPadding(dp(10), dp(12), dp(10), dp(4));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar s, int v, boolean user) {
                if (!user || v == prefs.bubbleSize()) return;
                prefs.bubbleSize(v);
                val.setText(L.t(names[v]));
                refreshSizePreview();
                FlowService.reload();
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar s) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar s) { }
        });
        box.addView(sb);
        LinearLayout labels = hrow();
        labels.setPadding(dp(4), 0, dp(4), 0);
        for (int i = 0; i < 3; i++) {
            TextView t = text(names[i], 12, false, MUTED);
            t.setGravity(i == 0 ? Gravity.START : i == 2 ? Gravity.END : Gravity.CENTER_HORIZONTAL);
            labels.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.addView(labels);
        outer.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(72), -2);
        pl.setMarginStart(dp(12));
        outer.addView(preview, pl);
        return outer;
    }

    private android.widget.FrameLayout sizePreview;

    /** Redraws the size preview in the current theme and size (slider moved or theme picked). */
    private void refreshSizePreview() {
        if (sizePreview == null) return;
        sizePreview.removeAllViews();
        sizePreview.addView(sizedBubble(Theme.byId(prefs.theme()), prefs.bubbleBtnDp()), new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }

    /** The writing bubble exactly as FlowService builds it (same padding, button size and gap), for the size preview. */
    private View sizedBubble(Theme t, int btnDp) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(4), dp(5), dp(4), dp(5));
        if (t.mini) b.setBackground(MiniFx.frost(getResources().getDisplayMetrics().density, false, 40));   // frosted pill
        else {
            GradientDrawable cap = new GradientDrawable();
            cap.setColor(t.capsule);
            cap.setCornerRadius(t.cornerDp < 0 ? dp(40) : dp(t.cornerDp));
            cap.setStroke(Math.max(1, dp(1)), t.stroke);
            b.setBackground(t.matrix ? new MatrixFx.PixelDrawable(t.capsule, t.stroke, Math.max(1, dp(1)), dp(2.5f)) : cap);
        }
        java.util.List<BubbleButton.Kind> kinds = new java.util.ArrayList<>();
        if (prefs.featImprove()) kinds.add(BubbleButton.Kind.EDIT);
        if (prefs.translateEnabled()) kinds.add(BubbleButton.Kind.TRANSLATE);
        if (prefs.featDictate()) kinds.add(BubbleButton.Kind.MIC);
        int size = dp(btnDp);
        for (int i = 0; i < kinds.size(); i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
            if (i < kinds.size() - 1) p.bottomMargin = dp(5);
            BubbleButton btn = new BubbleButton(this, kinds.get(i), t);
            btn.setClickable(false);
            b.addView(btn, p);
        }
        return b;
    }

    private View toggle(String title, String sub, boolean value, int accent, BoolCb cb) {
        LinearLayout r = hrow();
        r.setPadding(0, dp(10), 0, dp(10));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView s = null;
        if (sub != null) {
            s = text(sub, 13, false, MUTED);
            s.setPadding(0, dp(2), dp(10), 0);
            s.setVisibility(View.GONE);
        }
        LinearLayout titleRow = hrow();
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(text(title, 16, true, TEXT));
        if (s != null) titleRow.addView(infoButton(s));
        t.addView(titleRow);
        if (s != null) t.addView(s);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        sw.setChecked(value);
        int[][] states = {{android.R.attr.state_checked}, {}};
        // Android's own switch track is see-through, which made "on" look dim. Solid pills instead:
        // on = full-strength accent with a white knob, off = dark grey with a grey knob.
        GradientDrawable track = new GradientDrawable();
        track.setShape(GradientDrawable.RECTANGLE);
        track.setCornerRadius(dp(15));
        track.setSize(dp(50), dp(30));
        track.setColor(new ColorStateList(states, new int[]{accent, 0xFF2E2E3A}));
        track.setStroke(dp(1), new ColorStateList(states, new int[]{accent, 0xFF4A4A5A}));
        GradientDrawable knob = new GradientDrawable();
        knob.setShape(GradientDrawable.OVAL);
        knob.setSize(dp(24), dp(24));
        knob.setColor(new ColorStateList(states, new int[]{Color.WHITE, 0xFF8A8A9A}));
        android.graphics.drawable.InsetDrawable thumb = new android.graphics.drawable.InsetDrawable(knob, dp(3));
        sw.setTrackDrawable(track);
        sw.setThumbDrawable(thumb);
        sw.setThumbTintList(null);
        sw.setTrackTintList(null);
        sw.setSwitchMinWidth(dp(50));
        sw.setOnCheckedChangeListener((v, on) -> cb.on(on));
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
        return r;
    }

    private void toast(String s) { Toast.makeText(this, L.t(s), Toast.LENGTH_SHORT).show(); }

    private void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) { }
    }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }
}
