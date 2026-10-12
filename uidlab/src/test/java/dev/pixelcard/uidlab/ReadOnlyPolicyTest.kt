package dev.pixelcard.uidlab

import org.junit.Assert.assertThrows
import org.junit.Test

class ReadOnlyPolicyTest {
    @Test fun permitsOnlyAuditedGetters() {
        ReadOnlyPolicy.requireReadOnly("android.nfc.NfcAdapter", "getNfcOemExtension", 0)
        ReadOnlyPolicy.requireReadOnly("android.nfc.NfcOemExtension", "getRoutingStatus", 0)
        ReadOnlyPolicy.requireReadOnly("android.nfc.RfDiscoverConfig", "getTechnologyMode", 0)
        ReadOnlyPolicy.requireReadOnly("android.nfc.RfDiscoverConfig", "getFrequency", 0)
    }
    @Test fun deniesEmulationRegardlessOfArguments() {
        assertThrows(IllegalArgumentException::class.java) { ReadOnlyPolicy.requireReadOnly("android.nfc.NfcOemExtension", "emulateNfcTechnologyATag", 0) }
        assertThrows(IllegalArgumentException::class.java) { ReadOnlyPolicy.requireReadOnly("android.nfc.NfcOemExtension", "emulateNfcTechnologyATag", 7) }
    }
    @Test fun deniesRawCommandsAndRoutingWrites() {
        for (name in listOf("sendVendorNciMessage", "overwriteRoutingTable", "setAutoChangeEnabled", "pausePolling", "resumePolling", "triggerInitialization")) {
            assertThrows(IllegalArgumentException::class.java) { ReadOnlyPolicy.requireReadOnly("android.nfc.NfcOemExtension", name, 0) }
        }
    }
    @Test fun deniesUnexpectedClassOrOverload() {
        assertThrows(IllegalArgumentException::class.java) { ReadOnlyPolicy.requireReadOnly("android.nfc.INfcAdapter", "getRoutingStatus", 0) }
        assertThrows(IllegalArgumentException::class.java) { ReadOnlyPolicy.requireReadOnly("android.nfc.NfcOemExtension", "getRoutingStatus", 1) }
    }
}
