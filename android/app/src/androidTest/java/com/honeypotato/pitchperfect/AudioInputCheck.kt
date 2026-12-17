package com.honeypotato.pitchperfect

import androidx.test.platform.app.InstrumentationRegistry
import com.google.ai.edge.litertlm.*
import org.junit.Test
import java.io.File
import java.nio.*
import kotlinx.coroutines.*

class AudioInputCheck {
    @OptIn(ExperimentalApi::class)
    @Test fun gemmaAudio()=runBlocking {
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val f=File(app.filesDir,"audio-check.txt")
        f.writeText("Starting audio check")
        val model=Gemma(app,true)
        try{
            val bytes=app.assets.open("viva.pcm").use{it.readBytes()}
            val samples=ShortArray(80000)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
            val result=model.transcribe(voiceWav(samples),"en")
            f.appendText(" sample: "+result.take(160))
            check(result.isNotBlank())
        }finally{model.release()}
    }
}
