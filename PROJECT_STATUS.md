# Project status — 0.11.0-alpha

The app includes 11,000 draft Russian glossary entries, 27 role dialogues and 27 companion stories, eight structured lessons, 62 grammar pages, 38 timed listening items and 112 additional short exam items across seven bands. See [verification](TEST_REPORT.md) and [coverage](CONTENT_COVERAGE.md).

## 0.9.0-alpha

HSK 4 and 5 now have Russian glosses for all 2,600 new vocabulary entries. Including other bands, 2,929 of 11,000 words have Russian glosses. These drafts need language review. The dictionary counts only the selected scope.

There are eight guided lessons, 108 lesson questions and 16 productive tasks. The 62 standalone grammar pages include 237 examples and 248 questions. See [coverage](CONTENT_COVERAGE.md), [tests](TEST_REPORT.md) and [remaining work](TASKS.md).

## 0.8.0-alpha

The timed listening exercise uses all passages in the selected band. The app saves the attempt locally and evaluates the deadline at answer time. It shows separate phrase and dialogue results, skipped items, recommended topics, and a complete post-submit review. The 38 authored questions now have short Chinese answers with tone-marked pinyin and Russian. Each answer has two playback speeds.

The four integrated HSK 4 and 5 lessons include 56 objective questions. Internship interviews and dormitory contracts are the two new units. The grammar packs cover 50 of 593 indexed headings with 189 examples and 200 exercises. Learners can filter by read status, test success or current mistakes, and open matching grammar pages within lessons.

See [verification](TEST_REPORT.md), [coverage](CONTENT_COVERAGE.md), [sources](SOURCE_REGISTRY.md), [delegation](AI_DELEGATION_LOG.md) and [remaining work](TASKS.md).

## 0.7.0-alpha

- “Речь → На слух” covers word recognition, phrases and dialogues. Confirmed Android TTS playback unlocks answers. Immediate practice may use a labelled text aid. Delayed practice reveals feedback only after all questions and is reachable from the exam screen.
- The bank has 27 original passages and 38 questions, including six passages in each of HSK 4 and HSK 5. After answering, learners can read the trilingual transcript, replay the full audio or its parts at two speeds and open the reading and pitch-contour exercise.
- The guided HSK 5 lesson on discussing a research plan adds eight syllabus-linked words, two grammar constructions, separate reading and listening material, 12 objective questions and two self-check tasks. The working HSK 4 lesson now also waits for completed audio playback on its listening stage.
- Gemini returned Kotlin code and JUnit cases for the listening attempt model. The adapted code and independent test coverage are recorded in `docs/GEMINI_HANDOFF.md`.
- Local checks cover 69 Kotlin tests, data validation, three SQLite fixture tests, debug APK assembly and Android Lint. Physical-device verification of offline Mandarin and microphone behavior remains open.

## 0.6.x checkpoints

- The grammar index preserves 593 rows. The first two authored packs cover 20/70 new HSK 1 topics and 22/95 new HSK 4 topics. They contain 157 trilingual examples and 168 objective questions. The exact serial/title/level links pass structural checks. Professional editing remains open for all 42 pages.
- Full grammar pages link examples, practice, tests, related headings, favorites and SRS. All indexed reading characters now support two recognition card directions. Character stroke data and handwriting assessment remain pending.
- The local journal captures confirmed mistakes from the grammar pages and structured lesson. Listening evidence is classified when the full passage is answered, with a separate mark for transcript-assisted work. Entries can be reviewed and reopen on recurrence. Only objective selections from bundled exercises are stored. SQLite v1→v2 preserves the previous tables.
- The daily plan recomputes from local due-card counts, the last 14 days of unresolved exercise errors, the HSK target, exam date and a 15–120 minute time budget. Activity links open implemented screens. The estimates represent time and workload.
- `scripts/audit-content.py --json` produces the complete per-band report and the 551 missing grammar IDs. The official resource catalogue and product/evidence review are `docs/RESOURCE_CATALOG.md` and `docs/LEARNING_RESEARCH.md`.
- 2026-12-08 local verification passed 56 Kotlin tests, both existing data validators, the coverage audit, debug APK assembly and Android Lint with 0 errors and 5 warnings. The three generated SQLite fixture tests cover migration, deduplication, recurrence, reopen and rollback. Device evidence is tracked separately.
- Gemini performed an independent plan and journal design review on 2026-12-08 in the authorized browser session. The resulting 0.6.1 patch filters retired question IDs out of plan evidence while retaining their journal records. The review covered design scenarios. The implementation and tests run locally and in CI.
- 0.6.1 passed 58 Kotlin tests, three generated SQLite fixture tests, structural data checks, debug APK assembly and Android Lint. Local APK SHA-256 `e4552341f24cd5a40382f1f13c42cafb0e9b4e0c4a9789249cae6d39f0159c9e`.

## Previous checkpoints

- User device QA for 0.2.0 reported 63 pass, 13 fail and 19 untested. The retest plan is `docs/QA_0_3_REGRESSION.md`; source or CI checks do not mark device items passed.
- Published 0.3.0 commit `697aab1` passed data validation, Kotlin tests, debug APK assembly and Android Lint in GitHub Actions run 45698885382.
- Preserved all 11,000 words, 3,088 characters, 1,200 writing entries and 593 grammar index entries. Automated checks now assert every cumulative count, including HSK2 totals of 500 words, 371 recognition characters and 148 grammar headings.
- 300 original HSK1 Russian glosses plus previous matching glosses on other levels. Not native-editor reviewed. Remaining translations not complete.
- Russian regression fixture confirms `учиться` maps to `学习`; a physical-device search retest is still required.
- Four review presentation modes share a hardened SRS. Intervals grow monotonically, malformed legacy rows no longer break the queue, writes are serialized and batch additions are deduplicated.
- Added daily three-step lesson, four original dialogues, paste/TXT local private-dialogue input, listening drill, and device-only Android speech-to-text comparison for HSK characters/words and custom sentences. Private dialogues can be deleted and are never bundled. Speech text comparison is not phoneme or tone scoring; Android 12+ and a suitable local Mandarin recognizer are required.
- Isolated-tone F0 feedback uses the longest continuous voiced segment. Guided reading shows all stable voiced sections on one relative timeline and preserves pauses; neither mode performs syllable alignment or calibrated pronunciation scoring.
- Expanded the scalable original life-situation course to 20 high-frequency situations, 40 dialogue/story texts and 120 lines. Every line carries Hanzi, tone-marked pinyin and Russian translation, with normal/slow TTS, a separate on-device speech-text comparison and qualitative F0 contour practice.
- The guided-reading reference now exposes each written syllable and tone, does not invent a neutral-tone height, and warns about contextual sandhi without modifying the original pinyin.
- The bundled life-course TSV has its own parser, unit tests and CI validator. It contains no copied textbook passages, personal imports or recordings.
- No textbook dialogue extraction, licensed native audio, OCR, stroke grading, full grammar lessons, adaptive AI tutor or official mocks yet.
- The 0.4.0 implementation passed 27 JUnit tests, both data validators, debug APK assembly and Android Lint locally and in GitHub Actions runs 46061710393 / 46061715516 on 2026-11-28. Physical-device QA remains pending, including Mandarin TTS, local recognition, 5–15-second microphone recording and F0-analysis performance on a slower device.
- On 2026-11-29, the exact 0.4.0 CI artifact from run 46062317193 was installed on a temporary Android API 34 emulator. HSK 2 vocabulary and Hanzi counts, all seven grammar totals, SRS card opening, four grades and persistence after a process restart were observed. Cyrillic search still needs a device input test; see the regression document.
- 0.4.1 passed 29 JUnit tests, both data validators, APK assembly and Android Lint (0 errors). The final local APK installed/launched on API 34, showed all 20 situations and the 12/20 HSK 2 filter, opened the new returns dialogue/story, provided direct reading navigation and the tone labels, and recovered from microphone permission denial. CI status is tracked in PR #1; physical audio/other device tests remain pending.
- Confirmed an authorized Gemini browser session on 2026-11-29 with a unique test response. Gemini independently reviewed Mandarin tone guidance and drafted four original scenarios; ChatGPT corrected and validated its results. `docs/GEMINI_HANDOFF.md` records the actual delegation and its limitations. No private material or source code was transferred to Gemini.
- On 2026-12-02, Gemini returned independent pedagogy feedback and an original sample lesson outline (task `HF-AUDIT-20261202-K8`). It informed the guided lesson design; ambiguous draft questions were replaced. No private source or content was sent.
- 0.5.0 establishes a reusable eight-stage lesson format with strict data linking, first original HSK 4 lesson, local answer/stage tracking, transcript-assistance disclosure, productive self-checks, seven linked Russian glossary enhancements and targeted SRS reconciliation. Language expertise and expanded content coverage remain required.
- Local private-book import now rejects malformed UTF-8 and binary/NUL TXT and cooperates with cancellation and failed database commits. Generated-file process-death and real SAF import/deletion tests remain pending.
- The official research register distinguishes the 2025 syllabus, GF0025-2021 and the announced December 13, 2026 global exam launch. Exam-center rollout is not inferred from the syllabus; the current starter quiz is not a timed official mock.
- Remaining product gaps: complete HSK 1–9 lesson packs, native audio and learner-speech validation, full Russian gloss and grammar coverage, stroke grading/OCR, structured personal textbook import, adaptive planning and full HSK/HSKK practice. None is represented as finished.
- 0.5.0 local engineering gate on 2026-12-02: 40 JUnit tests (0 failures), both bundled-data validation scripts, debug APK assembly and Android Lint (0 errors, 5 maintenance warnings) passed. Local APK SHA-256 `64ba792c8c0b66e938be9ed33a34eaae3af33ff727116c7a8aedd2d4c09f3405`. Physical-device retest and CI remain separate gates.
