# Changelog

## 0.11.0-alpha

- Added a second short form to all seven bands. Each form retains its own attempt, deadline and score.
- Added an untimed retry for missed and skipped items. Feedback follows each selection. Original attempts remain intact.

## 0.10.0-alpha

- Completed draft Russian headword coverage across all seven bands. English CC-CEDICT glosses remain searchable and available on demand.
- Added seven dialogues and seven companion stories. Choose a role, hear the other speaker, compare text and practise one isolated tone at a time. Speech recognition highlights the changed span.
- Added seven eight-minute practice forms with 56 new items, local resume, separate section results and Russian explanations. Included links to the CTI archive and current demo page.

## 0.9.0-alpha

- Added Russian definitions for all new HSK 4 and 5 words. Search accepts ё and е, including decomposed spelling. Each dictionary scope shows Russian coverage.
- Added a level filter and four guided lessons on exchanging headphones, borrowing a book, completing a scholarship application and handling a train delay. These introduce 52 questions and eight speaking or writing tasks.
- Added twelve grammar pages with 48 examples and 48 practice or test questions.
- Fixed pinyin syllable boundaries in words such as kěnéng. Existing review IDs and stored lesson progress remain unchanged.

## 0.8.0-alpha

- Add timed listening across all seven bands, randomized order, local resume, attempt history, category scores and delayed review. Add separate trilingual answer keys to all 38 listening questions.
- Add two guided HSK 4 and 5 lessons with 36 objective questions and four productive tasks. Add eight HSK 5 grammar pages with 32 examples and 32 questions.
- Connect lessons to matching grammar practice. Add filters for read pages, completed mini-tests with a perfect score and current errors. Show the chosen and correct answers in lessons and grammar exercises.
- Keep the learner's current target separate from the saved training level. Review tests and limits in [TEST_REPORT.md](TEST_REPORT.md).

## 0.7.0-alpha — 2026-12-09

- Rebuild “Речь → На слух” for words, phrases and dialogues. Wait for completed TTS playback before unlocking the answers. Offer a labelled text aid in immediate practice.
- Show the selected and correct answers, explanation, Hanzi, tone-marked pinyin, Russian, glossary and grammar. Replay a word, sentence or whole passage at normal or slow speed. Open guided reading from each transcript line.
- Add delayed feedback after all questions in a passage. Expose it from the exam practice screen.
- Add 27 original listening passages with 38 questions across all seven bands, and a guided HSK 5 lesson on discussing a research plan.
- Add 11 unit tests for the listening attempt and bundled pack. Extend the coverage report with listening and structured lesson counts.

## 0.6.1-alpha — 2026-12-08

- Rank daily practice using recent objective errors whose exact question and exercise source still exist. The journal retains earlier records after a content revision.
- Record a new independent Gemini review of the journal and plan, including synthetic cases for rapid taps, interrupted delivery, content revisions and uneven queues.

## 0.6.0-alpha — 2026-12-08

- Add 42 syllabus-linked grammar pages for HSK 1 and 4, with 157 original examples and 168 practice and test questions. Keep the status of each remaining syllabus heading visible.
- Add grammar search, favorites, explanation completion, local test history, linked topics and scheduled grammar review. Mini-tests reveal corrections after submission.
- Add dedicated recognition cards for all 3,088 indexed characters, alongside the existing vocabulary queue. All three queues use the existing local scheduler.
- Add a journal for verified multiple-choice mistakes, with repeat counts, source links and an action to mark entries reviewed. SQLite migration preserves previous tables and progress.
- Add an offline daily plan based on the user's available time, selected level, exam date, actual due cards and recent unresolved exercise errors.
- Add a catalogue of official HSK resources and publisher pages, a research review and automated content coverage reporting.

## 0.5.0-alpha — 2026-12-02
- Add the first original structured HSK 4 lesson, with eight guided stages, seven linked vocabulary entries, two grammar constructions, a separate reading dialogue and listening passage, eight objective questions and two productive self-checks.
- Show answers only after an attempt, distinguish transcript-assisted listening from listening without the transcript, and allow saved stage/answer progress to resume. Send specifically linked vocabulary mistakes into SRS without resetting existing reviews.
- Open the existing guided reading and qualitative tone-contour practice directly from each study passage line, with return to the saved lesson stage.
- Enrich matching syllabus dictionary articles with original Russian glosses and examples; preserve the official level counts.
- Harden local book import with strict UTF-8 validation and cancellation/failure cleanup; deleting an already missing private copy is safe.
- Record independent Gemini pedagogy review and updated official HSK research. This is one original lesson, not a complete HSK 4 course or an official exam.

## 0.4.1-alpha — 2026-11-29
- Expand the original life course to 20 situations (40 texts, 120 lines): airport check-in, apartment rental, lost property and returns/exchanges. Drafts were prepared by Gemini and corrected/reviewed before integration.
- Show syllables and written tone numbers in guided reading. Neutral syllables leave a gap in the reference chart; third-tone sequences and contextual 一/不 changes are explained without automatic retone or pronunciation grades.
- Open guided reading on a dedicated screen directly from the chosen line, with system Back and an explicit return to the text.
- Validate the entire bundled course in Kotlin, including Hanzi/pinyin syllable counts with erhua and independent reference slots.
- Record Android API 34 emulator regression evidence for the 0.4.0 CI APK and a 0.4.1 local APK smoke test; physical-device audio and remaining device checks are still required.

## 0.4.0-alpha — 2026-11-28
- Add 16 original everyday situations covering introductions, home, family, study, work, transport, directions, shopping, cafes, health, emergencies, hotels, deliveries, banking, internet and leisure.
- Add one dialogue and one short story for every situation: 32 texts and 96 structured lines with Hanzi, tone-marked pinyin and Russian translation.
- Add guided reading with device Mandarin TTS at normal and slower speed, on-device speech-to-text comparison and a separate qualitative F0 contour view.
- Keep speech-text matching and tone contour feedback explicitly separate; neither is a calibrated pronunciation or per-syllable tone score.
- Validate the bundled situation course in CI; no copied textbook content or private user material is included.

## 0.3.1-alpha — 2026-11-27
- Add regression checks for all cumulative HSK word, recognition-character and grammar counts and the Russian `учиться` lookup fixture.
- Add device-local personal-dialogue TXT loading, structured Chinese/pinyin/Russian rows, explicit local save and deletion.
- Harden SRS interval growth, legacy-row restoration, duplicate batch addition and per-card database reads.
- Compare up to five local speech-recognition alternatives, expose partial/error states and keep text similarity distinct from pronunciation scoring.
- Build the F0 contour from one continuous voiced segment so pauses are not joined into a false tone shape.
- Add unit coverage and a public-safe independent-review handoff; no private textbook material is bundled.

## 0.3.0-alpha
- Add 300 original HSK1 Russian glosses and count validation.
- Add daily lesson, dialogues, listening drills and local speech text comparison.
- Improve SRS persistence, add review modes and explicit level selector.
- New build and device QA pending.

## 0.2.0-alpha — 2026-11-25
- Import 11,000 syllabus word records, 3,088 hanzi with pinyin, 1,200 writing flags, 593 grammar headings; verify all band counts.
- Add new/cumulative filters, dictionary search, recognition/writing lists and grammar index.
- Add 10,734 English CC-CEDICT definitions as a separate CC BY-SA data layer; Russian grammar category labels.
- Keep original Russian practice entries; incomplete translations and grammar explanations explicitly labeled.
- Load compact syllabus on background thread; preserve old review IDs. CI and device verification pending.

## 0.1.1-alpha — 2026-11-25
- Add explicit tone guide and neutral-tone contextual examples, multiple TTS targets, improve short-syllable F0 acceptance.
- Add daily rotating and manually selectable reading, grammar and character cards; expand starter dictionary to 50 entries.
- Add regression checks; build and device verification pending.

## 0.1.0-alpha — 2026-11-25
- Initial Android/Compose + Kotlin domain modules; local data, dictionary/reader, study plan, grammar/quiz and SRS.
- Local PDF/TXT library and single-syllable tone recording/F0 preview.
- Source register, coverage report, architecture, roadmap and privacy/security notes.
- Kotlin smoke checks passed; Android SDK/Gradle unavailable; no compiled APK or published repo.
