package com.honeypotato.pitchperfect

import android.content.Context
import android.graphics.Bitmap
import android.os.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

internal enum class NextMove(val trigger:String) {
    DETAIL("the answer is general and needs a concrete example"),
    METHOD("a project is introduced but how it was tested is missing"),
    OUTCOME("the speaker described taking action but left out its effect"),
    ROLE("the speaker discusses the team without saying what they personally did"),
    AUDIENCE("a pitch does not say who benefits"),
    PROOF("a result or claim needs supporting evidence"),
    CLOSE("a result is explained and it is time to finish")
}

internal fun nearEnd(tick:Int,limit:Int)=tick>=100 && limit-tick in 0..minOf(100,limit/4)
internal fun allowedMoves(mode:String,step:Int,closing:Boolean)=buildSet{
    add(NextMove.DETAIL)
    if(step<=1 && mode=="Viva")add(NextMove.METHOD)
    if(step<=1 && mode=="Interview")add(NextMove.ROLE)
    if(step==0 && mode=="Pitch")add(NextMove.AUDIENCE)
    if(step>=1 || mode=="Interview")add(NextMove.OUTCOME)
    add(NextMove.PROOF)
    if(closing)add(NextMove.CLOSE)
}

internal fun parseMove(value:String,topic:String):NextMove? =
    NextMove.entries.firstOrNull{it.name==value.trim().trimEnd('.').uppercase() &&
        (it!=NextMove.AUDIENCE || topic=="Pitch")}

internal enum class Exposure { DARK,BRIGHT,NORMAL }
internal fun parseExposure(value:String):Exposure? =
    Exposure.entries.firstOrNull{it.name==value.trim().trimEnd('.').uppercase()}

// Copy a small, upright monochrome thumbnail before CameraX releases the frame.
internal fun previewLuma(buffer:ByteBuffer,width:Int,height:Int,row:Int,stride:Int,rotation:Int):ByteArray?{
    if(width<12 || height<12 || stride<1 || row<(width-1L)*stride+1 ||
        (height-1L)*row+(width-1L)*stride>=buffer.remaining() || rotation !in listOf(0,90,180,270))return null
    val start=buffer.position()
    return ByteArray(96*144){i->
        val u=(i%96+.5)/96
        val v=(i/96+.5)/144
        val x=when(rotation){90->v;180->1-u;270->1-v;else->u}
        val y=when(rotation){90->1-u;180->1-v;270->u;else->v}
        buffer.get(start+(y*height).toInt()*row+(x*width).toInt()*stride)
    }
}

private fun jpeg(gray:ByteArray):ByteArray{
    val colors=IntArray(gray.size){(gray[it].toInt() and 255)*0x10101 or 0xff000000.toInt()}
    val bitmap=Bitmap.createBitmap(colors,96,144,Bitmap.Config.ARGB_8888)
    return try{
        ByteArrayOutputStream().use{check(bitmap.compress(Bitmap.CompressFormat.JPEG,80,it));it.toByteArray()}
    }finally{colors.fill(0);bitmap.recycle()}
}

/** Bounded Live-only buffers. The recogniser and camera never wait for inference. */
internal class LiveInputs(private val run:Rehearsal){
    private class Input(val tick:Int,val stage:Int=0,val level:ByteArray?=null,val audio:ShortArray?=null){
        fun erase(){level?.fill(0);audio?.fill(0)}
    }
    private val tasks=Channel<Input>(capacity=2,onUndeliveredElement={it.erase()})
    @Volatile var stage=0
    @Volatile private var latest=0
    @Volatile private var disposed=false
    private var nextImage=12
    private var nextAudio=1
    private var count=0
    private var firstWords=0
    private var captureStage=0
    private var samples:ShortArray?=null
    private fun submit(input:Input){if(tasks.trySend(input).isFailure)input.erase()}
    fun camera(frame:()->ByteArray?){
        val tick=latest
        if(disposed || tick<nextImage || run.limit-tick<40)return
        nextImage=tick+360
        frame()?.let{submit(Input(tick,level=it))}
    }
    @Synchronized fun audio(frame:ShortArray,tick:Int,words:Int){
        latest=tick
        if(disposed || tick<nextAudio)return
        if(count==0){
            if(run.limit-tick<93)return
            firstWords=words
            captureStage=stage
            samples=ShortArray(1600*80)
        }
        val buffer=samples ?:return
        frame.copyInto(buffer,count*1600)
        if(++count==80){
            if(words-firstWords>=4 && stage==captureStage)submit(Input(tick,stage=captureStage,audio=buffer)) else buffer.fill(0)
            samples=null
            count=0
            nextAudio=tick+95
        }
    }
    @Synchronized fun dispose(){
        disposed=true
        samples?.fill(0)
        samples=null
        tasks.cancel()
    }

    suspend fun collect(context:Context,scene:(Exposure)->Unit,suggestion:(NextMove)->Unit){
        val model=Gemma(context,enableAudio=true,enableVision=true)
        val power=context.getSystemService(PowerManager::class.java)
        fun hot()=Build.VERSION.SDK_INT>=29 && power!=null && power.currentThermalStatus>=PowerManager.THERMAL_STATUS_SEVERE
        try{
            if(hot())return
            val loading=SystemClock.elapsedRealtime()
            try{model.prepareLive()}
            catch(e:CancellationException){throw e}
            catch(e:Exception){run.onLocalDecision?.invoke("unavailable="+e.javaClass.simpleName);return}
            run.onLocalDecision?.invoke("ready ms="+(SystemClock.elapsedRealtime()-loading))
            for(input in tasks){
                try{
                    if(disposed || hot())continue
                    val start=SystemClock.elapsedRealtime()
                    if(input.level!=null){
                        val image=withContext(Dispatchers.Default){jpeg(input.level)}
                        val result=try{withTimeoutOrNull(18000){model.exposure(image)}}finally{image.fill(0)}
                        val answer=parseExposure(result.orEmpty())
                        run.onLocalDecision?.invoke("vision=$answer elapsed=${SystemClock.elapsedRealtime()-start}")
                        if(answer!=null && !disposed && latest-input.tick<155)scene(answer)
                    }else if(input.audio!=null && latest-input.tick<90 && stage==input.stage){
                        val closing=nearEnd(input.tick,run.limit)
                        val wav=voiceWav(input.audio)
                        val result=try{withTimeoutOrNull(8500){model.nextMove(wav,run.topic,run.question,input.stage,closing)}}finally{wav.fill(0)}
                        val answer=parseMove(result.orEmpty(),run.topic)?.takeIf{it in allowedMoves(run.topic,input.stage,closing)}
                        run.onLocalDecision?.invoke("speech=$answer elapsed=${SystemClock.elapsedRealtime()-start}")
                        if(answer!=null && !disposed && stage==input.stage && latest-input.tick<100)suggestion(answer)
                    }
                }catch(e:CancellationException){throw e}
                catch(e:Exception){run.onLocalDecision?.invoke("fallback="+e.javaClass.simpleName)}
                finally{input.erase()}
            }
        }finally{
            dispose()
            model.release()
        }
    }
}
