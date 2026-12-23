package com.max.assistant.voice

/**
 * Module 2 (Wake Word): Detects the "Bolo Max" activation phrase across
 * English, Hinglish, and Devanagari transcripts, and extracts any trailing command.
 */
object WakeWordDetector {

    private val wakePhrases = listOf(
        "bolo max",
        "bolomax",
        "hello max",
        "hey max",
        "hi max",
        "max suno",
        "suno max",
        "बोलो मैक्स",
        "हे मैक्स",
        "हेलो मैक्स"
    )

    data class WakeMatch(
        val detected: Boolean,
        val matchedPhrase: String = "",
        val trailingCommand: String = ""
    )

    fun detect(transcript: String): WakeMatch {
        val normalized = transcript
            .trim()
            .lowercase()
            .replace(Regex("[,!?.]+"), " ")
            .replace(Regex("\\s+"), " ")

        for (phrase in wakePhrases) {
            val idx = normalized.indexOf(phrase)
            if (idx >= 0) {
                val trailing = normalized
                    .substring(idx + phrase.length)
                    .trim()
                return WakeMatch(
                    detected = true,
                    matchedPhrase = phrase,
                    trailingCommand = trailing
                )
            }
        }
        return WakeMatch(detected = false)
    }
}
