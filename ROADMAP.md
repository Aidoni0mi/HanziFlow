# Roadmap and release gates

| Phase | Status | Required exit criteria |
|---|---|---|
| 0 Research & architecture | Partial | Exact CTI exam specs/level lists, rights review, corpus and source coverage checks; initial architecture recorded |
| 1 Foundation | Builds and emulator smoke tests passed; device/import coverage partial | Android build, lint, install and navigation smoke test; DB lifecycle; import tests |
| 2 Vocabulary & reader | Partial source | Licensed bilingual data and level mapping, editorial review, indexed search, real context/pinyin and unknown handling |
| 3 Tone engine | JVM prototype tested; UI integrated; real audio unverified | Device audio recording/replay, chart, reference recordings, noise/voice-range tests, measured accuracy; no unjustified score |
| 4 HSK 4 learning | First eight-stage original lesson implemented | Verified list + grammar, lessons, workbook links/import, original exercises, SRS, content report |
| 5 Exam center | Starter quiz only | Verified exam version/center, full timed original practice, scoring spec, HSKK recording/timers |
| 6 Levels 1–9 | All syllabus lists, not all lessons | Separate coverage and cumulative lists; all levels independently verified |
| 7 AI & personalization | Not implemented | Optional, consent, backend secrets, no core dependency, evaluation |
| 8 Release | Blocked | Android build, device test, unit/integration/UI/database/import/audio/regression suite, documented APK |

Immediate next gate: complete physical Android QA of the current release candidate using `docs/QA_0_3_REGRESSION.md` and structured lesson checks. Cyrillic search, multi-card isolation, remaining library/profile checks, real Mandarin TTS, local recognition and F0 recording still require observations. No phase is declared passed solely because code or an automated build exists. Expand the original reviewed HSK 4 lesson pack by practical themes, grow Russian glosses in the same linked batches, and add character-writing practice and HSKK-style exercises. Then build level-specific placement, adaptive recommendations, and a versioned exam engine with enough original questions. Sunday mock will only become a full mock after that verification.
