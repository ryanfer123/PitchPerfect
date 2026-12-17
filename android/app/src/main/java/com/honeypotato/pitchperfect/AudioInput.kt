package com.honeypotato.pitchperfect

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder.AudioSource
import kotlin.math.*

// Preserve Vosk's sample clock if the hardware only opens at 48 kHz.
// A stateful low-pass filter prevents high frequencies folding into the voice band.
internal class VoiceDecimator {
    private val kernel=DoubleArray(43){i->
        val j=i-21
        val f=6800.0/48000
        val sinc=if(j==0)2*f else sin(2*PI*f*j)/(PI*j)
        sinc*(.54-.46*cos(2*PI*i/42))
    }.apply{
        val gain=sum()
        for(i in indices)this[i]/=gain
    }
    private val ring=ShortArray(kernel.size*2)
    private var head=0
    fun convert(input:ShortArray,output:ShortArray){
        require(input.size==output.size*3)
        for(i in output.indices){
            for(k in 0..2){
                val x=input[i*3+k]
                ring[head]=x
                ring[head+kernel.size]=x
                if(++head==kernel.size)head=0
            }
            var sum=0.0
            for(j in kernel.indices)sum+=kernel[j]*ring[head+j]
            output[i]=sum.roundToInt().coerceIn(-32768,32767).toShort()
        }
    }
}

internal data class MicRoute(val id:Int,val rate:Int=16000,val source:Int=AudioSource.VOICE_RECOGNITION)

@SuppressLint("MissingPermission")
internal fun openMic(keepGoing:()->Boolean):AudioRecord? {
    val channel=AudioFormat.CHANNEL_IN_MONO
    val format=AudioFormat.ENCODING_PCM_16BIT
    for(hz in intArrayOf(16000,48000)){
        val min=AudioRecord.getMinBufferSize(hz,channel,format)
        if(min<=0)continue
        for(source in intArrayOf(AudioSource.VOICE_RECOGNITION,AudioSource.MIC)){
            if(!keepGoing())return null
            var pending:AudioRecord?=null
            try{
                val mic=AudioRecord(source,hz,channel,format,maxOf(hz*4,min))
                pending=mic
                if(mic.state!=AudioRecord.STATE_INITIALIZED || mic.sampleRate!=hz)continue
                if(!keepGoing())return null
                mic.startRecording()
                if(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING){
                    pending=null
                    return mic
                }
            }catch(denied:SecurityException){throw denied}
            catch(_:IllegalArgumentException){ /* Try the next supported input. */ }
            catch(_:IllegalStateException){ /* Vendor may reject this capture preset. */ }
            finally{pending?.release()}
        }
    }
    error("No supported microphone configuration")
}
