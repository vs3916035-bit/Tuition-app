package com.example.util

import java.security.SecureRandom

object TokenUtils {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private const val DEFAULT_TOKEN_LENGTH = 32
    private val VALID_TOKEN_REGEX = Regex("^[A-Za-z0-9_-]{24,64}$")
    private val LINK_TOKEN_REGEX = Regex("vivekcoaching://invite/([A-Za-z0-9_-]{24,64})")
    private val STANDALONE_TOKEN_REGEX = Regex("(?<![A-Za-z0-9_-])([A-Za-z0-9_-]{28,64})(?![A-Za-z0-9_-])")
    private val secureRandom = SecureRandom()

    fun generateInviteToken(length: Int = DEFAULT_TOKEN_LENGTH): String {
        val safeLen = length.coerceIn(24, 64)
        val chars = CharArray(safeLen)
        for (i in 0 until safeLen) {
            chars[i] = ALPHABET[secureRandom.nextInt(ALPHABET.length)]
        }
        return String(chars)
    }

    fun isValidToken(token: String): Boolean = VALID_TOKEN_REGEX.matches(token)

    fun buildInviteLink(token: String): String = "${AppConfig.INVITE_LINK_PREFIX}$token"

    /**
     * Extracts a validated invite token from a raw code, deep link URI,
     * or pasted WhatsApp invitation message. Returns null if none is valid.
     */
    fun extractInviteToken(rawInput: String?): String? {
        if (rawInput.isNullOrBlank()) return null
        val trimmed = rawInput.trim()
        if (isValidToken(trimmed)) return trimmed

        val linkMatch = LINK_TOKEN_REGEX.find(trimmed)
        if (linkMatch != null) {
            val candidate = linkMatch.groupValues[1]
            if (isValidToken(candidate)) return candidate
        }

        val standalone = STANDALONE_TOKEN_REGEX.find(trimmed)
        if (standalone != null) {
            val candidate = standalone.groupValues[1]
            if (isValidToken(candidate)) return candidate
        }
        return null
    }
}
