package dev.pixelcard

/** Process-local, expiring foreground authorization. Never contains physical-card data. */
class ForegroundLease(private val nowMillis: () -> Long, private val durationMillis: Long = 120_000) {
    private var generation = 0L
    private var deadline: Long? = null
    @Synchronized fun start() { generation++; deadline = nowMillis() + durationMillis }
    @Synchronized fun stop() { generation++; deadline = null }
    @Synchronized fun current(): Long? = if (deadline?.let { nowMillis() < it } == true) generation else null
}

object TestHceSession {
    val lease = ForegroundLease({ System.nanoTime() / 1_000_000 })
}

class TestApduProtocol(private val lease: ForegroundLease) {
    companion object {
        // Proprietary, lab-only AID; not a payment AID and not a globally registered production ID.
        const val AID = "F0504958454C4341524401"
        val SELECT: ByteArray get() = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x0B) +
            byteArrayOf(0xF0.toByte(), 0x50, 0x49, 0x58, 0x45, 0x4C, 0x43, 0x41, 0x52, 0x44, 0x01)
    }
    private var selectedGeneration: Long? = null
    private fun status(a: Int, b: Int) = byteArrayOf(a.toByte(), b.toByte())
    @Synchronized fun reset() { selectedGeneration = null }
    @Synchronized fun process(command: ByteArray): ByteArray {
        val current = lease.current() ?: run { reset(); return status(0x69, 0x85) }
        if (selectedGeneration != current) reset()
        if (command.size < 4) return status(0x67, 0x00)
        if (command[0] == 0.toByte() && command[1] == 0xA4.toByte()) {
            reset()
            val valid = command.contentEquals(SELECT) || command.contentEquals(SELECT + byteArrayOf(0))
            if (!valid) return status(0x6A, 0x82)
            selectedGeneration = current
            return "PixelCard/1".toByteArray(Charsets.US_ASCII) + status(0x90, 0x00)
        }
        if (selectedGeneration != current) return status(0x69, 0x85)
        if (command[0] != 0x80.toByte()) return status(0x6E, 0x00)
        if (command[1] != 0x10.toByte()) return status(0x6D, 0x00)
        if (command[2] != 0.toByte() || command[3] != 0.toByte()) return status(0x6A, 0x86)
        if (command.size != 13 || command[4] != 8.toByte()) return status(0x67, 0x00)
        // Echo a reader-supplied test challenge. No UID, keys, balance or campus credential.
        return command.copyOfRange(5, 13) + status(0x90, 0x00)
    }
}
