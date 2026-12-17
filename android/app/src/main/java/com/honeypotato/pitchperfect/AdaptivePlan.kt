package com.honeypotato.pitchperfect

/**
 * History stores the newest review first. Recompute from that history alone so
 * clearing it also clears inferred preferences. No transcript or extra profile
 * is required. Repeated occurrences in a long take count as one signal.
 */
internal fun adaptivePlan(mode: String, records: List<Report>): Suggestion {
    val takes = recentTakes(mode,records)

    if (takes.isEmpty()) {
        return Suggestion(Focus.Auto, "Your first answer will help me choose a drill.", mode)
    }

    // The same three-take window bounds all cues. Missing measurements
    // neither count towards a denominator nor qualify as a recovery.
    val optional = listOf(
        Focus.Voice to takes.map { it.voiceFade },
        Focus.Posture to takes.map { take ->
            if (!take.postureObserved) null
            else take.events.any { it.label == "Check your posture" }
        }
    ).mapNotNull { (focus, readings) ->
        val observed = readings.filterNotNull()
        val count = observed.count { it }
        if (observed.firstOrNull() != true || count < 2) return@mapNotNull null
        val fraction = "$count of ${observed.size}"
        val reason = if (focus == Focus.Voice) {
            "Volume dipped at the end of $fraction measured answers."
        } else {
            "Posture cues appeared in $fraction camera checks."
        }
        // Prefer the most recent evidence if both patterns recur.
        val weight = readings.indices.sumOf { i -> if (readings[i] == true) 4L - i else 0L }
        weight to Suggestion(focus, reason, mode)
    }
    optional.maxByOrNull { it.first }?.let { return it.second }

    wordHabits(mode,takes).firstOrNull()?.let { habit ->
        return Suggestion(Focus.Fillers,"“${habit.word}” came up in ${habit.answers} of ${habit.total} answers.", mode,habit)
    }
    val recent = takes.map { it.deliverySignals() }
    val latest = recent.first()
    if (latest.isEmpty()) {
        // Let the student move on after a clean take. Avoid claiming an
        // improvement in pace if the user simply adjusted the alert limit.
        val reason = when {
            recent.size >= 3 && recent[1].isEmpty() && recent[2].isNotEmpty() ->
                "Two answers without pace, filler or pause alerts."
            recent.getOrNull(1)?.isNotEmpty() == true ->
                "No pace, filler or pause alerts this time."
            else -> "Try opening with your main point, then add an example."
        }
        return Suggestion(Focus.Clarity, reason, mode)
    }

    // With weights 4, 3 and 2, a single new signal beats a single older
    // one, but a repeated pattern outweighs a one-off change. Retire any
    // signal absent from both of the two most recent takes.
    val priority = listOf(Focus.Pace, Focus.Fillers, Focus.Flow)
    val focus = priority.filter { candidate -> recent.take(2).any { candidate in it } }
        .maxBy { candidate ->
            recent.indices.sumOf { i -> if (candidate in recent[i]) 4L - i else 0L }
        }

    val count = recent.count { focus in it }
    val label = when (focus) {
        Focus.Pace -> "Above your pace alert"
        Focus.Fillers -> "Possible fillers"
        else -> "Long pauses"
    }
    val reason = when {
        focus !in latest -> "$label in both earlier answers. None flagged this time."
        count == 1 -> "$label in your last answer."
        else -> "$label in $count of your last ${recent.size} answers."
    }
    return Suggestion(focus, reason, mode)
}

private fun Report.deliverySignals(): Set<Focus> = buildSet {
    // Only exceeding the alert selected for this take is a pace signal.
    if ((pace ?: 0) > target) add(Focus.Pace)
    if (events.any { it.label.startsWith("Possible filler") }) add(Focus.Fillers)
    if (events.any { it.label == "Long pause" }) add(Focus.Flow)
}
