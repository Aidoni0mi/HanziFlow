# HSK 2025 content coverage — 0.6.0-alpha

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
- All 593 grammar headings and categories are indexed. The new grammar packs include 42 original pages with 157 examples and 168 exercises: 20 of the 70 new HSK 1 topics and 22 of the 95 new HSK 4 topics. The other 551 rows remain searchable with their coverage status. The ten legacy authored explanations remain accessible separately.
- Russian glosses are incomplete: All 300 HSK1 entries now have original Russian glosses, plus previously matched starter articles at other levels; these are not editorially validated. No machine-translated or invented mass translations. Traditional variants and examples are available only for matched articles. 10,734 of 11,000 entries have English CC-CEDICT meanings matched by headword and tone-marked pinyin (not verified sense-level matches). 266 lack matched English glosses. Grammar category labels have Russian translations; detailed explanations are separate.
- 50 existing original seed articles remain separately accessible for review history; five reading passages, 16 original character cards, ten grammar explanations, five quiz items and 16 tone examples remain.
- No official textbooks, workbook files, official past papers, native audio or full mocks are bundled; local PDF/TXT import stays separate.
- The original life course contains 20 high-frequency situations. Each has one four-line dialogue and one two-line story: 40 texts and 120 lines total, all with Hanzi, tone-marked pinyin and Russian translation. Four additional scenarios were drafted by Gemini and reviewed/corrected before integration. This is a practical starter set, not a claim to cover every possible real-life event or official HSK-level alignment.
- First structured lesson (HSK 4, planning time and meetings): seven syllabus-linked words with Russian glosses, usage and examples; two HSK 4 grammar headings with explanations and six examples; six dialogue turns and a three-line listening text; eight objective questions and two open productive tasks. The original examples supplement, not replace, the syllabus. The entries and trilingual content are structurally validated; professional language editing remains pending. The other levels and remaining HSK 4 modules are not yet authored.
- Content files and license notices in app/src/main/assets/hsk2025. Counts verified at import and by scripts/check-hsk-data.py.
- `python scripts/audit-content.py --json` reports every band, examples, questions, study cards, texts, audio availability, writing tasks, mock exams and missing grammar serials. See `docs/CONTENT_COVERAGE_METHOD.md` for definitions and the publishing workflow.
- HSK counts are verified by `scripts/check-hsk-data.py`; the situation-course structure is verified separately by `scripts/check-life-course.py`. Published 0.3.0 Android build and Lint passed in run 45698885382. The 0.4.0 implementation passes both validators, 27 JUnit tests, APK assembly and Lint locally and in runs 46061710393 / 46061715516; device QA is still pending. Private textbook dialogue may be pasted or loaded from a small UTF-8 TXT, stored privately and deleted locally.
