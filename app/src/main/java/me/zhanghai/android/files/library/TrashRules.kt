package me.zhanghai.android.files.library

import java.util.Locale

/** 回收站条目的纯逻辑：元数据序列化、30 天过期判定、恢复重名自动编号（不做 IO，不依赖 Android）。 */
object TrashRules {

    const val RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1000L

    /** 第196批：本地回收站容量上限 512MiB（与漫画缓存同量级）。超限淘汰最旧条目，但保留最新一条不淘汰
     *  （单条超上限的大文件不清掉，仅在同批多条时逐个淘汰最旧直至回落上限内）。 */
    const val MAX_TRASH_BYTES: Long = 512L * 1024L * 1024L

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

    /** 条目总大小（负值按 0；溢出钳 Long.MAX 防回绕成负数误判未超限）。 */
    fun totalSize(entries: List<Entry>): Long {
        var total = 0L
        for (e in entries) {
            val s = e.size.coerceAtLeast(0L)
            total = if (total > Long.MAX_VALUE - s) Long.MAX_VALUE else total + s
        }
        return total
    }

    /** 容量淘汰计划：总量不超上限返空表；超限按删除时间从旧到新淘汰，最新一条（删除时间最大，并列取 id 较大者）永不入选，
     *  淘汰至回落上限内为止。返回待删条目（旧到新序）。 */
    fun planCapacityEviction(entries: List<Entry>, maxBytes: Long = MAX_TRASH_BYTES): List<Entry> {
        if (entries.isEmpty()) return emptyList()
        if (totalSize(entries) <= maxBytes.coerceAtLeast(0L)) return emptyList()
        val newest = entries.maxWithOrNull(compareBy<Entry> { it.deletedAt }.thenBy { it.id }) ?: return emptyList()
        val candidates = entries.filter { it !== newest }.sortedWith(compareBy<Entry> { it.deletedAt }.thenBy { it.id })
        val evict = ArrayList<Entry>()
        var remaining = totalSize(entries)
        for (c in candidates) {
            if (remaining <= maxBytes.coerceAtLeast(0L)) break
            evict.add(c)
            remaining -= c.size.coerceAtLeast(0L)
        }
        return evict
    }

    /** 清空结果文案口径：全清成功简短句；部分失败如实报成功与失败数（失败项仍在回收站可重试），不假装全清。 */
    fun clearSummary(total: Int, removed: Int): String {
        val safeTotal = total.coerceAtLeast(0)
        val safeRemoved = removed.coerceIn(0, safeTotal)
        return if (safeRemoved >= safeTotal) {
            "已清空 " + safeRemoved + " 项"
        } else {
            "已清空 " + safeRemoved + " 项，" + (safeTotal - safeRemoved) + " 项删除失败仍在回收站"
        }
    }

    /** 跨卷复制被取消或中断时半成品副本处置口径：完整复制成功不丢弃；被中断且未完成则丢弃半成品（源文件未动，可重试）。 */
    fun shouldDiscardPartialCopy(interrupted: Boolean, completed: Boolean): Boolean = interrupted && !completed

    // 第226批：恢复目标父目录被普通文件占用时原路径不可达，应在 mkdirs 与移动之前以明确文案拦截
    //（原代码 mkdirs 返回值未检、失败后即以底层移动错误上屏，用户不知原目录被占）。
    // payloadExists 之外由调用方查父路径存在与是否为目录后传入，本函数不做 IO。
    fun restoreParentBlocked(parentExists: Boolean, parentIsDirectory: Boolean): Boolean =
        parentExists && !parentIsDirectory

    // 第226批：本地恢复移动失败时半成品副本处置口径：恢复未完成则丢弃目标残片（目标名经避让保证此前不存在，
    // 删残片不碰他人文件；回收站内源 payload 未动，可重试）；恢复已完成正常路径不走这里。
    fun shouldDiscardRestoreRemnant(copyCompleted: Boolean): Boolean = !copyCompleted

    fun restoreTargetName(originalName: String, occupied: Set<String>): String {
        val safe = if (originalName.isBlank()) "unnamed" else originalName
        // Batch 318: on case-insensitive volumes a name differing only in case from an
        // existing sibling would collide at the storage layer; treat it as occupied.
        val occupiedLower = occupied.map { it.lowercase(Locale.ROOT) }.toSet()
        if (safe.lowercase(Locale.ROOT) !in occupiedLower) return safe
        val dot = safe.lastIndexOf('.')
        val base = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        var n = 1
        while (true) {
            val cand = base + " (" + n + ")" + ext
            if (cand.lowercase(Locale.ROOT) !in occupiedLower) return cand
            n++
        }
    }

    // 第244批：回收站行展示纯逻辑。条目名行已显文件名，原路径全量尾段与之重复且长路径两行被截不可读，
    // 故第二行只显原父目录（去掉尾段文件名/目录名）：原路径为根或无分隔时回退退路径本身，空白回空串。
    // 删除时间与剩余天数并排、过期标记文字化：本地此前只有删除时间，过期条目与未过期同形不可分，
    // 此口径复用 VaultTrash 同口径（30 天整算过期、时钟回拨钳 30 天），与保险箱回收站条目行同口径。
    fun displayParentPath(originalPath: String?): String {
        val bs = 92.toChar()
        val raw = originalPath.orEmpty().replace(bs, '/').trim().trimEnd('/')
        if (raw.isEmpty()) return ""
        val idx = raw.lastIndexOf('/')
        if (idx <= 0) return raw
        return raw.substring(0, idx).ifEmpty { raw }
    }

    /** 剩余天数（向上取整到天、钳 [0,30]）：与 VaultTrash.remainingDays 同口径，不 import 保险箱子系统避免跨层依赖。 */
    fun remainingDays(deletedAt: Long, nowMs: Long): Int {
        if (deletedAt <= 0L) return (RETENTION_MS / (24L * 60L * 60L * 1000L)).toInt()
        if (nowMs <= deletedAt) return (RETENTION_MS / (24L * 60L * 60L * 1000L)).toInt()
        val remainingMs = RETENTION_MS - (nowMs - deletedAt)
        if (remainingMs <= 0L) return 0
        val dayMs = 24L * 60L * 60L * 1000L
        val days = (remainingMs + dayMs - 1L) / dayMs
        val maxDays = (RETENTION_MS / dayMs).toInt()
        return days.toInt().coerceIn(0, maxDays)
    }

    // 第339批：回收站原父目录展示纯逻辑——父目录只显一行的既有省略在 Compose 端按尾截丢根段，本口径在纯逻辑层中段省略保首尾（根段与近端目录同读，总长 44）；
    // 44 以内原样、空白回空串、单段路径原样，与 displayParentPath 分工：后者只定父目录，前者再定单行展示形态。
    const val PARENT_PATH_MAX_CHARS: Int = 44

    fun displayParentPath339(originalPath: String?): String {
        val parent = displayParentPath(originalPath)
        if (parent.length <= PARENT_PATH_MAX_CHARS) return parent
        val head = (PARENT_PATH_MAX_CHARS - 1) / 2
        val tail = PARENT_PATH_MAX_CHARS - 1 - head
        return parent.substring(0, head) + '\u2026' + parent.substring(parent.length - tail)
    }

    /** 删除时刻与剩余状态拼接纯逻辑：过期显已过期待清理，时钟回拨按已删除天数钳制不显负数，
     *  deletedAt 非正（未知时间）时仅显状态字，避免与既有未知时间文案叠床。 */
    fun deletedStatusText(deletedAtText: String?, isDirectory: Boolean, deletedAt: Long, nowMs: Long): String {
        val timePart = deletedAtText?.trim().orEmpty()
        val d = remainingDays(deletedAt, nowMs)
        val status = when {
            deletedAt <= 0L -> "待清理"
            d <= 0 -> "已过期，待清理"
            d == 1 -> "剩余 1 天"
            else -> "剩余 " + d + " 天"
        }
        val parts = ArrayList<String>()
        if (timePart.isNotEmpty()) parts.add(timePart)
        if (isDirectory) parts.add("文件夹")
        parts.add(status)
        return parts.joinToString(" · ")
    }

    // 第392批：回收站过期条目状态色判定纯逻辑——行内删除状态此前恒 onSurface 全字色，过期条目只在文字尾段报已过期与未过期同重同色，扫读难分（保险箱弹出行同型）。
    // 此口径复用既有过期判定（未知时间待清理、时钟回拨不算过期）：真过期走主题 error 色提醒先清，其余保 onSurface 不变；未知时间（deletedAt 非正）按待清理单列、非真过期不染 error 防时间缺失误报紧急。
    fun statusUsesError392(deletedAt: Long, nowMs: Long): Boolean = deletedAt > 0L && isExpired(deletedAt, nowMs)

    // 第585批：本地回收站行读屏纯逻辑——与保险箱 trashRowContentDescription539 同口径同句式：行名单行省略、父目录中段省略与状态行并排时行容器无 semantics，
    // 长名与长原路径读屏只剩可见尾；此口径拼完整原名加完整父目录加完整状态串逗号连接（各段 trim，空段过滤、全空回空串）。
    fun rowContentDescription585(name: String?, parentPath: String?, statusText: String?): String {
        val parts585 = ArrayList<String>()
        val n585 = name?.trim().orEmpty()
        val p585 = parentPath?.trim().orEmpty()
        val s585 = statusText?.trim().orEmpty()
        if (n585.isNotEmpty()) parts585.add(n585)
        if (p585.isNotEmpty()) parts585.add(p585)
        if (s585.isNotEmpty()) parts585.add(s585)
        return parts585.joinToString("，")
    }

    // 第585批：本地回收站行内两钮读屏辨识纯逻辑——与保险箱 550 同口径：两钮文恒恢复与彻底删除，读屏逐行只听动作、不知属哪一条；
    // 名仅 trim 不截断（与 585 行整名同源），空名回未命名条目供钮 contentDescription 消费，视觉短钮文与点击行为不变。
    fun restoreButtonContentDescription585(name: String?): String =
        "恢复" + lineName585(name) + "，将移回原目录"

    fun purgeButtonContentDescription585(name: String?): String =
        "彻底删除" + lineName585(name) + "，不可恢复"

    private fun lineName585(name: String?): String =
        "\"" + name?.trim()?.ifEmpty { "未命名条目" }.orEmpty().ifEmpty { "未命名条目" } + "\""

    // 第585批：本地单条彻底删除确认正文读屏纯逻辑——视觉正文 392 收口为确定删除加三十天截断名（保扩展），同 550 保险箱分工长名只剩尾段；
    // 此口径回完整原名整句（名仅 trim 不截断、空名回未命名条目）接确认正文 Text semantics，视觉截断与 392 去重句式不变。
    fun purgeConfirmContentDescription585(name: String?): String =
        "确定删除“" + name?.trim()?.ifEmpty { "未命名条目" }.orEmpty().ifEmpty { "未命名条目" } + "”吗？删除后无法恢复。媒体库中的过期记录将在下次检测时清除。"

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
    /** 第282批：回收站实际占用口径——以各条目实际 payload 字节（调用方实测传入，缺失按 0）汇总，与元数据登记 totalSize 分工：登记值仅作计划粗筛，界面占用与容量淘汰终判用实际值。负值钳 0、溢出钳 Long.MAX。 */
    fun actualTotalSize(actualBytesById: Map<String, Long>): Long {
        var total = 0L
        for ((_, b) in actualBytesById) {
            val s = b.coerceAtLeast(0L)
            total = if (total > Long.MAX_VALUE - s) Long.MAX_VALUE else total + s
        }
        return total
    }

    /** 第282批：按实际字节重算容量淘汰计划——以实际字节排序逐个淘汰最旧直至回落上限，最新一条（删除时间最大、并列 id 大）永不入选；与登记口径 planCapacityEviction 并行，终判用实际。 */
    fun planCapacityEvictionByActual(entries: List<Entry>, actualBytesById: Map<String, Long>, maxBytes: Long = MAX_TRASH_BYTES): List<Entry> {
        if (entries.isEmpty()) return emptyList()
        val cap = maxBytes.coerceAtLeast(0L)
        if (actualTotalSize(actualBytesById) <= cap) return emptyList()
        val newest = entries.maxWithOrNull(compareBy<Entry> { it.deletedAt }.thenBy { it.id }) ?: return emptyList()
        val candidates = entries.filter { it !== newest }.sortedWith(compareBy<Entry> { it.deletedAt }.thenBy { it.id })
        val evict = ArrayList<Entry>()
        var remaining = actualTotalSize(actualBytesById)
        for (cand in candidates) {
            if (remaining <= cap) break
            evict.add(cand)
            remaining -= (actualBytesById[cand.id] ?: 0L).coerceAtLeast(0L)
        }
        return evict
    }

    /** 第282批：恢复后媒体库标题是否需更新——恢复改名（避让编号）后条目标题应跟新名；原名恢复不更新。 */
    fun restoreTitleNeedsUpdate(restoredName: String, libraryTitle: String?): Boolean =
        libraryTitle != null && restoredName != libraryTitle
}
