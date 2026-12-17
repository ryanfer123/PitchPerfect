package com.honeypotato.pitchperfect

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FidelityRefinementTest {
    @Test fun separatesCompletedWorkFromFutureWork() {
        val speech = "we built a prototype we plan to launch it"
        assertNotNull(fidelityIssue(speech, "We built a prototype. We launched it."))
        assertNull(fidelityIssue(speech, "We built a prototype. We will launch it."))
        assertNull(fidelityIssue("we want to build an app", "We have not yet built an app."))
        assertNotNull(fidelityIssue("we want to make an app", "An app was built."))
    }

    @Test fun catchesDroppedOrAddedNegationOnTheSameAction() {
        assertNotNull(fidelityIssue("we haven't decided the fee", "We decided the fee."))
        assertNotNull(fidelityIssue("we tested it", "We didn’t test it."))
        assertNotNull(fidelityIssue("we did not find any errors", "We found errors."))
        assertNull(fidelityIssue("we have not decided the fee", "We haven’t yet decided the fee."))
    }

    @Test fun detectsSwappedOwnershipEvenWhenIStillAppears() {
        val speech = "i collected the samples our team tested them"
        assertNotNull(fidelityIssue(speech, "We collected the samples. I tested them."))
        assertNull(fidelityIssue(speech, "I collected the samples. We tested them."))
    }

    @Test fun avoidsJudgingAnAmbiguousActionOrTheClosingQuestion() {
        assertNull(fidelityIssue("we tested it we did not test it outdoors",
            "We tested it indoors. We did not test it outdoors."))
        assertNull(fidelityIssue("we have not launched", "We haven’t launched.\n\nWho launched first?"))
    }

    @Test fun digitChecksCountRepeatsWithoutRequiringAnOrder() {
        val speech = "we tested 4 samples on day 2 and 4 on day 3"
        assertNotNull(fidelityIssue(speech, "We tested 4 samples on days 2 and 3."))
        assertNull(fidelityIssue(speech, "On day 2 we tested 4 samples. On day 3 we tested 4."))
    }
}
