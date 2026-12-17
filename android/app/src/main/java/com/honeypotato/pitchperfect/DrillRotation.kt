package com.honeypotato.pitchperfect

import android.content.SharedPreferences
import kotlin.math.ceil

// A stage is a pacing aid, not an assessment. A timer cannot tell us how well someone spoke.
internal data class DrillPosition(val index: Int = 0, val practice: Int = 3) {
    val stage get() = practice / 3

    fun advance() = copy(index = (index + 1) % 120)
    fun finished() = copy(practice = (practice + 1).coerceAtMost(7))
    fun rated(easier: Boolean): DrillPosition {
        // Rating overrides the gentle automatic progression for the just-completed exercise.
        val priorStage = (practice - 1).coerceAtLeast(0) / 3
        return copy(practice = ((priorStage + if (easier) 1 else -1) * 3).coerceIn(0, 6))
    }

    fun material(base: Drill): Drill = when (base.id) {
        "pace" -> rhythmDrill(base, index, stage)
        "viva" -> projectDrill(base, index, stage)
        else -> alternateDrill(base, index)
    }
}

// Without evidence, start with the chosen scenario and alternate speaking skills
// with full answers. An explicit goal, observed habit or rating takes priority.
internal fun warmupOrder(mode:String)=when(mode){
    "Interview"->listOf("placement","sparring","pace","extempore","voice","clarity")
    "Pitch"->listOf("pitch","pace","extempore","voice","sparring","clarity")
    else->listOf("viva","pace","voice","extempore","posture","clarity")
}
internal fun warmupPick(plan:Suggestion,step:Int):Drill {
    campusDrills.find{it.id==plan.drill}?.let{return it}
    val order=warmupOrder(plan.mode)
    return campusDrills.first{it.id==order[Math.floorMod(step,order.size)]}
}

// Each profile needs two small counters per drill. No transcript, recording or history is copied.
internal class DrillRotation(private val prefs: SharedPreferences, private val rotationKey: String = "guest") {
    private fun key(id: String) = "rotation.v1.$rotationKey.$id"
    private fun position(id: String): DrillPosition {
        val raw = prefs.getInt(key(id), 3).coerceIn(0,1199)
        return DrillPosition(raw / 10, (raw % 10).coerceAtMost(7))
    }

    private fun save(id: String, state: DrillPosition) {
        prefs.edit().putInt(key(id), state.index * 10 + state.practice).apply()
    }

    fun featured(plan:Suggestion):Drill {
        val step=prefs.getInt(key("warmup."+plan.mode),0)
        return preview(warmupPick(plan,step))
    }

    fun completeWarmup(mode:String,id:String){
        val k=key("warmup."+mode)
        val step=prefs.getInt(k,0)
        val order=warmupOrder(mode)
        if(order[step%order.size]==id)prefs.edit().putInt(k,(step+1)%order.size).apply()
    }

    fun preview(base: Drill) = position(base.id).material(base)

    fun begin(base: Drill): Drill {
        if (base.id != "pace" && base.id != "viva") return preview(base)
        val current = position(base.id)
        save(base.id, current.advance())
        return current.material(base)
    }

    fun finish(id: String) {
        if (id == "pace" || id == "viva") save(id, position(id).finished())
        else save(id, position(id).advance())
    }

    fun rate(id: String, easier: Boolean) {
        if (id == "pace" || id == "viva") save(id, position(id).rated(easier))
    }

    fun nextStory(): Int = prefs.getInt(key("nextStory"), 0).coerceIn(stories.indices)

    fun completeStory(index: Int) {
        if (prefs.getInt(key("lastStory"), -1) == index) return
        val seen = prefs.getStringSet(key("seen"), emptySet()).orEmpty() + index.toString()
        val remaining = if (seen.size >= stories.size) emptySet() else seen
        val next = (1..stories.size).map { (index + it) % stories.size }.first { it.toString() !in remaining }
        prefs.edit().putInt(key("lastStory"), index).putStringSet(key("seen"), remaining).putInt(key("nextStory"), next).apply()
    }

    fun wordRound(mode: String): List<WordPick> {
        val pool = wordDeck(mode)
        val count = if (mode == "Word duel") 8 else 5
        val offset = prefs.getInt(key("word.$mode"), 0)
        return List(count) { pool[(offset + it) % pool.size] }
    }

    fun finishWords(mode: String) {
        val name = key("word.$mode")
        prefs.edit().putInt(name, (prefs.getInt(name, 0) + wordRound(mode).size) % wordDeck(mode).size).apply()
    }

    fun challengePrompt(mode: String): String {
        val prompts = listOf(
            "Ask me to defend my answer with one concrete example.",
            "Ask which assumption in my answer could be wrong.",
            "Ask how I would explain this to someone outside my course.",
            "Ask me to compare my approach with a simpler alternative.",
            "Ask how I would handle a last-minute change of plan.",
            "Ask me what I would do differently after a setback."
        )
        return prompts[position("coach.$mode").index % prompts.size]
    }

    fun panelRound(person: Panel, level: Pressure) =
        adaptivePanelRound(person, level, position("panel.${person.name}").index,
            trail(person), delivery(person.topic, "en").samples())

    // Keep only the next position. Never persist custom questions or transcripts.
    fun opening(mode:String,bank:List<String>):String =
        bank[prefs.getInt(key("opening.$mode"),0).coerceIn(bank.indices)]

    fun viewed(mode:String,bank:List<String>,prompt:String) {
        val index=bank.indexOf(prompt)
        if(index>=0)prefs.edit().putInt(key("opening.$mode"),(index+1)%bank.size).apply()
    }

    fun delivery(mode:String,code:String):DeliveryWindow {
        val name=key("delivery.$mode.$code")
        val prior=prefs.getString(name,"").orEmpty().split(';').mapNotNull{entry->
            val fields=entry.split(',').mapNotNull{it.toIntOrNull()}
            if(fields.size==3)Delivery(fields[0],fields[1],fields[2],false) else null
        }
        return DeliveryWindow(prior){items->
            prefs.edit().putString(name,items.joinToString(";"){"${it.pace},${it.pauses},${it.repairs}"}).apply()
        }
    }

    fun trail(panel:Panel,code:String="en"):QuestionTrail {
        val name=key("questions.${panel.name}.$code")
        return QuestionTrail(prefs.getString(name,"").orEmpty().split(',').filter{it.isNotEmpty()}){
            prefs.edit().putString(name,it.joinToString(",")).apply()
        }
    }

    fun clear() {
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith(key("")) }.forEach { edit.remove(it) }
        edit.apply()
    }
}

private data class BeatStory(val opening: String, val turn: String, val close: String, val question: String)
private val campusStories = listOf(
    BeatStory("Our last bus leaves at six.", "The lab stays open until half past six.",
        "One later bus would help.", "How would you convince the college to run a later bus?"),
    BeatStory("The library fills up before exams.", "Empty rooms sit upstairs.",
        "Let’s open those rooms for quiet study.", "Where could students study when the library fills up?"),
    BeatStory("Lunch break lasts thirty minutes.", "The queue takes twenty.",
        "Students could order before the bell rings.", "Pitch a way to shorten the canteen queue."),
    BeatStory("The first lecture starts at nine.", "My train reaches the station at eight fifty.",
        "A shared auto saves ten minutes.", "How would you arrange shared autos from the station?"),
    BeatStory("Our hostel throws away fresh rotis every night.", "Portions are fixed.",
        "Smaller servings could cut waste.", "Suggest one way to reduce food waste in your hostel."),
    BeatStory("The notice went up on Friday.", "Applications closed on Sunday.",
        "A weekly reminder could help students apply on time.", "How would you share scholarship deadlines on campus?"),
    BeatStory("Rain flooded the main entrance.", "The side gate was still open.",
        "A sign at the bus stop would have helped.", "How could commuters get important updates before reaching campus?"),
    BeatStory("I had a spare textbook.", "A junior needed that exact edition.",
        "We started a book exchange after our final paper.", "Pitch a book exchange for incoming students."),
    BeatStory("We had one working prototype.", "The judges wanted to see it outdoors.",
        "A short video saved our demo.", "How would you prepare for an unexpected demo request?"),
    BeatStory("The auditorium was packed.", "Students at the back missed the questions.",
        "We passed a second mic along the rows.", "How could you make a panel discussion easier to follow?"),
    BeatStory("Our team spoke three languages.", "New volunteers found the instructions hard to follow.",
        "Pictures made each step clearer.", "How would you welcome volunteers who speak different languages?"),
    BeatStory("The workshop ended early.", "Our mentor still had fifteen minutes to spare.",
        "We used that time for mock interviews.", "How would you use a short session with a visiting mentor?")
)

internal fun beatSeconds(line: String, stage: Int): Int {
    val words = line.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val wpm = when(stage) { 0 -> 90; 1 -> 120; else -> 150 }
    return ceil(words * 60.0 / wpm + .45).toInt().coerceIn(3, 12)
}

private fun rhythmDrill(base: Drill, index: Int, stage: Int): Drill {
    val story = campusStories[index % campusStories.size]
    val lines = listOf(story.opening, story.turn, story.close)
    val instructions = listOf("Set the scene", "Bring out the contrast", "Land the point")
    val lesson = when(stage) {
        0 -> "Take one breath before each line. Let the last word ring out."
        1 -> "Say each line aloud. Leave a short pause before the next."
        else -> "Keep the beat as you speed up. Stress just one word in each line."
    }
    return base.copy(lesson = lesson,
        turns = lines.mapIndexed { i, line -> Turn(instructions[i], line, beatSeconds(line,stage)) },
        reflection = "Did you leave a beat before the final line?",
        question = story.question)
}

private data class VivaScenario(val opening: String, val probe: String, val challenge: String)
private val vivaBank = listOf(
    VivaScenario("Who needs your project?", "How did you find out what they needed?",
        "What evidence would change your mind about that need?"),
    VivaScenario("What does your prototype do?", "Why did you choose this design?",
        "What would you change if your budget were cut in half?"),
    VivaScenario("What did you test first?", "What did you compare your results with?",
        "Could a different test have changed your conclusion?"),
    VivaScenario("What was your own contribution?", "How did it affect the rest of the team’s work?",
        "How could a new teammate verify your contribution?"),
    VivaScenario("Which result surprised you?", "How did you check it a second time?",
        "What else could explain that result?"),
    VivaScenario("What went wrong during a trial?", "How did you narrow down the cause?",
        "How would you find out if the same issue returns?"),
    VivaScenario("Which part took the most time?", "Where did the delay come from?",
        "With one week less, what would you leave out and why?"),
    VivaScenario("What did you learn from a user?", "Which decision did that feedback affect?",
        "How would you test whether another group has the same experience?"),
    VivaScenario("What is one limit of your project?", "When would someone notice that limit?",
        "Which claim would you remove from your report because of it?"),
    VivaScenario("Which tool did you use most?", "What made it suitable for your project?",
        "What simpler alternative did you consider and what would it cost you?"),
    VivaScenario("What information did you collect?", "How did you check it was accurate?",
        "Whose experience might be missing from your results?"),
    VivaScenario("What would you improve next?", "Why is that your first priority?",
        "What would count as enough progress to stop making changes?")
)

private val vivaHints = listOf(
    "Give one example from your own project.",
    "Take me through one moment when that mattered.",
    "Describe a detail I could see in your notes.",
    "What would a classmate remember about that?",
    "Put that point in simpler words.",
    "Give me one fact that helps explain it."
)
private val vivaClosings = listOf(
    "What could you show an examiner to support that answer?",
    "What would make you change your answer?",
    "How would you explain this to a first-year student?",
    "Which detail from your report backs that up?",
    "Name one part of that answer you are still unsure about.",
    "Can you sum up the point in a single sentence?"
)

private fun projectDrill(base: Drill, index: Int, stage: Int): Drill {
    val scenario = vivaBank[index % vivaBank.size]
    val turns = when(stage) {
        0 -> listOf(Turn("Start with one sentence", scenario.opening, 18),
            Turn("Add a detail", vivaHints[index % vivaHints.size], 20),
            Turn("Take a follow-up", scenario.probe, 24))
        1 -> listOf(Turn("Make your point", scenario.opening, 14),
            Turn("Explain your reasoning", scenario.probe, 18),
            Turn("Defend your answer", scenario.challenge, 22))
        else -> listOf(Turn("Answer directly", scenario.probe, 12),
            Turn("Handle the objection", scenario.challenge, 16),
            Turn("Finish clearly", vivaClosings[index % vivaClosings.size], 12))
    }
    return base.copy(
        lesson = when(stage) {
            0 -> "Use short sentences. Take a breath before each follow-up."
            1 -> "Answer the examiner directly, then give one concrete example."
            else -> "Keep it brief. Be clear about the limits of your evidence."
        },
        turns = turns,
        reflection = "Which part of your answer could you support with an example?",
        question = if (stage == 0) scenario.opening + " " + scenario.probe
            else scenario.opening + " " + scenario.challenge)
}
