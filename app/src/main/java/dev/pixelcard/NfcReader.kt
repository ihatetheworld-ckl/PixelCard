package dev.pixelcard

import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import java.util.UUID

object NfcReader {
    fun checkPublicCandidates(tag: Tag, expectedUid: String, sector: Int, isActive: () -> Boolean,
        onConnection: (ClassicReadConnection) -> Unit, progress: (Int, Int) -> Unit): CandidateResult {
        require(expectedUid.isNotEmpty() && tag.id.hex() == expectedUid) { "贴卡与所选卡片不一致" }
        val classic = MifareClassic.get(tag) ?: error("设备未提供 Classic 读取能力")
        require(classic.size == 1024) { "仅支持 Classic 1K" }
        val connection = object : ClassicReadConnection {
            override fun connect() { classic.connect(); classic.timeout = 1500 }
            override fun authenticate(sector: Int, key: ByteArray, useKeyB: Boolean) = classic.authenticateSectorWithKeyA(sector, key)
            override fun read(block: Int): ByteArray = error("公开候选测试不读取数据块")
            override fun close() = classic.close()
        }
        onConnection(connection)
        return CandidateAuthentication.run(connection, sector, authorized = true, isActive = isActive, progress = progress)
    }
    fun readAuthorizedBlock(tag: Tag, expectedUid: String, block: Int, key: ByteArray, useKeyB: Boolean,
        isActive: () -> Boolean, onConnection: (ClassicReadConnection) -> Unit): ByteArray {
        try {
            require(expectedUid.isNotEmpty() && tag.id.hex() == expectedUid) { "贴卡与所选卡片不一致；未认证" }
            val classic = MifareClassic.get(tag) ?: error("设备未提供 MifareClassic 读取能力")
            require(classic.size == 1024) { "本诊断仅支持 Classic 1K" }
            val connection = object : ClassicReadConnection {
                override fun connect() = classic.connect()
                override fun authenticate(sector: Int, key: ByteArray, useKeyB: Boolean): Boolean =
                    if (useKeyB) classic.authenticateSectorWithKeyB(sector, key) else classic.authenticateSectorWithKeyA(sector, key)
                override fun read(block: Int): ByteArray = classic.readBlock(block)
                override fun close() = classic.close()
            }
            onConnection(connection)
            return ClassicReadOperation.read(connection, block, key, useKeyB, authorized = true, isActive = isActive)
        } finally { key.fill(0) }
    }
    // No connect/authenticate/transceive: metadata only, never keys or protected content.
    fun inspect(tag: Tag): CardRecord {
        val techs = tag.techList.toList()
        val a = NfcA.get(tag)
        val classic = MifareClassic.get(tag)
        val sak = a?.sak?.toInt()?.and(0xff)
        val kind = CardClassifier.classify(techs, sak, classic?.size, classic?.sectorCount)
        return CardRecord(UUID.randomUUID().toString(), "我的 NFC 卡", tag.id.hex(), techs,
            a?.atqa?.hex(), sak, kind.type, kind.sectors, kind.capacity, kind.evidence, System.currentTimeMillis())
    }
}
