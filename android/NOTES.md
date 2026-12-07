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
- Last public release: **1.47**. Latest beta at time of writing: **1.61**.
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
- **Setup wizard** (9 steps): welcome ("A faster way to speak." / "The setup takes 2 minutes."), main language, learning language (accordion: language → variety → level; answered questions fold into a line with Change; after the level answer it shows "Your level: A2 · Elementary" + A1–C1 chips), languages you speak (Next saves the language answers; Translate button defaults on, switch off under Features), mic, accessibility, battery, Groq key, then one last step: **Meet your bubbles** (tap the box → keyboard + bubbles → tour runs over the page (solid dark veil) via `FlowService.tour()`; after Got it the same page becomes "You're set" with the keyboard kept on the box to try it; Skip the tour skips the tips for good; no accessibility → straight to You're set, tips later). Welcome is centered; tour/done text + box use a left 65% column so the writing bubble doesn't cover them. Tour = one screen each: Dictate › Translate › Improve › Smart bubble ("Always available", Tap and talk) › its 3 buttons (drawn strip + Type it / Lessons / Mode lines) › hold writing bubble › hold smart bubble (writing-bubble hold tip shows a small drawn hold menu). Variety lists: neutral first, then A–Z. The "Your languages" summary page was removed (7 Dec 2026). their overlay is solid dark (only the lit bubble shows) and tip text has a dark halo. Key check in setup is silent unless the key fails. Setup UI is deliberately compact (Thierry: "not an app for children"): 20 sp titles, 40 dp rows, 14 sp chips, 44 dp main button. Fresh setup (new install or Run setup again) resets the theme to `Theme.ALL[0]`.

- **Settings header** (7 Dec 2026): no Support / Buy me a coffee anywhere any more (header pill, card and the 30-min pop-up are gone). Header shows a bigger **Share with a friend** button and "🎙️ X h Y min transcribed so far" (`Prefs.recordedMs`, counted by `Support.add` for every recording incl. the Type it box mic). Bottom card is **Share VoxFlow**.

- **Matrix theme** (7 Dec 2026, option "I" from the bubble-shape canvas): pixel stair-step corners on the writing bubble, buttons, smart bubble, strip, translate menu and answer card (`MatrixFx.PixelDrawable`). Idle = nothing moves. Recording = glitch twitch + lime slice, and a status line typed above the strip (UPLINK / CONNECTION SECURE / AGENTS DETECTED…; the strip window is taller by `RecordingStrip.extraHeight`). Processing = falling code in the button; the dictation strip stays as a readout (DECRYPTING ▮▮▯ / PATCHING) then ACCESS GRANTED / PATCH APPLIED / SIGNAL LOST. Done = pixel check, error = pixel X. Code rain (`MatrixRainFx`) follows the Full-screen effects switch: ON = movie-style, every column streams under a ~62% dark-green veil that leaves the writing bubble clear (thins to every other column only if the phone drops below ~22 fps); OFF = a few drips around the bubble. All gated on `theme.matrix`.
- **Arc reactor theme** (7 Dec 2026): rings spin slower while recording; red REC light in the strip just left of the ✕. Effect `ArcSonarFx` ("target lock", option C): sonar rings from the bubble, contacts locked with brackets + `TGT-03 18m`, shockwave when done. Voice edit also locks onto the text field (TARGET · TEXT); Translate does one radar sweep onto the field. Runs for Dictate, Voice edit, Translate and the smart bubble (smart bubble effects are Arc-only). Full-screen switch off (or battery saver) = no overlay at all, only the bubble's own rings + REC light. All gated on `theme.arc`.
- **Mini rings theme** (7 Dec 2026, #5 of 8 themes): barely-there look, all code in `MiniFx` + `theme.mini` branches. No capsule, no icons: small 12 dp hollow rings at the normal button spacing (Improve violet, Translate teal, Dictate coral; smart bubble = one ring in its mode colour: Translate only teal, Mostly translate amber, Assistant violet). Recording: the ring glows and circles ripple outward with the voice (inside the button bounds), the other rings fade; no waveform strip, only a little × beside the ring (`MINI_X_W`). Working: green ring with a spinning gap; done: one soft green ring. Hold (both bubbles): a thin arc fills around the ring, then the usual hold menu / Settings. Translate menu shows language names only. Smart bubble: mode name above, "Type it · Lessons · Mode" as words under the ring, answer card with text buttons (Listen, Copy, + My List, Close). No full-screen effect (`fullFx` false). Mockup: https://claude.ai/artifact/Mm6VnHZLEGVZimK1aNr3k8

- **Full-screen effects** switch (Theme card): off by default, only shown for themes with `Theme.fullFx` (Bubblegum, Matrix; set it for new themes with a full-screen effect), text from `Theme.fullFxBlurb()`.

- **Bubble size** (Writing bubble card): 3-stop slider Small/Medium/Large = 34/40/46 dp buttons (`Prefs.bubbleSize()`, `bubbleBtnDp()`), default Medium; old "Large bubble" on → Large. Smart bubble follows it (40/46/52 dp, its 3 buttons 30/36/42). Slider track = `MainActivity.StepTrack` (dots at the stops).

## Ideas discussed but not built

- **Lottie** animations (welcome mascot, end-of-set celebration, waveform) — needs animation files; Thierry can pick them on lottiefiles.com and send links/files.
- **Rive** animated face for the smart bubble (reacts while listening/thinking/answering).
- Share message and download page still say "Free" — awaiting his yes to change.
- **Play Store** prep: decide the app ID before publishing (it's permanent), back up the signing key (currently only in CI), a Play variant without the self-updater/coffee link, privacy policy, AAB build.
- Discover/Daily words flowing into the main quiz over time (the old "quiz mix") — offered, no answer.
