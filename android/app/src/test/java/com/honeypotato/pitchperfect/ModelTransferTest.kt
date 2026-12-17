package com.honeypotato.pitchperfect
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ModelTransferTest {
    @Test fun rejectUnverifiedResume() {
        assertTrue(checkRange(206,"bytes 3-6/7",3,4,7))
        assertFalse(checkRange(200,null,3,7,7))
        assertFalse(checkRange(206,"bytes 0-6/7",3,7,7))
        assertFalse(checkRange(206,"bytes 3-6/7",3,2,7))
    }

    @Test fun checkBeforeInstall() = runBlocking {
        val dir = kotlin.io.path.createTempDirectory("transfer").toFile()
        try {
            val part=File(dir,"download")
            val model=File(dir,"target")
            part.writeText("spe")
            appendModel("aker".byteInputStream(),part,7){}
            assertEquals("speaker",part.readText())
            val sha=MessageDigest.getInstance("SHA-256").digest("speaker".toByteArray()).joinToString(""){"%02x".format(it)}
            verifyModel(part,model,7,sha)
            assertEquals("speaker",model.readText())
            part.writeText("broken!")
            val error=runCatching {verifyModel(part,model,7,sha)}.exceptionOrNull()
            assertTrue(error is SetupException && error.reason==SetupProblem.Integrity)
            assertFalse(part.exists())
            assertEquals("speaker",model.readText())
        } finally {dir.deleteRecursively()}
        Unit
    }
}
