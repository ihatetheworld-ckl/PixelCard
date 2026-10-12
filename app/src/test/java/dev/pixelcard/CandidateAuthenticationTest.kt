package dev.pixelcard

import org.junit.Assert.*
import org.junit.Test

class CandidateAuthenticationTest {
    private class Fake(val match: Int = -1, val lost: Boolean = false) : ClassicReadConnection {
        var calls = 0; var connects = 0; var closes = 0; var reads = 0; var sector = -1
        val received = mutableListOf<ByteArray>()
        override fun connect() { connects++ }
        override fun authenticate(sector: Int, key: ByteArray, useKeyB: Boolean): Boolean {
            this.sector = sector; assertFalse(useKeyB); received += key; calls++
            if (lost) throw java.io.IOException("lost tag")
            return calls == match
        }
        override fun read(block: Int): ByteArray { reads++; error("forbidden") }
        override fun close() { closes++ }
    }
    @Test fun stopsAtMatchWithoutReading() {
        val fake = Fake(match = 3); val counts = mutableListOf<Int>()
        assertEquals(CandidateResult(2, 3), CandidateAuthentication.run(fake, 0, true, progress = { n, _ -> counts += n }))
        assertEquals(listOf(1, 2, 3), counts); assertEquals(3, fake.calls); assertEquals(0, fake.reads)
        assertEquals(1, fake.closes); assertTrue(fake.received.all { key -> key.all { it == 0.toByte() } })
    }
    @Test fun exhaustedListDoesNotInventMatch() {
        val fake = Fake(); assertEquals(CandidateResult(null, 10), CandidateAuthentication.run(fake, 15, true))
        assertEquals(10, fake.calls); assertEquals(15, fake.sector); assertEquals(0, fake.reads)
    }
    @Test fun connectionLossAbortsWithoutRetry() {
        val fake = Fake(lost = true)
        assertTrue(runCatching { CandidateAuthentication.run(fake, 0, true) }.exceptionOrNull() is java.io.IOException)
        assertEquals(1, fake.calls); assertEquals(1, fake.closes); assertTrue(fake.received.single().all { it == 0.toByte() })
    }
    @Test fun cancellationStopsRemainingCandidates() {
        val fake = Fake()
        assertTrue(runCatching { CandidateAuthentication.run(fake, 0, true, isActive = { fake.calls < 2 }) }.exceptionOrNull() is CandidateSessionEnded)
        assertEquals(2, fake.calls); assertEquals(0, fake.reads)
    }
    @Test fun expiredClockStopsWithoutFalseSuccess() {
        val fake = Fake(match = 1)
        assertTrue(runCatching { CandidateAuthentication.run(fake, 0, true, clockMs = { if (fake.calls == 0) 0 else 20_000 }) }.exceptionOrNull() is CandidateSessionEnded)
        assertEquals(1, fake.calls); assertEquals(1, fake.closes)
    }
    @Test fun unauthorizedAndWrongSectorNeverConnect() {
        for ((sector, authorized) in listOf(0 to false, -1 to true, 16 to true)) {
            val fake = Fake(); assertTrue(runCatching { CandidateAuthentication.run(fake, sector, authorized) }.isFailure)
            assertEquals(0, fake.connects); assertEquals(0, fake.calls)
        }
    }
    @Test fun rejectsDuplicateOversizedAndMalformedLists() {
        for (keys in listOf(emptyList(), List(11) { "FFFFFFFFFFFF" }, listOf("GGFFFFFFFFFF"), listOf("FFFFFFFFFFFF", "FFFFFFFFFFFF"))) {
            val fake = Fake(); assertTrue(runCatching { CandidateAuthentication.run(fake, 0, true, candidates = keys) }.isFailure)
            assertEquals(0, fake.calls); assertEquals(0, fake.connects)
        }
    }
}
