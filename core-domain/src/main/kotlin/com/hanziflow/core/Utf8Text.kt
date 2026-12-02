package com.hanziflow.core

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** Decodes local text without silently replacing malformed bytes or accepting embedded NULs. */
fun decodeStrictUtf8Text(bytes: ByteArray): String {
    val text = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (e: CharacterCodingException) {
        throw IllegalArgumentException("Ожидается текст UTF-8", e)
    }
    require('\u0000' !in text) { "Ожидается текст UTF-8 без нулевых символов" }
    return text.removePrefix("\uFEFF")
}
