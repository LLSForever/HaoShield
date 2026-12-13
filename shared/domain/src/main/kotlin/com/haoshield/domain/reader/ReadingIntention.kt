package com.haoshield.domain.reader

/**
 * Whether the intention someone sets for their protected time is reading the books, so the
 * session can open the reader for them. Matches whole words in English ("read", "reading",
 * "Fa study", "study the Fa", "Zhuan Falun") and the usual Chinese phrases (学法, 读书, 看书, 读法,
 * 转法轮). Words that only contain "read", like "ready" or "bread", don't count.
 */
object ReadingIntention {
    private val english = listOf(
        Regex("""\bread(ing|s)?\b"""),
        Regex("""\bfa[\s-]*stud(y|ying|ies)\b"""),
        Regex("""\bstud(y|ying)\s+(the\s+)?fa\b"""),
        Regex("""\bzhuan\s*falun\b"""),
    )

    private val chinese = listOf("学法", "读书", "看书", "读法", "转法轮", "轉法輪", "學法", "讀書")

    fun matches(intention: String): Boolean {
        val text = intention.lowercase()
        return chinese.any { it in text } || english.any { it.containsMatchIn(text) }
    }
}
