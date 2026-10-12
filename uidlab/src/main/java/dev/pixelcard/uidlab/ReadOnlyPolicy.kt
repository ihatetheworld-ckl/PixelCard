package dev.pixelcard.uidlab

object ReadOnlyPolicy {
    private val allowed = mapOf(
        "android.nfc.NfcAdapter" to setOf("getNfcOemExtension"),
        "android.nfc.NfcOemExtension" to setOf("getRfDiscoverConfigurations", "getRoutingStatus", "isAutoChangeEnabled", "hasUserEnabledNfc"),
        "android.nfc.RoutingStatus" to setOf("getDefaultRoute", "getDefaultIsoDepRoute", "getDefaultOffHostRoute", "getDefaultFelicaRoute"),
        "android.nfc.RfDiscoverConfig" to setOf("getTechnologyMode", "getFrequency")
    )
    fun requireReadOnly(className: String, methodName: String, argumentCount: Int) {
        require(argumentCount == 0 && methodName in allowed[className].orEmpty()) { "Denied by read-only method allowlist" }
    }
}
