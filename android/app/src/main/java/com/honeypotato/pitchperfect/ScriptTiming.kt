package com.honeypotato.pitchperfect

import kotlin.math.abs
import kotlin.math.roundToInt

internal data class TimedDraft(val text: String, val seconds: Int, val speed: Int) {
    val count = wordCount(text)
    val target = (speed * seconds / 60.0).roundToInt()
    val error = abs(count - target)
    val fits get() = error <= maxOf(1, target / 30)
    val pace get() = (count * 60.0 / seconds).roundToInt()
}

private val token = Regex("\\S+")
internal fun wordCount(text: String) = token.findAll(text).count()
private val sentenceEnd = Regex("""[.!?।]["’”']*$""")
private val divider = Regex("""(?<=[.!?।])\s+(?=[A-Z0-9“"‘])|\n+""")

internal fun scriptSentences(text: String): List<String> = cleanScript(text).split(divider)
    .map { it.trim() }.filter { sentenceEnd.containsMatchIn(it) }
    .distinctBy { it.lowercase() }

// Keep the opening, ending and order. Prefer one continuous cut over several
// scattered cuts and never chop a sentence to fit the timer.
internal fun fitSentences(lines: List<String>, target: Int): String {
    if (lines.size < 3 || lines.sumOf(::wordCount) <= target) return lines.joinToString(" ")
    val sizes = lines.map(::wordCount)
    val excess = sizes.sum() - target
    data class Cut(val indices: List<Int>, val blocks: Int) {
        val cost get() = blocks * 2 + indices.size
    }
    val choices = mutableMapOf(0 to Cut(emptyList(), 0))
    for (i in 1 until lines.lastIndex) {
        for ((words, cut) in choices.toList()) {
            val n = words + sizes[i]
            if (n > excess + maxOf(2, target / 30)) continue
            val extended = Cut(cut.indices + i, cut.blocks + if (cut.indices.lastOrNull() == i-1) 0 else 1)
            if (extended.cost < (choices[n]?.cost ?: Int.MAX_VALUE)) choices[n] = extended
        }
    }
    val best = choices.minBy { (n, cut) -> 8 * abs(n - excess) + cut.cost }.value
    return lines.filterIndexed { i, _ -> i !in best.indices }.joinToString(" ")
}

internal suspend fun composeTimedDraft(
    topic: String, style: ScriptStyle, seconds: Int, speed: Int,
    write: suspend (prompt: String, pass: Int) -> String
): TimedDraft {
    val prompt = scriptPrompt(topic, style, seconds, speed)
    val target = (speed * seconds / 60.0).roundToInt()
    var lines = scriptSentences(write(prompt, 0))
    var best = TimedDraft(fitSentences(lines, target), seconds, speed)
    for (pass in 1..3) {
        if (best.fits) return best
        val missing = target - wordCount(lines.joinToString(" "))
        if (missing > 0 && lines.size >= 2) {
            val addition = """
                Write a short extra passage for this spoken ${style.title.lowercase()} about ${topic.take(300)}.
                Add a specific example or detail that fits just before the final sentence.
                Write ${(missing / 10 + 2).coerceAtLeast(3)} independent short sentences of different lengths, about ${missing + 18} words altogether.
                No heading, list, introduction, conclusion, invented numbers or repetition. Return only the new sentences.
                Existing speech
                ${lines.joinToString(" ").take(2200)}
            """.trimIndent()
            val extra = scriptSentences(write(addition, pass)).filterNot { it in lines }
            lines = lines.dropLast(1) + extra + lines.last()
        } else {
            val revised = write(prompt + "\nUse ${target / 9 + 1} complete sentences. Vary their length between 5 and 14 words.", pass)
            lines = scriptSentences(revised)
        }
        val candidate = TimedDraft(fitSentences(lines, target), seconds, speed)
        if (candidate.error < best.error) best = candidate
    }
    check(best.fits) { "Could not fit a complete draft to the requested time" }
    return best
}
