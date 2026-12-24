# 0.11.0-alpha test evidence

Local debug APK version code 15, SHA-256 `2235e3e5aac70f7599d2e4693489863a7680b5a662a9d37aee079df5226e4e33`. The Android signature, ZIP and source comparisons for all 29 assets passed.

- 88 Kotlin tests passed with no skips. Added a legacy saved answer fixture, cross-form key checks and review eligibility checks covering incorrect, skipped and correctly answered items.
- HSK and life course validators, all three journal fixtures and coverage audit passed. Each band has two short forms and 16 questions, for 112 questions in total. The audit enforces unique IDs and question tuples across both banks.
- Android Lint reported zero errors and two existing warnings. The Compose ClickableText deprecation remains. Hardware speech quality and expert linguistic verification are pending.

# 0.10.0-alpha test evidence

Local Android debug APK version code 14, SHA-256 `a68a89568308eb6a276d46995f9cbebd8e7a47ea9517964b7cca2580ad326990`. Verified signature, package, ZIP integrity and exact matches for all 28 assets.

- Ran the same reproduction commands as 0.9. Kotlin passed 86/86, including every short form, invalid keys, attempt restore, answer changes, deadline and submission, isolated pitch guidance, weak/repeated signals and text differences. Android Lint reported no errors and two existing warnings.
- The syllabus validator matched 11,000 Russian entries by serial and label. The life course covers 27 situations, 54 texts and 204 lines. The coverage audit found zero structural errors. All three journal migration fixtures passed.
- These checks cannot verify idiom accuracy, speech quality, acoustic calibration or exam equivalence. Physical-device tests remain open. See the draft PR for emulator observations.

# 0.9.0-alpha test evidence

Local Android debug APK version code 13, SHA-256 `2fe068563530af02e157c534cd8b920f7fda496862209b69661a4cc49bc6141f`. Android signature and ZIP integrity passed. All 23 packaged assets matched their sources byte for byte.

- Ran the reproduction commands below. Kotlin tests passed 80/80 without skips. Tests cover glossary alignment, duplicates, wrong levels and senses, normalized Russian search, six pinyin splits, and bundled lesson and grammar integrity.
- The HSK and life-course validators, coverage audit and three journal migration tests passed. Lint reported no errors and two existing warnings. The build also reports the deprecated Compose ClickableText API.
- On a separate Android 14 emulator, installed 0.8.0, selected HSK 5 and installed 0.9.0 with adb install -r. The updated app opened with the same target level.
- Physical-device microphone and playback quality, expert linguistic review and the complete manual QA checklist remain outstanding.

# 0.8.0-alpha test evidence

Local Android debug APK version code 12, SHA-256 `36e32b9a2a27659ff6643fa743acce3740d99e81eab508dda087c2747925c068`. APK signature verification passed. ZIP integrity passed and the 21 packaged assets matched their source files. The manifest requests microphone access. No new dependency was introduced.

## Reproduction

```sh
python scripts/check-hsk-data.py
python scripts/check-life-course.py
python scripts/audit-content.py --json
python scripts/check-journal-migration.py
gradle :core-domain:test --rerun :app:assembleDebug :app:lintDebug
```

- Kotlin tests passed 76/76 with no skipped cases. Seven new tests cover clock boundaries and rollback, reboot, malformed state, scoped question IDs, restoration across seven bands and V2 answer requirements.
- The HSK, life course and authored-content validators passed. Three SQLite fixtures passed migration, event delivery and rollback checks. Lint found zero errors and two warnings for data extraction rules and the missing application icon.
- On an isolated Android 14 emulator a preliminary candidate started a five-minute HSK 4 listening set. After changing the target to HSK 5 and installing a subsequent 0.8 candidate with `adb install -r`, Android retained the active HSK 4 attempt and reduced the remaining time. Early submission with all nine answers skipped produced separate phrase and dialogue counts and a trilingual answer. The lesson list showed four units.
- The final local build installed and cold-started on the same emulator. The previous result reopened at HSK 4 with the current target marked HSK 5. A new HSK 5 block started with six passages and nine questions.

- On the final build, the HSK 5 attempt survived an emulator reboot. The replay control appeared after playback. Selecting the wrong answer left the key hidden. Submission showed the selected answer and correct Chinese answer, one error, eight omissions and a score of 0/9.

## Upgrade from 0.7.0-alpha

On a clean API 34 emulator, install a local build of 0.7.0-alpha (code 11), set the target to HSK 5 and advance the HSK 4 meeting lesson to stage 2, “Лексика”. Install the final local 0.8.0-alpha (code 12) with `adb install -r`, then open “Учёба → Уроки HSK → Продолжить урок”. The target remained HSK 5. The same lesson reopened at stage 2 with 安排, ānpái and the Russian gloss. Both builds used the same local debug certificate. A separate run confirmed the “Чтение с подсказкой” label and visible Chinese text in the immediate phrase exercise.

## Limits

The emulator ran with audio output disabled. TTS state transitions cannot establish acoustic quality. Physical microphone performance, compatibility with a user's existing installed APK, professional content review, full dependency vulnerability scanning and the historical device checklist remain open. CI and local debug APKs can have different signing certificates. The [device regression plan](docs/QA_0_3_REGRESSION.md) tracks the earlier 63/95 report.
