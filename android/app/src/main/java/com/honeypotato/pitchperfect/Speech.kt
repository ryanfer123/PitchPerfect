package com.honeypotato.pitchperfect

import android.content.Context
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.math.sqrt

object Speech {
    private val cached=mutableMapOf<String,Model>()
    @Synchronized fun load(context:Context,language:String="en",progress:(Float?)->Unit={}):Model {
        require(language=="en" || language=="hi")
        cached[language]?.let { return it }
        val hindi=language=="hi"
        val dir=File(context.noBackupFilesDir,if(hindi)"hi-0.22" else "en-in-0.4")
        val ready=File(dir,"ready")
        if(!ready.exists()) {
            dir.mkdirs()
            val name=if(hindi)"hindi.zip" else "english.zip"
            val total=context.assets.openFd(name).use{it.length}
            val input=object:java.io.FilterInputStream(context.assets.open(name)){
                var loaded=0L
                var reported=0L
                override fun read(b:ByteArray,off:Int,len:Int):Int {
                    val n=super.read(b,off,len)
                    if(n>0)loaded+=n
                    if(total>0 && loaded-reported>=262144){
                        progress((loaded.toFloat()/total).coerceAtMost(1f))
                        reported=loaded
                    }
                    return n
                }
            }
            ZipInputStream(input).use { stream ->
                while(true) {
                    val entry=stream.nextEntry?:break
                    if(entry.isDirectory) continue
                    val file=File(dir,entry.name.substringAfter('/'))
                    require(file.canonicalPath.startsWith(dir.canonicalPath+"/"))
                    file.parentFile!!.mkdirs()
                    file.outputStream().use { stream.copyTo(it) }
                }
            }
        }
        progress(null) // Native initialisation has no byte count.
        return Model(dir.path).also { cached[language]=it; ready.createNewFile() }
    }
}

data class Meter(val tick:Int,val level:Float,val cue:String,val count:Int,val pauses:Int=0,val fillers:Int=0,val trace:List<Float> = emptyList(),val signal:VoiceSignal=VoiceSignal.None)

class Rehearsal(model:Model,val topic:String,val question:String="",val limit:Int=900,val target:Int=175,ignored:Set<String> = emptySet()):AutoCloseable {
    @Volatile internal var liveInputs:LiveInputs?=null
    internal var onLocalDecision:((String)->Unit)?=null
    private val dynamics=VoiceDynamics(target)
    private val engine=Coach(topic,target,ignored)
    private val decoder=Recognizer(model,16000f).apply { setWords(true) }
    private val levels=ArrayList<Float>(900)
    private var confirmed=0
    private var interim=0
    @Volatile var stopped=false
    @Volatile var moved=false
    @Volatile var postureObserved=false
    val visual=java.util.concurrent.atomic.AtomicReference<Moment?>(null)

    private fun absorb(json:String){
        val items=JSONObject(json).optJSONArray("result")?:return
        for(i in 0 until items.length()) {
            val item=items.getJSONObject(i)
            engine.word(item.getString("word"),(item.getDouble("start")*10).toInt(),
                (item.getDouble("end")*10).toInt(),item.optDouble("conf",0.0))
            confirmed++
        }
        interim=0
    }
    fun feed(pcm:ShortArray):Meter {
        require(pcm.size==1600)
        val rms=sqrt(pcm.sumOf { it.toDouble()*it }/pcm.size)
        if(decoder.acceptWaveForm(pcm,pcm.size)) absorb(decoder.result)
        else if(engine.ticks%4==0) {
            val partial=JSONObject(decoder.partialResult).optString("partial").trim()
            interim=if(partial.isBlank()) 0 else 1+partial.count{it==' '}
        }
        engine.frame(rms,interim,moved,visual.getAndSet(null))
        moved=false
        val level=sqrt(rms/6000).toFloat().coerceIn(0f,1f)
        levels.add(level)
        val words=confirmed+interim
        val signal=dynamics.observe(pcm,rms,words)
        liveInputs?.audio(pcm,engine.ticks,words)
        return Meter(engine.ticks,level,engine.message,words,engine.pauses,engine.fillers,levels.takeLast(56),signal)
    }
    fun finish():Report {
        absorb(decoder.finalResult)
        return engine.report().copy(levels=levels.toList(),question=question,limit=limit,target=target,date=System.currentTimeMillis(),postureObserved=postureObserved)
    }
    // Analyse a packaged synthetic answer at normal speed without opening either sensor.
    suspend fun sample(context:Context, update:(Meter)->Unit):Report {
        val start=android.os.SystemClock.elapsedRealtime()
        context.assets.open("viva.pcm").use { file ->
            val bytes=java.nio.ByteBuffer.wrap(file.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val frame=ShortArray(1600)
            while(!stopped && bytes.remaining()>=frame.size){
                bytes.get(frame)
                update(feed(frame))
                kotlinx.coroutines.delay(start+engine.ticks*100L-android.os.SystemClock.elapsedRealtime())
            }
        }
        return finish()
    }
    fun record(onPcm:((ShortArray)->Unit)?=null,update:(Meter)->Unit):Report {
        captureFrames({!stopped && engine.ticks<limit},{input->
            engine.startNoise(RoomCalibration.floor(input,android.os.SystemClock.elapsedRealtime()))
        }){onPcm?.invoke(it);update(feed(it))}
        return finish()
    }
    override fun close()=decoder.close()
}

internal fun captureFrames(keepGoing:()->Boolean,onInput:(MicRoute?)->Unit={},emit:(ShortArray)->Unit){
    val recorder=openMic(keepGoing) ?: return
    try {
        val hz=recorder.sampleRate
        val frame=ShortArray(hz/10)
        val decimator=if(hz==48000)VoiceDecimator() else null
        val output=if(decimator!=null)ShortArray(1600) else frame
        var routed=false
        var route:MicRoute?=null
        while(keepGoing()) {
            var count=0
            while(count<frame.size && keepGoing()) {
                val read=recorder.read(frame,count,frame.size-count)
                check(read>0)
                count+=read
            }
            if(count==frame.size){
                val input=runCatching{recorder.routedDevice?.let{MicRoute(it.id,hz,recorder.audioSource)}}.getOrNull()
                if(!routed || route!=input){
                    route=input
                    routed=true
                    onInput(input)
                }
                decimator?.convert(frame,output)
                emit(output)
            }
        }
    } finally {
        recorder.release()
    }
}

internal class ShortVoiceTake {
    @Volatile var stopped=false
    fun record(update:(Meter)->Unit):ByteArray?{
        val pcm=ShortArray(16000*20)
        var ticks=0
        val trace=mutableListOf<Float>()
        var sounded=0
        var threshold=130.0
        captureFrames({!stopped && ticks<200},{input->
            threshold=RoomCalibration.floor(input,android.os.SystemClock.elapsedRealtime())?.let{maxOf(115.0,it*3)} ?:130.0
        }){frame->
            frame.copyInto(pcm,ticks*frame.size)
            val rms=sqrt(frame.sumOf{it.toDouble()*it}/frame.size)
            if(rms>threshold)sounded++
            val level=sqrt(rms/6000).toFloat().coerceIn(0f,1f)
            trace.add(level)
            update(Meter(++ticks,level,"",0,trace=trace.takeLast(56)))
        }
        return if(sounded<3)null else voiceWav(pcm,ticks*1600)
    }
}

internal fun voiceWav(samples:ShortArray,count:Int=samples.size):ByteArray{
    require(count in 0..samples.size && count<=320000)
    val buffer=java.nio.ByteBuffer.allocate(count*2+44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    buffer.put("RIFF".toByteArray()).putInt(count*2+36).put("WAVEfmt ".toByteArray()).putInt(16)
        .putShort(1).putShort(1).putInt(16000).putInt(32000).putShort(2).putShort(16)
        .put("data".toByteArray()).putInt(count*2)
    buffer.asShortBuffer().put(samples,0,count)
    return buffer.array()
}
