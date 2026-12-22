package com.honeypotato.pitchperfect

import java.security.MessageDigest

internal fun roleFor(mode:String)=when(mode){
    "Viva"->Panel.Examiner
    "Pitch"->Panel.Judge
    else->Panel.Recruiter
}

private val punctuation=Regex("""[^\p{L}\p{M}\p{N}]+""")
internal fun questionKey(text:String)=text.lowercase().replace(punctuation," ").trim()
private fun lastLine(s:String)=s.trim().substringAfterLast(". ").substringAfterLast("।")
    .substringAfterLast("! ").substringAfterLast('\n').trim()

private val sameIntent=listOf(
    Regex("""\b(who (were|was|did you ask)|which (students|classmates|people) did you ask)\b.*\b(students|classmates|respondents|ask|survey)\b|\bwhich (students|classmates|people) did you ask\b"""),
    Regex("""\b(personally (?:do|did|contribute|handle|own)|your (?:own |personal |individual |specific )?(?:role|contribution|part)|you yourself|you contribute)\b"""),
    Regex("""\b(give|share|tell|provide|describe)\b.*\b(example|instance)\b"""),
    Regex("""\b(measure|assess|evaluate|gauge|track)\b.*\b(success|impact|outcome|results?)\b"""),
    Regex("""\b(who|whose)\b.*\b(missing|left out|missed|excluded)\b"""),
    Regex("""\b(what|which)\b.*\b(differently|change next time|do instead next time)\b""")
)
private val skipWords="a an the is that this it you your did do what how could would can please to of for in tell me about specifically".split(" ").toSet()
private fun signature(text:String):String {
    val key=questionKey(text)
    val intent=sameIntent.indexOfFirst{it.containsMatchIn(key)}
    if(intent>=0)return "angle"+intent
    val tokens=key.split(" ").filter{it !in skipWords}.distinct().sorted()
    val raw=if(tokens.size>=2)tokens.joinToString(" ") else key
    return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).take(12)
        .joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
}

// Recency survives a new chat. Only the current chat keeps wording for the local model.
internal class QuestionTrail(initial:List<String> = emptyList(),
    private val save:(List<String>)->Unit = {}) {
    private val recent=initial.toMutableList()
    private val current=mutableListOf<String>()
    fun note(reply:String){
        val q=lastLine(reply)
        if(q.isBlank())return
        val id=signature(q)
        recent.remove(id)
        recent.add(id)
        if(recent.size>32)recent.removeAt(0)
        if(current.lastOrNull()!=q)current.add(q)
        if(current.size>6)current.removeAt(0)
        save(recent.toList())
    }
    fun recency(question:String)=recent.indexOf(signature(lastLine(question)))
    fun hint()=current.takeLast(3).joinToString(" / "){it.take(95)}
    fun sameLead(q:String,asked:String):Boolean {
        fun lead(text:String)=questionKey(lastLine(text)).split(' ').take(2).joinToString(" ")
        val next=lead(q)
        return (current.takeLast(2)+asked).any{lead(it)==next}
    }
    fun repeated(q:String,asked:String):Boolean {
        val id=signature(lastLine(q))
        if(id in recent || id==signature(lastLine(asked)))return true
        val words=questionKey(q).split(" ").toSet()-skipWords
        return words.size>=3 && (current+lastLine(asked)).any{
            val old=questionKey(it).split(" ").toSet()-skipWords
            words.intersect(old).size>=.75*maxOf(words.size,old.size)
        }
    }
    fun choose(pool:List<String>,asked:String=""):String {
        return pool.firstOrNull{!sameLead(it,asked) && !repeated(it,asked)} ?:
            pool.firstOrNull{!repeated(it,asked)} ?:
            pool.filter{signature(lastLine(it))!=signature(lastLine(asked))}.minByOrNull{recency(it)}
            ?: pool.first()
    }
}

// A harder turn must test a limit, assumption, competing explanation or trade-off.
// A request to repeat a name or describe an object does not meet that bar.
private val challenge=Regex("""\b(if|unless|despite|double[ds]?|half|without|limit\w*|assumption\w*|alternative\w*|instead|bias|different|otherwise|disagree\w*|risk\w*|trade off|defend|prevent|rule out|other (?:causes|explanation\w*)|fail\w*|evidence|challenge\w*|change[ds]?|prove|verify|cost\w*|exception\w*)\b""")
private val statedChange=Regex("""\b(?:the|your|this|that|with|after|when|of) (?:new |unexpected |sudden )?(?:increase[ds]?|decrease[ds]?|higher|lower|lost|extra|failed|growing|additional|reduced|missing|angry|unhappy|negative|positive|improved|successful) ([a-z]+)""")
private val hypothetical=Regex("""\b(if|suppose|assuming|imagine|what if|in case)\b""")
private val namedDetail=Regex("""(?<=[a-z] )\b[A-Z][a-z]{2,}\b""")
private val inventedFigure=Regex("""\p{Nd}+""")

internal class QuestionFrame(val role:Panel,val tone:QuestionTone,val fallback:String,
    private val evidence:String){
    private fun unsupported(text:String):Boolean {
        val figures=inventedFigure.findAll(evidence).map{it.value}.toSet()
        if(inventedFigure.findAll(text).any{it.value !in figures})return true
        val words=questionKey(evidence).split(' ').toSet()
        if(namedDetail.findAll(text).any{it.value.lowercase() !in words})return true
        val key=questionKey(text)
        if(hypothetical.containsMatchIn(key) && text.endsWith("?"))return false
        return statedChange.findAll(key).any{it.groupValues[1] !in words}
    }

    fun direction()="Act as the "+role.title+". "+tone.direction+
        " Follow this angle when relevant: "+fallback+
        " Ask for one missing detail. Vary your wording. Never invent events. Omit names. Never label confidence, accent, emotions or ability."+
        if(tone==QuestionTone.Stretch)" Make any new condition explicitly hypothetical."
        else " Stay with the speaker's actual example."
    fun finish(raw:String,asked:String,trail:QuestionTrail):String {
        val reply=coachingTurn(raw.replace("？","?"))
        val q=lastLine(reply)
        val judgement=Regex("""(?i)\b(you (sound|seem|are|look) (very |so |quite )?(nervous|unsure|anxious|confident|unconfident)|your (confidence|accent)|lack confidence)\b""")
        if(judgement.containsMatchIn(reply))return fallback
        if(!reply.endsWith("?"))return if(reply.length in 6..220 && reply.last() in ".!।" && !unsupported(reply))
            "$reply $fallback" else fallback
        val tip=reply.removeSuffix(q).trim().takeIf{it.length in 1..180 && !unsupported(it)}
        val key=questionKey(q)
        val alreadyExplained="because" in questionKey(evidence).split(" ") &&
            Regex("""\b(what (?:specifically )?(?:action|caused|led to|did you do)|specific action|reason for)\b""").containsMatchIn(key)
        val missingChallenge=tone==QuestionTone.Stretch && fallback.first() in 'A'..'Z' &&
            !challenge.containsMatchIn(key)
        val useBackup=missingChallenge || q.length !in 7..215 || trail.repeated(q,asked) || trail.sameLead(q,asked) ||
            alreadyExplained || unsupported(q) || (tone==QuestionTone.Guide && key.startsWith("what if ")) ||
            (tone==QuestionTone.Guide && (q.split(' ').size>11 || " and " in q.lowercase()))
        val next=if(useBackup)fallback else q
        return if(tip.isNullOrBlank())next else "$tip $next"
    }
}

private data class Angles(val guide:List<String>,val explore:List<String>,val stretch:List<String>){
    fun ordered(tone:QuestionTone)=when(tone){
        QuestionTone.Guide->guide+explore
        QuestionTone.Explore->explore+guide+stretch
        QuestionTone.Stretch->stretch+explore
    }
}
private val angles=mapOf(
    Panel.Examiner to Angles(
        listOf("What did you set out to check?","What was the first step?","Which observation stands out?","What could you measure directly?","What did you write down?","Which tool did you use?"),
        listOf("Why choose that method?","Which factor would you keep constant?","How would a classmate reproduce that?","Which result would change your conclusion?","Where might a measurement error creep in?"),
        listOf("What other explanation fits the same evidence?","Where does that assumption stop holding?","How would you rule out coincidence?","Which limitation most affects your conclusion?","What would break if the sample changed?","How would you detect a biased reading?")),
    Panel.Recruiter to Angles(
        listOf("What was your first move?","Who did you speak to?","Which part was up to you?","What happened next?","Who needed your help?","Which task took longest?"),
        listOf("What guided that decision?","How did you check whether it worked?","What did you learn from the experience?","Who saw the situation differently?","How would you use that experience in this role?"),
        listOf("What did you give up by choosing that approach?","How would you defend that choice to a sceptical manager?","What would you do with half the time?","What would a teammate say you could improve?","How would you proceed without a manager available?","When would you reverse that decision?")),
    Panel.Judge to Angles(
        listOf("Who has this problem most often?","What would someone try first?","What is the smallest useful version?","What does a user do today?","Where could someone try it?","Which task does it simplify?"),
        listOf("How would you reach your first users?","What would make someone switch?","Who would pay to keep this running?","How would you check whether people come back?","Which part would you pilot first?"),
        listOf("What would make you abandon this idea?","What stops a larger competitor copying this?","Which cost grows fastest as usage doubles?","Why would a college renew after a free trial?","Which assumption would you test before taking payments?","If support costs doubled, what would you simplify?")),
    Panel.Client to Angles(
        listOf("What would my staff do first?","Who would help us get started?","Which task becomes easier?","Who would train us?","Which records do we need?","What could we test today?"),
        listOf("Who handles support after launch?","How would you train a new employee?","What would we need to change?","How would we check progress?","What does the first week look like?"),
        listOf("What happens if we stop using it?","Which costs could surprise us later?","How would you handle a failure on our busiest day?","What if our staff prefer the old process?","Which part could we trial without a contract?","How would you handle conflicting requests from two departments?")),
    Panel.Debater to Angles(
        listOf("Which point matters most?","Who might disagree?","What is one example?","Who makes that decision?","What should change first?","Who could benefit most?"),
        listOf("Which group would lose out?","What evidence supports your view?","What would be a fair compromise?","How would you define that in practice?","What is the strongest opposing argument?"),
        listOf("Which exception undermines your argument?","What would change your mind?","Where would your position create a new problem?","Which assumption would an opponent reject?","What if a majority voted against this?","How could you protect a minority view?"))
)

private fun detailQuestions(role:Panel,answer:String,tone:QuestionTone):List<String> = buildList {
    val words=questionKey(answer).split(' ').toSet()
    fun has(vararg terms:String)=terms.any{it in words}
    fun offer(guide:String,explore:String,stretch:String){
        add(when(tone){QuestionTone.Guide->guide;QuestionTone.Explore->explore;QuestionTone.Stretch->stretch})
        if(tone!=QuestionTone.Guide)add(explore)
    }
    if(role==Panel.Recruiter && has("team","we","our","group") && !has("i","my","myself"))
        offer("Which task was yours?","What did you personally contribute?","What would have changed without your contribution?")
    if(has("plan","planning","propose","proposed","intend","hope") && !has("built","tried","tested","launched"))
        offer("What would you do first?",when(role){
            Panel.Examiner->"What observation would tell you whether the plan works?"
            Panel.Recruiter->"Which first step would you take responsibility for?"
            else->"Who could try the smallest version of your idea?"
        },"What would make you reconsider the plan before you commit resources?")
    if(has("survey","surveyed","respondents","polled","questionnaire") ||
        ("asked" in words && has("students","users","classmates","customers","people"))){
        if(has("excluded","missed","missing","only","biased"))
            offer("Who else could you ask?","How would you reach people outside that group?",
                "How might a more representative sample change your conclusion?")
        else offer(if(has("students","classmates","customers","users"))"What did you ask them?" else "Who did you ask first?","Whose viewpoint might be missing from those responses?",
            when(role){
                Panel.Judge->"How would you test whether people would actually pay?"
                Panel.Recruiter->"How did you handle feedback that challenged your idea?"
                else->"How would you check for selection bias?"
            })
    }
    if(has("budget","cost","costs","price","rupees","funding","paid","pay") || "₹" in answer)
        offer("Which cost comes first?",when(role){
            Panel.Judge->"Which expense drives up your cost per user?"
            Panel.Client->"What would we pay after the trial?"
            Panel.Recruiter->"How did you decide where to spend the money?"
            else->"How would you verify that estimate?"
        },"Which expense could double before you had to rethink the plan?")
    if(has("deadline","deadlines","overdue","late","postponed","delayed","schedule"))
        offer("What needed to happen first?","Which part of the schedule could you change?",
            "What would you cut if the deadline moved forward?")
    if(has("trained","training","dataset","classifier","accuracy","predictions") && has("data","model","classifier","accuracy","dataset"))
        offer("What did you test it on?","How did you keep the test data separate?",
            "What would you check if accuracy dropped on a new dataset?")
    if(has("users","customers","students") && has("app","platform","product","service","prototype"))
        offer("What do they do first?",when(role){
            Panel.Recruiter->"What did you learn from watching someone use it?"
            Panel.Examiner->"How could you check whether people can use it unaided?"
            else->"What would bring someone back a second time?"
        },"What would make them choose an alternative instead?")
    if(has("internship","intern","mentor","manager","supervisor"))
        offer("Which task was yours?","What feedback changed the way you worked?",
            "How would you handle advice you disagreed with?")
    if(has("faster","minute","minutes","seconds","hours","time","delay","queue","queues"))
        offer(if(has("queue","queues","wait","waiting"))"How did you time the wait?" else "Which step takes the longest?",
            if("from" in words && "to" in words)"How did you time both runs?" else "How would you measure the time difference?",
            if(role==Panel.Examiner)"How would you rule out other causes of the time difference?"
            else "Would that time saving hold if demand doubled?")
    if(has("privacy","private","permission","permissions","personal","consent"))
        offer("Which data is essential?","How would someone withdraw consent?","How would the service work without personal data?")
    if(has("offline","network","internet","connectivity"))
        offer("What still works offline?","What happens when the connection returns?","How would you reconcile two conflicting offline edits?")
    if(has("failed","mistake","wrong","error","bug","broke"))
        offer("What was the first sign of trouble?","How did you trace the cause?","How would you catch the same problem earlier?")
    if(has("disagreement","disagreed","conflict","argued"))
        offer("What did the other person want?","How did you find common ground?","What would you do if neither side budged?")
    if(has("tested","trial","pilot","experiment","measured","results","improved","increased","reduced","percent") || "%" in answer)
        offer("What did you notice first?",when(role){
            Panel.Examiner->"What did you use as a control?"
            Panel.Recruiter->"Which part of the result can you trace to your own work?"
            else->"What would show the improvement lasts beyond a pilot?"
        },"How would you rule out other causes of that change?")
}

internal fun frameQuestion(role:Panel,code:String,answer:String,asked:String,trail:QuestionTrail,
    tone:QuestionTone=questionTone(answer),previous:String=""):QuestionFrame {
    if(code!="en")return QuestionFrame(role,tone,
        trail.choose(regionalQuestions(code,role.topic,tone,answer),asked),"$previous $answer")

    // Prefer a real detail even when its question shares a lead with the last
    // one. Only borrow context for short replies without a new detail.
    val actions=panelDetails(role,asked,answer,previous,tone)
    val focus=detailQuestions(role,answer,tone)
    val carry=if(actions.isEmpty() && focus.isEmpty() && answer.trim().split(' ').size<=6)
        panelDetails(role,asked,previous,"",tone)+detailQuestions(role,previous,tone) else emptyList()
    val choices=listOf(actions,focus,carry,scenarioProbes(role,asked,tone),angles.getValue(role).ordered(tone))
    val selected=choices.firstOrNull{group->group.any{!trail.repeated(it,asked)}} ?: choices.flatten()
    return QuestionFrame(role,tone,trail.choose(selected,asked),"$previous $answer")
}
