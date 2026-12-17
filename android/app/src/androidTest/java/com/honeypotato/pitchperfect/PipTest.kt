package com.honeypotato.pitchperfect

import androidx.test.platform.app.InstrumentationRegistry
import androidx.core.graphics.drawable.toBitmap
import android.graphics.Bitmap
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PipTest {
    @Test fun twoTurnInterview() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val icon=context.packageManager.getApplicationIcon(context.packageName)
        File(context.filesDir,"pip-icon.png").outputStream().use{
            icon.toBitmap(256,256).compress(Bitmap.CompressFormat.PNG,100,it)
        }
        assertTrue(Gemma.ready(context))
        val role=Panel.Recruiter
        val c=TrainerContext(role.topic,role.opening,90,175,panel=role,pressure=Pressure.Tough)
        val chat=mutableListOf<Exchange>()
        val engine=Gemma(context)
        val rows=JSONArray()
        runBlocking{
            try{
                for(message in listOf("I would put up a sign at the old hall and tell the class representatives.",
                    "I would ask a volunteer to walk late candidates to the new hall.")){
                    val response=withTimeout(90000){engine.answer(trainerPrompt(c,chat,message),42+chat.size)}
                    val reply=trainerReply(message,response.text)
                    chat.add(Exchange(message,reply))
                    rows.put(JSONObject().put("input",message).put("reply",reply)
                        .put("loadMs",response.loadMs).put("firstTextMs",response.firstTextMs)
                        .put("totalMs",response.totalMs))
                    File(context.filesDir,"pip-bench.json").writeText(rows.toString(2))
                    assertNotNull(extractPracticeQuestion(reply))
                }
                assertNotEquals(chat.first().reply,chat.last().reply)
            }finally{engine.release()}
        }
    }
}
