package dev.pixelcard

import org.junit.Assert.*
import org.junit.Test

class ClassicReadOperationTest {
    private class Fake(private val accepted: Boolean = true, private val readError: Boolean = false) : ClassicReadConnection {
        var connects = 0; var authentications = 0; var reads = 0; var closes = 0
        var sector = -1; var keyB = false
        override fun connect() { connects++ }
        override fun authenticate(sector: Int, key: ByteArray, useKeyB: Boolean): Boolean {
            authentications++; this.sector = sector; keyB = useKeyB; return accepted
        }
        override fun read(block: Int): ByteArray { reads++; if (readError) error("lost tag"); return ByteArray(16) }
        override fun close() { closes++ }
    }
    @Test fun readsExactlyOnceWithKeyBAndCloses() {
        val fake = Fake(); val key = ByteArray(6) { 7 }
        assertEquals(16, ClassicReadOperation.read(fake, 62, key, true, true).size)
        assertEquals(15, fake.sector); assertTrue(fake.keyB)
        assertEquals(1, fake.authentications); assertEquals(1, fake.reads); assertEquals(1, fake.closes)
        assertTrue(key.all { it == 0.toByte() })
    }
    @Test fun authenticationFailureNeverRetriesOrReads() {
        val fake = Fake(accepted = false); val key = ByteArray(6) { 7 }
        assertTrue(runCatching { ClassicReadOperation.read(fake, 4, key, false, true) }.exceptionOrNull() is ClassicAuthenticationRejected)
        assertEquals(1, fake.authentications); assertEquals(0, fake.reads); assertEquals(1, fake.closes)
        assertTrue(key.all { it == 0.toByte() })
    }
    @Test fun prohibitedBlocksNeverConnect() {
        for (block in listOf(-1, 0, 3, 7, 63, 64)) {
            val fake = Fake(); val key = ByteArray(6) { 7 }
            assertTrue(runCatching { ClassicReadOperation.read(fake, block, key, false, true) }.isFailure)
            assertEquals(0, fake.connects); assertTrue(key.all { it == 0.toByte() })
        }
    }
    @Test fun missingAuthorizationNeverConnects() {
        val fake = Fake()
        assertTrue(runCatching { ClassicReadOperation.read(fake, 1, ByteArray(6), false, false) }.isFailure)
        assertEquals(0, fake.connects)
    }
    @Test fun tagLossClosesAndClearsKey() {
        val fake = Fake(readError = true); val key = ByteArray(6) { 7 }
        assertTrue(runCatching { ClassicReadOperation.read(fake, 1, key, false, true) }.isFailure)
        assertEquals(1, fake.closes); assertTrue(key.all { it == 0.toByte() })
    }
    @Test fun cancelledSessionNeverAuthenticates() {
        val fake = Fake(); var checks = 0
        assertTrue(runCatching { ClassicReadOperation.read(fake, 1, ByteArray(6), false, true) { ++checks < 2 } }.isFailure)
        assertEquals(1, fake.connects); assertEquals(0, fake.authentications); assertEquals(1, fake.closes)
    }
    @Test fun cancellationAfterAuthenticationNeverReads() {
        val fake = Fake(); var checks = 0
        assertTrue(runCatching { ClassicReadOperation.read(fake, 1, ByteArray(6), false, true) { ++checks < 3 } }.isFailure)
        assertEquals(1, fake.authentications); assertEquals(0, fake.reads)
    }
    @Test fun rejectsMalformedKeysAndAcceptsExactHex() {
        for (text in listOf("", "FFFFFFFFFF", "FFFFFFFFFFFF00", "GGFFFFFFFFFF", " FF FF FF FF FF FF")) {
            assertTrue(runCatching { ClassicReadPolicy.parseKey(text) }.isFailure)
        }
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6), ClassicReadPolicy.parseKey("010203040506"))
    }
}
