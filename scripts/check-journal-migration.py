#!/usr/bin/env python3
"""Run HanziFlow's journal SQL on a generated file-based SQLite database.

The fixture extracts the production SQL from Store.kt and mirrors its transaction
order. It does not exercise Android's SQLiteOpenHelper, Kotlin parameter binding,
or app process lifecycle. The Android upgrade still needs device verification.
"""

from contextlib import closing
from pathlib import Path
import re
import sqlite3
from tempfile import TemporaryDirectory
import unittest


STORE = Path(__file__).resolve().parents[1] / "app/src/main/java/com/hanziflow/app/Store.kt"
LEGACY_FIXTURES = {
    "review": ("INSERT INTO review VALUES (?, ?, ?, ?, ?, ?)", ("hsk25-1", 4, 1, 7, 2.5, "2026-12-11")),
    "history": ("INSERT INTO history(word, grade, day) VALUES (?, ?, ?)", ("hsk25-1", "GOOD", "2026-12-04")),
    "book": ("INSERT INTO book VALUES (?, ?, ?, ?, ?)", ("fixture", "Generated", "txt", 2, "HSK 3.0")),
    "quiz": ("INSERT INTO quiz(correct, total, day) VALUES (?, ?, ?)", (4, 5, "2026-12-04")),
}


def sql_literals(source, method):
    expression = rf'\b{method}\("""(.*?)"""|\b{method}\("([^"\n]+)"'
    return [raw.strip() if raw else simple for raw, simple in re.findall(expression, source, re.S)]


def statement(statements, prefix):
    matches = [sql for sql in statements if sql.startswith(prefix)]
    if len(matches) != 1:
        raise ValueError(f"Expected one Store.kt statement starting with {prefix!r}; found {len(matches)}")
    return matches[0]


class JournalMigrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        source = STORE.read_text(encoding="utf-8")
        ddl = sql_literals(source, "execSQL")
        cls.legacy_schema = [statement(ddl, f"CREATE TABLE {table}(") for table in LEGACY_FIXTURES]
        cls.journal_schema = [
            statement(ddl, "CREATE TABLE error_journal("),
            statement(ddl, "CREATE TABLE error_journal_event("),
            statement(ddl, "CREATE INDEX error_journal_sort ON error_journal("),
        ]
        writes = sql_literals(source, "compileStatement")
        cls.insert_event = statement(writes, "INSERT OR IGNORE INTO error_journal_event VALUES(")
        cls.insert_entry = statement(writes, "INSERT OR IGNORE INTO error_journal(")
        cls.update_entry = statement(writes, "UPDATE error_journal SET context=")
        cls.resolve_entry = statement(writes, "UPDATE error_journal SET resolved=1 WHERE")
        cls.read_entries = statement(sql_literals(source, "rawQuery"), "SELECT source, item_id, context,")

    def setUp(self):
        directory = TemporaryDirectory(prefix="hanziflow-journal-")
        self.addCleanup(directory.cleanup)
        self.database = Path(directory.name) / "hanziflow.db"
        with closing(sqlite3.connect(self.database)) as connection:
            connection.execute("BEGIN")
            for sql in self.legacy_schema:
                connection.execute(sql)
            connection.execute("PRAGMA user_version = 1")
            for sql, parameters in LEGACY_FIXTURES.values():
                connection.execute(sql, parameters)
            connection.commit()
            self.before = self.legacy_snapshot(connection)

    def migrate(self, connection):
        self.assertEqual((1,), connection.execute("PRAGMA user_version").fetchone())
        with connection:
            connection.execute("BEGIN")
            for sql in self.journal_schema:
                connection.execute(sql)
            connection.execute("PRAGMA user_version = 2")

    @staticmethod
    def legacy_snapshot(connection):
        return {table: connection.execute(f"SELECT * FROM {table}").fetchall() for table in LEGACY_FIXTURES}

    def record(self, connection, events):
        recorded = 0
        with connection:
            for source, item, attempt, day, answer in events:
                key = (source, item)
                content = ("Choose the correct answer", answer, "Correct", "Explanation")
                if connection.execute(self.insert_event, (*key, attempt)).rowcount == 0:
                    continue
                if connection.execute(self.insert_entry, (*key, *content, day, day)).rowcount == 0:
                    changed = connection.execute(self.update_entry, (*content, day, day, *key)).rowcount
                    if changed != 1:
                        raise RuntimeError("Could not update journal entry")
                recorded += 1
        return recorded

    def test_upgrade_preserves_existing_data_and_starts_with_an_empty_journal(self):
        with closing(sqlite3.connect(self.database)) as connection:
            self.migrate(connection)
            self.assertEqual((2,), connection.execute("PRAGMA user_version").fetchone())
            self.assertEqual(self.before, self.legacy_snapshot(connection))
            self.assertEqual([], connection.execute(self.read_entries).fetchall())
            self.assertEqual(("ok",), connection.execute("PRAGMA integrity_check").fetchone())

    def test_replay_recurrence_resolution_and_assisted_listening_survive_reopen(self):
        first = ("GRAMMAR_TEST", "299:t1", "attempt-1", "2026-12-08", "Wrong first answer")
        repeated = ("GRAMMAR_TEST", "299:t1", "attempt-2", "2026-12-09", "Another wrong answer")
        independent = ("LESSON_LISTENING", "lesson:q1", "attempt-1", "2026-12-08", "Wrong answer")
        assisted = ("LESSON_LISTENING_ASSISTED", "lesson:q1", "attempt-1", "2026-12-08", "Wrong answer")

        with closing(sqlite3.connect(self.database)) as connection:
            self.migrate(connection)
            self.assertEqual(1, self.record(connection, [first, first]))
            with connection:
                self.assertEqual(1, connection.execute(self.resolve_entry, (*first[:2], 1)).rowcount)

        with closing(sqlite3.connect(self.database)) as connection:
            self.assertEqual(0, self.record(connection, [first]))
            self.assertEqual((1, 1), connection.execute(self.read_entries).fetchone()[-2:])
            self.assertEqual(3, self.record(connection, [repeated, independent, assisted, repeated]))
            with connection:
                self.assertEqual(0, connection.execute(self.resolve_entry, (*first[:2], 1)).rowcount)

        with closing(sqlite3.connect(self.database)) as connection:
            rows = connection.execute(self.read_entries).fetchall()
            self.assertEqual(3, len(rows))
            self.assertEqual({first[0], independent[0], assisted[0]}, {row[0] for row in rows})
            grammar = rows[0]
            self.assertEqual(first[:2], grammar[:2])
            self.assertEqual(repeated[-1], grammar[3])
            self.assertEqual(("2026-12-08", "2026-12-09", 2, 0), grammar[-4:])
            self.assertEqual((4,), connection.execute("SELECT count(*) FROM error_journal_event").fetchone())
            self.assertEqual(self.before, self.legacy_snapshot(connection))

    def test_failed_aggregate_rolls_back_dedupe_marker_and_prior_batch_entries(self):
        valid = ("GRAMMAR_TEST", "299:t1", "attempt-1", "2026-12-08", "Wrong")
        broken = ("GRAMMAR_TEST", "fixture:failure", "attempt-1", "2026-12-08", "Wrong")
        with closing(sqlite3.connect(self.database)) as connection:
            self.migrate(connection)
            connection.execute("""
                CREATE TRIGGER fail_fixture BEFORE INSERT ON error_journal
                WHEN NEW.item_id = 'fixture:failure' BEGIN SELECT RAISE(IGNORE); END
            """)
            with self.assertRaisesRegex(RuntimeError, "Could not update journal entry"):
                self.record(connection, [valid, broken])
            self.assertEqual([], connection.execute(self.read_entries).fetchall())
            self.assertEqual((0,), connection.execute("SELECT count(*) FROM error_journal_event").fetchone())
            self.assertEqual(1, self.record(connection, [valid]))


if __name__ == "__main__":
    unittest.main()
