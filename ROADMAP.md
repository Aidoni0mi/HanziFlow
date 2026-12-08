# Roadmap and release gates

| Phase | Status | Required exit criteria |
|---|---|---|
| 0 Research & architecture | Partial | Exact CTI exam specs/level lists, rights review, corpus and source coverage checks; initial architecture recorded |
| 1 Foundation | Android build and tests pass. Objective-error migration checked with a generated SQLite fixture | Android upgrade, library import, device audio and regression checks |
| 2 Vocabulary & reader | Partial source | Licensed bilingual data and level mapping, editorial review, indexed search, real context/pinyin and unknown handling |
| 3 Tone engine | JVM prototype tested; UI integrated; real audio unverified | Device audio recording/replay, chart, reference recordings, noise/voice-range tests, measured accuracy; no unjustified score |
| 4 HSK 4 learning | First eight-stage lesson and 22 of 95 new grammar pages | Full reviewed coverage, workbook links/import, exercises, SRS and a maintained coverage report |
| 5 Exam center | Starter quiz only | Verified exam version/center, full timed original practice, scoring spec, HSKK recording/timers |
| 6 Levels 1–9 | All syllabus lists, not all lessons | Separate coverage and cumulative lists; all levels independently verified |
| 7 AI & personalization | Offline daily plan and objective-error journal implemented | Skill evidence by activity, evaluated speech feedback, opt-in provider integration |
| 8 Release | Blocked | Android build, device test, unit/integration/UI/database/import/audio/regression suite, documented APK |

Immediate next gate: complete physical Android QA of the current release candidate using `docs/QA_0_3_REGRESSION.md` and structured lesson checks. Cyrillic search, multi-card isolation, remaining library/profile checks, real Mandarin TTS, local recognition and F0 recording still require observations. No phase is declared passed solely because code or an automated build exists. Expand the original reviewed HSK 4 lesson pack by practical themes, grow Russian glosses in the same linked batches, and add character-writing practice and HSKK-style exercises. Then build level-specific placement, adaptive recommendations, and a versioned exam engine with enough original questions. Sunday mock will only become a full mock after that verification.

### Advanced learning sequence

| Priority | Delivered in 0.6 | Remaining work |
|---|---|---|
| P0 progress and continuity | Three scheduled queues, grammar progress and a daily plan with an objective-error journal | Skill-specific learning evidence, FSRS with safe schedule migration, imports/exports and device tests under interrupted writes |
| P1 listening and speaking | Existing local audio drill, read-aloud F0 visualization, guided listening and 20 dialogue situations | Verified audio corpus, shadowing timing and recordings, listening stages, adaptive tone perception, lexical chunks, thematic units, consent-based provider architecture |
| P2 applied practice | Existing guided reading and exercise links | Adaptive comprehensible input, sentence mining, timed 4–3–2, retelling, branching scenarios, immersion and productive feedback |
| P3 expansion | Automated content coverage and verified resources | Skill dashboard, spaced mastery evidence, language-independent content and analytics boundaries |
