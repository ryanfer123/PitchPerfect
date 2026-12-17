package com.honeypotato.pitchperfect

import android.content.*
import android.os.*
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.json.*
import org.junit.*
import java.io.File
import java.nio.*
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

// Only the packaged synthetic viva is read. Never use session history or AudioRecord.
class GemmaBench {
    @Test fun syntheticViva(){
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        Assume.assumeTrue(Gemma.ready(ctx))
        val file=File(ctx.filesDir,"bench-auto.json")
        val rows=JSONArray()
        val report=JSONObject().put("device",Build.MODEL).put("sdk",Build.VERSION.SDK_INT)
            .put("fixture","viva.pcm").put("runs",rows)
        fun save(){file.writeText(report.toString(2))}
        fun temp()=ctx.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1)?:-1
        fun now()=SystemClock.elapsedRealtime()
        fun thermal()=if(Build.VERSION.SDK_INT>=29) ctx.getSystemService(PowerManager::class.java).currentThermalStatus else -1
        report.put("batteryStartTenthsC",temp()).put("thermalStart",thermal()).put("baselinePssKiB",Debug.getPss())
        val bytes=ctx.assets.open("viva.pcm").use{it.readBytes()}
        val buffer=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val start=now()
        val model=Speech.load(ctx)
        val loaded=now()
        val session=Rehearsal(model,"Viva",limit=161).use { run ->
            val frame=ShortArray(1600)
            while(buffer.remaining()>=frame.size) {buffer.get(frame);run.feed(frame)}
            run.finish()
        }
        report.put("speechLoadMs",loaded-start).put("speechProcessMs",now()-loaded)
            .put("speechPssKiB",Debug.getPss()).put("words",session.words).put("pace",session.pace)
            .put("durationMs",session.duration*100).put("transcript",session.transcript)
            .put("pauseTicks",JSONArray(session.events.filter{it.label=="Long pause"}.map{it.at}))
        save()
        Assert.assertTrue(session.words>0)
        val coach=Gemma(ctx)
        val high=AtomicLong(0)
        val peakThermal=AtomicLong(0)
        val probe=thread(isDaemon=true){
            try{
                while(!Thread.currentThread().isInterrupted){
                    high.set(maxOf(high.get(),Debug.getPss()))
                    peakThermal.set(maxOf(peakThermal.get(),thermal().toLong()))
                    Thread.sleep(300)
                }
            }catch(_:InterruptedException){}
        }
        try{
            runBlocking {
                repeat(4){ i->
                    val r=withTimeout(120000){coach.answer(coachingPrompt(session.topic,session.transcript))}
                    rows.put(JSONObject().put("run",i+1).put("backend",r.backend)
                        .put("initMs",r.loadMs).put("firstTextMs",r.firstTextMs)
                        .put("totalMs",r.totalMs)
                        .put("pssKiB",Debug.getPss()).put("batteryTenthsC",temp()).put("thermal",thermal())
                        .put("accepted",fidelityIssue(session.transcript,r.text)==null).put("text",r.text))
                    report.put("peakPssKiB",high.get()).put("peakThermal",peakThermal.get())
                    save()
                    Assert.assertTrue(r.text.isNotBlank())
                }
            }
        }finally{
            probe.interrupt()
            probe.join(1000)
            report.put("batteryEndTenthsC",temp()).put("peakThermal",peakThermal.get()).put("peakPssKiB",high.get())
            save()
            runBlocking{coach.release()}
        }
    }
}
