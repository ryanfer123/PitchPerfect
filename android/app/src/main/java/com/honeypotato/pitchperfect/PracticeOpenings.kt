package com.honeypotato.pitchperfect

// Persist a coaching angle, never a quote, a name or a generated question.
internal enum class OpeningAngle(val subject:String) {
    Ownership("your part in a team project"),
    Survey("feedback you collected"),
    Budget("a cost estimate"),
    Timing("a change in waiting time"),
    Recovery("a setback"),
    Evidence("a result you measured"),
    Choice("a decision you made"),
    Project("your project"),
    Idea("your idea")
}

internal data class OpeningPlan(val angle:OpeningAngle,val tone:QuestionTone) {
    fun prompts(mode:String):List<String> {
        val context="Think about ${angle.subject}."
        val starter=when(mode) {
            "Interview" -> when(tone){
                QuestionTone.Guide -> "What was your first step?"
                QuestionTone.Explore -> "Which decision was yours to make?"
                QuestionTone.Stretch -> "How would you defend your approach to a teammate who disagreed?"
            }
            "Pitch" -> when(tone){
                QuestionTone.Guide -> "Who would care most about it?"
                QuestionTone.Explore -> "What would persuade a customer to try your solution?"
                QuestionTone.Stretch -> "What could change your mind about launching?"
            }
            else -> when(tone){
                QuestionTone.Guide -> "What did you observe first?"
                QuestionTone.Explore -> "Which assumption did you check first?"
                QuestionTone.Stretch -> "What other explanation could fit the same evidence?"
            }
        }
        val detail=when(angle){
            OpeningAngle.Ownership -> "What would your teammates have missed without you?"
            OpeningAngle.Survey -> "Whose perspective is still missing?"
            OpeningAngle.Budget -> "Which cost would you verify first?"
            OpeningAngle.Timing -> "How could you compare two equally busy days?"
            OpeningAngle.Recovery -> "What warning sign would you look for next time?"
            OpeningAngle.Evidence -> "What would you use as a baseline?"
            OpeningAngle.Choice -> "What did you give up by choosing that approach?"
            OpeningAngle.Project -> "How would you show a junior that it works?"
            OpeningAngle.Idea -> "How would you try it with just one customer?"
        }
        return listOf("$context $starter","$context $detail")
    }
}

internal fun openingPlan(r:Report, samples:List<Report>):OpeningPlan {
    val words=questionKey(r.transcript).split(' ').toSet()
    fun mentions(vararg terms:String)=terms.any{it in words}
    val angle=when {
        r.topic=="Interview" && mentions("team","we","our","group") && !mentions("i","my","myself") -> OpeningAngle.Ownership
        mentions("survey","surveyed","feedback","respondents","polled") -> OpeningAngle.Survey
        mentions("budget","cost","costs","rupees","price") -> OpeningAngle.Budget
        mentions("queue","queues","waiting") && mentions("faster","reduced","minutes","seconds","cut") -> OpeningAngle.Timing
        mentions("failed","mistake","bug","setback") -> OpeningAngle.Recovery
        mentions("tested","measured","reduced","increased") -> OpeningAngle.Evidence
        r.topic=="Interview" -> OpeningAngle.Choice
        r.topic=="Pitch" -> OpeningAngle.Idea
        else -> OpeningAngle.Project
    }
    val prior=samples.filter{it.topic==r.topic}.mapNotNull(Delivery::from)
    val tone=questionTone(r.transcript,Delivery.from(r),prior)
    return OpeningPlan(angle,tone)
}

internal fun practiceDeck(mode:String,bank:List<String>,plan:OpeningPlan?,trail:QuestionTrail):List<String> {
    val pool=plan?.prompts(mode).orEmpty()+bank
    // Prefer unseen angles. When the pool runs out, revisit the oldest first.
    return pool.distinctBy(::questionKey).sortedBy{trail.recency(it)}
}
