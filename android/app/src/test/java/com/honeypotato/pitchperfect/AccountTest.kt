package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class AccountTest {
    @Test fun retryAndVerificationMessages() {
        assertTrue(accountMessage(429, null, true).contains("Wait"))
        assertTrue(accountMessage(400, "email_not_confirmed", false).contains("Confirm"))
        assertTrue(accountMessage(400, "invalid_credentials", false).contains("password"))
    }

    @Test fun noRawErrorDetails() {
        val unknown = "an unrecognised error with private details"
        assertFalse(accountMessage(500, unknown, false).contains(unknown))
        assertTrue(accountMessage(403, "email_address_not_authorized", true).contains("guest"))
    }
}
