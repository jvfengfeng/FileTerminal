package me.zhanghai.android.files.library

import java.util.Locale

/** 回收站条目的纯逻辑：元数据序列化、30 天过期判定、恢复重名自动编号（不做 IO，不依赖 Android）。 */
object TrashRules {

    const val RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1000L

    data class Entry(
        val id: String,
        val name: String,
        val originalPath: String,
        val deletedAt: Long,
        val size: Long,
        val isDirectory: Boolean
    ) {
        val dirName: String get() = deletedAt.toString() + "-" + id
    }

    /** 过期判定（恰满 30 天算过期，与保险箱 VaultTrash.isExpired 同口径）：deletedAt<=0（孤儿元数据）算过期可清理；
     *  时钟回拨（now<deletedAt）不算过期，避免误清未来条目。 */
    fun isExpired(deletedAt: Long, nowMs: Long): Boolean {
        if (deletedAt <= 0L) return true
        if (nowMs < deletedAt) return false
        return nowMs - deletedAt >= RETENTION_MS
    }

    fun partitionExpired(entries: List<Entry>, nowMs: Long): Pair<List<Entry>, List<Entry>> {
        val keep = ArrayList<Entry>()
        val expired = ArrayList<Entry>()
        for (e in entries) {
            if (isExpired(e.deletedAt, nowMs)) expired.add(e) else keep.add(e)
        }
        return Pair(keep, expired)
    }

    fun restoreTargetName(originalName: String, occupied: Set<String>): String {
        val safe = if (originalName.isBlank()) "unnamed" else originalName
        if (safe !in occupied) return safe
        val dot = safe.lastIndexOf('.')
        val base = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        var n = 1
        while (true) {
            val cand = base + " (" + n + ")" + ext
            if (cand !in occupied) return cand
            n++
        }
    }

    /** 回收站条目是否“完整可用”（第 93 批）：有 payload 且大小已登记完整时才可恢复/计入总数。
     *  纯判定：purge/list 若 payload 缺失应删条目而非留孤儿元数据。
     *  注意 payloadExists 由调用方查文件系统传入，本函数不做 IO。 */
    fun isUsable(entry: Entry, payloadExists: Boolean, payloadIsDirectory: Boolean): Boolean {
        if (!payloadExists) return false
        if (entry.isDirectory != payloadIsDirectory) return false
        return true
    }

    fun escapeJson(value: String): String {
        val bs = 92.toChar()
        val sb = StringBuilder(value.length + 8)
        for (c in value) {
            when (c) {
                '"' -> { sb.append(bs); sb.append('"') }
                bs -> { sb.append(bs); sb.append(bs) }
                '\n' -> { sb.append(bs); sb.append('n') }
                '\r' -> { sb.append(bs); sb.append('r') }
                '\t' -> { sb.append(bs); sb.append('t') }
                '\b' -> { sb.append(bs); sb.append('b') }
                12.toChar() -> { sb.append(bs); sb.append('f') }
                else -> {
                    if (c.code < 0x20) sb.append(String.format(Locale.ROOT, "\\u%04x", c.code))
                    else sb.append(c)
                }
            }
        }
        return sb.toString()
    }

    fun toJson(e: Entry): String =
        "{\"id\":\"" + escapeJson(e.id) +
            "\",\"name\":\"" + escapeJson(e.name) +
            "\",\"originalPath\":\"" + escapeJson(e.originalPath) +
            "\",\"deletedAt\":" + e.deletedAt.toString() +
            ",\"size\":" + e.size.coerceAtLeast(0L).toString() +
            ",\"isDirectory\":" + e.isDirectory.toString() + "}"

    fun parseJson(text: String?): Entry? {
        if (text.isNullOrBlank()) return null
        val raw = JsonLite(text) ?: return null
        val id = raw.str("id")?.trim().orEmpty()
        if (id.isEmpty()) return null
        val originalPath = raw.str("originalPath")?.orEmpty().orEmpty()
        if (originalPath.isBlank()) return null
        val nameRaw = raw.str("name")?.orEmpty().orEmpty()
        val name = if (nameRaw.isBlank()) {
            val trimmed = originalPath.trimEnd('/')
            val tail = if (trimmed.contains('/')) trimmed.substringAfterLast('/') else trimmed
            if (tail.isBlank() || tail == "." || tail == "..") return null else tail
        } else nameRaw
        val deletedAt = raw.num("deletedAt") ?: 0L
        val size = (raw.num("size") ?: 0L).coerceAtLeast(0L)
        val isDir = raw.bool("isDirectory") ?: false
        return Entry(id = id, name = name, originalPath = originalPath, deletedAt = deletedAt, size = size, isDirectory = isDir)
    }

    private class JsonLite(private val s: String) {
        private var i = 0
        private val bs = 92.toChar()
        private val len get() = s.length
        private fun ws() { while (i < len && s[i].isWhitespace()) i++ }
        private fun peek(): Char = if (i < len) s[i] else '\u0000'
        private fun expect(c: Char): Boolean { ws(); if (peek() == c) { i++; return true }; return false }
        private fun strRaw(): String? {
            ws(); if (peek() != '"') return null; i++
            val sb = StringBuilder()
            while (i < len) {
                val c = s[i++]
                if (c == '"') return sb.toString()
                if (c == bs) {
                    if (i >= len) return null
                    val e = s[i++]
                    when (e) {
                        '"' -> sb.append('"')
                        bs -> sb.append(bs)
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append(12.toChar())
                        'u' -> {
                            if (i + 4 > len) return null
                            val hex = s.substring(i, i + 4); i += 4
                            val code = hex.toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                        }
                        else -> return null
                    }
                } else sb.append(c)
            }
            return null
        }
        fun str(key: String): String? {
            i = 0
            if (!expect('{')) return null
            var guard = 0
            while (i < len && guard++ < 10000) {
                ws()
                if (peek() == '}') return null
                val k = strRaw() ?: return null
                if (!expect(':')) return null
                var vStr: String? = null; var vNum: Long? = null; var vBool: Boolean? = null; var has = false
                ws()
                when (peek()) {
                    '"' -> { vStr = strRaw(); has = vStr != null }
                    't', 'f' -> {
                        val lit = if (s.startsWith("true", i)) "true" else if (s.startsWith("false", i)) "false" else return null
                        if (lit == "true") { i += 4; vBool = true } else { i += 5; vBool = false }
                        has = true
                    }
                    else -> {
                        val start = i
                        if (i < len && s[i] == '-') i++
                        var digits = 0
                        while (i < len && s[i].isDigit()) { i++; digits++ }
                        if (digits == 0) return null
                        vNum = s.substring(start, i).toLongOrNull()
                        if (vNum == null) return null
                        has = true
                    }
                }
                if (!has) return null
                if (k == key) return vStr ?: vBool?.toString() ?: vNum?.toString()
                ws()
                if (expect(',')) continue
                if (expect('}')) return null
                return null
            }
            return null
        }
        fun num(key: String): Long? = str(key)?.toLongOrNull()
        fun bool(key: String): Boolean? = when (str(key)) { "true" -> true; "false" -> false; else -> null }
        companion object {
            operator fun invoke(s: String): JsonLite? = JsonLite(s)
        }
    }
}
