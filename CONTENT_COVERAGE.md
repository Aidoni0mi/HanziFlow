# HSK 2025 content coverage — 0.10.0-alpha

Lists follow the November 2025 examination syllabus, not GF0025-2021. Cross-checked two independent machine-readable compilations; not manually checked line by line against official PDF. Seven bands, with HSK 7–9 combined. All counts cumulative except new words.

| Band | New words | Total words | Recognition | Writing | Grammar topics |
|---|---:|---:|---:|---:|---:|
| 1 | 300 | 300 | 246 | 0 | 70 |
| 2 | 200 | 500 | 371 | 100 | 148 |
| 3 | 500 | 1000 | 655 | 250 | 244 |
| 4 | 1000 | 2000 | 1096 | 400 | 339 |
| 5 | 1600 | 3600 | 1527 | 550 | 409 |
| 6 | 1800 | 5400 | 1940 | 700 | 459 |
| 7–9 | 5600 | 11000 | 3088 | 1200 | 593 |

- All 11,000 word records contain syllabus headword, level, pinyin, POS when provided. Numbered homographs remain separate; suffix numerals excluded from pronunciation.
- All 3,088 characters have pinyin reading lists from pinyin-data, and writing-level annotation where required.
## Authored material by new band

The text, dialogue and TTS columns combine life situations, guided lessons and the listening bank. Dialogues are included in texts. Question counts exclude dynamically generated drills and prior seed quizzes. Each guided lesson adds a speaking task and a writing task. All seven bands currently have zero full mock exams, zero bundled native recordings and zero teacher-certified pages.

| Band | Russian glosses ≥ | Grammar pages / missing | Grammar questions | Lessons | Lesson questions | Listening questions | Texts | Dialogues | TTS lines |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 300 | 20 / 50 | 80 | 0 | 0 | 4 | 13 | 6 | 41 |
| 2 | 200 | 0 / 78 | 0 | 0 | 0 | 4 | 21 | 10 | 65 |
| 3 | 500 | 0 / 96 | 0 | 0 | 0 | 4 | 17 | 8 | 54 |
| 4 | 1000 | 28 / 67 | 112 | 4 | 52 | 9 | 20 | 10 | 82 |
| 5 | 1600 | 14 / 56 | 56 | 4 | 56 | 9 | 16 | 8 | 72 |
| 6 | 1800 | 0 / 50 | 0 | 0 | 0 | 4 | 5 | 2 | 18 |
| 7–9 | 5600 | 0 / 134 | 0 | 0 | 0 | 4 | 5 | 2 | 18 |

- The grammar packs have 62 original pages with 237 examples and 248 questions. The other 531 rows remain searchable with their coverage status. The ten legacy authored explanations remain accessible separately.
- Seven additional short practice sets have 14 listening and 42 reading questions. They are tracked separately from the listening bank and the full mock column.
- Russian coverage is 11,000 draft definitions. All seven new-word bands have complete serial and label matches. Teacher verification is pending. Traditional variants and examples are available only for matched articles. 10,734 of 11,000 entries have English CC-CEDICT meanings matched by headword and tone-marked pinyin (not verified sense-level matches). 266 lack matched English glosses. Grammar category labels have Russian translations; detailed explanations are separate.
- 50 existing original seed articles remain separately accessible for review history; five reading passages, 16 original character cards, ten grammar explanations, five quiz items and 16 tone examples remain.
- No official textbooks, workbook files, official past papers, native audio or full mocks are bundled; local PDF/TXT import stays separate.
- The original life course contains 20 high-frequency situations. Each has one four-line dialogue and one two-line story: 40 texts and 120 lines total, all with Hanzi, tone-marked pinyin and Russian translation. Four additional scenarios were drafted by Gemini and reviewed/corrected before integration. This is a practical starter set, not a claim to cover every possible real-life event or official HSK-level alignment.
- The guided HSK 4 and HSK 5 lessons cover meetings, internship interviews, research plans and student housing. They include 35 vocabulary slots, nine grammar sections, eight passages, 56 objective questions and eight open speaking or writing tasks. Vocabulary and grammar reuse syllabus IDs. Professional language editing remains pending.
- The original listening bank adds 16 short phrase exercises and 11 dialogues (55 lines, 38 questions). Bands 1, 2, 3, 6 and 7–9 have three passages each. Bands 4 and 5 have six each. Each passage includes Hanzi, tone-marked pinyin, Russian translation, glossary and a language note. The counts exclude dynamically generated word recognition drills.
- Content files and license notices in app/src/main/assets/hsk2025. Counts verified at import and by scripts/check-hsk-data.py.
- `python scripts/audit-content.py --json` reports every band, examples, questions, study cards, texts, audio availability, writing tasks, mock exams and missing grammar serials. See `docs/CONTENT_COVERAGE_METHOD.md` for definitions and the publishing workflow.
- HSK counts are verified by `scripts/check-hsk-data.py`; the situation-course structure is verified separately by `scripts/check-life-course.py`. Published 0.3.0 Android build and Lint passed in run 45698885382. The 0.4.0 implementation passes both validators, 27 JUnit tests, APK assembly and Lint locally and in runs 46061710393 / 46061715516; device QA is still pending. Private textbook dialogue may be pasted or loaded from a small UTF-8 TXT, stored privately and deleted locally.
