package dev.pixelcard

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VaultStoreTest {
    @Test fun encryptedRoundTripTamperAndClear() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val store = VaultStore(ctx, "instrumentation-test")
        val record = CardRecord("test", "测试", "01020304", listOf("android.nfc.tech.NfcA"), "0400", 8, "疑似", 16, 1024, "测试数据", 1L)
        try {
            store.clear(); assertEquals(emptyList<CardRecord>(), store.load())
            store.save(listOf(record)); assertEquals(listOf(record), store.load())
            val file = java.io.File(ctx.noBackupFilesDir, "instrumentation-test.pcv")
            val first = file.readBytes()
            assertFalse(first.toString(Charsets.UTF_8).contains("01020304"))
            store.save(listOf(record)); assertFalse(first.contentEquals(file.readBytes()))
            val damaged = file.readBytes(); damaged[damaged.lastIndex] = (damaged.last().toInt() xor 1).toByte(); file.writeBytes(damaged)
            assertThrows(Exception::class.java) { store.load() }
            store.clear(); assertTrue(store.load().isEmpty())
        } finally { store.clear() }
    }
}
