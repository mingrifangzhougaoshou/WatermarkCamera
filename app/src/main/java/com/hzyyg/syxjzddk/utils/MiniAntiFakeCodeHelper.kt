package com.hzyyg.syxjzddk.utils

import kotlin.random.Random

object MiniAntiFakeCodeHelper {

    private const val DEFAULT_LENGTH = 10
    private const val DIGITS = "0123456789"
    private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val ALLOWED = DIGITS + LETTERS

    fun generate(length: Int = DEFAULT_LENGTH): String {
        if (length <= 1) {
            return randomFrom(ALLOWED, 1)
        }
        val chars = mutableListOf<Char>()
        chars += randomFrom(LETTERS, 1).first()
        chars += randomFrom(DIGITS, 1).first()
        repeat(length - 2) {
            chars += ALLOWED.random()
        }
        chars.shuffle(Random(System.currentTimeMillis()))
        return chars.joinToString(separator = "")
    }

    fun normalize(raw: String, length: Int = DEFAULT_LENGTH): String {
        return raw.uppercase()
            .filter { it in '0'..'9' || it in 'A'..'Z' }
            .take(length)
    }

    private fun randomFrom(source: String, length: Int): String {
        val builder = StringBuilder()
        repeat(length) {
            builder.append(source.random())
        }
        return builder.toString()
    }
}
