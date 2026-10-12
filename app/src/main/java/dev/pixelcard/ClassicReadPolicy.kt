package dev.pixelcard

object ClassicReadPolicy {
    fun validate(block: Int, key: ByteArray, authorized: Boolean) {
        require(authorized) { "请确认持卡及数据读取授权" }
        require(key.size == 6) { "密钥必须为 6 字节" }
        require(block in 1..63 && block % 4 != 3) { "仅允许 Classic 1K 普通数据块，排除厂商块与扇区尾块" }
    }

    fun parseKey(text: String): ByteArray {
        require(text.matches(Regex("[0-9a-fA-F]{12}"))) { "输入 12 位十六进制已知密钥" }
        return ByteArray(6) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
}

interface ClassicReadConnection {
    fun connect()
    fun authenticate(sector: Int, key: ByteArray, useKeyB: Boolean): Boolean
    fun read(block: Int): ByteArray
    fun close()
}

class ClassicAuthenticationRejected : IllegalStateException("认证被拒绝；未重试、未读取")

object ClassicReadOperation {
    fun read(connection: ClassicReadConnection, block: Int, key: ByteArray, useKeyB: Boolean, authorized: Boolean,
        isActive: () -> Boolean = { true }): ByteArray {
        try {
            ClassicReadPolicy.validate(block, key, authorized)
            check(isActive()) { "诊断已取消" }
            connection.connect()
            check(isActive()) { "诊断已取消" }
            if (!connection.authenticate(block / 4, key, useKeyB)) throw ClassicAuthenticationRejected()
            check(isActive()) { "诊断已取消" }
            val data = connection.read(block)
            if (!isActive() || data.size != 16) { data.fill(0); error("诊断取消或数据块长度异常") }
            return data
        } finally {
            key.fill(0)
            runCatching { connection.close() }
        }
    }
}
