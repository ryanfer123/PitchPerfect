package com.honeypotato.pitchperfect

import android.graphics.*
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.google.ai.edge.litertlm.*
import java.io.*
import java.nio.*
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.Assert.*

class MultimodalSmokeTest {
    @OptIn(ExperimentalApi::class)
    @Test fun syntheticInputs()=runBlocking{
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(Gemma.ready(app))
        val log=File(app.filesDir,"modal-probe.txt")
        log.writeText("Synthetic probes\n")
        val start=SystemClock.elapsedRealtime()
        val model=Engine(EngineConfig(modelPath=Gemma.weights(app).absolutePath,backend=Backend.GPU(),
            visionBackend=if(InstrumentationRegistry.getArguments().getString("vision")=="gpu")Backend.GPU() else Backend.CPU(),audioBackend=Backend.CPU(),maxNumTokens=2048,
            cacheDir=app.cacheDir.absolutePath))
        model.initialize()
        log.appendText("load "+(SystemClock.elapsedRealtime()-start)+" ms\n")
        try{
            suspend fun infer(name:String,input:Contents):String{
                val t=SystemClock.elapsedRealtime()
                val output=StringBuilder()
                model.createConversation(ConversationConfig(samplerConfig=SamplerConfig(topK=1,topP=1.0,temperature=.1,seed=42))).use{chat->
                    chat.sendMessageAsync(input,maxOutputToken=64).collect{
                        output.append(it.contents.contents.filterIsInstance<Content.Text>().joinToString(""){it.text})
                    }
                }
                log.appendText("$name ${SystemClock.elapsedRealtime()-t} ms $output\n")
                return output.toString().trim()
            }
            for(v in listOf(8,240,156)){
                val bitmap=Bitmap.createBitmap(96,144,Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.rgb(v,v,v))
                if(v==156)Canvas(bitmap).drawRect(0f,0f,96f,144f,Paint().apply{shader=LinearGradient(0f,0f,96f,144f,Color.DKGRAY,Color.LTGRAY,Shader.TileMode.CLAMP)})
                val jpg=ByteArrayOutputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,80,it);it.toByteArray()}
                bitmap.recycle()
                val result=infer("light-$v",Contents.of(Content.ImageBytes(jpg),Content.Text("Classify exposure only. Output one word: DARK if almost black, BRIGHT if nearly white, NORMAL for other images.")))
                assertTrue(result.isNotBlank())
            }
            val buffer=ByteBuffer.wrap(app.assets.open("viva.pcm").use{it.readBytes()}).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val pcm=ShortArray(16000*8)
            buffer.get(pcm)
            val message=infer("speech",Contents.of(Content.AudioBytes(voiceWav(pcm)),Content.Text("Transcribe the spoken Indian English verbatim. Return just the words you hear.")))
            assertTrue(message.isNotBlank())
        }finally{model.close()}
    }
}
