#!/usr/bin/env python3
"""Deterministic coverage report. It audits indexes and authored records, not language mastery.

Run python scripts/audit-content.py [--json] [--require-complete-grammar]. Missing content
is reported, not fabricated. Structural errors always fail; incomplete coverage fails only
under the explicit completion gate.
"""
import argparse
import csv
import json
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

ASSET = Path(__file__).resolve().parents[1] / "app/src/main/assets"
HSK = ASSET / "hsk2025"
LEVELS = range(1, 8)
EXPECTED_WORDS = [300, 200, 500, 1000, 1600, 1800, 5600]
EXPECTED_HANZI = [246, 125, 284, 441, 431, 413, 1148]
EXPECTED_GRAMMAR = [70, 78, 96, 95, 70, 50, 134]


def records(path):
    with path.open(encoding="utf-8", newline="") as f:
        rows = list(csv.DictReader(f, delimiter="\t", quoting=csv.QUOTE_NONE))
    if any(None in row or None in row.values() for row in rows):
        raise ValueError(f"Malformed row in {path.name}")
    return rows


def tab_rows(path, header):
    with path.open(encoding="utf-8-sig", newline="") as f:
        reader = csv.reader(f, delimiter="\t", quoting=csv.QUOTE_NONE)
        if next(reader, None) != [header]:
            raise ValueError(f"Invalid version header in {path.name}")
        for line, row in enumerate(reader, 2):
            yield f"{path.name}:{line}", row


def check(condition, at, message):
    if not condition:
        raise ValueError(f"{at}: {message}")


def nonempty(row):
    return all(v and v == v.strip() and not any(ord(c) < 32 or ord(c) == 127 for c in v) for v in row)


def py_key(text):
    return "".join(c for c in unicodedata.normalize("NFC", text).lower() if not c.isspace() and c not in "-'’")


def grammar_audit(index):
    topics = {}
    files = sorted(ASSET.glob("grammar-lessons-*.tsv"))
    check(files, "grammar", "no grammar packs")
    for path in files:
        active = None
        for at, row in tab_rows(path, "HANZIFLOW_GRAMMAR_V1"):
            check(row and row[0] in {"TOPIC", "EXAMPLE", "QUESTION"}, at, "unknown row type")
            kind = row[0]
            check(len(row) == {"TOPIC": 17, "EXAMPLE": 7, "QUESTION": 13}[kind] and nonempty(row), at, "missing/invalid field")
            serial = int(row[1])
            if kind == "TOPIC":
                check(serial in index and serial not in topics, at, "unknown or duplicate topic serial")
                official = index[serial]
                title = official["content"] or official["detail"] or official["category"] or official["type"]
                check(int(row[2]) == int(official["level"]) and row[3] == title, at, "wrong syllabus title or level")
                check(row[15] in {"DRAFT", "AI_REVIEWED", "EXPERT_REVIEWED"}, at, "unknown review status")
                check(all(v != "-" for v in row[2:16]), at, "placeholder in required topic fields")
                related = [] if row[16] == "-" else [int(x) for x in row[16].split(",")]
                check(len(related) == len(set(related)) and all(i in index and i != serial for i in related), at, "invalid related topics")
                topics[serial] = {"band": int(row[2]), "status": row[15], "examples": {}, "questions": {}}
                active = serial
            else:
                check(serial == active and serial in topics, at, "child row not adjacent to its topic")
                group = topics[serial]["examples" if kind == "EXAMPLE" else "questions"]
                check(row[2] not in group, at, "duplicate child ID")
                if kind == "EXAMPLE":
                    check(row[3] in {"POSITIVE", "NEGATIVE", "QUESTION", "SPOKEN", "WRITTEN"} and all(v != "-" for v in row[4:]), at, "invalid trilingual example")
                    check(row[4] not in {v[4] for v in group.values()}, at, "duplicate example")
                else:
                    check(row[3] in {"PRACTICE", "TEST"} and (row[4] == "-") == (row[5] == "-"), at, "invalid question type or optional prompt")
                    check(len(set(row[7:11])) == 4 and row[11] in {"0", "1", "2", "3"} and all(v != "-" for v in row[6:]), at, "invalid options, answer or explanation")
                    check(not any(v[4:7] == row[4:7] and set(v[7:11]) == set(row[7:11]) for v in group.values()), at, "duplicate question")
                group[row[2]] = row
    for serial, topic in topics.items():
        kinds = Counter(x[3] for x in topic["examples"].values())
        questions = Counter(x[3] for x in topic["questions"].values())
        check(sum(kinds.values()) >= 3 and kinds["POSITIVE"] + kinds["SPOKEN"] > 0 and kinds["SPOKEN"] + kinds["WRITTEN"] > 0, serial, "insufficient example coverage")
        check(questions["PRACTICE"] >= 2 and questions["TEST"] >= 2, serial, "insufficient practice or tests")
    return topics


def report():
    words = records(HSK / "vocabulary.tsv")
    hanzi = records(HSK / "hanzi.tsv")
    grammar = records(HSK / "grammar.tsv")
    word_index = {int(r["serial"]): r for r in words}
    grammar_index = {int(r["serial"]): r for r in grammar}
    check(sorted(word_index) == list(range(1, 11001)) and len(words) == 11000, "vocabulary", "unexpected serials")
    check(len(hanzi) == 3088 and len({r["hanzi"] for r in hanzi}) == len(hanzi), "hanzi", "unexpected recognition count")
    check(sorted(grammar_index) == list(range(1, 594)) and len(grammar) == 593, "grammar", "unexpected serials")
    topics = grammar_audit(grammar_index)
    ru = set()
    for level in LEVELS:
        expected = {i: r["label"] for i, r in word_index.items() if int(r["level"]) == level}
        rows = records(HSK / f"ru-hsk{level}.tsv")
        check(len(rows) == len(expected), level, "unexpected Russian glossary size")
        for row in rows:
            serial = int(row["serial"])
            check(serial not in ru and expected.get(serial) == row["label"], serial, "Russian glossary mismatch")
            check(any('а' <= c <= 'я' or c == 'ё' for c in row["russian"].lower()), serial, "missing Russian gloss")
            ru.add(serial)
    starter = {(r["simplified"], py_key(r["pinyin"])) for r in records(ASSET / "words.tsv") if r["russian"]}
    ru |= {serial for serial, r in word_index.items() if (r["word"], py_key(r["pinyin"])) in starter}
    en = {int(r["serial"]) for band in LEVELS for r in records(HSK / f"cedict-{band}.tsv") if r["english"]}
    lessons = {}
    passages = defaultdict(dict)
    line_counts = Counter()
    structured_questions = Counter()
    writing = Counter()
    for at, r in tab_rows(ASSET / "structured_lessons.tsv", "HANZIFLOW_LESSONS_V1"):
        if r[0] == "LESSON":
            lessons[r[1]] = int(r[2])
        elif r[0] == "VOCAB":
            entry = word_index[int(r[2])]
            # Conservative exact normalized reading match; the Kotlin asset test also checks syllables.
            if r[3] == entry["word"] and py_key(r[4]) == py_key(entry["pinyin"]) and r[5]:
                ru.add(int(r[2]))
        elif r[0] == "PASSAGE":
            passages[r[1]][r[2]] = r[3]
        elif r[0] == "LINE":
            line_counts[lessons[r[1]]] += 1
        elif r[0] == "QUESTION":
            structured_questions[lessons[r[1]]] += 1
        elif r[0] == "TASK" and r[2] == "WRITING":
            writing[lessons[r[1]]] += 1
    listening_ids = {}
    listening_counts = defaultdict(Counter)
    for at, row in tab_rows(ASSET / "listening_course.tsv", "HANZIFLOW_LISTENING_V2"):
        kind = row[0]
        if kind == "PASSAGE":
            band = int(row[2])
            check(band in LEVELS and row[1] not in listening_ids, at, "invalid listening band or duplicate passage")
            listening_ids[row[1]] = band
            listening_counts[band][kind] += 1
            if row[3] == "DIALOGUE":
                listening_counts[band]["DIALOGUE"] += 1
        elif kind in ("LINE", "QUESTION"):
            check(row[1] in listening_ids, at, "unknown listening passage")
            if kind == "QUESTION":
                check(len(row) == 12 and all(field.strip() for field in row), at, "missing listening answer or reading")
                check(row[8] in ("0", "1", "2", "3"), at, "invalid listening answer key")
            listening_counts[listening_ids[row[1]]][kind] += 1
    situations = records(ASSET / "life_course.tsv")
    sample_rows = []
    for name in ("sample_exam.tsv", "sample_exam_b.tsv"):
        form = [r for _, r in tab_rows(ASSET / name, "HANZIFLOW_SAMPLE_1")]
        check(len(form) == 56 and all(len(r) == 8 for r in form), name, "invalid bank")
        for level in LEVELS:
            check(Counter(r[2] for r in form if int(r[0]) == level) == {"L":2,"R":6}, level, "invalid sample sections")
        sample_rows.extend(form)
    check(len({r[1] for r in sample_rows}) == len(sample_rows), "samples", "duplicate ID")
    check(len({(r[3],r[4],r[5]) for r in sample_rows}) == len(sample_rows), "samples", "duplicate item")
    for r in sample_rows:
        check(len(r) == 8 and nonempty(r) and r[2] in ("L","R"), "samples", "invalid sample")
        choices = r[5].split("|")
        check(len(set(choices)) == len(choices) and 0 <= int(r[6]) < len(choices), r[1], "invalid answer key")
    bands = []
    for band in LEVELS:
        w = {s for s, r in word_index.items() if int(r["level"]) == band}
        h = [r for r in hanzi if int(r["recognition_level"]) == band]
        g = {s for s, r in grammar_index.items() if int(r["level"]) == band}
        authored = {s: topics[s] for s in g if s in topics}
        check(len(w) == EXPECTED_WORDS[band-1] and len(h) == EXPECTED_HANZI[band-1] and len(g) == EXPECTED_GRAMMAR[band-1], band, "band count drift")
        life = [r for r in situations if int(r["level"]) == band]
        sample = [r for r in sample_rows if int(r[0]) == band]
        lesson_ids = {lid for lid, b in lessons.items() if b == band}
        lesson_passages = [kind for lid in lesson_ids for kind in passages[lid].values()]
        texts = len({r["text_id"] for r in life}) + len(lesson_passages)
        dialogues = len({r["text_id"] for r in life if r["kind"] == "DIALOGUE"}) + lesson_passages.count("DIALOGUE")
        bands.append({
            "band": band, "words_required": EXPECTED_WORDS[band-1], "words_indexed": len(w),
            "word_srs_available": len(w), "words_with_ru_gloss_at_least": len(w & ru), "words_with_en_gloss": len(w & en), "words_expert_validated": 0,
            "hanzi_required": EXPECTED_HANZI[band-1], "hanzi_indexed": len(h), "hanzi_dedicated_srs": len(h),
            "writing_hanzi_required": sum(int(r["writing_level"]) == band for r in hanzi if r["writing_level"]),
            "grammar_required": len(g), "grammar_authored_with_exercises": len(authored),
            "grammar_without_exercises": len(g) - len(authored), "grammar_ai_reviewed": sum(t["status"] == "AI_REVIEWED" for t in authored.values()),
            "grammar_expert_reviewed": sum(t["status"] == "EXPERT_REVIEWED" for t in authored.values()),
            "grammar_examples": sum(len(t["examples"]) for t in authored.values()), "grammar_questions": sum(len(t["questions"]) for t in authored.values()),
            "grammar_srs_available": len(authored), "structured_lessons": len(lesson_ids), "life_situations": len({r["situation_id"] for r in life}),
            "authored_passage_texts": texts, "dialogues": dialogues,
            "tts_passage_lines": len(life) + line_counts[band], "bundled_native_audio": 0,
            "listening_passages": listening_counts[band]["PASSAGE"],
            "listening_dialogues": listening_counts[band]["DIALOGUE"],
            "listening_questions": listening_counts[band]["QUESTION"],
            "listening_tts_lines": listening_counts[band]["LINE"],
            "structured_questions": structured_questions[band], "structured_open_writing_tasks": writing[band],
            "short_practice_forms": 2, "short_form_questions": len(sample),
            "full_mock_exams": 0, "validated_mock_exams": 0,
            "missing_ru_gloss_upper_bound": len(w - ru), "missing_grammar_lessons": len(g) - len(authored),
        })
    return {"basis": "HSK examination syllabus 2025; non-cumulative new-band counts", "structural_validation_errors": 0,
            "linguistic_error_count": None, "bands": bands, "missing_grammar_serials": sorted(set(grammar_index) - set(topics))}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--json", action="store_true", help="Emit full machine-readable matrix with missing serial IDs")
    p.add_argument("--require-complete-grammar", action="store_true", help="Fail while any syllabus grammar topic lacks a complete authored page")
    args = p.parse_args()
    data = report()
    if args.json:
        print(json.dumps(data, ensure_ascii=False, indent=2))
    else:
        print(data["basis"])
        print("band | words indexed/required | RU>= | EN | hanzi indexed/required | grammar authored/required | examples | questions | lessons | text | dialogue | TTS lines | writing | mocks")
        for b in data["bands"]:
            print(f"{b['band']} | {b['words_indexed']}/{b['words_required']} | {b['words_with_ru_gloss_at_least']} | {b['words_with_en_gloss']} | {b['hanzi_indexed']}/{b['hanzi_required']} | {b['grammar_authored_with_exercises']}/{b['grammar_required']} | {b['grammar_examples']} | {b['grammar_questions']} | {b['structured_lessons']} | {b['authored_passage_texts']} | {b['dialogues']} | {b['tts_passage_lines']} | {b['structured_open_writing_tasks']} | {b['full_mock_exams']}")
        print("band | listening passages | listening dialogues | listening questions | listening TTS lines | structured lesson questions")
        for b in data["bands"]:
            print(f"{b['band']} | {b['listening_passages']} | {b['listening_dialogues']} | {b['listening_questions']} | {b['listening_tts_lines']} | {b['structured_questions']}")
        print(f"Structural validation: PASS; grammar pages missing: {len(data['missing_grammar_serials'])}. No linguistic error count, native audio or full mock exams certified.")
    if args.require_complete_grammar and data["missing_grammar_serials"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
