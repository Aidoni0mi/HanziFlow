package com.hanziflow.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.hanziflow.core.*
import java.time.LocalDate

class Store(context: Context): SQLiteOpenHelper(context,"hanziflow.db",null,2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE review(id TEXT PRIMARY KEY, reps INTEGER NOT NULL, lapses INTEGER NOT NULL, interval INTEGER NOT NULL, ease REAL NOT NULL, due TEXT NOT NULL)")
        db.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY AUTOINCREMENT, word TEXT NOT NULL, grade TEXT NOT NULL, day TEXT NOT NULL)")
        db.execSQL("CREATE TABLE book(id TEXT PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL, page INTEGER NOT NULL DEFAULT 0, version TEXT NOT NULL DEFAULT 'unknown')")
        db.execSQL("CREATE TABLE quiz(id INTEGER PRIMARY KEY AUTOINCREMENT, correct INTEGER NOT NULL, total INTEGER NOT NULL, day TEXT NOT NULL)")
        createErrorJournalTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 1 && newVersion == 2) {
            createErrorJournalTables(db)
        } else {
            error("Migration $oldVersion -> $newVersion required")
        }
    }

    private fun createErrorJournalTables(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE error_journal(
                source TEXT NOT NULL, item_id TEXT NOT NULL, context TEXT NOT NULL,
                selected_answer TEXT NOT NULL, correct_answer TEXT NOT NULL, explanation TEXT NOT NULL,
                first_seen TEXT NOT NULL, last_seen TEXT NOT NULL,
                occurrences INTEGER NOT NULL CHECK(occurrences > 0),
                resolved INTEGER NOT NULL CHECK(resolved IN (0, 1)),
                PRIMARY KEY(source, item_id)
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE error_journal_event(
                source TEXT NOT NULL, item_id TEXT NOT NULL, attempt_id TEXT NOT NULL,
                PRIMARY KEY(source, item_id, attempt_id)
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX error_journal_sort ON error_journal(resolved, last_seen DESC, source, item_id)")
    }

    /** Both the attempt deduplication and aggregate update commit in the same transaction. */
    fun recordMistakes(mistakes: List<ObjectiveMistake>, day: LocalDate = LocalDate.now()): Int {
        if (mistakes.isEmpty()) return 0
        val date = day.toString()
        val db = writableDatabase
        var recorded = 0
        db.beginTransaction()
        try {
            db.compileStatement("INSERT OR IGNORE INTO error_journal_event VALUES(?,?,?)").use { event ->
                db.compileStatement("""
                    INSERT OR IGNORE INTO error_journal(
                        source, item_id, context, selected_answer, correct_answer, explanation,
                        first_seen, last_seen, occurrences, resolved
                    ) VALUES(?,?,?,?,?,?,?,?,1,0)
                """.trimIndent()).use { insert ->
                    db.compileStatement("""
                        UPDATE error_journal SET context=?, selected_answer=?, correct_answer=?, explanation=?,
                            first_seen=MIN(first_seen, ?), last_seen=MAX(last_seen, ?),
                            occurrences=occurrences+1, resolved=0
                        WHERE source=? AND item_id=?
                    """.trimIndent()).use { update ->
                        for (mistake in mistakes) {
                            event.bindString(1, mistake.source.name)
                            event.bindString(2, mistake.itemId)
                            event.bindString(3, mistake.attemptId)
                            if (event.executeInsert() == -1L) continue
                            val content = listOf(mistake.context, mistake.selectedAnswer, mistake.correctAnswer, mistake.explanation)
                            val key = listOf(mistake.source.name, mistake.itemId)
                            (key + content + listOf(date, date)).forEachIndexed { i, value -> insert.bindString(i + 1, value) }
                            if (insert.executeInsert() == -1L) {
                                (content + listOf(date, date) + key).forEachIndexed { i, value -> update.bindString(i + 1, value) }
                                check(update.executeUpdateDelete() == 1) { "Could not update journal entry" }
                            }
                            recorded++
                        }
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return recorded
    }

    fun errorJournal(): List<ErrorJournalEntry> = readableDatabase.rawQuery("""
        SELECT source, item_id, context, selected_answer, correct_answer, explanation,
            first_seen, last_seen, occurrences, resolved
        FROM error_journal ORDER BY resolved, last_seen DESC, source, item_id
    """.trimIndent(), null).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(ErrorJournalEntry(
                    ErrorJournalSource.valueOf(cursor.getString(0)), cursor.getString(1),
                    cursor.getString(2), cursor.getString(3), cursor.getString(4), cursor.getString(5),
                    LocalDate.parse(cursor.getString(6)), LocalDate.parse(cursor.getString(7)),
                    cursor.getLong(8), cursor.getInt(9) != 0,
                ))
            }
        }
    }

    /** A stale card cannot resolve an error that recurred while it was displayed. */
    fun resolveMistake(entry: ErrorJournalEntry): Boolean = writableDatabase.compileStatement("""
        UPDATE error_journal SET resolved=1 WHERE source=? AND item_id=? AND occurrences=? AND resolved=0
    """.trimIndent()).use { statement ->
        statement.bindString(1, entry.source.name)
        statement.bindString(2, entry.itemId)
        statement.bindLong(3, entry.occurrences)
        statement.executeUpdateDelete() == 1
    }
    fun reviews(): Map<String,Review> {
        val today=LocalDate.now()
        return readableDatabase.rawQuery("SELECT id,reps,lapses,interval,ease,due FROM review",null).use { c -> buildMap {
            while(c.moveToNext()) put(c.getString(0),restoreReview(c.getInt(1),c.getInt(2),c.getLong(3),c.getDouble(4),c.getString(5),today))
        } }
    }
    fun add(id:String) { writableDatabase.execSQL("INSERT OR IGNORE INTO review VALUES(?,0,0,0,2.5,?)",arrayOf(id,LocalDate.now().toString())) }
    fun addAll(ids:List<String>){
        val db=writableDatabase;val today=LocalDate.now().toString();db.beginTransaction()
        try{db.compileStatement("INSERT OR IGNORE INTO review VALUES(?,0,0,0,2.5,?)").use{statement->ids.distinct().forEach{id->statement.clearBindings();statement.bindString(1,id);statement.bindString(2,today);statement.executeInsert()}};db.setTransactionSuccessful()}finally{db.endTransaction()}
    }
    fun grade(id:String, grade:Grade) {
        val db=writableDatabase;val today=LocalDate.now();db.beginTransaction()
        try {
            val old=db.rawQuery("SELECT reps,lapses,interval,ease,due FROM review WHERE id=?",arrayOf(id)).use{c->
                if(c.moveToFirst())restoreReview(c.getInt(0),c.getInt(1),c.getLong(2),c.getDouble(3),c.getString(4),today) else Review(due=today)
            }
            val r=schedule(old,grade,today)
            db.execSQL("INSERT OR REPLACE INTO review VALUES(?,?,?,?,?,?)",arrayOf(id,r.repetitions,r.lapses,r.interval,r.ease,r.due.toString()))
            db.execSQL("INSERT INTO history(word,grade,day) VALUES(?,?,?)",arrayOf(id,grade.name,today.toString()))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun books(): List<Book> = readableDatabase.rawQuery("SELECT id,name,kind,page,version FROM book ORDER BY rowid DESC",null).use { c -> buildList { while(c.moveToNext()) add(Book(c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getString(4))) } }
    fun addBook(b: Book) = writableDatabase.execSQL("INSERT INTO book VALUES(?,?,?,?,?)",arrayOf(b.id,b.name,b.kind,b.page,b.version))
    fun page(id:String,page:Int) = writableDatabase.execSQL("UPDATE book SET page=? WHERE id=?",arrayOf(page,id))
    fun version(id:String,version:String) = writableDatabase.execSQL("UPDATE book SET version=? WHERE id=?",arrayOf(version,id))
    fun deleteBook(id:String) = writableDatabase.execSQL("DELETE FROM book WHERE id=?",arrayOf(id))
    fun quiz(correct:Int,total:Int) = writableDatabase.execSQL("INSERT INTO quiz(correct,total,day) VALUES(?,?,?)",arrayOf(correct,total,LocalDate.now().toString()))
    fun lastQuiz(): String = readableDatabase.rawQuery("SELECT correct,total,day FROM quiz ORDER BY id DESC LIMIT 1",null).use { if(it.moveToFirst()) "${it.getInt(0)}/${it.getInt(1)} · ${it.getString(2)}" else "Нет результатов" }
}
data class Book(val id:String,val name:String,val kind:String,val page:Int=0,val version:String="unknown")
fun readWords(context:Context): List<Word> = context.assets.open("words.tsv").bufferedReader().useLines { lines -> lines.drop(1).filter{it.isNotBlank()}.map { line -> val f=line.split('\t'); require(f.size==9); Word(f[0],f[1],f[2],f[3],f[4],f[6],f[7],f[8],f[5],null,"original-unreviewed") }.toList() }
