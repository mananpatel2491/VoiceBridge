package com.mananpatel.voicebridge

/** A spoken language: [tag] is the BCP-47 tag for STT and TTS, [code] the Translation API code. */
enum class Language(val displayName: String, val tag: String, val code: String) {
    GUJARATI("Gujarati", "gu-IN", "gu"),
    ENGLISH("English", "en-US", "en"),
}

enum class Direction(val source: Language, val target: Language) {
    GUJARATI_TO_ENGLISH(Language.GUJARATI, Language.ENGLISH),
    ENGLISH_TO_GUJARATI(Language.ENGLISH, Language.GUJARATI);

    companion object {
        /**
         * Direction for typed text: any Gujarati letter means Gujarati, other letters mean
         * English. Null when the text has no letters, so the caller keeps the current one.
         * Gujarati typed in Latin letters counts as English.
         */
        fun ofTypedText(text: String): Direction? = when {
            text.any { it in '\u0A80'..'\u0AFF' } -> GUJARATI_TO_ENGLISH
            text.any { it.isLetter() } -> ENGLISH_TO_GUJARATI
            else -> null
        }
    }
}
