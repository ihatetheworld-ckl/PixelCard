package dev.pixelcard

import android.nfc.cardemulation.HostApduService
import android.os.Bundle

class TestApduService : HostApduService() {
    private val protocol = TestApduProtocol(TestHceSession.lease)
    override fun processCommandApdu(commandApdu: ByteArray, extras: Bundle?): ByteArray = protocol.process(commandApdu)
    override fun onDeactivated(reason: Int) { protocol.reset() }
}
