package me.zhanghai.android.files.library

import java.util.Calendar
import java.util.Locale

/**
 * 阅读日历纯逻辑（第61批）：按日累计的阅读/观看时长聚合。
 * 数据口径复用 MediaLibrary 既有累计：addSpentMs 的已钳制增量，在同一记账点按当天日期累加，
 * 不新启计时器、不重复计（增量只来自 ViewerForegroundTime 10 秒批与播放器 1 秒增量）。
 * 按日数据以「yyyy-MM-dd -> 毫秒」保存在 library.json 新增可选 dailySpent 字段（本地/保险箱分开），
 * 旧文件无此字段时按空表读取，向后兼容。
 * 日期不用 java.time（minSdk 21 无 desugar），改用 epochDay 纯整数运算（civil 算法），
 * 毫秒转 epochDay 时用 java.util.Calendar 取本地时区当天（API 21+ 可用）。epochDay = 自 1970-01-01 的天数。
 */
object ReadingCalendar {

    const val WEEKS = 12
    const val MAX_DAY_MS = 24L * 60 * 60 * 1000L
    const val LEVEL1_MS = 5L * 60 * 1000L
    const val LEVEL2_MS = 30L * 60 * 1000L
    const val LEVEL3_MS = 60L * 60 * 1000L

    data class DayCell(val epochDay: Long, val dateText: String, val ms: Long, val level: Int, val future: Boolean)

    data class Summary(
        val todayMs: Long,
        val weekMs: Long,
        val streakDays: Int,
        val weeks: List<List<DayCell>>
    )

    // ---- epochDay <-> yyyy-MM-dd（Howard Hinnant civil 算法，纯整数） ----

    fun epochDayOf(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = if (y >= 0) y else y - 399
        val yoe = (era - era / 400 * 400).toLong()
        val mp = ((month + 9) % 12).toLong()
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era / 400 * 146097L + doe - 719468L
    }

    /** 返回 [year, month, day] */
    fun civilOf(epochDay: Long): IntArray {
        val z = epochDay + 719468L
        val era = if (z >= 0) z / 146097 else (z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        var y = (yoe + era * 400).toInt()
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        if (m <= 2) y += 1
        return intArrayOf(y, m, d)
    }

    fun dayKeyOf(epochDay: Long): String {
        val c = civilOf(epochDay)
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c[0], c[1], c[2])
    }

    fun todayEpochDay(epochMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(Locale.ROOT)
        cal.timeInMillis = epochMs
        return epochDayOf(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun dayKeyToday(epochMs: Long = System.currentTimeMillis()): String = dayKeyOf(todayEpochDay(epochMs))

    /** 星期索引：周一=0..周日=6。1970-01-01 为周四（索引 3）。 */
    fun weekdayMon0(epochDay: Long): Int {
        val r = ((epochDay + 3) % 7 + 7) % 7
        return r.toInt()
    }

    fun mondayOf(epochDay: Long): Long = epochDay - weekdayMon0(epochDay)
    fun sundayOf(epochDay: Long): Long = mondayOf(epochDay) + 6

    // ---- 按日表 ----

    fun parseDay(key: String?): Long? {
        if (key.isNullOrEmpty()) return null
        val t = key.trim()
        val parts = t.split('-')
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31 || y !in 1970..9999) return null
        val ed = epochDayOf(y, m, d)
        // 回转校验：非法日期（如 02-30）会被规范化到别的日期，拒绝
        val back = civilOf(ed)
        if (back[0] != y || back[1] != m || back[2] != d) return null
        return ed
    }

    fun msOn(map: Map<String, Long>, epochDay: Long): Long = map[dayKeyOf(epochDay)] ?: 0L

    fun accumulate(map: Map<String, Long>, dayKey: String, deltaMs: Long): Map<String, Long> {
        if (deltaMs <= 0L) return map
        val ed = parseDay(dayKey) ?: return map
        val key = dayKeyOf(ed)
        val next = LinkedHashMap(map)
        val cur = next[key] ?: 0L
        next[key] = (cur + deltaMs).coerceAtMost(MAX_DAY_MS)
        return next
    }

    fun normalize(map: Map<String, Long>?): Map<String, Long> {
        if (map.isNullOrEmpty()) return emptyMap()
        val out = LinkedHashMap<String, Long>()
        for ((k, v) in map) {
            val ed = parseDay(k) ?: continue
            if (v <= 0L) continue
            out[dayKeyOf(ed)] = v.coerceAtMost(MAX_DAY_MS)
        }
        return out
    }

    fun weekMs(map: Map<String, Long>, today: Long): Long {
        val start = mondayOf(today)
        var sum = 0L
        var d = start
        while (d <= today) {
            sum += msOn(map, d)
            d++
        }
        return sum
    }

    fun streakDays(map: Map<String, Long>, today: Long): Int {
        var cursor = when {
            msOn(map, today) > 0L -> today
            msOn(map, today - 1) > 0L -> today - 1
            else -> return 0
        }
        var streak = 0
        while (msOn(map, cursor) > 0L) {
            streak++
            cursor--
        }
        return streak
    }

    fun heatLevel(ms: Long): Int = when {
        ms <= 0L -> 0
        ms < LEVEL1_MS -> 1
        ms < LEVEL2_MS -> 2
        ms < LEVEL3_MS -> 3
        else -> 4
    }

    fun grid(map: Map<String, Long>, today: Long, weeks: Int = WEEKS): List<List<DayCell>> {
        val n = weeks.coerceAtLeast(1)
        var monday = mondayOf(today) - 7L * (n - 1)
        val columns = ArrayList<List<DayCell>>(n)
        for (w in 0 until n) {
            val column = ArrayList<DayCell>(7)
            for (dow in 0..6) {
                val ed = monday + dow
                val future = ed > today
                val ms = if (future) 0L else msOn(map, ed)
                column.add(DayCell(ed, dayKeyOf(ed), ms, heatLevel(ms), future))
            }
            columns.add(column)
            monday += 7
        }
        return columns
    }

    // 第551批：统计总览日历首行读屏纯逻辑——「今日 X · 本周 Y · 连续阅读 Z 天」视觉单行省略长尾折外且无整句读屏。
    // 此口径与总览行拼装同源（调用方以同一 today/week/formatSpent 文本传入），时长格式化委托 formatSpentText 注入，避免本文件反依 MediaLibraryQuery。
    fun statRowContentDescription551(todayText: String, weekText: String, streakDays: Int): String =
        "今日 " + todayText.trim() + " · 本周 " + weekText.trim() + " · 连续阅读 " + streakDays.coerceAtLeast(0) + " 天"

    // 第551批：统计总览近12周热力图整图读屏纯逻辑——84 个色块 Box 无文字无点击焦点，读屏完全跳过热力图、只听图下说明行不知分布。
    // 此口径回「近12周阅读热力图，共 N 个活跃日，累计 <formatSpentText(总量)>，最长单日 <最高日的 <dateText>>>」整句；
    // 无活跃日只回「近12周阅读热力图，暂无阅读记录」；future 格与零毫秒不计、负毫秒钳零、空weeks 回暂无口径。总量与最长单日由注入格式化口径（调用方以 MediaLibraryQuery.formatSpent 传入），并列最高单日取输入顺序首个（grid 按周列序调用方已排好序）。
    fun heatmapContentDescription551(cells: List<DayCell>, formatSpentText: (Long) -> String): String {
        val active551 = cells.filter { !it.future && it.ms > 0L }
        if (active551.isEmpty()) return "近12周阅读热力图，暂无阅读记录"
        val total551 = active551.sumOf { it.ms }
        val best551 = active551.maxByOrNull { it.ms } ?: return "近12周阅读热力图，暂无阅读记录"
        return "近12周阅读热力图，共 " + active551.size + " 个活跃日，累计 " + formatSpentText(total551) +
            "，最长单日 " + formatSpentText(best551.ms) + "（" + best551.dateText + "）"
    }

    fun summary(map: Map<String, Long>, today: Long, weeks: Int = WEEKS): Summary {
        val norm = normalize(map)
        return Summary(
            todayMs = msOn(norm, today),
            weekMs = weekMs(norm, today),
            streakDays = streakDays(norm, today),
            weeks = grid(norm, today, weeks)
        )
    }

    /** 兼容旧命名：把毫秒转当天 epochDay。 */
    fun dateOf(epochMs: Long): Long = todayEpochDay(epochMs)
}
