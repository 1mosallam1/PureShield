package com.pureshield.core.common.text

/**
 * Normalizes Arabic and English text for consistent keyword matching across
 * search inputs, URLs, and accessibility node text (diacritics, hamza, taa marbuta).
 */
object ArabicTextNormalizer {

    private val DIACRITICS_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val lowered = input.lowercase().trim()
        val stripped = DIACRITICS_REGEX.replace(lowered, "")
        val normalizedChars = buildString(stripped.length) {
            for (ch in stripped) {
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                    'ة' -> append('ه')
                    'ى' -> append('ي')
                    'ؤ' -> append('و')
                    'ئ' -> append('ي')
                    else -> append(ch)
                }
            }
        }
        return MULTI_SPACE_REGEX.replace(normalizedChars, " ").trim()
    }
}
