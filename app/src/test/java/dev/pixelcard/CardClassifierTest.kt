package dev.pixelcard

import org.junit.Assert.*
import org.junit.Test

class CardClassifierTest {
    @Test fun unsignedUidKeepsZerosAndOrder() { assertEquals("0080FF01", byteArrayOf(0, -128, -1, 1).hex()) }
    @Test fun confirmsClassicOnlyWhenTechnologyReported() {
        val c = CardClassifier.classify(listOf("android.nfc.tech.MifareClassic"), 8, 1024, 16)
        assertEquals("MIFARE Classic 1K", c.type); assertEquals(16, c.sectors)
    }
    @Test fun sakHeuristicIsNotConfirmation() {
        val c = CardClassifier.classify(listOf("android.nfc.tech.NfcA"), 8)
        assertTrue(c.type.startsWith("疑似")); assertTrue(c.evidence.contains("标称"))
    }
    @Test fun sakWithoutNfcAIsNotClassic() { assertEquals("未知 NFC 类型", CardClassifier.classify(emptyList(), 8).type) }
    @Test fun isoDepDoesNotImplyClassic() { assertEquals("ISO-DEP", CardClassifier.classify(listOf("android.nfc.tech.IsoDep"), 32).type) }
    @Test fun unknownDoesNotInventCapacity() { assertNull(CardClassifier.classify(emptyList(), null).capacity) }
    @Test fun allRequiredStatusesPresent() { assertEquals(5, EmulationStatus.entries.size) }
}
