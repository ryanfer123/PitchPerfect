package com.honeypotato.pitchperfect

/** Session-only 100 ms levels. Recognition timestamps arrive after their audio frames. */
internal class VoiceTrend {
    private val levels = mutableListOf<Double>()

    fun frame(rms: Double, noise: Double) {
        levels += if (rms > maxOf(220.0, noise * 4) && rms < 26000.0) rms else 0.0
    }

    // Give each recognised word equal weight, even across pauses and changes of pace.
    fun fade(wordStarts: List<Int>): Boolean? {
        val starts = wordStarts.filter { it in levels.indices }.distinct().sorted()
        if (starts.size < 16 || starts.last() - starts.first() < 120) return null
        val third = starts.size / 3
        fun typical(indices: IntRange): List<Double>? {
            var count = 0
            val medians = mutableListOf<Double>()
            for (i in indices) {
                val start = starts[i]
                val end = minOf(start + 5, starts.getOrNull(i + 1) ?: levels.size)
                val samples = levels.subList(start, end).filter { it > 0 }.sorted()
                if (samples.size < 2) continue
                count += samples.size
                medians += samples.median()
            }
            if (count < 15 || medians.size < 5 || medians.size * 2 < third) return null
            return medians.sorted()
        }
        val open = typical(0 until third) ?: return null
        val close = typical(starts.size - third until starts.size) ?: return null
        // About 6 dB lower at the median, with louder words also falling away.
        return close.median() <= open.median() * .5 &&
            close[thirdQuartile(close)] <= open[thirdQuartile(open)] * .7
    }

    private fun List<Double>.median() = (this[lastIndex / 2] + this[size / 2]) / 2
    private fun thirdQuartile(values: List<Double>) = values.size * 3 / 4
}

/** Only count consecutive usable frames after calibration. */
internal class PostureCoverage {
    private var count = 0
    private var start = 0L
    private var last = 0L

    fun reset() { count = 0 }

    fun observe(now: Long, calibrated: Boolean): Boolean {
        if (!calibrated || now - last !in 0L..750L) reset()
        if (!calibrated) return false
        if (count == 0) start = now
        count++
        last = now
        return count >= 15 && now - start >= 1000L
    }
}
