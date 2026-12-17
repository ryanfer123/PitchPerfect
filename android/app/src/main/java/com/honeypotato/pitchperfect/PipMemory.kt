package com.honeypotato.pitchperfect

import android.content.Context
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

private const val capacity=12
private val modes=setOf("Viva","Interview","Pitch")
private val ratedDrills=campusDrills.map{it.id}.toSet()+setOf("panel","prompter")
internal data class Reflection(val drill:String,val easier:Boolean,val turns:Int=0)

// Memory contains small signal summaries, never the question, free text, timings of cues or media.
internal fun Report.summary():Report? {
    if(topic !in modes || !voice || duration<100 || words<5)return null
    val cues=events.filter { it.habitWord()!=null || it.label in setOf("Long pause","Check your posture") }
        .take(80).map{Moment(0,it.label,"")}
    return Report(topic,duration,words,cues,true,target=target,date=date,voiceFade=voiceFade,postureObserved=postureObserved)
}

internal data class PipMemory(
    val samples:List<Report> = emptyList(),
    val notes:Map<String,Reflection> = emptyMap(),
    val openings:Map<String,OpeningPlan> = emptyMap()
) {
    fun learn(report:Report, interrupted:Boolean=false):PipMemory {
        if(interrupted)return this
        val entry=report.summary() ?: return this
        val mode=entry.topic
        if(entry.date>0 && samples.any{it.topic==mode && it.date==entry.date})return this
        val keep=listOf(entry)+samples.filter{it.topic==mode}.take(capacity-1)+samples.filter{it.topic!=mode}
        val note=notes[mode]
        return copy(samples=keep,openings=openings+(mode to openingPlan(report,samples)),notes=if(note!=null && note.turns<1)
            notes+(mode to note.copy(turns=note.turns+1)) else notes-mode)
    }
    fun rate(mode:String,drill:String,easier:Boolean):PipMemory =
        if(mode !in modes || drill !in ratedDrills)this else copy(notes=notes+(mode to Reflection(drill,easier)))

    fun choose(choice:Focus,mode:String,ignored:Set<String>):Suggestion {
        val rows=samples.withoutIgnored(ignored).filter{it.topic==mode}
        val base=suggestion(choice,mode,rows)
        if(choice!=Focus.Auto)return base
        val response=notes[mode]
        if(response!=null){
            val drill=campusDrills.find{it.id==response.drill}
            val title=drill?.title?:if(response.drill=="panel")"Sparring" else "Teleprompter"
            val focus=when(response.drill){
                "voice"->Focus.Voice
                "posture"->Focus.Posture
                "pace"->Focus.Pace
                "clarity"->Focus.Fillers
                "extempore","panel"->Focus.Flow
                else->Focus.Clarity
            }
            if(!response.easier && (response.turns==0 || base.focus==focus)){
                return Suggestion(focus,"You marked “$title” as tricky.",mode,
                    preferred=drill?.id,personalTip=drill?.lesson?:focus.tip)
            }
            if(response.easier && response.turns==0){
                val next=if(focus==Focus.Clarity)Focus.Flow else Focus.Clarity
                return Suggestion(next,"You said “$title” felt easier.",mode,
                    personalTip=if(next==Focus.Flow)"Now link two points with “For example…”." else "Try it in a full answer. Start with your main point.")
            }
        }
        // Keep the next drill tied to current evidence. Older repetitions only reinforce
        // a cue still present now, and never override an improvement in the latest take.
        if(rows.size>=4 && base.habit==null && base.focus in setOf(Focus.Flow,Focus.Pace,Focus.Fillers)){
            val flags=rows.map{row->when(base.focus){
                Focus.Pace->(row.pace?:0)>row.target
                Focus.Flow->row.events.any{it.label=="Long pause"}
                else->row.events.any{it.label.startsWith("Possible filler")}
            }}
            val count=flags.count{it}
            if(flags.first() && count>=3 && count*2>=flags.size){
                val what=when(base.focus){
                    Focus.Pace->"You crossed your pace alert"
                    Focus.Flow->"Long pauses came up"
                    else->"I flagged possible fillers"
                }
                return base.copy(reason="$what again.",
                    personalTip=when(base.focus){
                        Focus.Pace->"Say one line, breathe in, then give an example."
                        Focus.Flow->"Keep a bridge ready. Try “The next thing we did was…”"
                        else->"Take a silent beat before the first word of each point."
                    })
            }
        }
        return base
    }

    fun encode():String {
        val rows=JSONArray()
        samples.forEach{r->rows.put(JSONArray().put(r.topic).put(r.duration).put(r.words).put(r.target)
            .put(r.date).put(r.voiceFade?:JSONObject.NULL).put(r.postureObserved)
            .put(JSONArray(r.events.map{it.label})))}
        val feedback=JSONArray()
        notes.forEach{(mode,n)->feedback.put(JSONArray().put(mode).put(n.drill).put(n.easier).put(n.turns))}
        val plans=JSONArray()
        openings.forEach{(mode,plan)->plans.put(JSONArray().put(mode).put(plan.angle.name).put(plan.tone.name))}
        return JSONObject().put("signals",rows).put("feedback",feedback).put("openings",plans).toString()
    }
    companion object {
        fun decode(raw:String):PipMemory{
            val obj=JSONObject(raw)
            val rows=obj.getJSONArray("signals")
            var memory=PipMemory()
            for(i in rows.length()-1 downTo 0){
                val a=rows.getJSONArray(i)
                val labels=a.getJSONArray(7)
                val events=List(labels.length()){Moment(0,labels.getString(it),"")}
                memory=memory.learn(Report(a.getString(0),a.getInt(1),a.getInt(2),events,true,
                    target=a.getInt(3),date=a.getLong(4),voiceFade=a.opt(5) as? Boolean,postureObserved=a.getBoolean(6)))
            }
            val feedback=obj.getJSONArray("feedback")
            for(i in 0 until feedback.length()){
                val a=feedback.getJSONArray(i)
                val mode=a.getString(0)
                val n=Reflection(a.getString(1),a.getBoolean(2),a.getInt(3))
                if(mode in modes && n.drill in ratedDrills && n.turns in 0..1)memory=memory.copy(notes=memory.notes+(mode to n))
            }
            val plans=obj.optJSONArray("openings") ?: return memory
            for(i in 0 until plans.length()){
                val a=plans.optJSONArray(i) ?: continue
                val mode=a.optString(0)
                if(mode !in memory.openings)continue
                val angle=OpeningAngle.entries.find{it.name==a.optString(1)} ?: continue
                val tone=QuestionTone.entries.find{it.name==a.optString(2)} ?: continue
                memory=memory.copy(openings=memory.openings+(mode to OpeningPlan(angle,tone)))
            }
            return memory
        }
    }
}

internal class PipStore(context:Context) {
    private val prefs=context.getSharedPreferences("pip_memory",Context.MODE_PRIVATE)
    internal fun key(email:String?)=email?.let{
        MessageDigest.getInstance("SHA-256").digest(it.trim().lowercase().toByteArray()).joinToString(""){v->"%02x".format(v)}
    }?:"guest"
    fun load(email:String?):PipMemory {
        val raw=prefs.getString(key(email),null) ?: return PipMemory()
        return runCatching{PipMemory.decode(raw)}.getOrDefault(PipMemory())
    }
    fun save(email:String?,value:PipMemory){prefs.edit().putString(key(email),value.encode()).apply()}
}

internal fun progressNote(mode:String,rows:List<Report>):String?{
    val takes=recentTakes(mode,rows)
    val latest=takes.firstOrNull()?:return null
    val before=takes.getOrNull(1)?:return null
    fun Report.fillerCount()=events.count{it.label.startsWith("Possible filler")}
    fun Report.gap()=events.any{it.label=="Long pause"}
    fun Report.shift()=events.any{it.label=="Check your posture"}
    return when{
        latest.target==before.target && before.pace!!>before.target && latest.pace!!<=latest.target ->
            "Back under your alert. You went from ${before.pace} to ${latest.pace} words a minute."
        latest.words>=before.words && latest.fillerCount()<before.fillerCount() ->
            "You used fewer possible fillers while saying just as much."
        before.voiceFade==true && latest.voiceFade==false -> "Your volume held up at the end this time."
        before.postureObserved && latest.postureObserved && before.shift() && !latest.shift() -> "No posture cue in this camera check."
        before.gap() && !latest.gap() && latest.duration>=before.duration -> "You kept going without a long pause this time."
        else -> null
    }
}

// Keep measurements inside the reasoning layer. Pip talks about the task.
internal fun observationFor(mode:String, records:List<Report>, plan:Suggestion):String {
    val latest=records.firstOrNull{it.topic==mode && it.voice && it.pace!=null}
    val word=plan.habit
    if(plan.reason.startsWith("You marked") || plan.reason.startsWith("You said"))return plan.reason
    progressNote(mode,records)?.let{return it}
    if(word!=null)return if(word.restart)"You sometimes repeat “${word.word}” when starting a thought."
        else "“${word.word}” often comes up when you pause."
    if(plan.reason=="You chose this focus.")return "Let’s work on the focus you picked."
    if(latest==null)return when(mode){
        "Pitch"->"Tell me who needs your idea. I’ll listen for where you pause."
        "Interview"->"Talk me through a challenge. I’ll help you keep the story moving."
        else->"Explain your project aloud. I’ll help you find a comfortable pace."
    }
    return when(plan.focus){
        Focus.Pace->if(latest.pace!!>latest.target)"You went a little faster than your pace alert." else "You stayed within your pace alert this time."
        Focus.Flow->if(latest.events.any{it.label=="Long pause"})"There was a long pause between ideas." else "You kept the ideas flowing this time."
        Focus.Voice->"Your last few words sometimes sound quieter."
        Focus.Posture->"Your position shifted during a camera check."
        Focus.Fillers->if(latest.events.any{it.label.startsWith("Possible filler")})"I picked up a possible filler as you spoke." else "No filler cues this time."
        else->"You kept within your pace alert. Let’s build on that."
    }
}
