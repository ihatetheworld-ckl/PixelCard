package dev.pixelcard

data class CardRecord(
    val id: String, val name: String, val uid: String, val technologies: List<String>,
    val atqa: String?, val sak: Int?, val type: String,
    val sectors: Int?, val capacity: Int?, val evidence: String, val scannedAt: Long
)

fun ByteArray.hex(): String = joinToString("") { "%02X".format(it.toInt() and 0xff) }

data class Classification(val type: String, val sectors: Int?, val capacity: Int?, val evidence: String)

object CardClassifier {
    fun classify(technologies: List<String>, sak: Int?, size: Int? = null, sectors: Int? = null): Classification {
        if ("android.nfc.tech.MifareClassic" in technologies) {
            return Classification(if (size == 1024) "MIFARE Classic 1K" else "MIFARE Classic", sectors, size, "Android MifareClassic 技术报告；不代表已读取扇区")
        }
        if ("android.nfc.tech.NfcA" in technologies && sak == 0x08) {
            return Classification("疑似 MIFARE Classic 1K", 16, 1024, "SAK 特征推测，容量为标称值；硬件未提供 MifareClassic，不能确认芯片或读取扇区")
        }
        return Classification(when {
            "android.nfc.tech.IsoDep" in technologies -> "ISO-DEP"
            "android.nfc.tech.MifareUltralight" in technologies -> "MIFARE Ultralight"
            "android.nfc.tech.NfcF" in technologies -> "NFC-F"
            "android.nfc.tech.NfcV" in technologies -> "NFC-V"
            "android.nfc.tech.NfcA" in technologies -> "ISO 14443-A"
            "android.nfc.tech.NfcB" in technologies -> "ISO 14443-B"
            else -> "未知 NFC 类型"
        }, null, null, "仅依据 Android 技术列表；不确认卡片用途")
    }
}

enum class EmulationStatus(val label: String) {
    UNCHECKED("未检测"), INCOMPATIBLE("硬件不兼容"), UID_ONLY("仅支持 UID"), TEST_HCE("支持测试用 HCE"), VERIFIED("已通过实际测试")
}
