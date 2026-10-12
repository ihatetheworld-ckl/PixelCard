package dev.pixelcard

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

object VaultCodec {
    fun encode(cards: List<CardRecord>): ByteArray = JSONArray().apply {
        cards.forEach { c -> put(JSONObject().apply {
            put("id", c.id); put("name", c.name); put("uid", c.uid)
            put("technologies", JSONArray(c.technologies)); put("atqa", c.atqa ?: JSONObject.NULL)
            put("sak", c.sak ?: JSONObject.NULL); put("type", c.type)
            put("sectors", c.sectors ?: JSONObject.NULL); put("capacity", c.capacity ?: JSONObject.NULL)
            put("evidence", c.evidence); put("scannedAt", c.scannedAt)
        }) }
    }.toString().toByteArray(Charsets.UTF_8)
    fun decode(data: ByteArray): List<CardRecord> {
        val array = JSONArray(data.toString(Charsets.UTF_8))
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            fun number(k: String) = if (o.isNull(k)) null else o.getInt(k)
            val t = o.getJSONArray("technologies")
            CardRecord(o.getString("id"), o.getString("name"), o.getString("uid"), List(t.length()) { t.getString(it) },
                if (o.isNull("atqa")) null else o.getString("atqa"), number("sak"), o.getString("type"),
                number("sectors"), number("capacity"), o.getString("evidence"), o.getLong("scannedAt"))
        }
    }
}

class VaultStore(context: Context, storageName: String = "vault") {
    init { require(storageName.matches(Regex("[a-z-]+"))) }
    private val file = AtomicFile(java.io.File(context.noBackupFilesDir, "$storageName.pcv"))
    private val alias = "pixelcard.$storageName.v1"
    private fun key(create: Boolean): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "加密密钥不存在；请清除本地数据后重新扫描" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).setKeySize(256).build())
        }.generateKey()
    }
    @Synchronized fun load(): List<CardRecord> {
        if (!file.baseFile.exists() && !java.io.File(file.baseFile.path + ".bak").exists()) return emptyList()
        return VaultCodec.decode(VaultCipher.decrypt(key(false), file.readFully()))
    }
    @Synchronized fun save(cards: List<CardRecord>) {
        val bytes = VaultCipher.encrypt(key(true), VaultCodec.encode(cards))
        val stream = file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) } catch (e: Exception) { file.failWrite(stream); throw e }
    }
    @Synchronized fun clear() {
        file.delete()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
    }
}
