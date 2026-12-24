package com.hanziflow.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Utf8TextTest {
    @Test fun acceptsChineseRussianAndPinyinWithOrWithoutBom() {
        val content = "你好！\tNǐ hǎo!\tПривет!"
        assertEquals(content, decodeStrictUtf8Text(content.toByteArray(Charsets.UTF_8)))
        assertEquals(content, decodeStrictUtf8Text(("\uFEFF" + content).toByteArray(Charsets.UTF_8)))
        assertEquals("", decodeStrictUtf8Text(byteArrayOf()))
        assertEquals("\uFFFD", decodeStrictUtf8Text("\uFFFD".toByteArray(Charsets.UTF_8)))
    }

    @Test fun rejectsMalformedOverlongAndTruncatedUtf8() {
        assertFailsWith<IllegalArgumentException> { decodeStrictUtf8Text(byteArrayOf(0xC3.toByte(), 0x28)) }
        assertFailsWith<IllegalArgumentException> { decodeStrictUtf8Text(byteArrayOf(0xC0.toByte(), 0x80.toByte())) }
        assertFailsWith<IllegalArgumentException> { decodeStrictUtf8Text(byteArrayOf(0xE4.toByte(), 0xBD.toByte())) }
    }

    @Test fun rejectsEmbeddedNulEvenInOtherwiseValidText() {
        assertFailsWith<IllegalArgumentException> { decodeStrictUtf8Text("你好\u0000世界".toByteArray(Charsets.UTF_8)) }
    }
}
