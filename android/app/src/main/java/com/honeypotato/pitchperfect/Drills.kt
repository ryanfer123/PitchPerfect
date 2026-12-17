package com.honeypotato.pitchperfect


internal data class Turn(val instruction: String, val prompt: String, val seconds: Int)
internal data class Drill(
    val id: String,
    val title: String,
    val topic: String,
    val lesson: String,
    val turns: List<Turn>,
    val reflection: String,
    val question: String
)

internal val campusDrills = listOf(
    Drill("clarity", "Tongue twisters", "Interview", "Keep your accent. Aim for clear word endings.", listOf(
        Turn("Say it slowly", "Six students shared seven seats on the Surat bus.", 8),
        Turn("Repeat twice", "Priya packed purple pens for Pune.", 8),
        Turn("Keep a steady beat", "Three fresh filter coffees for four friends.", 8)
    ), "Which sound needed a second try?", "Introduce yourself to a new teammate. Say your name and course clearly."),
    Drill("placement", "Placement interview", "Interview", "Give one example of your work before naming your strengths.", listOf(
        Turn("Set the scene", "Tell the recruiter about a deadline your team nearly missed.", 12),
        Turn("Name your part", "Start with “I”. What did you change that day?", 18),
        Turn("Show the result", "What did your team deliver because of that decision?", 15)
    ), "Could the recruiter tell what you contributed?", "When did you help a team meet a difficult deadline?"),
    Drill("sparring", "Group discussion", "Interview", "Listen for the concern behind the objection. Then build on it.", listOf(
        Turn("A classmate says", "“Our college should make every lecture compulsory.” Give your view.", 15),
        Turn("Another student asks", "“What about students who commute two hours each way?” Respond.", 20),
        Turn("The panel asks", "“Can you suggest a compromise?” Offer one rule and invite a response.", 15)
    ), "Did you acknowledge a different view?", "What attendance policy would work for students with long commutes?"),
    Drill("viva", "Project viva", "Viva", "Show the examiner how you tested your claim.", listOf(
        Turn("Explain the need", "Who did your project help? Give a campus example.", 15),
        Turn("Defend your method", "Why did you choose this approach over a simpler one?", 20),
        Turn("Be precise", "Name one result and one thing you still need to test.", 15)
    ), "Which claim could use a number or an example?", "How did you check if your project solved the original problem?"),
    Drill("pace", "Speak in beats", "Pitch", "Read each line aloud. Leave a little silence before the next.", listOf(
        Turn("First beat", "The last bus left campus at six.", 4),
        Turn("Second beat", "Our lab closed at half past six.", 4),
        Turn("Land the point", "So we asked for a later bus.", 4)
    ), "Could you hear the contrast between the two times?", "Make the case for a later college bus. Pause before your solution."),
    Drill("extempore", "Think on your feet", "Pitch", "Pick a side quickly. Spend your time explaining why.", listOf(
        Turn("Choose a side", "Should the college canteen go fully cashless?", 10),
        Turn("Tell a story", "Picture the lunch queue when UPI is down. What happens?", 20),
        Turn("Close the argument", "Give the canteen manager one practical suggestion.", 15)
    ), "Would your first sentence still work as your closing line?", "Should a campus canteen accept only digital payments?"),
    Drill("pitch", "Hackathon final", "Pitch", "Start with a person the judges can picture.", listOf(
        Turn("Show the problem", "A first-year student missed a scholarship deadline. Why?", 12),
        Turn("Show your idea", "Explain how your idea helps that student in one tap.", 15),
        Turn("Make an ask", "What would you test with the next batch of students?", 12)
    ), "Could a judge repeat your idea in one sentence?", "Pitch a way for students to find scholarships before the deadline."),
    Drill("voice", "Finish the sentence", "Pitch", "Use a comfortable volume. Keep the last few words easy to hear.", listOf(
        Turn("Start with the ending", "Say the last three words first. “Every Friday afternoon.”", 8),
        Turn("Add the detail", "Our placement team shares new openings every Friday afternoon.", 10),
        Turn("Make it yours", "Announce a campus event. Pause before the time and place, then say both clearly.", 15)
    ), "Could someone at the back hear the time and place?", "Invite your class to a workshop. End with the time and venue."),
    Drill("posture", "Find your position", "Viva", "Choose a position that feels comfortable. Sit or stand as you prefer.", listOf(
        Turn("Settle in", "Relax your shoulders. Introduce your project in one sentence.", 10),
        Turn("Check your notes", "Glance at your notes, then look up and explain your method.", 12),
        Turn("Finish the answer", "Pause, get comfortable again and share one result.", 12)
    ), "Which position made it easiest to explain your work?", "Explain your project to the examiner, using your notes for one detail.")
)

// Honour written pauses and balance long runs so the last word is not stranded.
internal fun cueGroups(script:String):List<List<String>> = buildList {
    val whitespace=Regex("\\s+")
    val clause=mutableListOf<String>()
    fun flush(){
        var offset=0
        while(offset<clause.size){
            val remaining=clause.size-offset
            val length=when{
                remaining<=7->remaining
                remaining<=12->(remaining+1)/2
                else->6
            }
            add(clause.subList(offset,offset+length).toList())
            offset+=length
        }
        clause.clear()
    }
    for(line in script.lineSequence()){
        for(word in line.trim().split(whitespace).filter(String::isNotBlank)){
            clause.add(word)
            val stop=word.trimEnd('”','"','’',')').lastOrNull()
            if(stop in listOf('.', '!', '?', '।') || (clause.size>=3 && stop in listOf(',', ';', ':')))flush()
        }
        flush()
    }
}

internal fun cueMillis(words: Int, speed: Int) = words * 60_000L / speed

internal enum class Panel(val title: String, val topic: String, val practice: String,
    val opening: String, val gentle: List<String>, val tough: List<String>) {
    Examiner("Viva examiner", "Viva", "How would you test a campus water leak detector?",
        "Your hostel water tank empties too quickly. How would you spot a leak?",
        listOf("What would you measure each morning?", "How would you explain the result to the warden?"),
        listOf("What if the tank emptied because more students moved in?", "Your sensor failed on Sunday. Which claim can you still defend?")),
    Recruiter("Placement officer", "Interview", "How would you handle a last-minute recruitment drive change?",
        "Your placement cell has to move 80 interviews to a new hall. What do you do first?",
        listOf("Who else would you ask for help?", "How will you know everyone got the message?"),
        listOf("Ten candidates have no mobile data. How will they find the hall?", "One student missed the slot. What will you say to the recruiter?")),
    Judge("Hackathon judge", "Pitch", "Pitch a queue solution for a crowded railway station.",
        "Your team wants to shorten ticket queues at a busy railway station. What’s your idea?",
        listOf("Walk me through one passenger’s trip.", "How would you measure time saved on the first day?"),
        listOf("How is your approach different from buying a ticket on a phone?", "Your pilot budget is ₹2,000. What will you test and what will you cut?")),
    Client("College client", "Pitch", "How would you persuade a college to try your product?",
        "The canteen has a paper token system. Why should we try your app?",
        listOf("How would the staff use it?", "What would a trial look like?"),
        listOf("What happens when the network fails?", "Why pay for a change when paper tokens are free?")),
    Debater("Debate rival", "Interview", "Should colleges require an internship before graduation?",
        "Every student should complete an internship to graduate. What do you think?",
        listOf("Who benefits most?", "Can you think of a fair alternative?"),
        listOf("What about students who cannot afford unpaid work?", "How would you prevent fake certificates?"));

    fun exercise(hard: Boolean) = exercise(if(hard) Pressure.Tough else Pressure.Easy)

    fun exercise(level: Pressure): Drill {
        val seconds = level.seconds
        val hard = level == Pressure.Tough
        val follow = when(level){
            Pressure.Easy -> gentle
            Pressure.Real -> listOf(gentle.first(),tough.last())
            Pressure.Tough -> tough
        }
        return Drill("panel", title, topic,
            if (hard) "Answer the objection first. Then give one reason." else "Give a short answer and one example.",
            listOf(Turn("Opening question", opening, seconds), Turn("Follow-up", follow.first(), seconds),
                Turn("Last question", follow.last(), seconds)),
            "Which question made you stop and think?", practice)
    }
}

internal enum class Pressure(val title:String, val seconds:Int, val direction:String) {
    Easy("Gentle",25,"Give a hint and ask for a simple example."),
    Real("Standard",20,"Probe one detail and ask for evidence."),
    Tough("Tough",15,"Challenge one assumption with a realistic objection.")
}

internal data class WordPick(val clue: String, val answer: String, val others: List<String>, val tip: String)

internal val wordPicks = listOf(
    WordPick("A pass valid until Friday will ___ on Friday.", "expire", listOf("retire", "resign"), "A pass expires when its validity ends."),
    WordPick("The viva moved from Monday to Wednesday. It was ___.", "postponed", listOf("cancelled", "advanced"), "Postpone means move to a later time."),
    WordPick("We changed the survey so everyone could read it. We made it more ___.", "accessible", listOf("profitable", "frequent"), "Accessible means easier to reach or use."),
    WordPick("I will ___ the team’s results in three sentences.", "summarise", listOf("substitute", "interrupt"), "A summary gives the main points briefly."),
    WordPick("Our project costs ₹500 each month. That’s a ___ expense.", "recurring", listOf("one-time", "former"), "Recurring expenses come back regularly."),
    WordPick("I built a working model to test our idea. It’s a ___.", "prototype", listOf("proposal", "portfolio"), "A prototype lets people try a design."),
    WordPick("We checked the figures against the receipts to ___ them.", "verify", listOf("predict", "estimate"), "Verify means check whether something is correct."),
    WordPick("Two lab partners disagreed, so a tutor helped them reach a compromise. The tutor ___.", "mediated", listOf("donated", "resigned"), "A mediator helps two sides reach agreement.")
)

internal val wordModes = linkedMapOf(
    "Usage" to wordPicks,
    "Word stress" to listOf(
        WordPick("Which syllable is stressed in “computer”?","pu",listOf("com","ter"),"Say com-PU-ter. Give the middle syllable more weight."),
        WordPick("Where is the stress in “interview”?","in",listOf("ter","view"),"Say IN-ter-view."),
        WordPick("Where is the stress in “solution”?","lu",listOf("so","tion"),"Say so-LU-tion."),
        WordPick("Which part stands out in “evidence”?","ev",listOf("i","dence"),"Say EV-i-dence."),
        WordPick("Where is the main stress in “presentation”?","ta",listOf("pre","sen"),"Say pres-en-TA-tion."),
        WordPick("Where is the main stress in “engineer”?","neer",listOf("en","gi"),"Say en-gi-NEER.")
    ),
    "Word meaning" to listOf(
        WordPick("The panel wants a concise answer. What should it be?","Brief and clear",listOf("Full of examples","Spoken slowly"),"Keep just the main point and its evidence."),
        WordPick("A feasible project is one we can…","Carry out",listOf("Postpone","Describe quickly"),"A feasible plan can work with the time and money available."),
        WordPick("Which phrase describes a pilot study?","A small trial",listOf("A final report","A cost estimate"),"A pilot lets you test an idea before expanding it."),
        WordPick("What does a deadline extension give you?","More time",listOf("Extra marks","Fewer tasks"),"An extension moves the deadline to a later date."),
        WordPick("What does it mean to justify a choice?","Give reasons",listOf("Change your mind","Repeat the choice"),"Explain why you chose it over the alternatives."),
        WordPick("Your mentor asks for an estimate. What do they want?","An approximate figure",listOf("A guarantee","A full breakdown"),"Base your estimate on the information you have.")
    )
)
