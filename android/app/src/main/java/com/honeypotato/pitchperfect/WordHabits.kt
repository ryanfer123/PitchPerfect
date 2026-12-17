package com.honeypotato.pitchperfect

// Only phrases on this list can enter a saved cue. Never retain an arbitrary
// repeated token, which might be a name or another identifying detail.
private val sounds=setOf("um","uh","umm","uhh","erm")
private val markers=setOf("actually","basically","like","so","well","right","matlab","haan","acha","achha","you know","i mean","as in")
private val starters=setOf("i","we","it","the","and","but","my","our","to","this","that","so","like")
// These words are common verbs, conjunctions or proper nouns (e.g. MATLAB).
// Require gaps on both sides or a restart before suggesting a change.
private val ambiguous=setOf("matlab","like","right","well","so","haan","acha","achha")
private val repeatable=starters+markers
private val allowed=sounds+repeatable
internal fun Moment.habitWord():String? {
    if(!label.startsWith("Possible filler · ") && !label.startsWith("Possible restart · ")) return null
    return label.substringAfter(" · ").lowercase().takeIf{it in allowed}
}

// A word gap is a recognition cue, not proof of silence or hesitation.
internal class WordCues(private val ignored:Set<String>) {
    private data class Token(val word:String,val start:Int,val end:Int,val gapBefore:Boolean)
    private var last:Token?=null
    private var previousPhrase:Token?=null
    private var lastSent=-100
    fun accept(raw:String,start:Int,end:Int,confidence:Double):List<Moment>{
        if(confidence !in .65..1.0 || end<start || start<0){
            last=null
            previousPhrase=null
            return emptyList()
        }
        val result=mutableListOf<Moment>()
        val prev=last
        val gap=prev!=null && start-prev.end in 7..30
        val current=Token(raw.lowercase().trim(),start,end,gap)
        fun mark(item:Token,restart:Boolean=false){
            val word=item.word
            if(word in ignored || item.start<=lastSent) return
            lastSent=item.start
            val kind=if(restart)"Possible restart" else "Possible filler"
            val tip=when {
                restart -> "I heard “$word” twice. If you were restarting, pause once and finish the thought."
                word in sounds -> "Try a quiet beat here while you choose your next word."
                else -> "I heard “$word” near a gap. Keep it if it helps your meaning."
            }
            result.add(Moment(item.start,"$kind · $word",tip))
        }
        val phrase=if(prev!=null && start-prev.end in -1..4 && "${prev.word} ${current.word}" in markers)
            Token("${prev.word} ${current.word}",prev.start,end,prev.gapBefore) else current
        val repeated=prev!=null && current.word==prev.word && current.word in repeatable &&
            start>prev.start && start-prev.end in -1..15
        if(repeated) {
            if(prev!!.start>lastSent) mark(prev,true)
        }else if(gap) previousPhrase?.takeIf{it.word in markers && (it.word !in ambiguous || it.gapBefore)}?.let{mark(it)}
        if(phrase.word in sounds || (!repeated && phrase.gapBefore && phrase.word in markers && phrase.word !in ambiguous)) mark(phrase)
        last=current
        previousPhrase=if(repeated)null else phrase
        return result
    }
}

internal data class WordHabit(val word:String,val answers:Int,val total:Int,val occurrences:Int,val restart:Boolean){
    val cue get()=if(restart)"Try saying “$word” once, then finish the thought."
        else "Try a quiet beat in place of “$word” if it adds no meaning."
}

internal fun recentTakes(mode:String,records:List<Report>)=
    records.filter{it.topic==mode && it.voice && it.pace!=null}.take(3)

internal fun wordHabits(mode:String,records:List<Report>):List<WordHabit>{
    val takes=recentTakes(mode,records)
    val byTake=takes.map{it.events.mapNotNull{e->e.habitWord()?.let{w->w to e.label.startsWith("Possible restart")}}}
    return byTake.flatten().map{it.first}.distinct().mapNotNull{word->
        val n=byTake.count{row->row.any{it.first==word}}
        if(n<2 || byTake.first().none{it.first==word})return@mapNotNull null
        val hits=byTake.flatten().filter{it.first==word}
        WordHabit(word,n,takes.size,hits.size,hits.count{it.second}*2>=hits.size)
    }.sortedWith(compareByDescending<WordHabit>{it.answers}.thenByDescending{it.occurrences})
}

internal fun List<Report>.withoutIgnored(words:Set<String>)=if(words.isEmpty()) this else
    map{report->report.copy(events=report.events.filterNot{it.habitWord() in words})}
