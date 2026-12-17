package com.honeypotato.pitchperfect

private val person=Regex("""\bi\s+(\w+)""",RegexOption.IGNORE_CASE)
private val proposal=Regex("""\b(we|i)\s+(want to|plan to|hope to|aim to|would like to|propose to|intend to)\b""",RegexOption.IGNORE_CASE)
private val delivered=Regex("""\b(built|developed|implemented|launched|released|created|completed)\b""",RegexOption.IGNORE_CASE)
private val completedWork=Regex(
    """\b(?:i|we|our team|was|were|has been|have been|have)\s+${delivered.pattern}""",
    RegexOption.IGNORE_CASE
)
private val figures=Regex("""\d+(?:[.,]\d+)*%?""")
private fun action(s:String)=person.findAll(s.lowercase()).firstOrNull {
    it.groupValues[1] !in setOf("will","think","mean","am","guess")
}?.value

internal fun factHints(speech:String):String=buildList {
    action(speech)?.let{add("Keep the personal action \"$it\" in the first person singular. Keep any team result separate.")}
    if(proposal.containsMatchIn(speech) && !delivered.containsMatchIn(speech)){
        add("Describe the proposed work as a plan. Do not claim that it already exists.")
    }
    if(figures.containsMatchIn(speech)) add("Copy digits exactly as digits.")
}.joinToString(" ")

// Bound the comparison to explicit first-person claims. "We built a model
// and plan to launch it" contains a real achievement and a proposed one.
private val verbForms = listOf(
    "build built", "write wrote written", "make made", "find found",
    "test tested", "verify verified", "decide decided", "start started",
    "launch launched", "ship shipped", "complete completed", "release released",
    "implement implemented", "create created", "develop developed",
    "collect collected", "translate translated", "design designed",
    "recruit recruited", "measure measured", "deliver delivered", "reduce reduced"
)
private val verbRoots = verbForms.flatMap { forms ->
    forms.split(' ').map { it to forms.substringBefore(' ') }
}.toMap()
private val claimPattern = Regex(
    """\b(i|we|our team)\s+(?:(did not|didn't|have not|haven't|never|have never|will not|won't|have yet to|plan to|want to|aim to|intend to|propose to|hope to|would like to|will|have|did)\s+)?(?:yet\s+)?([a-z]+)\b"""
)
private enum class Status { DONE, DENIED, PLANNED }
private data class Claim(val verb:String, val status:Status, val personal:Boolean)

private fun claims(text:String):List<Claim> {
    val clean=text.lowercase().replace('’','\'')
    return claimPattern.findAll(clean).mapNotNull { match ->
        val (subject,auxiliary,word)=match.destructured
        val root=verbRoots[word] ?: return@mapNotNull null
        val status=when(auxiliary) {
            "" -> if(word==root) return@mapNotNull null else Status.DONE
            "have","did" -> Status.DONE
            "plan to","want to","aim to","intend to","propose to","hope to","would like to","will" -> Status.PLANNED
            else -> Status.DENIED
        }
        Claim(root,status,subject=="i")
    }.toList()
}

private fun claimIssue(original:String, body:String):String? {
    val before=claims(original).groupBy { it.verb }
    val after=claims(body).groupBy { it.verb }
    for((verb,rows) in before) {
        // Repeated verbs may describe unrelated tasks, so avoid guessing.
        val source=rows.singleOrNull() ?: continue
        val result=after[verb]?.singleOrNull() ?: continue
        if(source.status==Status.PLANNED && result.status==Status.DONE)
            return "That version turned a plan into a result. Try another version."
        if((source.status==Status.DONE && result.status==Status.DENIED) ||
            (source.status==Status.DENIED && result.status==Status.DONE))
            return "That version changed whether the work happened. Try another version."
        if(source.status==Status.DONE && result.status==Status.DONE && source.personal!=result.personal)
            return "That version changed who did the work. Try another version."
    }
    return null
}

// Conservative checks on the proposed rewrite, never on the follow-up question.
internal fun fidelityIssue(original:String,reply:String):String?{
    val body=reply.substringBefore("\n\n").trim()
    if(body.isEmpty())return "Try a shorter answer."
    claimIssue(original,body)?.let{return it}
    if(proposal.containsMatchIn(original) && !delivered.containsMatchIn(original) &&
        completedWork.containsMatchIn(body))
        return "That version turned a plan into a result. Try another version."
    if(action(original)!=null && !Regex("""\b(I|my|me)\b""",RegexOption.IGNORE_CASE).containsMatchIn(body))
        return "That version lost your individual contribution. Try another version."
    fun digits(s:String)=figures.findAll(s).map{it.value}.sorted().toList()
    if(digits(original)!=digits(body))
        return "That version changed how a number was written. Try another version."
    return null
}

// Avoid implying that a partner search has already succeeded.
internal fun guardFollowUp(original:String,reply:String):String {
    if (!Regex("""\b(looking for|searching for|seeking|yet to find|trying to find)\b""",
            RegexOption.IGNORE_CASE).containsMatchIn(original)) return reply
    val question = Regex("""(?i)(?:^|(?<=[.!]\s)|(?<=\n))(?:how|where|when|why)\s+(?:did|have)\s+(?:you|we|they)\s+(?:find|found|recruit|recruited|choose|chosen|select|selected|secure|secured)\b[^?]*\?$""")
    return question.replace(reply, "What will you do next to find the right fit?")
}
