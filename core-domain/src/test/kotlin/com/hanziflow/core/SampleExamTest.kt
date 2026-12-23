package com.hanziflow.core

import java.io.File
import kotlin.test.*

class SampleExamTest {
    private val data = sequenceOf(File("../app/src/main/assets/sample_exam.tsv"), File("app/src/main/assets/sample_exam.tsv"))
        .first { it.isFile }.readText()
    private val bank = parseSampleBank(data)
    private val clock = PracticeClock(1000,100,480000,1)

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
