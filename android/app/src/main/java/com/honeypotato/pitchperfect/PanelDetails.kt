package com.honeypotato.pitchperfect

// Use the latest action before broad matches such as "team" or "time". The
// context only decides which branch applies. Never interpolate raw ASR output.
internal fun panelDetails(
    role: Panel, asked: String, answer: String, previous: String, tone: QuestionTone
): List<String> = buildList {
    val current = questionKey(answer)
    val words = current.split(' ').toSet()
    val context = questionKey("$asked $previous").split(' ').toSet()
    fun says(vararg choices: String) = choices.any { it in words }
    fun about(vararg choices: String) = choices.any { it in context || it in words }
    fun offer(guide: String, explore: String, stretch: String) {
        add(when(tone) {
            QuestionTone.Guide -> guide
            QuestionTone.Explore -> explore
            QuestionTone.Stretch -> stretch
        })
    }
    val relocation = role == Panel.Recruiter &&
        about("hall","venue","location","building","room","rooms","slots","slot","reschedule","interviews")
    if (relocation) {
        if (says("acknowledge","acknowledged","acknowledgement","read","reply","replies","respond","receipt","confirmed","confirmations"))
            offer("Who still needs a reminder?", "How would you reach candidates who never reply?",
                "If someone confirms but goes to the old venue, what would you do?")
        if (says("volunteer","volunteers","signs","signage","directions","guide","redirect","posters"))
            offer("Where would you put the first volunteer?", "Who would redirect students at the old venue?",
                "If nobody could stay at the old venue, what would guide late arrivals?")
        if (says("capacity","seats","chairs","equipment","projector","seating","available","availability"))
            offer("How many seats do you need?", "Which facilities need checking before interviews can start?",
                "If the room is too small for everyone, how would you stagger arrivals?")
        if (says("slots","schedule","reschedule","rescheduled","batch","batches","timetable","priority","prioritise","prioritize"))
            offer("Which slot would you move first?", "How would you avoid giving one candidate overlapping slots?",
                "If the panel starts late, how would you protect the last slot?")
        if (says("permission","approval","approve","authorise","authorize","principal","coordinator","coordinators","faculty","recruiters","recruiter"))
            offer("Who can confirm the new venue?", "Which details need agreement before you notify candidates?",
                "If the coordinator cannot be reached, who can approve the move?")
    }
    val channel = when {
        says("whatsapp","whatsap") || "whats app" in current || "what s app" in current -> "WhatsApp"
        says("email","mail","emails","mails") || "e mail" in current -> "email"
        says("sms","texts") -> "SMS"
        says("notification","notifications","alert","alerts","broadcast","message","messages","notify","inform","announce","announcement","text") -> "the message"
        else -> null
    }
    if (channel != null) {
        val recipient = when {
            relocation -> "candidates"
            role == Panel.Client -> "our staff"
            says("students","classmates") -> "students"
            else -> "people"
        }
        val update = if (channel == "the message") channel else "the $channel update"
        offer("Which detail must the update include?", "How would you check who read $update?",
            "How would you reach $recipient if $channel failed?")
        offer("Which group needs the update first?", "What would you do about unanswered messages?",
            "How would you correct conflicting updates without adding confusion?")
    }
    if (relocation) {
        if (says("call","calling","phone","calls","called"))
            offer("Who would you phone first?", "How would you track the calls that went unanswered?",
                "If there were too few callers, which candidates would get priority?")
        // Keep the original scene available when a partial transcript contains
        // little more than a pronoun or a short request for help.
        if (asked == role.opening && (says("move","hall","venue","candidates","interviews","students")))
            offer("Who needs to know about the move?", "How would you help someone who arrives at the old hall?",
                "What if the new hall cannot host all the interviews?")
    }
    when (role) {
        Panel.Examiner -> {
            if (says("control","baseline","comparison","compared","comparing","reference"))
                offer("What stayed constant?", "How did you make the comparison fair?",
                    "Which difference between the groups could explain the result instead?")
            if (says("limitation","limitations","weakness","constraint","drawback"))
                offer("Which result needs caution?", "How does that limitation narrow your conclusion?",
                    "What would still hold if you could never remove that limitation?")
            if (says("sensor","readings","reading","thermometer","calibrate","calibration"))
                offer("What did the instrument measure?", "Which reference could you use to check the readings?",
                    "What if the instrument drifted during the trial?")
        }
        Panel.Recruiter -> {
            if (says("delegated","assigned","divided","split","allocated"))
                offer("Which task did you keep?", "How did you match each task to a teammate?",
                    "How would you redistribute the work if a teammate dropped out?")
            if (says("skills","skill","strength","strengths","passion","passionate","hardworking"))
                offer("Where did you use that skill?", "Which experience best shows what you could bring to this role?",
                    "When might that strength work against you?")
            if (says("learned","learnt","feedback","criticism"))
                offer("What did you change first?", "How did you put that lesson to use?",
                    "What would tell you that the same lesson does not apply here?")
        }
        Panel.Judge -> {
            if (says("demo","mock","mocked","simulated","simulation","hardcoded"))
                offer("Which part can I try?", "What can I change to test the demo with my own input?",
                    "If you replaced the simulation with live data, what might break?")
            if (says("unique","different","novel","competitor","competitors","existing","alternative"))
                offer("What do users do instead?", "Which task can you demonstrate side by side with the alternative?",
                    "If a competitor matched that feature, why would users stay?")
            if (says("subscription","subscriptions","freemium","revenue","monthly","advertising"))
                offer("Who pays the bill?", "How would you test willingness to pay?",
                    "What happens if most users never pay?")
        }
        Panel.Client -> {
            if (says("stakeholders","stakeholder","approval","approvers","committee","management","principal","finance","signoff","director"))
                offer("Who signs off?", "What evidence should I take to the decision maker?",
                    "What if our users support the proposal but finance rejects it?")
            if (says("pilot","trial","demo"))
                offer("Who would join our trial?", "Which result should decide whether we renew?",
                    "How could we stop the pilot without losing our records?")
            if (says("migrate","migration","transfer","import","spreadsheet","excel","records"))
                offer("Which records move first?", "How would you check for missing entries after the transfer?",
                    "What if our existing records disagree with the new system?")
        }
        Panel.Debater -> {
            if (says("access","inequality","unfair","afford","expensive","exclusion","equal","fairness"))
                offer("Who could be left out?", "What change would make participation fairer?",
                    "What if your solution creates a different barrier for another group?")
            if (says("ban","banned","compulsory","mandatory","prohibit","require","restriction"))
                offer("Who enforces that rule?", "Which exception would you allow?",
                    "How could you meet the same goal without a blanket rule?")
            if (says("hybrid","balance","compromise","both"))
                offer("What could both sides accept?", "Which part of your compromise should each side give up?",
                    "What if one side cannot afford the compromise?")
        }
    }
}
