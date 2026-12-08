# YaVoz (Android, formerly VoxFlow) — handoff notes

Read this first in a new session. It's the state of the Android app and how Thierry likes to work.

## How Thierry works (follow these)

- **Questions get answers only.** If he asks a question or describes a problem, explain and propose — don't edit, build or push.
- **Build only on an explicit "go" / "build it" / "do it".** List the planned changes, then wait.
- **Beta channel for every test build.** Publish publicly only when he asks ("push the update for the public").
- Blunt, pragmatic answers; push back when something is a bad idea. Short replies; no recaps.
- He tests on a **Samsung Galaxy S24** (Android 14, ~360×780 dp). Mockups help him decide — draw at that scale.
- Never commit or embed a Groq API key in the app or repo. Users paste their own key.
- The bug-report email in the app is his and approved for that use only; don't spread it elsewhere.
- Don't trigger Mac or Windows builds (see CI below).

## Repo, build, release

- Repo `thimith/freeflow-mac`; Android app in `android/`, package `com.freeflow.bubble`, plain Java, minSdk 29, target/compile 35.
- Work on branch **`beta`**. Push with `git -c push.negotiate=true push -q origin beta`.
- CI: `.github/workflows/android.yml` builds on pushes to `main` and `beta` touching `android/**`.
  - Version = `1.(run − 44)`, code = run number.
  - beta → tag `android-beta-v<V>.<run>`, prerelease, APK `VoxFlow-v<V>-beta.apk`
  - main → tag `android-v<V>.<run>`, public release, APK `VoxFlow-v<V>.apk`
- **Public release** = `git push origin beta:main` (fast-forward). Update `WhatsNew.java` (bump `ID`, write `LATEST` lines + EN/FR/ES in `L.java`) before a public release.
- Mac `build.yml` ignores `android/**`, `windows/**`, `remote/**`, `docs/**` — editing `build.yml` itself triggers a Mac build (cancel it).
- Docs-only commits: add `[skip ci]` to the message to avoid a pointless APK build.
- Commit trailer used in this project:
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>` + the session line.
- Download page: repo `thimith/voxflow` → https://thimith.github.io/voxflow/ (fetches the latest `android-v` release). The share button links there.
- Remote config: `remote/android.json` (support text, model overrides like `ask_fast_model`).
- Beta updates in the app: tap the version 7× in settings (`Prefs.betaUpdates`).
- Last public release: first YaVoz public release on 8 Dec 2026 (after beta 1.91). What's New ID 13.
- Dependencies: Konfetti (`nl.dionsegijn:konfetti-xml:2.0.4`), `android.useAndroidX=true`. Size isn't a concern for him ("20 MB is fine") — cool libraries are welcome.
- Icons: Material Symbols Rounded as VectorDrawables (`res/drawable/ic_*.xml`, viewport 960, `translateY=960`), generated from the `@material-symbols/svg-400` / `svg-300` npm packages (the workspace's shell can install npm packages; it can't browse websites like LottieFiles).
- Fonts (SIL OFL, `assets/fonts/`): **Fraunces** for big titles/words (≥20 sp bold), **Nunito** for everything else — via `Fonts.apply()` in the `text()` helpers.

## Names (use these everywhere)

- **YaVoz** is the app name (renamed from VoxFlow on 7 Dec 2026; "ya" = now/already, "voz" = voice). Play listing title planned: "YaVoz: One-Tap Translator". Deliberately still VoxFlow: package `com.freeflow.bubble` (Play app ID still undecided), the backup folder/file `Downloads/VoxFlow/VoxFlow words backup.csv` (so restores keep working), the CI APK file name `VoxFlow-v*.apk` (download page / updater), the download page URL, and the old 1.00 rename line in `L.java`.

- **Writing bubble** — the 3-button bubble next to the keyboard: Improve (wand), Translate (文A), Dictate (mic).
- **Smart bubble** — the round bubble at the screen edge you talk to. Modes: **Translate only** (thin globe), **Mostly translate** (thin smile), **Assistant** (thin sparkles). Icons via `Icons.face(mode)`; mode ids `translate` / `lean` / `general`.
- **My List** — your saved words (not "My words"). Buttons say **+ My List** / **✓ My List**.
- **Daily words** (not Discover), **Verbs** (the grammar section), **Learned** (a word you know; stays in the list).

## Main files

- `FlowService.java` — accessibility service: writing bubble, recording, insert/paste, Improve/Translate, smart-bubble flow (`askProcess` → `askAnswer`, `askText` for typed questions, `askSave` for + My List), first-run tips, settings-sync (`settingsSig`).
- `AskBubble.java` — smart bubble UI: face, waveform strip, mode label above it, the 3 buttons under it (keyboard → lessons → mode), answer card (+ My List / Close), type box. Hold = opens settings.
- `ReviewActivity.java` — the lessons: home page, Quiz my list, Daily words (4 rounds), Verbs, My List, Add a word, word card.
- `Learn.java` — Daily words sets (`DailySet`, 6 words, rounds Meet → Recognise → Recall → Match), packs, known/seen, verb-quiz generation (JSON mode), streak (`practiced`, `streak`), mistakes.
- `AskHistory.java` — saved words (weight: 1 = new … 0 = Learned; Show less halves it). `Backup.java` CSV backup in Download/VoxFlow.
- `MainActivity.java` — settings + the first-run setup wizard (9 steps, fixed bottom button; language steps 1–4 built from `ob*` fields; "Run setup again" = fresh start).
- `Groq.java` — Whisper + chat calls (`askQuick`, `askContext`, `voiceEdit` returns a `CHANGE:` summary into `lastChange`, `learnChat`, `learnJson`, `transcribeAs`). Retries once on rate limits.
- `TipOverlay.java` (first-run tips with arrows), `MatchView.java` (drag-lines round), `ScratchView.java` (scratch-card foil over the quiz answer), `FlowLayout.java` (wrapping chips), `Fonts.java`, `L.java` (EN/FR/ES strings, keyed by English).

## Current behaviour (as of 1.61)

- **Lessons home** (design "B"): date + 🔥 streak, greeting in the learning language, a compact top card (Daily words continue/start, or Quiz my list once done, with a round ▶), then a calm Practise list (Quiz my list, Verbs, My List, Add a word, Your mistakes). Paused exercises show a **▶ Continue** chip.
- In an exercise: **← Home** pauses (place kept); **End** (top right) confirms, then discards (Daily words restart at round 1; scores reset).
- **Quiz my list**: Learned (green, piggy-bank fly-in animation) / Show less / Next. Answer card: scratch-card foil ("Scratch to peek"), scraped off like a coin edge (silver foil, streaky lanes, no haptics), past ~60% the rest fades and the answer counts as revealed; Tap to reveal at the bottom.
- **Daily words**: 6 words, 4 rounds, misses come back within a round, mute icon top-right of the round header, **+ My List** in the middle button, results with a + per word and **Done**. Perfect set → confetti.
- **Verbs**: collapsible tense menu (with All verbs / Irregular only switch inside), 2×2 multiple choice, full conjugation table + example after answering. First question loads alone, the rest in the background.
- **My List**: newest first, score bar (5 blocks), Learned tag, Hide learned words switch, ✕ with Undo, tap a word for its card, + Add a word (type either language, check/edit the suggestion), ⋯ for export / restore / check words.
- **Smart bubble**: tap = record with waveform + mode label above + 3 buttons below; answer card has + My List (only saved when tapped) and Close. Typed questions go through the same answer flow. Thierry is happy with tap-to-record as it is (decided 7 Dec 2026). Tapping Type it / Lessons / ✕ while recording (and ✕ on the writing bubble's Dictate / Voice edit strip) plays a ~¼ s "discarded" animation, no vibration (bars flatten into a red line, strip shrinks into the bubble) before opening. The Type it box hides the writing bubble and has its own mic on the right of the field (dictates into the box).
- **Writing bubble**: Translate menu hides the language being typed (on-device detection, ≥70% confidence); Improve shows a short "what changed" chip above Undo.
- **Setup wizard** (11 steps, `STEPS`/`TOUR` in MainActivity): welcome (centered), main language (no subtitle), learning language → variety (neutral first, A–Z; skipped for one-variety languages) → level (5 rows: Just starting A1 … Fluent C1, each with a description), languages you speak ("What do you want YaVoz to understand?"), mic, accessibility, battery, Groq key (checked quietly), then **Meet your bubbles**: tap the box → keyboard + bubbles → the tour runs over the page (`FlowService.tour()`); after Got it the same page becomes "You're set" with the keyboard on the box. Language pages show 5 (OB_TOP + your picks) and "Other languages ▾". Tour (TipOverlay): solid background, both whole bubbles faded through (~35%), the explained one lit with a ring; slides: AI dictation (+ strip) › Translate (+ 2 of your languages) › Improve (+ 2 things to say) › Multi-use smart bubble (modes at top) › While it listens (strip + 3 buttons drawn like the app, an arrow to each) › Hold me writing bubble (real-style hold menu, 2 example texts, copy icons) › Hold me smart bubble ("Opens Settings"). Setup UI is compact on purpose (Thierry: "not an app for children"). Fresh setup resets the theme to `Theme.ALL[0]` (Aurora). Mockup of the flow: https://claude.ai/artifact/FK3bou5eQvGdAbnkC3D7VD

- **Settings header** (7 Dec 2026): no Support / Buy me a coffee anywhere any more (header pill, card and the 30-min pop-up are gone). Header shows a bigger **Share with a friend** button and "🎙️ X h Y min transcribed so far" (`Prefs.recordedMs`, counted by `Support.add` for every recording incl. the Type it box mic). Bottom card is **Share VoxFlow**.

- **Matrix theme** (7 Dec 2026, option "I" from the bubble-shape canvas): pixel stair-step corners on the writing bubble, buttons, smart bubble, strip, translate menu and answer card (`MatrixFx.PixelDrawable`). Idle = nothing moves. Recording = glitch twitch + lime slice, and a status line typed above the strip (UPLINK / CONNECTION SECURE / AGENTS DETECTED…; the strip window is taller by `RecordingStrip.extraHeight`). Processing = falling code in the button; the dictation strip stays as a readout (DECRYPTING ▮▮▯ / PATCHING) then ACCESS GRANTED / PATCH APPLIED / SIGNAL LOST. Done = pixel check, error = pixel X. Code rain (`MatrixRainFx`) follows the Full-screen effects switch: ON = movie-style, every column streams under a ~62% dark-green veil that leaves the writing bubble clear (thins to every other column only if the phone drops below ~22 fps); OFF = a few drips around the bubble. All gated on `theme.matrix`.
- **Arc reactor theme** (7 Dec 2026): rings spin slower while recording; red REC light in the strip just left of the ✕. Effect `ArcSonarFx` ("target lock", option C): sonar rings from the bubble, contacts locked with brackets + `TGT-03 18m`, shockwave when done. Voice edit also locks onto the text field (TARGET · TEXT); Translate does one radar sweep onto the field. Runs for Dictate, Voice edit, Translate and the smart bubble (smart bubble effects are Arc-only). Full-screen switch off (or battery saver) = no overlay at all, only the bubble's own rings + REC light. All gated on `theme.arc`.
- **Mini icons theme** (7 Dec 2026, #5 of 8, id `mini`; replaced the short-lived Mini rings): barely-there look, all code in `MiniFx` + `theme.mini` branches. No capsule, no circles: bare white icons (~18 dp, soft dark shadow so they read on light and dark apps) at the normal button spacing; smart bubble = its mode icon (globe / smile / sparkles) in white. Recording: the `RecordingStrip` window is transparent and draws one thin white wave line from the icon with a little × at the far end (`setSide`); the other icons fade. Working: the strip stays (like Matrix) as a faint line with a green dash sliding along it; done: small green check. Hold: the icon dips (`startHold`). Translate menu shows names only. Smart bubble: mode name above (mode colour), "Type it · Lessons · Mode" as words under the icon, answer card with text buttons. No full-screen effect. Update 8 Dec (Thierry): flat dark see-through pill behind the three icons and a matching circle behind the smart bubble (`MiniFx.frost`, ~58% dark, thin light edge; a true background blur isn't available to overlay windows from public APIs, so it's a dark tint); wave line and × stay bare; smart bubble labels are white (no mode colours) on slim frosted chips; icons, line and × scale with Bubble size (`MiniFx.iconScale`, `setMiniScale`); Translate quick menu is one vertical column in every theme (no 2×2 grid; Mini icons also drops the "Translate to" title and flags). Settings size preview also refreshes when the theme changes. Mockup: https://claude.ai/artifact/1av84D8Xoc1nctpmafKbRK
- **Bubble size preview** (7 Dec 2026): Settings › Bubble size shows the real writing bubble (current theme, real padding/size/gap via `sizedBubble`) beside the slider and resizes it live.

- **Always-on bubble** (8 Dec 2026): `App` (Application) starts `Diag` + schedules `BubbleWatch`. `Diag` keeps its file across restarts (loads old lines, `── YaVoz started (after a crash / after phone restart)` markers, dated timestamps), records full crashes via a default uncaught-exception handler, and saves in batches (3 s). `BubbleWatch`: boot / app-update receiver + 15-min JobScheduler job + check on Settings resume; if the accessibility service was on and now isn't, one silent "Bubble is off" notification opening Accessibility settings. Switch: Advanced › More bubble options › "Alert me if the bubble gets switched off" (`Prefs.offAlert`, on by default). Battery: Arc reactor rings stand still when idle (no redraw loop); `refresh()` returns early (no screen search, no log) when the keyboard is down and the bubble is hidden. Rule: no theme may redraw in a loop while idle.
- **Full-screen effects** switch (Theme card): off by default, only shown for themes with `Theme.fullFx` (Bubblegum, Matrix; set it for new themes with a full-screen effect), text from `Theme.fullFxBlurb()`.

- **Bubble size** (Writing bubble card): 3-stop slider Small/Medium/Large = 34/40/46 dp buttons (`Prefs.bubbleSize()`, `bubbleBtnDp()`), default Medium; old "Large bubble" on → Large. Smart bubble follows it (40/46/52 dp, its 3 buttons 30/36/42). Slider track = `MainActivity.StepTrack` (dots at the stops).

## Ideas discussed but not built

- **Lottie** animations (welcome mascot, end-of-set celebration, waveform) — needs animation files; Thierry can pick them on lottiefiles.com and send links/files.
- **Rive** animated face for the smart bubble (reacts while listening/thinking/answering).
- Share message and download page still say "Free" — awaiting his yes to change.
- **Play Store** prep: decide the app ID before publishing (it's permanent), back up the signing key (currently only in CI), a Play variant without the self-updater/coffee link, privacy policy, AAB build.
- Discover/Daily words flowing into the main quiz over time (the old "quiz mix") — offered, no answer.
