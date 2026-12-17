package com.honeypotato.pitchperfect

import android.os.Build
import android.os.SystemClock
import android.speech.*
import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.nio.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// All input comes from the test fixture or synthetic speech, never the microphone.
class VoiceDeviceTest {
    private val inst=InstrumentationRegistry.getInstrumentation()
    private val context=inst.targetContext
    private val log get()=File(context.filesDir,"voice100.txt")
    internal fun synthesize(code:String,text:String):File? {
        val out=File(context.cacheDir,"test-pip-$code.wav")
        out.delete()
        val done=CountDownLatch(1)
        var success=false
        lateinit var speaker:PipSpeaker
        inst.runOnMainSync {
            speaker=PipSpeaker(context)
            speaker.say(text,code,out){ok->success=ok;done.countDown()}
        }
        done.await(20,TimeUnit.SECONDS)
        inst.runOnMainSync{speaker.stop()}
        log.appendText("$code local synthesis="+success+" bytes="+out.length()+"\n")
        if(success && out.length()>44)return out
        out.delete()
        return null
    }
    internal fun decode(language:String,pcm:ShortArray):Report {
        return Rehearsal(Speech.load(context,language),"Viva").use{session->
            var n=0
            while(n+1600<=pcm.size){session.feed(pcm.copyOfRange(n,n+1600));n+=1600}
            repeat(9){session.feed(ShortArray(1600))}
            session.finish()
        }
    }
    @Test fun spokenTurnAndLanguages(){
        log.writeText("Local speech checks\n")
        val audio=context.assets.open("viva.pcm").use{it.readBytes()}
        val samples=ShortArray(audio.size/2)
        ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
        val report=decode("en",samples)
        assertTrue(report.words>5)
        val gemma=if(Gemma.ready(context))Gemma(context) else null
        val reply=runBlocking{
            try{voiceReply(gemma,"en","Viva",1,spokenQuestion("en","Viva"),report.transcript,"")}
            finally{gemma?.release()}
        }
        log.appendText("English input words="+report.words+" generated="+(reply!=spokenQuestion("en","Viva",1))+" reply chars="+reply.length+"\n")
        val english=synthesize("en",reply)
        english?.delete()
        Speech.load(context,"hi")
        val audioModel=if(Gemma.ready(context))Gemma(context,true) else null
        try{
            for(code in listOf("hi","mr","ta")){
                val question=spokenQuestion(code,"Viva")
                val out=synthesize(code,question) ?: (if(code=="mr")synthesize("hi",question) else null)
                if(out==null)continue
                try{
                    val bytes=out.readBytes()
                    val b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                    val hz=b.getInt(24)
                    val channels=b.getShort(22).toInt()
                    if(hz in 8000..96000 && channels in 1..2 && b.getShort(34).toInt()==16){
                        val data=ShortArray(((bytes.size-44)/2/channels)*16000/hz){i->
                            b.getShort(44+(i.toLong()*hz/16000).toInt()*2*channels)
                        }
                        if(code=="hi"){
                            val hi=decode("hi",data)
                            log.appendText("Hindi synthetic words="+hi.words+"\n")
                            assertTrue(hi.words>0)
                        }else if(audioModel!=null){
                            val answer=runBlocking{audioModel.transcribe(voiceWav(data),code)}
                            log.appendText("$code synthetic transcript="+answer.take(130)+"\n")
                            assertTrue(answer.isNotBlank())
                        }
                    }
                }finally{out.delete()}
            }
        }finally{runBlocking{audioModel?.release()}}
        if(Build.VERSION.SDK_INT>=33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)){
            for(code in listOf("mr","ta")){
                val done=CountDownLatch(1)
                lateinit var service:SpeechRecognizer
                inst.runOnMainSync {
                    service=SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                    service.checkRecognitionSupport(voiceIntent(code),context.mainExecutor,object:RecognitionSupportCallback{
                        override fun onSupportResult(s:RecognitionSupport){
                            fun List<String>.has()=any{it.startsWith(code,true)}
                            log.appendText("$code installed="+s.installedOnDeviceLanguages.has()+" supported="+s.supportedOnDeviceLanguages.has()+"\n")
                            done.countDown()
                        }
                        override fun onError(error:Int){log.appendText("$code support check error=$error\n");done.countDown()}
                    })
                }
                done.await(8,TimeUnit.SECONDS)
                inst.runOnMainSync{service.destroy()}
            }
        }else log.appendText("No on-device recognition service\n")
        assertNotNull("English synthesis",english)
    }
}
class VoicePanelTest:SheetDeviceTestBase(){
    @Test fun talkSheet(){
        val code=inst.targetContext.getSharedPreferences("practice",0)
            .getString("voiceLanguage",appLanguage)?.takeIf{it in voiceNames} ?: "en"
        androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
            tab("Start practice")
            press("Training")
            tab("Sparring")
            tab("Talk to Pip")
            inst.waitForIdleSync()
            SystemClock.sleep(350)
            press("Talk to Pip")
            tab("Speak to Pip")
            SystemClock.sleep(600)
            tab(coachWelcome(code))
            tab("Type a question")
            capture("talk100")
            press(coachStarters(code).first().first)
            tab("Try this drill")
            capture("talk-tip")
            press("Speak in beats")
            inst.waitForIdleSync()
            tab("Start round")
            tab("Speak in beats")
            press("Close")
            tab("Talk to Pip")
        }
    }
}
