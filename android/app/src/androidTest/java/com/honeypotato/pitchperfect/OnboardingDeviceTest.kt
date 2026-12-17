package com.honeypotato.pitchperfect

import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.test.core.app.ActivityScenario
import org.junit.Test

/** Exercise the real intro without changing the current account, goals or drills. */
class OnboardingDeviceTest: SheetDeviceTestBase() {
    @Test fun welcomeAndSetup() {
        val context = inst.targetContext
        val mode = context.getSharedPreferences("practice",0).getString("goal","Viva")
        val example = when (mode) {
            "Interview" -> "I led our college fest."
            "Pitch" -> "Our app helps students share auto rides."
            else -> "We surveyed 40 students at our college."
        }
        val account = Account(context, "intro-test", "intro-test-training", "intro-test-key") {
            error("This test should never call an account endpoint")
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme(colorScheme=if(night)darkColorScheme(primary=gold,onSurface=cream)
                       else lightColorScheme(primary=ink,onSurface=ink)){
                        Surface(color=paper,contentColor=ink) { Welcome(true,account){} }
                    }
                }
            }
            tab("Hi, I’m Pip!")
            SystemClock.sleep(650)
            capture("welcome")
            press("Next")
            tab("What trips you up?")
            capture("goals")
            press("Next")
            tab(example)
            SystemClock.sleep(350)
            press(example)
            tab("Practise aloud")
            capture("choice")
            press("Next")
            tab("Set up your coach")
            tab("Ready for your first take.")
            capture("models")
            press("Continue")
            tab("Email address")
            capture("signin")
            press("Create an account")
            tab("Create account")
            capture("signup")
        }
    }
}
