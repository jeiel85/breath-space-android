package com.jeiel85.breathspace.session

/**
 * Mood picked before a session. [key] is what gets stored, so records stay readable when the device
 * language changes. Versions up to 1.0.1 stored the label that was on screen instead; [legacyLabels]
 * lists those (Korean and English) so old records still resolve.
 */
enum class Mood(val key: String, private val legacyLabels: Set<String>) {
    CALM("calm", setOf("편안해요", "Peaceful")),
    TENSE("tense", setOf("조금 긴장돼요", "Slightly Anxious")),
    TIRED("tired", setOf("지쳤어요", "Exhausted")),
    BUSY_MIND("busy_mind", setOf("생각이 많아요", "Overthinking")),
    UNSURE("unsure", setOf("모르겠어요", "Not Sure")),

    /** The user's own rhythm: press to breathe in, let go to breathe out. */
    OWN("own", emptySet());

    /** The rhythm this mood is guided with, or null when the user sets the pace. */
    val pattern: BreathingPattern? get() = if (this == OWN) null else BreathingPattern.forMood(this)

    companion object {
        /** What the home screen offers, in swipe order. UNSURE only appears in records from 1.x. */
        val pages = listOf(CALM, TENSE, TIRED, BUSY_MIND, OWN)

        fun fromStored(value: String?): Mood? {
            if (value == null) return null
            return entries.firstOrNull { it.key == value || it.legacyLabels.contains(value) }
        }
    }
}

/** Mood picked after a session. Stored and resolved the same way as [Mood]. */
enum class MoodAfter(val key: String, private val legacyLabels: Set<String>) {
    CALM("calm", setOf("편안해요", "Peaceful")),
    LIGHTER("lighter", setOf("가뿐해요", "Refreshed")),
    SAME("same", setOf("그대로예요", "The Same")),
    UNSURE("unsure", setOf("잘 모르겠어요", "Not Sure"));

    companion object {
        fun fromStored(value: String?): MoodAfter? {
            if (value == null) return null
            return entries.firstOrNull { it.key == value || it.legacyLabels.contains(value) }
        }
    }
}
