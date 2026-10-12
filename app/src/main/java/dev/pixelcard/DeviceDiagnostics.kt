package dev.pixelcard

object DeviceDiagnostics {
    fun controllerEvidence(config: String): String? {
        val firmware = Regex("(?m)^STNFC_FW_BIN_NAME\\s*=\\s*\"([^\"]+)\"").find(config)?.groupValues?.get(1)
        return when (firmware) {
            "/st54l_fw.bin" -> "STMicroelectronics ST54L 系列（厂商固件配置证据，非芯片直接查询）"
            else -> null
        }
    }
    fun controller(): String = try {
        controllerEvidence(java.io.File("/vendor/etc/libnfc-hal-st.conf").readText())
            ?: "未确认；厂商配置不足以确定型号"
    } catch (e: Exception) { "未确认；应用无法读取厂商配置，可用只读 ADB 核验" }
}
