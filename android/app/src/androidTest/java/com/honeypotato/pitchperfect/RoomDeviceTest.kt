package com.honeypotato.pitchperfect

import androidx.compose.runtime.*
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.ByteOrder
import java.nio.ByteBuffer

class RoomDeviceTest:SheetDeviceTestBase(){
    @Test fun setupAndEdit(){
        val sample=RoomSample()
        var m=Meter(0,0f,"",0)
        repeat(50){tick->m=sample.accept(ShortArray(1600){if(tick<20)50 else (2500+tick%5*800).toShort()})}
        render({
            var edit by remember{mutableStateOf(false)}
            SoundPanel(m,sample.finish(),false)
            Text("Fix wording",Modifier.clickable{edit=true})
            if(edit)EditVoiceAnswer("We built the up",{edit=false}){}
        }){
            tab("Voice stands out")
            press("Fix wording")
            tab("Update feedback")
            capture("correct103")
            press("Close")
            tab("Fix wording")
        }
    }
    @Test fun localSecondPass()=runBlocking{
        val app=inst.targetContext
        org.junit.Assume.assumeTrue(Gemma.ready(app))
        val model=Gemma(app,true)
        val log=File(app.filesDir,"checked-speech.jsonl")
        log.writeText("")
        try{
            for(code in listOf("en","hi")){
                val files=app.cacheDir.listFiles().orEmpty().filter{it.name.startsWith("fixture-$code-") && it.extension=="pcm"}
                org.junit.Assume.assumeTrue(files.size>=4)
                for(file in files.sortedBy{it.name}){
                    val raw=file.readBytes()
                    val buf=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    val samples=ShortArray(buf.remaining())
                    buf.get(samples)
                    val base=VoiceDeviceTest().decode(code,samples).transcript
                    val turn=ShortTurn()
                    for(i in samples.indices step 1600)turn.add(samples.copyOfRange(i,i+1600))
                    val text=turn.refine(model,code,base)
                    assertTrue(text.isNotBlank())
                    val sha=java.security.MessageDigest.getInstance("SHA-256").digest(raw).joinToString(""){"%02x".format(it)}
                    log.appendText(org.json.JSONObject().put("sha",sha).put("code",code).put("final",text).toString()+"\n")
                }
            }
        }finally{model.release()}
        Unit
    }
}
