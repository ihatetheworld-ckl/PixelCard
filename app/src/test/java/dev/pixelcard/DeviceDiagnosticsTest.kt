package dev.pixelcard
import org.junit.Assert.*
import org.junit.Test
class DeviceDiagnosticsTest {
    @Test fun firmwareEvidenceIsLabeled() {
        val evidence = DeviceDiagnostics.controllerEvidence("STNFC_FW_BIN_NAME=\"/st54l_fw.bin\"")!!
        assertTrue(evidence.contains("ST54L")); assertTrue(evidence.contains("非芯片直接查询"))
    }
    @Test fun driverNameAloneDoesNotInventChip() { assertNull(DeviceDiagnostics.controllerEvidence("ST_NFC_DEV_NODE=\"/dev/st21nfc\"")) }
    @Test fun commentDoesNotConfirmChip() { assertNull(DeviceDiagnostics.controllerEvidence("# STNFC_FW_BIN_NAME=\"/st54l_fw.bin\"")) }
}
