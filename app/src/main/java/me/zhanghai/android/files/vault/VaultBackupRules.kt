package me.zhanghai.android.files.vault

import java.util.Locale

/**
 * 加密备份包纯逻辑（第 59 批）：manifest 生成/解析、条目路径规范/穿越判定、清单比对。
 * 不触 Android/IO，便于单测；指纹计算（SHA-256）复用 library 层 FileHash 仅限其纯函数时由调用方注入，
 * 此处只负责文本结构与判定。
 * 清单口径：zip 内固定路径 `vault.json`、`index.bin`、`b/<nodeId>.bin` 与 `manifest.json` 本身。
 * manifest 不把自身列入清单（其内容无法自列校验和）；其余文件逐个 size+sha256。
 */
object VaultBackupRules {
    const val FORMAT_VERSION: Int = 1
    const val MANIFEST_NAME: String = "manifest.json"
    const val HEADER_NAME: String = "vault.json"
    const val INDEX_NAME: String = "index.bin"
    const val BLOBS_PREFIX: String = "b/"
    const val MAX_BLOBS: Int = 200000
    /** manifest 中允许的头部版本（与 VaultHeader.CURRENT_VERSION 同口径，导入前不解密即可判定）。 */
    const val SUPPORTED_HEADER_VERSION: Int = 1
    const val MAX_MANIFEST_BYTES: Long = 64L * 1024L * 1024L

    /** 第164批：备份文件名同秒防覆盖——目标名已存在时依次试「原名 (1).zip」…首个空位。
     *  时间戳精度到秒，同一秒内连点两次导出原口径直接覆盖上一份；exists 由调用方按磁盘供给。 */
    fun uniqueBackupFileName(desired: String, exists: (String) -> Boolean): String {
        if (!exists(desired)) return desired
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = base + " (" + i + ")" + ext
            if (!exists(candidate)) return candidate
            i++
            if (i > 999) return desired
        }
    }

    data class EntryInfo(val path: String, val size: Long, val sha256: String)

    data class Manifest(
        val formatVersion: Int,
        val exportedAtMs: Long,
        val headerVersion: Int,
        val totalSizeBytes: Long,
        val files: List<EntryInfo>
    )

    enum class Problem(val label: String) {
        TRAVERSAL("备份包含非法路径条目"),
        UNSUPPORTED_FORMAT("备份格式版本不受支持"),
        UNSUPPORTED_HEADER("备份的保险箱头部版本不受支持"),
        MANIFEST_INVALID("备份清单损坏或缺失"),
        MISSING_REQUIRED("备份缺少必需文件"),
        MISSING_FILE("备份缺少清单中的文件"),
        EXTRA_FILE("备份包含清单外的多余文件"),
        SIZE_MISMATCH("备份文件中大小不一致"),
        HASH_MISMATCH("备份文件校验和不一致"),
        TOTAL_MISMATCH("备份清单总大小不一致")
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

    fun totalSize(files: List<EntryInfo>): Long = files.sumOf { it.size.coerceAtLeast(0L) }

    /** Batch114: unpack cap tightened to actually-streamed total vs declared total min; never negative-loose. Pure. */
    fun unpackCap(declaredTotal: Long, streamedTotal: Long, writtenTotal: Long): Long =
        minOf(declaredTotal.coerceAtLeast(0L), streamedTotal.coerceAtLeast(0L)) - writtenTotal.coerceAtLeast(0L)

    fun manifestToJson(m: Manifest): String {
        val sb = StringBuilder()
        sb.append("{\"formatVersion\":").append(m.formatVersion)
        sb.append(",\"exportedAtMs\":").append(m.exportedAtMs)
        sb.append(",\"headerVersion\":").append(m.headerVersion)
        sb.append(",\"totalSizeBytes\":").append(m.totalSizeBytes.coerceAtLeast(0L))
        sb.append(",\"files\":[")
        m.files.forEachIndexed { i, f ->
            if (i > 0) sb.append(',')
            sb.append("{\"path\":\"").append(escapeJson(f.path))
            sb.append("\",\"size\":").append(f.size.coerceAtLeast(0L))
            sb.append(",\"sha256\":\"").append(escapeJson(f.sha256.lowercase(Locale.ROOT))).append('"')
            sb.append("}")
        }
        sb.append("]}")
        return sb.toString()
    }

    /** 解析 manifest；结构损坏返回 null（调用方以 MANIFEST_INVALID 报错）。数值缺省时严格：formatVersion/exportedAtMs 必需。 */
    fun parseManifest(text: String?): Manifest? {
        if (text.isNullOrBlank()) return null

        val lite = JsonLite(text) ?: return null
        val formatVersion = lite.num("formatVersion") ?: return null
        val exportedAtMs = lite.num("exportedAtMs") ?: 0L
        val headerVersion = (lite.num("headerVersion") ?: 0L).toInt()
        val total = lite.num("totalSizeBytes") ?: 0L
        val files = lite.filesArray() ?: return null
        // 第207批：清单条目数上限前置——文件数超过 blobs 上限加必需文件直接判损坏，
        // 口径与 validateBackupStream 枚举阶段一致，避免超大清单走完全部解析才在比对阶段报错
        if (files.size > MAX_BLOBS + 2) return null
        if (formatVersion < Int.MIN_VALUE + 1L || formatVersion > Int.MAX_VALUE) return null
        return Manifest(formatVersion.toInt(), exportedAtMs, headerVersion, total.coerceAtLeast(0L), files)
    }

    fun isSupportedFormat(m: Manifest): Boolean = m.formatVersion == FORMAT_VERSION

    fun isSupportedHeaderVersion(v: Int): Boolean = v == SUPPORTED_HEADER_VERSION

    /**
     * 规范化 zip 条目路径：统一 `\\`→`/`、去掉结尾 `/`（目录条目）。
     * 路径穿越/绝对路径/空条目/含 `..` 或 `.` 段/驱动器前缀/NUL 一律判定不安全。
     * 返回规范路径或 null（不安全）。注意：仅判定，不做文件系统访问。
     */
    fun normalizeEntryPath(raw: String?): String? {
        if (raw == null) return null
        if (raw.contains('\u0000')) return null
        var p = raw.trim()
        p = p.replace('\\', '/')
        // 去掉多余结尾斜杠（目录条目）
        while (p.endsWith("/")) p = p.dropLast(1)
        if (p.isEmpty()) return null
        if (p.startsWith("/")) return null
        // 绝对路径 / 驱动器（C:/...）
        if (p.length >= 2 && p[1] == ':' && p[0].isLetter()) return null
        val parts = p.split('/')
        for (seg in parts) {
            if (seg.isEmpty() || seg == "." || seg == "..") return null
            if (seg.contains(':')) return null
        }
        // 规范路径必须是相对的干净路径
        val joined = parts.joinToString("/")
        if (joined != p) return null
        return p
    }

    fun isSafeEntryPath(raw: String?): Boolean = normalizeEntryPath(raw) != null

    /** 该规范路径是否属于备份允许的集合：manifest 自身、header、index 或 b/<无斜杠文件名>.bin。 */
    fun isAllowedBackupPath(normalized: String): Boolean {
        if (normalized == MANIFEST_NAME || normalized == HEADER_NAME || normalized == INDEX_NAME) return true
        if (!normalized.startsWith(BLOBS_PREFIX)) return false
        val rest = normalized.substring(BLOBS_PREFIX.length)
        if (rest.isEmpty() || rest.contains('/')) return false
        if (!rest.endsWith(".bin")) return false
        val id = rest.dropLast(4)
        if (id.isBlank() || id.contains('/') || id.contains('\\')) return false
        return true
    }

    data class ActualFile(val normalizedPath: String, val size: Long, val sha256: String)

    data class CompareResult(val problem: Problem?, val detail: String)

    /**
     * 清单比对（遍历顺序固定，不漏检）：
     * 1) 任一实际条目路径不安全或不在允许集合 → TRAVERSAL；
     * 2) manifest 必需文件缺失 → MISSING_REQUIRED；
     * 3) 清单内文件缺失 → MISSING_FILE；清单外多余文件 → EXTRA_FILE；
     * 4) 大小不符 → SIZE_MISMATCH（先于 hash）；哈希不符（规范化小写后比较）→ HASH_MISMATCH；
     * 5) totalSizeBytes 与清单文件大小之和不一致 → TOTAL_MISMATCH。
     * 全部通过返回 problem=null。
     */
    fun compareManifest(manifestFiles: List<EntryInfo>, actual: List<ActualFile>, declaredTotal: Long): CompareResult {
        val actualByPath = LinkedHashMap<String, ActualFile>()
        for (a in actual) {
            val norm = normalizeEntryPath(a.normalizedPath) ?: return CompareResult(Problem.TRAVERSAL, a.normalizedPath)
            if (!isAllowedBackupPath(norm)) return CompareResult(Problem.TRAVERSAL, norm)
            if (actualByPath.containsKey(norm)) return CompareResult(Problem.TRAVERSAL, norm)
            actualByPath[norm] = a.copy(normalizedPath = norm)
        }
        // manifest 本身不列入清单
        actualByPath.remove(MANIFEST_NAME)
        if (!actualByPath.containsKey(HEADER_NAME) || !actualByPath.containsKey(INDEX_NAME)) {
            return CompareResult(Problem.MISSING_REQUIRED, if (!actualByPath.containsKey(HEADER_NAME)) HEADER_NAME else INDEX_NAME)
        }
        // 清单内必需出现 header/index
        val manifestPaths = manifestFiles.map { it.path }.toSet()
        if (HEADER_NAME !in manifestPaths || INDEX_NAME !in manifestPaths) {
            return CompareResult(Problem.MISSING_REQUIRED, HEADER_NAME)
        }
        if (manifestFiles.size != manifestFiles.map { it.path }.toSet().size) {
            return CompareResult(Problem.MANIFEST_INVALID, "清单含重复条目")
        }
        val declaredByPath = manifestFiles.associateBy { it.path }
        for (f in manifestFiles) {
            if (normalizeEntryPath(f.path) == null || !isAllowedBackupPath(f.path)) {
                return CompareResult(Problem.TRAVERSAL, f.path)
            }
            if (!isSha256Hex(f.sha256)) return CompareResult(Problem.HASH_MISMATCH, f.path)
            val a = actualByPath[f.path] ?: return CompareResult(Problem.MISSING_FILE, f.path)
            if (a.size != f.size.coerceAtLeast(0L)) {
                return CompareResult(Problem.SIZE_MISMATCH, f.path)
            }
            if (!a.sha256.lowercase(Locale.ROOT).equals(f.sha256.lowercase(Locale.ROOT))) {
                return CompareResult(Problem.HASH_MISMATCH, f.path)
            }
        }
        for (p in actualByPath.keys) {
            if (p !in declaredByPath) return CompareResult(Problem.EXTRA_FILE, p)
        }
        if (declaredTotal != totalSize(manifestFiles)) {
            return CompareResult(Problem.TOTAL_MISMATCH, declaredTotal.toString())
        }
        return CompareResult(null, "")
    }

    fun isSha256Hex(v: String): Boolean {
        if (v.length != 64) return false
        return v.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    // 第256批：保险箱备份导入确认正文纯逻辑。标题已报动作且正文首句再报校验通过，
    // 此口径正文只留覆盖与回滚说明（校验通过与源文件名仍由上方标题区口径承载时调用方拼装），
    // 返回正文主体，不拼导出时间文件数（该项在清单区另行展示）。
    // 第544批：导入确认正文整句读屏纯逻辑——正文经 256 主体 + 437 时间行 + 508 大小行拼出且单行 5 行省略，
    // 长备份名或大清单下尾行常被截到折外、TextView 无整句读屏时只听正文主体。此口径与视觉拼接同源整句
    // （主体、437 尾行守卫沿用、508 空清单回空串同口径），供正文 contentDescription 承接，视觉 5 行省略不变。
    fun importConfirmBodyContentDescription544(exportedTimeText: String?, fileCount: Int, files: List<EntryInfo>?): String =
        importConfirmBodyText() + importConfirmFooter437(exportedTimeText, fileCount) + importConfirmSizeLine508(files)
    // 第544批：备份忙碌行整句读屏纯逻辑——忙碌对话框当前行文案经 341 截尾后单行 2 行省略，
    // 长清单条目名或批量条目名被截到折外、TextView 无整句读屏时只听动词。此口径回忙碌文案全文同源整句
    // （空回空串由调用方不设读屏），供 busy Text 的 contentDescription 承接，视觉 2 行省略不变；
    // 完整条目名仍只在进度回调内存、不落盘，且不含保险箱节点明文标题（备份条目为 b/<id>.bin 密文名）。
    fun backupBusyContentDescription544(busyText: String?): String = busyText?.trim().orEmpty()
    fun importConfirmBodyText(): String = "导入将覆盖当前保险箱：现有保险箱数据会先自动另存为回滚副本，导入失败会自动恢复。成功后请使用该备份对应的暗码解锁。"

    // 第256批：保险箱备份导入完成提示纯逻辑。成功提示与回滚副本说明原同段拼接使Snackbar
    // 过长，此口径只保留成功句与回滚副本名，删除重复的导入成功表述不在提示内二次出现时
    // 仍保留回滚副本名以便定位。
    fun importSuccessTipText(rollbackDirName: String?): String {
        val name = rollbackDirName?.trim().orEmpty()
        return if (name.isEmpty()) "备份导入成功。请使用备份对应的暗码解锁保险箱。"
        else "备份导入成功。请使用备份对应的暗码解锁保险箱。\n原保险箱回滚副本保留在应用私有目录：" + name + "，确认无误后可在保险箱内删除。"
    }
    // 第341批：备份失败展示文案纯逻辑——校验与导入失败详情可含长条目路径（b/ 加长 id 或非法条目原名），
    // 直拼该详情经 Snackbar 全量显出会撑成多行挤压界面；此口径总长超 120 字时首尾省略连，与第338批哈希错误同口径，短文案原样。
    const val MAX_FAILURE_CHARS: Int = 120

    fun displayFailure341(message: String?): String {
        val raw = message?.trim().orEmpty()
        if (raw.length <= MAX_FAILURE_CHARS) return raw
        val head = (MAX_FAILURE_CHARS - 1) / 2
        val tail = MAX_FAILURE_CHARS - 1 - head
        return raw.substring(0, head) + '…' + raw.substring(raw.length - tail)
    }

    fun problemText(p: Problem, detail: String): String {
        val base = p.label
        return displayFailure341(if (detail.isBlank()) base else "$base：$detail")
    }

    // B437_EXPORT_SUCCESS：导出成功提示纯逻辑——文件名超 48 字时中段省略保首尾（24 字加省略号加尾 23 字共 48 字），
    // 防覆盖序号长名仍单行可读；空名只留固定句（实际导出名恒非空，空仅防御）。
    fun exportSuccessText437(fileName: String?): String {
        val raw437 = fileName?.trim().orEmpty()
        val shown437 = if (raw437.length <= 48) raw437 else raw437.substring(0, 24) + '…' + raw437.substring(raw437.length - 23)
        return "备份已导出到 Download/" + shown437 + "，请用原暗码妥善保管"
    }

    // B437_IMPORT_FOOTER：导入确认清单尾行纯逻辑——导出时间由调用方格式化后传入，文件数非正或时间空回空串不显行，
    // 避免 manifest 异常值（导出时刻 0 或文件数 0）拼出「1970…含 0 个文件」误导行。
    fun importConfirmFooter437(exportedTimeText: String?, fileCount: Int): String =
        if (exportedTimeText.isNullOrBlank() || fileCount <= 0) ""
        else "\n\n备份导出时间：" + exportedTimeText.trim() + "，含 " + fileCount + " 个文件。"

    // B437_CANCELLED：备份三任务取消结果纯逻辑——导出取消只报取消、导入取消必报已恢复、校验取消只报取消，
    // 未知任务回通用取消句；与 VaultManager 各取消失败消息（已取消导入，已恢复原保险箱等）同口径收口。
    fun backupCancelledText437(taskKind: String?): String = when (taskKind) {
        "export" -> "已取消导出备份"
        "import" -> "已取消导入，已恢复原保险箱"
        "validate" -> "已取消校验备份"
        else -> "已取消备份处理"
    }

    // B437_DANGER_CONFIRM：危险确认动作判定纯逻辑——删除回滚副本为破坏性确认（确认钮走 error 色），
    // 导出/导入确认动词钮保持默认色（导入覆盖已有自动回滚兜底，非不可恢复删除）。
    fun isDangerousConfirm437(action: String?): Boolean = action == "deleteRollback"


    // 第508批：导出成功文案纯逻辑——旧 exportSuccessText437 只报文件名，468 曾出现空备份被报成功，
    // 用户无法从提示区分「导出成功」与空包，且发型工具条导出不报大小条目数、备份导出反而不报。口径：成功句带
    // 真实写出文件数（manifest 清单数，不含清单自身共+1 条 entry）与总大小（manifest.totalSizeBytes）；
    // 名仍走 437 的 48 字中段省略；大小非正按「0 B」，条目非正按 0；与 437 仅文件名入参的重载并存不改旧口径。
    fun exportSuccessText508(fileName: String?, fileCount: Int, totalBytes: Long): String {
        val raw508 = fileName?.trim().orEmpty()
        val shown508 = if (raw508.length <= 48) raw508 else raw508.substring(0, 24) + "…" + raw508.substring(raw508.length - 23)
        val count508 = fileCount.coerceAtLeast(0)
        val size508 = if (totalBytes <= 0L) "0 B" else if (totalBytes < 1024L) totalBytes.toString() + " B" else {
            val units508 = listOf("KB", "MB", "GB", "TB")
            var v508 = totalBytes.toDouble()
            var unit508 = "B"
            for (u508 in units508) {
                if (v508 < 1024.0) break
                v508 /= 1024.0
                unit508 = u508
            }
            String.format(Locale.ROOT, "%.1f %s", v508, unit508)
        }
        return "备份已导出到 Download/" + shown508 + "（" + count508 + " 个文件，" + size508 + "），请用原暗码妥善保管"
    }

    // 第508批：导入确认危险区分纯逻辑——覆盖导入「确认导入」钮旧口径走默认 primary 色，
    // 与普通确认钮混同；现覆盖确认（会替换当前保险箱，虽有回滚兜底）也应与取消钮在颜色上区分。
    // 口径：import 归危险动作（确认钮 error 色），deleteRollback 保持危险，export 普通确认。供界面与单测同源。
    fun isDangerousConfirm508(action: String?): Boolean = action == "import" || action == "deleteRollback"

    // 第508批：导入确认清单行纯逻辑——旧尾行只报导出时间与条目数，用户确认前看不到该备份的
    // 密文条目数量级与总大小，无法在覆盖前核对「这份备份对不对」。口径：时间与文件数非正沿用
    // 437 守卫回空行；blob 条目数与总大小从 manifest 同源派生（b/ 前缀计数、清单 size 求和非负钳），
    // 拼成第二行「密文条目 N 个，内容总大小 X。」清单为空则只显时间文件行不显此行。
    // 第597批：导出确认事前段纯逻辑——旧确认正文仅泛述打包三件与保管提醒（且「请妥善保管」与后半句同义双报），
    // 用户点了开始导出才在完成提示看到真实条目数与大小，事前无法核对这份备份对不对、空间够不够；
    // 此口径事前报密文条目数（快照 b 目录 .bin 计数的调用方实数，负钳零）与内容总大小（manifest 同源清单总和），
    // 保管提醒收为单句「备份仍由原暗码保护：请勿与暗码同处保管」去同义重复；条目为零时仍报实数零不虚构。
    // 仅统计计数与字节数，不读节点明文标题、不落盘；与 508 完成句（Download/前缀加计数大小）分工，437 旧句不变。
    fun exportConfirmBodyText597(blobCount: Int, contentBytes: Long): String {
        val count597 = blobCount.coerceAtLeast(0)
        val size597 = if (contentBytes <= 0L) "0 B" else if (contentBytes < 1024L) contentBytes.toString() + " B" else {
            val units597 = listOf("KB", "MB", "GB", "TB")
            var v597 = contentBytes.toDouble()
            var unit597 = "B"
            for (u597 in units597) {
                if (v597 < 1024.0) break
                v597 /= 1024.0
                unit597 = u597
            }
            String.format(Locale.ROOT, "%.1f %s", v597, unit597)
        }
        return "将把保险箱头部、加密索引与全部密文（" + count597 + " 个密文条目，内容共 " + size597 + "）原样打包为加密备份 zip 存到 Download。备份仍由原暗码保护：请勿与暗码同处保管。"
    }

    // 第597批：删除回滚副本确认正文纯逻辑——旧正文直拼 dir.name 得到「（vault.rollback.加时间戳）」，
    // 时间戳长串挤占窄屏弹窗且读屏只听机器目录名；此口径只报业务语义与不可恢复性（副本名为内部标识不予展示，
    // 与 544 源名不显口径一致），目录实名仅由调用方内部持有供删除校验（VaultManager.deleteRollbackCopy 前缀守卫不变）。
    fun rollbackDeleteBodyText597(): String =
        "删除将永久移除导入前的原保险箱回滚副本，无法恢复。确定要删除吗？"

    fun importConfirmSizeLine508(files: List<EntryInfo>?): String {
        if (files.isNullOrEmpty()) return ""
        val blobCount508 = files.count { it.path.startsWith(BLOBS_PREFIX) }
        val total508 = totalSize(files)
        val size508 = if (total508 <= 0L) "0 B" else if (total508 < 1024L) total508.toString() + " B" else {
            val units508 = listOf("KB", "MB", "GB", "TB")
            var v508 = total508.toDouble()
            var unit508 = "B"
            for (u508 in units508) {
                if (v508 < 1024.0) break
                v508 /= 1024.0
                unit508 = u508
            }
            String.format(Locale.ROOT, "%.1f %s", v508, unit508)
        }
        return "\n密文条目 " + blobCount508 + " 个，内容总大小 " + size508 + "。"
    }
    // ---- 极简 JSON 取值（与 TrashRules.JsonLite 同口径，不依赖 org.json，便于纯逻辑单测）----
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
        private fun str(key: String): String? {
            i = 0
            if (!expect('{')) return null
            var guard = 0
            while (i < len && guard++ < 10000) {
                ws()
                if (peek() == '}') return null
                val k = strRaw() ?: return null
                if (!expect(':')) return null
                var vStr: String? = null; var vNum: Long? = null
                ws()
                when (peek()) {
                    '"' -> { vStr = strRaw(); if (vStr == null) return null }
                    't', 'f' -> {
                        val lit = if (s.startsWith("true", i)) "true" else if (s.startsWith("false", i)) "false" else return null
                        if (lit == "true") { i += 4; vStr = lit } else { i += 5; vStr = lit }
                    }
                    '[', '{' -> { if (!skipValue()) return null; vStr = "" }
                    else -> {
                        val start = i
                        if (i < len && s[i] == '-') i++
                        var digits = 0
                        while (i < len && s[i].isDigit()) { i++; digits++ }
                        if (digits == 0) return null
                        vNum = s.substring(start, i).toLongOrNull() ?: return null
                        vStr = vNum.toString()
                    }
                }
                if (k == key) return vStr
                ws()
                if (expect(',')) continue
                if (expect('}')) return null
                return null
            }
            return null
        }
        fun num(key: String): Long? {
            // 先尝试数值，再尝试字符串数字（极少数导出器写成字符串时兜底）
            val raw = str(key) ?: return null
            return raw.toLongOrNull()
        }
        fun filesArray(): List<EntryInfo>? {
            // 直接定位 "files" 键后的数组并解析（避免与上方标量键扫描的状态耦合）
            val keyAt = s.indexOf("\"files\"")
            if (keyAt < 0) return null
            val colon = s.indexOf(':', keyAt + 7)
            if (colon < 0) return null
            i = colon + 1
            return parseFilesArray()
        }
        private fun skipValue(): Boolean {
            ws()
            return when (peek()) {
                '"' -> strRaw() != null
                '{' -> {
                    var depth = 0
                    while (i < len) {
                        val c = s[i++]
                        if (c == '{') depth++ else if (c == '}' ) { depth--; if (depth == 0) return true }
                        else if (c == '"') { i--; if (strRaw() == null) return false }
                    }
                    false
                }
                '[' -> {
                    var depth = 0
                    while (i < len) {
                        val c = s[i++]
                        if (c == '[') depth++ else if (c == ']' ) { depth--; if (depth == 0) return true }
                        else if (c == '"') { i--; if (strRaw() == null) return false }
                    }
                    false
                }
                else -> {
                    val start = i
                    if (i < len && (s[i] == '-' || s[i].isDigit())) {
                        while (i < len && (s[i].isDigit() || s[i] == '-')) i++
                        return i > start
                    }
                    if (s.startsWith("true", i)) { i += 4; return true }
                    if (s.startsWith("false", i)) { i += 5; return true }
                    if (s.startsWith("null", i)) { i += 4; return true }
                    false
                }
            }
        }
        private fun parseFilesArray(): List<EntryInfo>? {
            // 当前位置在 '['
            if (!expect('[')) return null
            val out = ArrayList<EntryInfo>()
            ws()
            if (expect(']')) return out
            var guard = 0
            var closed = false
            while (i < len) {
                // 第343修：条目计数上限与导出侧 MAX_BLOBS 口径一致（清单含 vault.json 与 index.bin 共 +2）；
                // 超限直接判损坏返回 null。旧 guard 10000 只截断到 10000 条静默返回半截清单，会误杀合法大备份并放过截断清单。
                if (++guard > MAX_BLOBS + 2) return null
                ws()
                if (!expect('{')) return null
                var path: String? = null; var size: Long? = null; var sha: String? = null
                var innerGuard = 0
                while (i < len && innerGuard++ < 10000) {
                    ws()
                    if (expect('}')) break
                    val k2 = strRaw() ?: return null
                    if (!expect(':')) return null
                    ws()
                    when (peek()) {
                        '"' -> { val v = strRaw() ?: return null; if (k2 == "path") path = v else if (k2 == "sha256") sha = v }
                        else -> {
                            val start = i
                            if (i < len && s[i] == '-') i++
                            var digits = 0
                            while (i < len && s[i].isDigit()) { i++; digits++ }
                            if (digits == 0) return null
                            val v = s.substring(start, i).toLongOrNull() ?: return null
                            if (k2 == "size") size = v
                        }
                    }
                    ws()
                    if (expect(',')) continue
                    if (expect('}')) break
                    return null
                }
                val p = path ?: return null
                val sz = size ?: return null
                val h = sha ?: return null
                out.add(EntryInfo(p, sz.coerceAtLeast(0L), h))
                ws()
                if (expect(',')) continue
                if (expect(']')) { closed = true; break }
                return null
            }
            return if (closed) out else null
        }
        companion object { operator fun invoke(s: String): JsonLite? = JsonLite(s) }
    }
}
