package com.honeypotato.pitchperfect

// Only the current drill keeps the last answer, for short replies such as "we did".
// The profile keeps the same question signatures and delivery rates as Live.
internal class TimedQuestions(
    private val panel: Panel,
    private val level: Pressure,
    private val trail: QuestionTrail,
    private val history: DeliveryWindow,
    custom: Boolean = false,
    private val subject: String = ""
) {
    private var previous = ""
    private var tone: QuestionTone? = null
    private var offScript = custom || subject.isNotBlank()

    private val askedHere = mutableListOf<String>()
    private val seen = mutableSetOf<String>()

    fun shown(question: String) {
        if (seen.add(questionKey(question))) {
            askedHere += question
            // Match guided probes against their original wording even when
            // the topic is prefixed for the speaker.
            trail.note(if (subject.isBlank()) question else question.removePrefix("$subject · "))
        }
    }

    // Only the time budget and learning goal go into the model, never the
    // prepared prompt. Retries reuse a request without learning a turn twice.
    fun opening(drill: Drill, goal: String = ""): InterviewRequest {
        val needsSpace = history.samples().take(3).count { it.pauses >= 3 || it.repairs >= 4 } >= 2
        val style = when {
            level == Pressure.Easy || needsSpace -> QuestionTone.Guide
            level == Pressure.Tough -> QuestionTone.Stretch
            else -> QuestionTone.Explore
        }
        val focus = listOf(drill.title, goal, "Allow a ${drill.turns.first().seconds}-second response.")
            .filter { it.isNotBlank() }.joinToString(". ")
        return InterviewRequest(person = panel, level = level, focus = focus, tone = style, subject = subject)
    }

    fun answered(asked: String, take: Report?, next: Turn?): InterviewRequest? {
        val answer = take?.takeIf { it.voice }?.transcript.orEmpty().trim()
        val delivery = take?.takeIf { answer.isNotEmpty() }?.let { Delivery.from(it) }
        val style = questionTone(answer, delivery, history.samples(), level, tone)
        history.add(delivery)
        if (next == null) {
            previous = ""
            return null
        }
        val direction = when {
            answer.isEmpty() -> "Timer only. Stay on the selected topic. Ask a fresh question without assuming an answer."
            subject.isNotBlank() -> "Probe a detail of the latest answer related to the selected topic. Steer tangents back to the topic."
            else -> "Probe one detail in the latest spoken answer."
        }
        // Keep the setup and the conclusion of a longer response within the
        // model prompt budget. Conclusions often contain the result or evidence.
        val excerpt = if (answer.length <= 650) answer else
            answer.take(210).substringBeforeLast(' ') + " … " + answer.takeLast(430).substringAfter(' ')
        val request = InterviewRequest(person = panel, level = level,
            current = asked, answer = excerpt, previous = previous,
            history = askedHere.takeLast(9), tone = style, index = askedHere.size + 1, subject = subject,
            focus = "$direction Allow a ${next.seconds}-second response.")
        if (answer.isNotEmpty()) {
            previous = answer.takeLast(175)
            offScript = true
        }
        tone = style
        return request
    }

    fun generated(request: InterviewRequest, next: Turn, text: String?): Turn? {
        val q = text?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (questionKey(q) in seen || trail.repeated(q, request.current)) return null
        // A future fallback must follow the generated question, not switch
        // back to the unrelated opening in the bundled drill.
        offScript = true
        return next.copy(instruction = if (request.index == 1) "Opening question"
            else instruction(request.tone, request.answer.isNotEmpty()), prompt = q)
    }

    fun guided(request: InterviewRequest, next: Turn): Turn {
        if (request.index == 1 && subject.isNotBlank())
            return next.copy(instruction = "Opening question", prompt = guidedSubject(panel, subject))
        if (request.index == 1 || (!offScript && request.answer.isEmpty())) return next
        fun probe(style: QuestionTone) = guidedForSubject(subject, frameQuestion(panel, "en", request.answer,
            request.current, trail, style, request.previous).fallback)
        val question = sequenceOf(request.tone, QuestionTone.Explore).distinct().map(::probe)
            .firstOrNull { questionKey(it) !in seen }
        if (question == null) {
            if (subject.isNotBlank()) return next.copy(instruction = "Another angle",
                prompt = subjectOpening(panel.topic, subject, trail))
            // A long guided session can exhaust the available probes on one
            // topic. Explicitly mark the change instead of looping a question.
            val fresh = List(panelCaseCount(panel)) { panelDrill(panel, level, it).turns.first().prompt }
                .filter { questionKey(it) !in seen }
            if (fresh.isNotEmpty()) return next.copy(instruction = "New scenario",
                prompt = trail.choose(fresh, request.current))
            return next
        }
        return next.copy(instruction = instruction(request.tone, request.answer.isNotEmpty()), prompt = question)
    }

    private fun instruction(style: QuestionTone, heard: Boolean): String = when {
        !heard -> "Follow-up"
        style == QuestionTone.Guide -> "One detail is enough"
        style == QuestionTone.Stretch -> "Defend your reasoning"
        else -> "Build on your answer"
    }

    // Fallback path for a speaker who explicitly opted into guided practice.
    fun advance(asked: String, take: Report?, next: Turn?): Turn? {
        shown(asked)
        val request = answered(asked, take, next) ?: return null
        return guided(request, requireNotNull(next))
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

// Allocate speaking time only. Loading, retries and transitions cost no time.
// Slots keep guided material available until a generated question replaces it.
internal fun Drill.timedDuration(panel: Panel, level: Pressure, seconds: Int, trail: QuestionTrail): Drill {
    require(seconds in setOf(60, 120, 180, 300))
    val count = (seconds + level.seconds / 2) / level.seconds
    val perTurn = seconds / count
    val extraSeconds = seconds % count
    val open = turns.first().prompt
    val extra = (0 until panelCaseCount(panel)).map { panelDrill(panel, level, it) }
        .filter { it.turns.first().prompt != open }
        .sortedBy { trail.recency(it.turns.first().prompt) }
    val pool = (turns + extra.flatMap { it.turns }).distinctBy { questionKey(it.prompt) }
    val planned = List(count) { i ->
        val turn = pool[i % pool.size]
        val instruction = when {
            i == 0 -> turn.instruction
            turn.instruction == "Opening question" -> "New scenario"
            i == count - 1 -> "Last question"
            else -> "Follow-up"
        }
        turn.copy(instruction = instruction, seconds = perTurn + if (i < extraSeconds) 1 else 0)
    }
    return copy(turns = planned)
}
