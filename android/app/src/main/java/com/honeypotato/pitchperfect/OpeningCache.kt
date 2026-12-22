package com.honeypotato.pitchperfect

// Only unused model-generated previews on the current Sparring screen.
// No transcript, follow-up, custom question or answer enters the cache.
internal class OpeningCache {
    private val previews=LinkedHashMap<InterviewRequest,String>(8,.75f,true)
    private fun InterviewRequest.isPreview()=answer.isBlank() && current.isBlank() &&
        previous.isBlank() && history.isEmpty() && index==1
    fun lookup(request:InterviewRequest,trail:QuestionTrail):String? {
        if(!request.isPreview())return null
        val q=previews[request]?:return null
        if(!trail.repeated(q,""))return q
        previews.remove(request)
        return null
    }
    fun save(request:InterviewRequest,question:String){
        if(!request.isPreview() || question.isBlank())return
        previews[request]=question
        if(previews.size>8)previews.remove(previews.keys.first())
    }
    fun used(question:String){previews.values.removeAll{it==question}}
}
