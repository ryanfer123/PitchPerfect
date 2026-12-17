package com.honeypotato.pitchperfect

private val sets = mapOf(
    "clarity" to listOf(
        listOf("Ten tiny tickets tore at Thane station.", "Kala kept crisp khakhras in a clean case.", "Five fast ferries crossed the foggy river."),
        listOf("Bright blue buses bound for Bengaluru.", "Ritu read Rohan’s revised report.", "Seven silver spoons slipped sideways."),
        listOf("Two teams tested twelve timers.", "Four friends found five fresh figs.", "Nine new names need neat notes.")
    ),
    "placement" to listOf(
        listOf("Describe the first time a customer questioned your work.", "How did you find out what they needed?", "How did you know the change helped?"),
        listOf("When did your team discover a mistake just before a demo?", "Which fix did you personally choose?", "What did you show the judges?"),
        listOf("Describe a responsibility you picked up unexpectedly.", "How did you learn what to do?", "What could the next volunteer reuse?")
    ),
    "sparring" to listOf(
        listOf("Should colleges stop using plastic cups?", "A vendor says alternatives cost twice as much. Respond.", "Offer a plan both vendors and students could test."),
        listOf("Should all final-year projects be group projects?", "One student says the work is never shared fairly. Respond.", "Propose one fair way to assign marks."),
        listOf("Should libraries stay open overnight during exams?", "The staff cannot work extra hours. What would you change?", "Suggest a trial and invite another view.")
    ),
    "extempore" to listOf(
        listOf("Should students be allowed to record lectures?", "Your classmate missed a week with fever. What would help?", "Propose one rule for sharing recordings."),
        listOf("Should every student learn first aid?", "Imagine a crowded sports day. Who could help?", "Make one request to the organiser."),
        listOf("Should a college replace paper notices with an app?", "A commuter travels without mobile data. What would they miss?", "Suggest one alternative.")
    ),
    "pitch" to listOf(
        listOf("A new student gets lost between lab buildings. What goes wrong?", "Show how your map finds the right room.", "Ask for a pilot during induction."),
        listOf("A commuter misses the last bus after a practical. What happens?", "Describe how your ride board works.", "Ask for a week's trial on one route."),
        listOf("A hostel resident has a broken fan. Who handles the request?", "Show how your repair queue tracks the job.", "Ask the warden to try it on one floor.")
    ),
    "voice" to listOf(
        listOf("Say the ending clearly. “At gate three.”", "The bus will pick up volunteers at gate three.", "Announce a pickup. Finish with the exact gate."),
        listOf("Say the final words. “Before noon tomorrow.”", "Please collect your project files before noon tomorrow.", "Announce a deadline and let the last words carry."),
        listOf("Say the closing phrase. “In the seminar hall.”", "Our alumni meet starts in the seminar hall.", "Invite a senior and finish with the venue.")
    ),
    "posture" to listOf(
        listOf("Sit comfortably and name the question you studied.", "Glance at a diagram and describe one part.", "Return to your listener and explain what changed."),
        listOf("Set your notes down and name the tool you used.", "Check one measurement and explain it aloud.", "Look up and explain why it matters."),
        listOf("Find a relaxed stance and introduce your teammate.", "Check your notes for the next speaker’s topic.", "Hand over to them in one clear sentence.")
    )
)

internal fun alternateDrill(base: Drill, index: Int): Drill {
    val choices = sets[base.id] ?: return base
    val prompts = choices.getOrNull(index % (choices.size + 1) - 1) ?: return base
    return base.copy(turns = base.turns.mapIndexed { i, t -> t.copy(prompt = prompts[i]) },
        question = if (base.id == "clarity") "Say these words clearly. ${prompts.first()}" else prompts.first())
}

private val extraUsage = listOf(
    WordPick("Please send the file ___ Friday.", "by", listOf("at", "under"), "By marks the latest time."),
    WordPick("The club is responsible ___ the event.", "for", listOf("to", "with"), "Use responsible for a task."),
    WordPick("The results depend ___ the sample.", "on", listOf("at", "from"), "We depend on something."),
    WordPick("We divided the class ___ groups.", "into", listOf("over", "at"), "Divide a whole into parts.")
)

private val extraMeaning = listOf(
    WordPick("What does a revised plan contain?", "Changes", listOf("Only names", "No details"), "Revising means making changes."),
    WordPick("What does it mean to outline an idea?", "Give the main points", listOf("Hide the purpose", "List every detail"), "An outline gives the main points."),
    WordPick("What is a constraint?", "A limit", listOf("An award", "An invitation"), "A budget can be a constraint."),
    WordPick("What is a milestone?", "A significant stage", listOf("A rumour", "A daily expense"), "A first demo is a project milestone.")
)

private val extraStress = listOf(
    WordPick("Where is the stress in “banana”?", "na in the middle", listOf("ba","na at the end"), "Say ba-NA-na."),
    WordPick("Which syllable is stressed in “tomorrow”?", "mor", listOf("to","row"), "Say to-MOR-row."),
    WordPick("Where is the stress in “important”?", "por", listOf("im","tant"), "Say im-POR-tant."),
    WordPick("Which part stands out in “volunteer”?", "teer", listOf("vol","un"), "Say vol-un-TEER.")
)

internal fun wordDeck(mode: String): List<WordPick> = when (mode) {
    "Usage" -> wordPicks + extraUsage
    "Word stress" -> wordModes.getValue(mode) + extraStress
    "Word meaning" -> wordModes.getValue(mode) + extraMeaning
    else -> wordPicks + extraUsage + extraMeaning + extraStress
}
