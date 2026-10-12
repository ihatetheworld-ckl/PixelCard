package dev.pixelcard.uidlab

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProbeTest {
    @Test fun collectsReadOnlyReport() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val report = ReadOnlyProbe.run(context)
        assertFalse(report.getBoolean("uidEmissionTested"))
        assertFalse(report.getBoolean("completeControllerBaselineAvailable"))
        assertTrue(java.io.File(context.noBackupFilesDir, ReadOnlyProbe.REPORT_NAME).exists())
        assertTrue(report.getString("mode").contains("no NFC setters"))
    }
}
