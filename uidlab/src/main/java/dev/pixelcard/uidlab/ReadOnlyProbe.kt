package dev.pixelcard.uidlab

import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.InvocationTargetException

object ReadOnlyProbe {
    const val REPORT_NAME = "readonly-report.json"
    private fun invokeReadOnly(target: Any, className: String, name: String): Any? {
        ReadOnlyPolicy.requireReadOnly(className, name, 0)
        return Class.forName(className).getMethod(name).invoke(target)
    }
    private fun error(e: Exception): String {
        val root = if (e is InvocationTargetException) e.targetException else e
        // Do not dump arbitrary system exception text or private credentials.
        return root.javaClass.simpleName
    }
    private fun probe(name: String, body: () -> Any?): JSONObject = try {
        JSONObject().put("probe", name).put("ok", true).put("value", body() ?: JSONObject.NULL)
    } catch (e: Exception) { JSONObject().put("probe", name).put("ok", false).put("error", error(e)) }

    fun run(context: Context): JSONObject {
        val permission = context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED
        val adapter = NfcAdapter.getDefaultAdapter(context)
        val result = JSONObject().put("mode", "read-only: no NFC setters, emulation calls, raw NCI or Binder calls")
            .put("model", Build.MODEL).put("api", Build.VERSION.SDK_INT).put("buildId", Build.ID)
            .put("writeSecureSettingsGranted", permission).put("nfcEnabled", adapter?.isEnabled ?: false)
            .put("completeControllerBaselineAvailable", false).put("uidEmissionTested", false)
        val candidates = JSONArray()
        result.put("candidateSignatures", candidates)
        try {
            // Observe signatures only. Never obtain invocation access to the mutation method.
            Class.forName("android.nfc.NfcOemExtension").methods.filter { it.name == "emulateNfcTechnologyATag" }
                .forEach { candidates.put(it.name + "(" + it.parameterTypes.joinToString(",") { p -> p.name } + "):" + it.returnType.name) }
        } catch (e: Exception) { result.put("candidateLookupError", error(e)) }
        val reads = JSONArray(); result.put("reads", reads)
        if (adapter != null) {
            reads.put(probe("getNfcOemExtension") {
                val oem = invokeReadOnly(adapter, "android.nfc.NfcAdapter", "getNfcOemExtension")
                    ?: error("OEM accessor returned null")
                for (name in listOf("getRfDiscoverConfigurations", "getRoutingStatus", "isAutoChangeEnabled", "hasUserEnabledNfc")) {
                    reads.put(probe(name) {
                        // Before grant/revocation: do not call protected getters.
                        check(permission) { "Privilege absent" }
                        val value = invokeReadOnly(oem, "android.nfc.NfcOemExtension", name)
                        when (name) {
                            "getRoutingStatus" -> JSONObject().apply {
                                if (value != null) for (getter in listOf("getDefaultRoute", "getDefaultIsoDepRoute", "getDefaultOffHostRoute", "getDefaultFelicaRoute")) {
                                    put(getter, probe(getter) { invokeReadOnly(value, "android.nfc.RoutingStatus", getter) })
                                }
                            }
                            "getRfDiscoverConfigurations" -> JSONArray().apply {
                                (value as? List<*>)?.take(32)?.forEach { item ->
                                    when (item) {
                                        is Int, is Long, is Boolean, is String -> put(item)
                                        is ByteArray -> put(item.joinToString("") { "%02X".format(it.toInt() and 255) })
                                        else -> if (item?.javaClass?.name == "android.nfc.RfDiscoverConfig") {
                                            put(JSONObject().apply {
                                                for (getter in listOf("getTechnologyMode", "getFrequency")) {
                                                    put(getter, probe(getter) { invokeReadOnly(item, "android.nfc.RfDiscoverConfig", getter) })
                                                }
                                            })
                                        } else put(JSONObject().put("type", item?.javaClass?.name ?: "null"))
                                    }
                                }
                            }
                            else -> value
                        }
                    })
                }
                "accessor available; not a UID emission test"
            })
        }
        java.io.File(context.noBackupFilesDir, REPORT_NAME).writeText(result.toString(2))
        return result
    }
}
