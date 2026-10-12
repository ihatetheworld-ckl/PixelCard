package dev.pixelcard

import org.junit.Assert.*
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator

class VaultCipherTest {
    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    @Test fun roundTripAndRandomNonce() {
        val key = key(); val plain = "校园卡 UID 0080FF01".toByteArray()
        val first = VaultCipher.encrypt(key, plain); val second = VaultCipher.encrypt(key, plain)
        assertArrayEquals(plain, VaultCipher.decrypt(key, first))
        assertFalse(first.contentEquals(second))
        assertFalse(first.toString(Charsets.UTF_8).contains("0080FF01"))
    }
    @Test fun emptyRoundTrip() { val key = key(); assertArrayEquals(byteArrayOf(), VaultCipher.decrypt(key, VaultCipher.encrypt(key, byteArrayOf()))) }
    @Test fun tamperRejected() {
        val key = key(); val data = VaultCipher.encrypt(key, "private".toByteArray())
        data[data.lastIndex] = (data.last().toInt() xor 1).toByte()
        assertThrows(AEADBadTagException::class.java) { VaultCipher.decrypt(key, data) }
    }
    @Test fun wrongKeyRejected() {
        val data = VaultCipher.encrypt(key(), "private".toByteArray())
        assertThrows(AEADBadTagException::class.java) { VaultCipher.decrypt(key(), data) }
    }
    @Test fun nonceTamperRejected() {
        val key = key(); val data = VaultCipher.encrypt(key, "private".toByteArray()); data[1] = (data[1].toInt() xor 1).toByte()
        assertThrows(AEADBadTagException::class.java) { VaultCipher.decrypt(key, data) }
    }
    @Test fun unknownVersionRejected() {
        val key = key(); val data = VaultCipher.encrypt(key, byteArrayOf()); data[0] = 2
        assertThrows(IllegalArgumentException::class.java) { VaultCipher.decrypt(key, data) }
    }
    @Test fun truncatedEnvelopeRejected() {
        val key = key()
        assertThrows(IllegalArgumentException::class.java) { VaultCipher.decrypt(key, byteArrayOf(1, 0, 1)) }
    }
}
