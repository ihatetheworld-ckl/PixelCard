package dev.pixelcard

/** Fixed public defaults/test patterns; source and limitations in PUBLIC_KEY_TESTING.md. */
object PublicKeyCandidates {
    val keys: List<String> = listOf(
        "FFFFFFFFFFFF", "000000000000", "A0A1A2A3A4A5", "D3F7D3F7D3F7",
        "B0B1B2B3B4B5", "C0C1C2C3C4C5", "D0D1D2D3D4D5", "AABBCCDDEEFF",
        "010203040506", "123456789ABC"
    )
}

data class CandidateResult(val matchedIndex: Int?, val attempts: Int)
class CandidateSessionEnded : IllegalStateException("会话取消或达到 20 秒测试期限")

object CandidateAuthentication {
    fun run(connection: ClassicReadConnection, sector: Int, authorized: Boolean,
        candidates: List<String> = PublicKeyCandidates.keys,
        isActive: () -> Boolean = { true },
        clockMs: () -> Long = { System.nanoTime() / 1_000_000 },
        progress: (Int, Int) -> Unit = { _, _ -> }): CandidateResult {
        try {
            require(authorized) { "请确认密钥测试授权" }
            require(sector in 0..15) { "仅支持 Classic 1K 扇区" }
            require(candidates.isNotEmpty() && candidates.size <= 10 && candidates.distinct().size == candidates.size)
            require(candidates.all { it.matches(Regex("[0-9A-F]{12}")) })
            val start = clockMs()
            fun checkSession() { if (!isActive() || clockMs() - start >= 20_000) throw CandidateSessionEnded() }
            checkSession()
            connection.connect()
            for ((index, candidate) in candidates.withIndex()) {
                checkSession()
                val key = ClassicReadPolicy.parseKey(candidate)
                val matched = try { connection.authenticate(sector, key, false) } finally { key.fill(0) }
                checkSession()
                progress(index + 1, candidates.size)
                if (matched) return CandidateResult(index, index + 1)
            }
            return CandidateResult(null, candidates.size)
        } finally { runCatching { connection.close() } }
    }
}
