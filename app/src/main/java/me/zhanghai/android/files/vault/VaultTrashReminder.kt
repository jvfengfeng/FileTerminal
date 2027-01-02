package me.zhanghai.android.files.vault

import java.util.Locale

/** 保险箱回收站提醒与过期清理纯逻辑（第 79 批）：只读索引元数据（不解密 blob、不读盘）。
 *  统计口径：仅统计回收站顶层条目（parentId==TRASH_ROOT_ID）的子树文件数与大小；
 *  过期与最旧天数均复用既有 VaultTrash 口径（30 天保留、恰满 30 天算过期、时钟回拨不算过期）。
 *  隐私口径：lockedLine 只含数量与天数，不含任何条目名/路径；解锁时 unlockedLine 才拼占用大小。 */
object VaultTrashReminder {

    data class Entry(
        val id: String,
        val size: Long,
        val isDirectory: Boolean,
        val trashedAt: Long
    )

    data class Reminder(
        val topCount: Int,
        val fileCount: Int,
        val bytes: Long,
        val expiredCount: Int,
        val expiredBytes: Long,
        /** 最旧顶层条目的已删除天数（向下取整、钳 >=0）；空回收站为 0。 */
        val oldestDays: Int,
        val hasExpired: Boolean
    ) {
        val isEmpty: Boolean get() = topCount <= 0
    }

    /** ageDays：已删除天数（毫秒差除以一天向下取整，负值钳 0）。恰满 30 天与 VaultTrash.isExpired 同口径算过期。 */
    fun ageDays(trashedAt: Long, nowMs: Long): Int {
        if (trashedAt <= 0L) return 0
        val diff = nowMs - trashedAt
        if (diff <= 0L) return 0
        val days = diff / (24L * 60L * 60L * 1000L)
        return days.toInt().coerceAtLeast(0)
    }

    /** 文件数与大小的口径：顶层条目为文件计 1 个文件与自身大小，顶层文件夹计 0 个文件与 0 大小
     *  （子树内文件由调用方经 VaultTrash.subtreeStats 汇总时另算；提醒只统计顶层直属文件，避免重复与越界读子树）。 */
    fun summarize(entries: List<Entry>, nowMs: Long): Reminder {
        var fileCount = 0
        var bytes = 0L
        var expiredCount = 0
        var expiredBytes = 0L
        var oldest = 0
        for (entry in entries) {
            val size = entry.size.coerceAtLeast(0L)
            if (!entry.isDirectory) {
                fileCount++
                bytes = saturatingAdd(bytes, size)
            }
            if (VaultTrash.isExpired(entry.trashedAt, nowMs)) {
                expiredCount++
                if (!entry.isDirectory) expiredBytes = saturatingAdd(expiredBytes, size)
            }
            val age = ageDays(entry.trashedAt, nowMs)
            if (age > oldest) oldest = age
        }
        return Reminder(
            topCount = entries.size,
            fileCount = fileCount,
            bytes = bytes,
            expiredCount = expiredCount,
            expiredBytes = expiredBytes,
            oldestDays = oldest,
            hasExpired = expiredCount > 0
        )
    }

    // 第129批：含子树的占用统计——顶层文件夹按其子树文件数/字节计入（旧 summarize 只算顶层直属文件，文件夹整棵漏计，与实际占用不一致）。
    // subtreeById：顶层 id -> (子树文件数, 子树字节数)；缺失的顶层文件夹按 0 计，文件条目忽略映射用自身 size。
    fun summarizeWithSubtrees(entries: List<Entry>, subtreeById: Map<String, Pair<Int, Long>>, nowMs: Long): Reminder {
        var fileCount = 0
        var bytes = 0L
        var expiredCount = 0
        var expiredBytes = 0L
        var oldest = 0
        for (entry in entries) {
            val size = if (entry.isDirectory) {
                subtreeById[entry.id]?.let { it.second.coerceAtLeast(0L) } ?: 0L
            } else {
                entry.size.coerceAtLeast(0L)
            }
            val files = if (entry.isDirectory) {
                subtreeById[entry.id]?.let { it.first.coerceAtLeast(0) } ?: 0
            } else {
                1
            }
            fileCount += files
            bytes = saturatingAdd(bytes, size)
            if (VaultTrash.isExpired(entry.trashedAt, nowMs)) {
                expiredCount++
                expiredBytes = saturatingAdd(expiredBytes, size)
            }
            val age = ageDays(entry.trashedAt, nowMs)
            if (age > oldest) oldest = age
        }
        return Reminder(
            topCount = entries.size,
            fileCount = fileCount,
            bytes = bytes,
            expiredCount = expiredCount,
            expiredBytes = expiredBytes,
            oldestDays = oldest,
            hasExpired = expiredCount > 0
        )
    }

    /** 一键清理过期条目的逐项结果（第129批）：仅成功项的子树 id 进媒体库清理名单；文案按成功/失败如实拼（禁全成功误报）。 */
    data class PurgeOutcome(val total: Int, val succeeded: Int, val failed: Int) {
        fun line(kind: String = "过期条目"): String = when {
            total <= 0 -> "没有可清理的" + kind
            failed <= 0 -> kind + "已清空（" + succeeded + " 项）"
            succeeded <= 0 -> kind + "清理失败（" + failed + " 项），请检查存储空间"
            else -> kind + "部分清空：成功 " + succeeded + " 项，失败 " + failed + " 项"
        }
    }

    fun purgeOutcome(total: Int, succeeded: Int): PurgeOutcome {
        val t = total.coerceAtLeast(0)
        val s = succeeded.coerceIn(0, t)
        return PurgeOutcome(t, s, t - s)
    }

    /** 过期顶层条目 id（保持输入顺序）：供一键清理逐个彻底删除。 */
    fun expiredIds(entries: List<Entry>, nowMs: Long): List<String> {
        val result = ArrayList<String>()
        for (entry in entries) {
            if (VaultTrash.isExpired(entry.trashedAt, nowMs)) {
                result.add(entry.id)
            }
        }
        return result
    }

    /** 解锁后提醒行：占用与最旧天数 + 过期提示（无过期不拼过期段）。 */
    fun reminderLine(reminder: Reminder, formatSize: (Long) -> String): String {
        if (reminder.isEmpty) return "回收站是空的。"
        val base = "回收站共 " + reminder.topCount + " 项 · 占用 " + formatSize(reminder.bytes) +
            " · 最旧已删除 " + reminder.oldestDays + " 天"
        return if (reminder.hasExpired) {
            base + " · 其中 " + reminder.expiredCount + " 项已过期（超 30 天）"
        } else {
            base
        }
    }

    // 第244批：回收站弹窗标题已带条数时用去总数提醒行（顶部行与标题同数双显），只报占用与最旧/过期状态；
    // 锁定提醒 lockedLine 仍保留总数口径（无标题带数场景），本函数只服务弹窗双显收口。
    fun reminderLineWithoutCount(reminder: Reminder, formatSize: (Long) -> String): String {
        if (reminder.isEmpty) return "回收站是空的。"
        val base = "占用 " + formatSize(reminder.bytes) +
            " · 最旧已删除 " + reminder.oldestDays + " 天"
        return if (reminder.hasExpired) {
            base + " · 其中 " + reminder.expiredCount + " 项已过期"
        } else base
    }

    // 第392批：回收站空态一处承载纯逻辑——保险箱回收站弹窗空时提醒行已报回收站是空的、其下空态文又报同句加保留期说明，同义双显占两行；此处空时提醒行回空串、只留空态文一处承载保留期说明，非空提醒行口径不变（标题回收站(N)已带计数、提醒行只报占用与最旧）。
    fun reminderLineWithoutCountOnce392(reminder: Reminder, formatSize: (Long) -> String): String =
        if (reminder.isEmpty) "" else reminderLineWithoutCount(reminder, formatSize)

    /** 锁定时提醒行：只显示数量与最旧天数，不显示名称、不显示占用大小。 */
    fun lockedLine(reminder: Reminder): String {
        if (reminder.isEmpty) return "回收站是空的。"
        val base = "回收站共 " + reminder.topCount + " 项 · 最旧已删除 " + reminder.oldestDays + " 天"
        return if (reminder.hasExpired) {
            base + " · 其中 " + reminder.expiredCount + " 项已过期"
        } else {
            base
        }
    }

    // 第457批：清空过期入口显隐纯逻辑——过期数等于顶层总数时与清空回收站全量出口动作重复，双红钮同屏易混；
    // 此口径全部过期只留清空回收站一处，部分过期才另显一键清空过期，空与无过期均不显。
    fun shouldShowPurgeExpired457(reminder: Reminder): Boolean =
        reminder.hasExpired && reminder.topCount > 0 && reminder.expiredCount < reminder.topCount

    /** 清理过期二次确认文案：只含数量（解锁后调用方可再拼已选 ID 列表，不写盘）。 */
    fun confirmLine(reminder: Reminder): String {
        if (!reminder.hasExpired) return "没有已过期的条目。"
        return "确定彻底删除已过期的 " + reminder.expiredCount + " 项吗？未过期的条目不会被删除，此操作不可恢复。"
    }

    /** 格式化 Locale 固定 ROOT（与包内既有口径一致），供测试与界面拼大小时复用同一写法。 */
    fun formatBytes(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L)
        return String.format(Locale.ROOT, "%d B", value)
    }
    /** 第282批：占用字节饱和加——负值入参先钳 0，溢出钳 Long.MAX，避免回绕成负数误判占用为小。纯逻辑。 */
    fun saturatingAdd(a: Long, b: Long): Long {
        val x = a.coerceAtLeast(0L)
        val y = b.coerceAtLeast(0L)
        return if (x > Long.MAX_VALUE - y) Long.MAX_VALUE else x + y
    }
}
