package dev.pixelcard

import org.junit.Assert.*
import org.junit.Test

class TestApduProtocolTest {
    private var time = 0L
    private val lease = ForegroundLease({ time })
    private val protocol = TestApduProtocol(lease)
    private val echo = byteArrayOf(0x80.toByte(), 0x10, 0, 0, 8, 1, 2, 3, 4, 5, 6, 7, 8)
    private fun response(hex: String, command: ByteArray) = assertEquals(hex, protocol.process(command).hex())
    @Test fun inactiveRejectsSelect() { response("6985", TestApduProtocol.SELECT) }
    @Test fun selectThenChallenge() { lease.start(); assertEquals("506978656C436172642F319000", protocol.process(TestApduProtocol.SELECT).hex()); response("01020304050607089000", echo) }
    @Test fun selectWithLe() { lease.start(); assertEquals("506978656C436172642F319000", protocol.process(TestApduProtocol.SELECT + byteArrayOf(0)).hex()) }
    @Test fun requiresSelection() { lease.start(); response("6985", echo) }
    @Test fun stopRejectsAll() { lease.start(); protocol.process(TestApduProtocol.SELECT); lease.stop(); response("6985", echo) }
    @Test fun expiresAtDeadline() { lease.start(); protocol.process(TestApduProtocol.SELECT); time = 120000; response("6985", echo) }
    @Test fun newLeaseRequiresNewSelection() { lease.start(); protocol.process(TestApduProtocol.SELECT); lease.start(); response("6985", echo) }
    @Test fun deactivationRequiresSelection() { lease.start(); protocol.process(TestApduProtocol.SELECT); protocol.reset(); response("6985", echo) }
    @Test fun rejectsWrongAidAndClearsSelection() { lease.start(); protocol.process(TestApduProtocol.SELECT); val wrong = TestApduProtocol.SELECT; wrong[wrong.lastIndex] = 2; response("6A82", wrong); response("6985", echo) }
    @Test fun rejectsTruncatedCommand() { lease.start(); response("6700", byteArrayOf(0, 1)) }
    @Test fun rejectsOtherClass() { lease.start(); protocol.process(TestApduProtocol.SELECT); response("6E00", byteArrayOf(0, 0x10, 0, 0)) }
    @Test fun rejectsOtherInstruction() { lease.start(); protocol.process(TestApduProtocol.SELECT); response("6D00", byteArrayOf(0x80.toByte(), 0x11, 0, 0)) }
    @Test fun rejectsParameters() { lease.start(); protocol.process(TestApduProtocol.SELECT); response("6A86", echo.copyOf().also { it[2] = 1 }) }
    @Test fun rejectsWrongLength() { lease.start(); protocol.process(TestApduProtocol.SELECT); response("6700", echo.copyOfRange(0, 12)) }
}
