package com.honeypotato.pitchperfect

// Only the current drill keeps the last answer, for short replies such as "we did".
// The profile keeps the same question signatures and delivery rates as Live.
internal class TimedQuestions(
    private val panel: Panel,
    private val level: Pressure,
    private val trail: QuestionTrail,
    private val history: DeliveryWindow,
    custom: Boolean = false
) {
    private var previous = ""
    private var tone: QuestionTone? = null
    private var offScript = custom

    fun shown(question: String) = trail.note(question)

    fun advance(asked: String, take: Report?, next: Turn?): Turn? {
        val answer = take?.takeIf { it.voice }?.transcript.orEmpty().trim()
        val delivery = take?.takeIf { answer.isNotEmpty() }?.let { Delivery.from(it) }
        val style = questionTone(answer, delivery, history.samples(), level, tone)
        history.add(delivery)
        if (next == null) {
            previous = ""
            return null
        }
        // A timer-only round gives us no spoken evidence. Keep its scenario unless
        // a custom opener or a spoken answer has already changed the subject.
        if (!offScript && answer.isEmpty()) return next
        offScript = true
        val question = frameQuestion(panel, "en", answer, asked, trail, style, previous).fallback
        if (answer.isNotEmpty()) previous = answer.take(500)
        tone = style
        return next.copy(instruction = when (style) {
            QuestionTone.Guide -> "One detail is enough"
            QuestionTone.Explore -> "Build on your answer"
            QuestionTone.Stretch -> "Defend your reasoning"
        }, prompt = question)
    }
}

internal fun timedRole(id: String) = when (id) {
    "placement" -> Panel.Recruiter
    "viva" -> Panel.Examiner
    "pitch" -> Panel.Judge
    "sparring", "extempore" -> Panel.Debater
    else -> null // Read-aloud lines and posture exercises keep their intended sequence.
}

internal fun adaptivePanelRound(
    panel: Panel, level: Pressure, index: Int, trail: QuestionTrail, recent: List<Delivery>
): Drill {
    val rounds = List(panelCaseCount(panel)) { panelDrill(panel, level, index + it) }
    // Start with a shorter setup after several interrupted answers. Do not
    // change the selected time limit, or draw conclusions from a single pause.
    val needsSpace = recent.take(3).count { it.pauses >= 3 || it.repairs >= 4 } >= 2
    val options = if (needsSpace || level == Pressure.Easy)
        rounds.sortedBy { it.turns.first().prompt.length } else rounds
    val opening = trail.choose(options.map { it.turns.first().prompt })
    return options.first { it.turns.first().prompt == opening }
}

internal fun Drill.withOpening(custom: String): Drill {
    val text = custom.trim().ifEmpty { return this }
    return copy(turns = listOf(turns.first().copy(prompt = text)) + turns.drop(1), question = text)
}
