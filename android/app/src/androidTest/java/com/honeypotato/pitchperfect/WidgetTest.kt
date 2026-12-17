package com.honeypotato.pitchperfect

import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class WidgetTest {
    @Test fun renderWithoutPinning(){
        val runner=InstrumentationRegistry.getInstrumentation()
        val ctx=runner.targetContext
        runner.runOnMainSync{
            val root=WarmupWidget().content(ctx).apply(ctx,FrameLayout(ctx))
            assertTrue(root.findViewById<TextView>(R.id.weekly_progress).text.contains("rounds",true))
            assertTrue(root.findViewById<TextView>(R.id.drill_title).text.isNotBlank())
            assertTrue(root.findViewById<android.view.View>(R.id.open_drills).hasOnClickListeners())
        }
    }
}
