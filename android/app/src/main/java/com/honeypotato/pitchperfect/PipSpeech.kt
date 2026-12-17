package com.honeypotato.pitchperfect

import android.content.Context
import android.content.Intent
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.Locale
import kotlinx.coroutines.*

internal val voiceNames=linkedMapOf("en" to "English","hi" to "हिन्दी","mr" to "मराठी","ta" to "தமிழ்")
internal fun voiceIntent(code:String)=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"$code-IN")
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)

// Never fall through to the network recognizer. Only ask for a pack on an explicit tap.
internal class RegionalListener(private val context:Context) {
    private var current:SpeechRecognizer?=null
    val supported get()=Build.VERSION.SDK_INT>=31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    fun stop(){current?.stopListening()}
    fun cancel(){current?.let{current=null;it.cancel();it.destroy()}}
    fun install(code:String):Boolean {
        cancel()
        if(Build.VERSION.SDK_INT<33 || !supported)return false
        return runCatching{
            current=SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            current!!.triggerModelDownload(voiceIntent(code))
        }.isSuccess
    }
    fun start(code:String,partial:(String)->Unit,done:(String,Int?)->Unit){
        cancel()
        if(Build.VERSION.SDK_INT<31 || !supported){done("",SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED);return}
        try {
            val recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            current=recognizer
            recognizer.setRecognitionListener(object:RecognitionListener{
                fun result(b:Bundle?)=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                fun finish(text:String,error:Int?){
                    if(current!==recognizer)return
                    current=null
                    recognizer.destroy()
                    done(text,error)
                }
                override fun onResults(results:Bundle?)=finish(result(results),null)
                override fun onError(error:Int)=finish("",error)
                override fun onPartialResults(b:Bundle?){if(current===recognizer)partial(result(b))}
                override fun onReadyForSpeech(params:Bundle?)=Unit
                override fun onRmsChanged(rmsdB:Float)=Unit
                override fun onBeginningOfSpeech()=Unit
                override fun onEndOfSpeech()=Unit
                override fun onEvent(eventType:Int,params:Bundle?)=Unit
                override fun onBufferReceived(buffer:ByteArray?)=Unit
            })
            recognizer.startListening(voiceIntent(code))
        } catch(_:Exception){cancel();done("",SpeechRecognizer.ERROR_CLIENT)}
    }
}

internal fun localVoice(voices:Set<Voice>,code:String)=voices.asSequence()
    .filter{it.locale.language==code && !it.isNetworkConnectionRequired &&
        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()}
    .sortedWith(compareByDescending<Voice>{it.locale.country=="IN"}.thenByDescending{it.quality}.thenBy{it.name})
    .firstOrNull()

// A single utterance owns the synthesizer. Ignore callbacks from stopped or replaced speech.
internal class PipSpeaker(private val context:Context){
    private val main=Handler(Looper.getMainLooper())
    private var engine:TextToSpeech?=null
    private var id=0
    var speaking by mutableStateOf(false)
        private set
    var unavailable by mutableStateOf(false)
        private set
    fun stop(){
        id++
        speaking=false
        unavailable=false
        engine?.let{ it.stop();it.shutdown() }
        engine=null
    }
    fun say(text:String,code:String,output:File?=null,rate:Float=.94f,finished:(Boolean)->Unit={}){
        stop()
        if(text.isBlank())return
        val job=id
        speaking=true
        fun complete(success:Boolean){
            if(job!=id)return
            stop()
            unavailable=!success
            finished(success)
        }
        val candidates=ArrayDeque(listOf<String?>(null))
        val tried=mutableSetOf<String>()
        fun attempt(){
            if(job!=id)return
            engine?.shutdown()
            engine=null
            if(candidates.isEmpty()){complete(false);return}
            val chosen=candidates.removeFirst()
            if(chosen!=null && !tried.add(chosen)){attempt();return}
            try{
                val callback=TextToSpeech.OnInitListener{status->
                    main.post {
                        val tts=engine ?: return@post
                        if(job!=id)return@post
                        if(chosen==null){
                            tried+=tts.defaultEngine.orEmpty()
                            candidates.addAll(tts.engines.map{it.name}.filter{it !in tried})
                        }
                        if(status!=TextToSpeech.SUCCESS){attempt();return@post}
                        val voice=runCatching{localVoice(tts.voices.orEmpty(),code)}.getOrNull()
                        if(voice==null || tts.setVoice(voice)!=TextToSpeech.SUCCESS){attempt();return@post}
                        tts.setSpeechRate(rate)
                        tts.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                            override fun onStart(u:String?)=Unit
                            override fun onDone(u:String?){main.post{if(engine===tts)complete(true)}}
                            @Deprecated("Framework callback")
                            override fun onError(u:String?){main.post{if(engine===tts)attempt()}}
                        })
                        val message=text.take(1200)
                        val result=if(output==null)tts.speak(message,TextToSpeech.QUEUE_FLUSH,null,"pip-$job")
                            else tts.synthesizeToFile(message,Bundle(),output,"pip-$job")
                        if(result==TextToSpeech.ERROR)attempt()
                    }
                }
                engine=if(chosen==null)TextToSpeech(context,callback) else TextToSpeech(context,callback,chosen)
            }catch(_:Exception){attempt()}
        }
        attempt()
        main.postDelayed({if(job==id)complete(false)},90000)
    }
}

@Composable internal fun rememberSpeaker():PipSpeaker {
    val app=LocalContext.current.applicationContext
    val speaker=remember(app){PipSpeaker(app)}
    val owner=LocalLifecycleOwner.current
    DisposableEffect(owner,speaker){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)speaker.stop()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);speaker.stop()}
    }
    return speaker
}
