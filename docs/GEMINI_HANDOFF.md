# Gemini review handoff — HanziFlow

This document is a public-safe handoff for an independent Gemini code review. It does not contain private textbooks, recordings, credentials, account details, or unpublished user content.

## Repository and verified baseline

- Repository: `Aidoni0mi/HanziFlow`
- Baseline commit: `697aab1e2ea22dc0feab517ff49c9c9adaaac753`
- Baseline version: `0.3.0-alpha`
- GitHub Actions run: `45698885382`
- Result: success on 2026-11-25
- Passed gates: HSK data validation, Kotlin unit tests, debug APK build, Android Lint
- APK artifact: `HanziFlow-debug`, SHA-256 `069fdc64022b983014e7b6f99cea83c44b6ec66da4b21ccc7fcb1a80573b7a5e`

The successful CI run proves that the baseline compiles and passes the automated checks. It does not replace Android device QA.

## Product constraints

- Offline-first Android application; no internet permission.
- Public repository must contain only redistributable or original content.
- Never add private textbook pages, workbook answers, pasted user dialogues, recordings, API keys, tokens, signing keys, or local paths containing personal data.
- Private textbook material must remain device-local through the existing PDF/TXT library or personal-dialogue input.
- Do not claim phoneme, tone, or pronunciation accuracy from Android speech-to-text. Text recognition and F0 direction hints are separate, limited signals.
- Do not replace HSK 2025 syllabus counts with legacy HSK or GF0025-2021 counts.

## User QA baseline

Android 0.2.0 device QA reported 63/95 passing, 13 failing, and 19 untested. The 13 failures were:

1. HSK 2 vocabulary count display.
2. Russian dictionary search for `учиться`.
3. HSK 2 recognition-character count display.
4–10. All seven cumulative grammar-count displays.
11. Opening review cards.
12. Applying all four review grades.
13. Persisting review progress.

Several fixes landed before the baseline commit: category-only grammar rows are retained, new/cumulative counts are explicit, review navigation and serialized writes were reworked, and all 300 HSK 1 entries now have Russian glosses. These items still require device regression testing; do not mark them passed from source inspection alone.

## Requested independent review

Review the current branch without changing product scope. Prioritize correctness defects and missing regression coverage in this order:

1. **Curriculum and search**
   - Verify cumulative/new word counts `[300, 500, 1000, 2000, 3600, 5400, 11000]`.
   - Verify cumulative recognition counts `[246, 371, 655, 1096, 1527, 1940, 3088]`.
   - Verify cumulative grammar counts `[70, 148, 244, 339, 409, 459, 593]`.
   - Confirm Russian search finds `学习` for `учиться` at HSK 1 and cumulative higher levels.
   - Check that pinyin search handles tone marks, unmarked pinyin, `ü`, `u:`, and `v` consistently.

2. **Local private content**
   - Review PDF/TXT import size limits, cleanup on failure, UTF-8 validation, page bounds, deletion, and process-death persistence.
   - Review personal-dialogue input limits and local storage behavior.
   - Propose tests using generated fixtures only. Do not request or embed real textbook content.

3. **SRS and persistence**
   - Review `Again`, `Hard`, `Good`, and `Easy` transitions, due dates, lapse counts, interval bounds, duplicate additions, and concurrent UI actions.
   - Check recovery from malformed legacy rows without silently losing all review data.
   - Confirm grading one card cannot mutate another card.

4. **Speech assessment honesty and robustness**
   - Review Chinese text normalization and edit-distance comparison.
   - Check multiple recognition hypotheses, partial results, cancellation, recognizer errors, and lifecycle cleanup.
   - Review F0 extraction edge cases, but preserve the current truthful limitation: it is a visual/qualitative hint, not a calibrated pronunciation score.

5. **Tests and release gate**
   - Prefer deterministic unit tests and generated fixtures.
   - Identify which claims require a physical Android device and a locally installed Mandarin recognizer/TTS voice.
   - Treat the 19 previously untested device checks as pending until observed on a device.

## Expected response format

Return:

1. Findings ordered by severity, with file and line references.
2. A minimal patch or commit containing only justified changes.
3. Tests executed and exact results.
4. Remaining device-only checks and product limitations.
5. A statement confirming that no private textbook content or secrets were accessed or added.

## Verified collaboration — 2026-11-29

- Connection: authorized Google Gemini browser conversation; no Gemini CLI, configured API key, or provider connector was available. No paid API was connected.
- Unique test ID `HF-GEMINI-20261129-8Q4M`; Gemini returned `HF-GEMINI-20261129-8Q4M | 19+23=42`, as requested. This confirms a real response from Gemini, not an internal agent simulation.
- Task `HF-LING-20261129-A`: independent general Mandarin tone-guidance review. Accepted the neutral-tone/no-fixed-height recommendation and conservative handling of third-tone chains, pauses and prosody. Rejected inconsistent formulas/examples for 一 (including the incorrect 2+3 example for 一起); correct typical rules are yí before tone 4 and yì before tones 1–3, with contextual exceptions. The implementation preserves the written pinyin.
- Task `HF-CONTENT-20261129-B`: four original dialogue/story scenarios (airport, apartment rental, lost property, returns), 24 lines. ChatGPT revised awkward sentences, pinyin and Russian wording, then an independent local review checked all 24 rows. Integrated only the corrected content; structural and syllable-count validation remains mandatory.
- The transmitted prompts contained only generic Mandarin-learning questions and requests for invented examples. No repository source, non-public implementation, private textbook, recording, credential, or personal data was transmitted.

## Verified collaboration — 2026-12-02

- Task `HF-AUDIT-20261202-K8`: Gemini returned the task ID, five pedagogical risks and an independent sample lesson outline for six publicly listed HSK 4 words. It recommended contextual examples, separate reading/listening texts, objective practice, productive tasks with self-check criteria and links to spaced repetition.
- Accepted the distinction between a complete lesson and a list of disconnected activities, and the caution that synthetic TTS and self-checks cannot certify speech or exam proficiency. Two draft objective items were ambiguous; the integrated original lesson uses independently authored replacements and seven exact syllabus vocabulary serials.
- A separate local agent reviewed the application integration, reference resolution and progress behavior. The draft was not blindly adopted; neither AI review replaces Mandarin/Russian editorial or learner testing.
- The prompt supplied only a generic feature description and public vocabulary, not repository source, private textbooks, imported text, recordings, credentials or shared-chat contents. No paid API or persistent Gemini service was connected.

## Grammar and source audit, 2026-12-02

- `HF-GRAMMAR-20261202-M3-A` returned advice on the 把 construction, passive variants, factual versus hypothetical concessions and question particles. The review used public headings and invented examples. Keep context-specific limits in the authored grammar explanations.
- The response's 585-item claim did not match the attributed 593-row syllabus index. The project's validators and exact topic mappings retain the 593-row count. The categorical claim about indefiniteness with 把 was also too strong. The public resource catalogue records directly checked CTI and publisher links.

## Availability check, 2026-12-08

- The first 2026-12-08 browser check showed a sign-in screen. After the authorized tab became available, Gemini answered independent task `HF-P0-20261208-B` using an abstract design and synthetic errors. It received no repository code, credentials, textbooks, recordings or study records.
- Gemini identified regressions to exercise for rapid duplicate taps, interrupted delivery, retired questions, uneven review queues and sparse first-run evidence. Local review found that the planner already bounded and shared review time and the journal already used idempotent deliveries. The 0.6.1 patch adopts the retired-question check. Exact topic, question and source keys govern whether an error contributes to today's plan. The journal retains historical entries. Manual review remains deliberate. One correct response alone does not prove mastery.
- Gemini also proposed an original Mandarin shadowing example and distinguished acoustic F0 observations from lexical tone correctness. The example is a draft for future audio practice. No audio recording, learner score or feature completion is attributed to this response.

## 0.7.0-alpha Kotlin contribution — 2026-12-09

- Task `HF-LISTEN-20261209-KOTLIN` was sent through the authorized Gemini browser session. Gemini returned a pure Kotlin attempt model and JUnit 4 cases covering playback confirmation, duplicate choices, text fallback and delayed feedback.
- `ListeningAttempt.kt` and `ListeningAttemptTest.kt` adapt the returned design to current option counts, check stable question IDs and reject text fallback in delayed mode. The Android screen uses the model and binds audio confirmation to the active utterance. Local pack tests validate the shipped passages separately.
- The request used an abstract interface and synthetic examples. It contained no repository source, private textbooks, recordings, secrets or learner data. The integration uses no paid API.
