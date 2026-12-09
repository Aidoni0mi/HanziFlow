# Android regression plan — 0.4.x alpha

## Baselines

- User device QA for 0.2.0: **63 passed / 13 failed / 19 untested** out of 95 checks.
- Automated baseline for commit `697aab1`: GitHub Actions run `45698885382` passed data validation, Kotlin unit tests, debug APK assembly, and Android Lint.
- Automated 0.4.0 implementation: push run `46061710393` and pull-request run `46061715516` passed both validators, 27 Kotlin tests, debug APK assembly, and Android Lint; use the pull-request run's `HanziFlow-debug` artifact for device QA.
- Automated success does not change a device item to passed. The items below remain pending until observed on Android.

## Emulator checkpoint — 2026-11-29

The exact `0.4.0-alpha` (versionCode 6) APK from PR run `46062317193`, artifact `15229646349`, was installed on a temporary Pixel 6 API 34 Android emulator after verifying the archive SHA-256. No physical Android device was connected.

| Regression | Emulator observation |
|---|---|
| HSK 2 vocabulary | 500 cumulative / 200 new displayed in Dictionary |
| HSK 2 recognition Hanzi | 371 cumulative / 125 new displayed in the Hanzi screen |
| HSK 1–7/9 grammar | All seven cumulative counts displayed: 70, 148, 244, 339, 409, 459, 593 |
| SRS card open | Saved 爱 from Dictionary; opened in due and all-saved modes |
| SRS grades | All four actions acknowledged a saved grade and a next date; later Good/Easy dates advanced |
| SRS persistence | After force-stop/relaunch, selected HSK and saved card/three successful repetitions remained; due queue was empty |
| Russian search `учиться` | Pending UI retest: stock ADB text injection cannot enter Cyrillic; data fixture passes |

These observations supplement, but do not replace, the physical-device QA gate. They do not prove microphone quality, speech recognition, TTS availability, multi-card isolation, or complete library/profile behavior.

### 0.4.1 local APK smoke test (API 34)

- Installed and started versionCode 7 (`0.4.1-alpha`); local APK SHA-256 `47c1f15ae662686a1e24f9a6af464cc5e3648c5e8fcf059fb54abdc48bf0ec9b`.
- Course displayed `20/20`; HSK 2 filter displayed `12/20`, then `20/20` again.
- The original greeting dialogue/story and the new returns dialogue/story opened with Hanzi, pinyin and Russian text. Selecting the first greeting line opened a dedicated reading screen immediately; system Back returned to the dialogue.
- Reading displayed `Nǐ 3 · hǎo 3 … me 0 … zi 0` and the contextual third-tone/neutral-tone explanation. The no-neutral-height rule is also covered by Kotlin tests.
- Android microphone permission prompt appeared; denying it showed `Микрофон недоступен` and returned to the usable reading screen. No HanziFlow crash was observed in the crash log during these checks.
- Real Mandarin speech recognition, auditory TTS, tone recording quality and the remaining physical-device tests were not verified.

## Retest the 13 previous failures first

| Area | 0.2.0 report | 0.3.x evidence | Required device result |
|---|---|---|---|
| Vocabulary | HSK 2 count failed | Data check proves 200 new / 500 cumulative; UI has explicit new/cumulative selection | Both modes show the correct count after level changes |
| Dictionary | Russian search `учиться` failed | `学习` is HSK 1 serial 249 with `учиться; изучать`; search includes the Russian field | Query returns `学习` at HSK 1 and cumulative higher levels |
| Hanzi | HSK 2 count failed | Data check proves 125 new / 371 cumulative | Reading mode shows 125 new and 371 cumulative |
| Grammar | Seven cumulative counts failed | All 593 category/headings load; category-only rows are no longer dropped | Counts are 70, 148, 244, 339, 409, 459, 593 |
| Review | Cards did not open | Review pool/navigation and saved-card view were reworked | A saved card opens in due and all-saved modes |
| Review | Four grades failed | Four explicit grade actions use serialized persistence | Each grade changes only the selected card and shows its next due date |
| Review | Progress did not persist | Review rows are stored in SQLite and reloaded | State survives app restart and device process recreation |

## Retest the 19 previously untested checks

### Grammar — 4

- Search by Chinese construction.
- Search by Russian category.
- Open a grammar card, including a category-only syllabus row.
- Distinguish the small set of original explanations from the complete 593-heading index.

### Local library — 7

- Import a generated PDF fixture and render all pages.
- Move between pages and restore the last page after restart.
- Change and restore the user-entered HSK/book version label.
- Import a generated UTF-8 TXT fixture.
- Delete each fixture and confirm its private copy is removed.
- Reject unsupported, malformed, oversized, or binary-as-TXT files without leaving partial files.
- Confirm no imported fixture is added to Git or exported by the application.

### Profile and offline behavior — 8

- Save a valid exam date and restore it after restart.
- Change daily study minutes and restore them.
- Confirm review, quiz, and library statistics update after each action.
- Use the dictionary in airplane mode.
- Use the grammar index in airplane mode.
- Record and analyze an isolated tone in airplane mode.
- Restore all supported progress after process restart.
- Run a longer navigation/import/review/audio session without a crash or unreleased microphone/recognizer.

## Speech-specific acceptance rules

- For character, word, and sentence practice, label the result as recognized-text comparison.
- A perfect text match must explicitly say it is not a tone or phoneme score.
- Recognition errors and homophones must not be presented as definite pronunciation errors.
- F0 feedback may describe a measured contour direction only when enough stable voiced frames exist.
- Do not show a percentage or pass/fail pronunciation grade until a validated Mandarin learner-speech model and evaluation set exist.

## Life-situation course — 0.4.x

- The 0.4.1 course list shows 20 original situations; “all” and “up to my level” filters update without losing or duplicating entries.
- Every situation opens one four-line dialogue and one two-line story. Across the course, all 120 lines display Hanzi, tone-marked pinyin, and Russian translation.
- The written tone guide displays each syllable and tone separately; neutral slots have no pitch target, and possible contextual tone changes do not rewrite the text.
- Normal and 0.7× Mandarin TTS work for an individual line; full-text playback follows the visible line order.
- Opening “read aloud” selects the intended line and resets recognition and recording results when the line changes.
- On Android 12+ with an installed on-device Mandarin recognizer, recognized text and cautious comparison feedback appear after an explicit microphone action.
- A separate recording uses a five-to-fifteen-second window based on line length, can be played back, and displays the full measured F0 phrase contour without presenting syllable alignment or a pronunciation score.
- Denied permission, missing offline TTS/recognition packages, silence, noisy input, cancellation, and leaving the screen all recover without a crash or a retained microphone session.
- The course remains usable in airplane mode after required Mandarin system voice and recognition packages have been installed.

## Structured HSK lesson — 0.5.0

- Open “Уроки HSK” from learning and home; open the only authored HSK 4 module and visit all eight stages without losing navigation or content.
- Seven words and two grammar topics show Hanzi, pinyin, Russian and original examples. Tap a text word to open the corresponding dictionary article; add one or all linked words to SRS.
- The reading dialogue and listening text are separate. Reading pinyin/translation can be hidden; listening transcript is initially hidden, and answers are unavailable until TTS is requested or explicit text help is opened. Record independently attempted vs transcript-assisted listening status; synthetic audio playback itself requires real-device verification.
- Open “Читать вслух и тренировать тоны” from a visible passage line, check the selected Hanzi/pinyin/translation and tone guide, return to the same lesson stage. A hidden listening transcript must never be accessible through this route.
- Verify correct and incorrect options reveal feedback only after selection; specific wrong answers add the matching word to SRS without changing an existing grade.
- Finish both productive self-checks, inspect the summary, restart the app mid-lesson, and confirm the stage, answers, assistance and checkmarks persist. An open writing draft and recording must not be saved.
- Reset the lesson with confirmation and verify only its own progress clears; SRS and other progress stay intact. Test microphone rejection and recording lifecycle separately.
- Import generated UTF-8/BOM and malformed byte fixtures, cancel a long import, retry deletion of a missing private copy and inspect local book list/files; never use a personal textbook as a regression fixture.

## Grammar, SRS and adaptive plan — 0.6.0

- Open an authored topic from “С уроками”, check rule, examples, exercise, mini-test, related topics, favorites and explanation-read status. Open an index-only topic and inspect its coverage status.
- Submit an incorrect practice answer and verify the journal includes the selected and expected answers, correction and a link back to the same topic. Only submitted mini-tests contribute their objective errors. The passage journal classifies listening after every question in that passage has an answer.
- Mark an entry reviewed, repeat the exact item in a new attempt and verify it reopens with a higher count. Verify previous answer selections and the journal after force-stop. Use generated fixtures for migration and storage checks.
- Add a grammar topic and a character to SRS. Verify deck filters, answer reveal, four grades, persistence and unchanged word schedules after an upgrade.
- Open the daily plan with an empty history, then repeat with due cards and a recent unresolved topic error. Verify source links, the time budget, the remaining queue estimate and updated recommendations when an error is marked reviewed.
- In a regression fixture, replace a question while retaining its parent lesson or topic and reopen the daily plan. The historical journal should still show the earlier record. Only a matching current source and question ID may contribute to the plan.
- Verify that opening the official catalogue requires deliberate user interaction and launches the system browser. The offline lessons, queues, journal and plan should work in airplane mode.

## Listening and HSK 5 lesson — 0.7.0

- Open “Речь → На слух” and visit all three modes on HSK 4 and 5. Before playback finishes, verify the answer buttons are disabled. Interrupt one playback by switching modes or leaving the app. Confirm the interruption never unlocks that attempt.
- In immediate practice, submit one incorrect selection and one correct selection on separate attempts. Check the full review and the trilingual transcript, both replay speeds for the whole passage and its parts, and the guided reading entry. Rotate during an attempt and verify the answers already entered survive.
- Open delayed practice from “Экзамены”. After the first answer, check that the selection appears and the source text and key stay hidden. After the final answer, confirm the full review opens. With offline Mandarin unavailable, verify that immediate practice offers a labelled text aid and delayed practice still requires successful playback.
- Open the HSK 5 “Обсуждаем план исследования с преподавателем” lesson, complete vocabulary and grammar practice, and verify the independent listening stage waits until playback finishes. Exercise the separate microphone permission, recognition and pitch-contour paths on a physical device.

## Release gate

A release candidate can be called device-verified only after:

1. The current commit passes the same CI gates as run `45698885382`.
2. The 13 previous failures are retested on Android.
3. The 19 untested checks have recorded observations.
4. The life-situation and guided-reading checks above have recorded observations.
5. No private textbook, workbook, recording, signing key, or credential appears in the Git diff or artifacts.
6. For 0.5.x, structured lesson and hardened local import checks have recorded observations.
