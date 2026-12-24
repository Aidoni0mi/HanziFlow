# Content coverage and grammar packs

The source register in `SOURCES.md` identifies the syllabus, the originating dataset and redistribution terms. `scripts/audit-content.py` reports the contents of the app for each of the seven HSK bands. Counts refer to newly introduced items per band. `CONTENT_COVERAGE.md` gives cumulative totals separately.

```sh
python scripts/check-hsk-data.py
python scripts/check-life-course.py
python scripts/audit-content.py
python scripts/audit-content.py --json
```

The audit distinguishes indexed entries, available cards, known gloss coverage, grammar pages with exercises, review status, original texts, supported TTS lines, native recordings and full exam packs. The `listening_*` fields report the separate authored listening bank, independently of life-situation and guided-lesson text counts. `structured_questions` counts objective guided lesson items. The audit lists missing grammar serials. The `--require-complete-grammar` check exits unsuccessfully while any of the 593 headings lacks a complete page. Format, serial and content-link checks cannot measure linguistic accuracy.

Each bank (`sample_exam.tsv` and `sample_exam_b.tsv`) has seven short practice forms, each with two audio and six reading questions. IDs must be unique across both banks. The audit reports `short_practice_forms` and `short_form_questions` separately. These items do not increase full mock counts or the independent timed listening pool.

## Adding content

1. Verify the official HSK version and source scope. Record the publisher, access date, link and permitted use. Keep private textbooks and recordings on the owner's device.
2. Match each authored grammar page to the exact syllabus row and band. Write original explanations, examples and questions. Use the structure already used by `app/src/main/assets/grammar-lessons-hsk1.tsv` and `grammar-lessons-hsk4.tsv`. A topic needs at least three different trilingual examples, two practice questions and two mini-test items. Keep at least one spoken or written example and useful distractors with a single defensible answer.
3. Review naturalness, tone-marked pinyin, translations, context and exceptions. Record actual review status. Current alpha packs are marked `DRAFT` pending professional language editing. Scope a passed linguistic review to the material each reviewer actually checked.
4. Run the coverage report and the Kotlin pack tests. The Android loader also checks that all references match before showing an authored page. Test an authored page and an index-only entry before uploading a candidate.
5. Keep stable serials and question IDs while their meanings and answer options are compatible. A substantially revised question gets a new ID. Preserve the user tables during data changes. The coverage report is included as a CI artifact.
