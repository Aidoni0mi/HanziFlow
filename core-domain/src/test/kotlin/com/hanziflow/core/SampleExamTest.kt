package com.hanziflow.core

import java.io.File
import kotlin.test.*

class SampleExamTest {
    private val data = sequenceOf(File("../app/src/main/assets/sample_exam.tsv"), File("app/src/main/assets/sample_exam.tsv"))
        .first { it.isFile }.readText()
    private val bank = parseSampleBank(data)
    private val clock = PracticeClock(1000,100,480000,1)

    @Test fun distinctFormsPreserveLegacyAttemptAndHaveIndependentKeys() {
        val second = sequenceOf(File("../app/src/main/assets"),File("app/src/main/assets")).first { it.isDirectory }
        val other = parseSampleBank(File(second,SampleForm.B.asset).readText())
        val keys = SampleForm.entries.flatMap { form -> (1..7).map { form.storageKey(it) } }
        assertEquals(14,keys.distinct().size)
        assertEquals("band5",SampleForm.A.storageKey(5))
        assertEquals(112, (bank.values.flatten()+other.values.flatten()).distinctBy { it.id }.size)
        val legacy = "5|1000|100|480000|1|1|false|s5_1:2"
        assertEquals(1,SampleAttempt.restore(legacy,bank)?.score(bank.getValue(5)))
        assertNull(SampleAttempt.restore(legacy,other))
        for ((level,items) in other) {
            val a = items.fold(SampleAttempt(level,clock)) { attempt,q -> attempt.choose(q,q.answer,100) }
            assertEquals(8,a.score(items))
            assertEquals(a,SampleAttempt.restore(a.encode(),other))
            assertTrue(a.copy(submitted=true).reviewItems(items).isEmpty())
        }
    }

    @Test fun drillIncludesWrongAndOmittedOnlyAfterSubmission() {
        val items=bank.getValue(4)
        val a=SampleAttempt(4,clock).choose(items[0],items[0].answer,1).choose(items[1],0,1)
        assertTrue(a.reviewItems(items).isEmpty())
        val done=a.copy(submitted=true)
        assertEquals(items.drop(1),done.reviewItems(items))
        assertEquals(1,done.score(items))
        assertTrue(done.reviewItems(bank.getValue(3)).isEmpty())
    }

    @Test fun sevenFormsHaveCompleteKeysAndDistinctTasks() {
        assertEquals(56,bank.values.flatten().distinctBy { it.text to it.question }.size)
        for ((level,items) in bank) {
            val full = items.fold(SampleAttempt(level,clock)) { a,q -> a.choose(q,q.answer,1) }
            assertEquals(8, full.score(items))
            assertEquals(2, full.score(items.filter { it.listening }))
            assertEquals(full, SampleAttempt.restore(full.encode(),bank))
        }
    }

    @Test fun rejectsBrokenChoicesAndDuplicateIds() {
        assertFailsWith<IllegalArgumentException> { parseSampleBank(data.replace("茶|水|牛奶","茶|茶|牛奶")) }
        assertFailsWith<IllegalArgumentException> { parseSampleBank(data.replace("s1_2","s1_1")) }
    }

    @Test fun skipChangeAndSubmit() {
        val items=bank.getValue(4)
        val q=items[0]
        val a=SampleAttempt(4,clock)
        assertEquals(a,SampleAttempt.restore(a.encode(),bank))
        assertEquals(a,a.choose(q,q.answer,0))
        assertEquals(a,a.choose(bank.getValue(5).first(),0,10))
        val b=a.choose(q,1-q.answer,100).choose(q,q.answer,5).copy(index=7,submitted=true)
        assertEquals(1,b.score(items))
        assertEquals(b,b.choose(items[1],1,5))
        assertEquals(b,SampleAttempt.restore(b.encode(),bank))
        assertNull(SampleAttempt.restore(b.encode()+"invalid",bank))
    }
}
