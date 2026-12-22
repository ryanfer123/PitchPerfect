package com.honeypotato.pitchperfect

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

class QuestionDeviceTest:SheetDeviceTestBase(){
    @Test fun persistedRotationAndIsolation(){
        val ctx=inst.targetContext
        val name="question-test-"+UUID.randomUUID()
        val prefs=ctx.getSharedPreferences(name,0)
        try{
            val source=ctx.assets.open("prompts.json").bufferedReader().use{it.readText()}
            for(mode in listOf("Pitch","Viva","Interview")){
                val items=questions(source,mode)
                assertEquals(15,items.distinctBy(::questionKey).size)
                val openings=items.map{
                    val rotation=DrillRotation(prefs,"test")
                    rotation.opening(mode,items).also{q->rotation.viewed(mode,items,q)}
                }
                assertEquals(items,openings)
            }
            val rotation=DrillRotation(prefs,"test")
            rotation.trail(Panel.Judge).note("What did you personally contribute?")
            assertTrue(DrillRotation(prefs,"test").trail(Panel.Judge).repeated("What was your own role?",""))
            assertFalse(DrillRotation(prefs,"other").trail(Panel.Judge).repeated("What was your own role?",""))
            val window=rotation.delivery("Pitch","en")
            repeat(10){window.add(Delivery(120+it,2,1,false))}
            assertEquals(8,DrillRotation(prefs,"test").delivery("Pitch","en").samples().size)
            assertTrue(rotation.delivery("Interview","en").samples().isEmpty())
            assertTrue(rotation.delivery("Pitch","hi").samples().isEmpty())
            assertFalse(prefs.all.values.any{"personally" in it.toString()})
            rotation.clear()
            assertTrue(prefs.all.isEmpty())
        }finally{ctx.deleteSharedPreferences(name)}
    }

    @Test fun followUpIsActionable(){
        val take=Report("Interview",180,24,emptyList(),true,question="Tell me about your project.",
            transcript="We worked as a team and finished the prototype.")
        var selected=""
        render({Review(take,null,false,{}){selected=it}}){
            val label="Your interviewer asks"
            val deadline=android.os.SystemClock.uptimeMillis()+30000L
            while(bounds(ui.rootInActiveWindow,label)==null && android.os.SystemClock.uptimeMillis()<deadline){
                android.os.SystemClock.sleep(100)
            }
            capture("question112")
            press(label)
            assertTrue(selected.endsWith("?"))
            assertNotEquals(take.question,selected)
        }
    }

    @Test fun localModelWithFixtureAndScriptedTurns(){
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val log=File(ctx.filesDir,"questions112.txt")
        log.writeText("")
        val audio=ctx.assets.open("viva.pcm").use{it.readBytes()}
        val pcm=ShortArray(audio.size/2)
        ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
        val r=VoiceDeviceTest().decode("en",pcm)
        assertTrue(r.words>5)
        assertTrue(Gemma.ready(ctx))
        val gemma=Gemma(ctx)
        runBlocking{
            try {
                val history=QuestionTrail()
                var question="How did you test your project?"
                var previous=""
                var last:QuestionTone?=null
                history.note(question)
                val responses=listOf(r.transcript,"I I guess we surveyed some students at the canteen",
                    "We asked thirty classmates about the queue at lunch",
                    "I measured a drop from ten minutes to five because we added a second counter")
                for((index,answer) in responses.withIndex()){
                    val style=questionTone(answer,if(index==0)Delivery.from(r) else null,previous=last)
                    val frame=frameQuestion(Panel.Examiner,"en",answer,question,history,style,previous)
                    val reply=voiceReply(gemma,"en","Viva",index+1,question,answer,previous,history,style)
                    log.appendText("$style fallback="+reply.endsWith(frame.fallback)+" "+reply+"\n")
                    val q=requireNotNull(extractPracticeQuestion(reply))
                    assertFalse(history.repeated(q,question))
                    assertFalse(history.sameLead(q,question))
                    history.note(reply)
                    last=style
                    previous=answer
                    question=reply
                }
                // Hold the words fixed and vary only the delivery relative to the same baseline.
                val identical="We measured a drop from ten minutes to five because we opened another counter"
                val base=List(5){Delivery(146,0,0,false)}
                val styles=mutableListOf<QuestionTone>()
                val paired=mutableListOf<String>()
                for(sample in listOf(Delivery(90,6,0,false,2),Delivery(144,0,0,false))){
                    val style=questionTone(identical,sample,base)
                    styles+=style
                    val result=voiceReply(gemma,"en","Pitch",1,"What changed during your trial?",
                        identical,"",QuestionTrail(),style)
                    assertFalse("the increased traffic" in result.lowercase())
                    paired+=requireNotNull(extractPracticeQuestion(result))
                    log.appendText("Paired $style "+result+"\n")
                }
                assertEquals(listOf(QuestionTone.Guide,QuestionTone.Stretch),styles)
                assertNotEquals(paired.first(),paired.last())
                assertFalse("kind of counter" in paired.last().lowercase())
            }finally{gemma.release()}
        }
    }
}
