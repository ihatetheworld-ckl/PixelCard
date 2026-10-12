package dev.pixelcard

import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import java.util.UUID

object NfcReader {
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
