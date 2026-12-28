package me.zhanghai.android.files.library

/** 媒体库条目备注的纯逻辑：规范化（去首尾空白、单条上限）与卡片摘要截断。 */
object EntryNotes {
    const val MAX_NOTE_CHARS = 200
    const val SUMMARY_CHARS = 40

    fun normalize(raw: String?): String = (raw ?: "").trim().take(MAX_NOTE_CHARS)

    fun summary(note: String, limit: Int = SUMMARY_CHARS): String {
        val n = normalize(note)
        if (n.length <= limit.coerceAtLeast(0)) return n
        return n.take(limit.coerceAtLeast(0)).trimEnd() + "…"
    }

    // 第169批：备份导入的自定义封面文件名归一——只接受裸文件名（无路径分隔、非空、长度有限），
    // 防止备份携带路径穿越值污染 coversDir 引用；不符合一律视为无自定义封面。
    fun normalizeCoverName(raw: String?): String? {
        val n = (raw ?: "").trim()
        if (n.isEmpty() || n.length > 80) return null
        if (n.contains('/') || n.contains('\\')) return null
        if (n == "." || n == "..") return null
        if (n.any { it.code < 32 }) return null
        return n
    }
}

/** 单个漫画条目的阅读偏好（模式/方向/适应方式）；null 表示未为该条目单独设置，应回退全局默认。 */
data class MangaItemPrefs(
    val mode: Int = 0,
    val rtl: Boolean = false,
    val fitWidth: Boolean = false,
    /** 双页时「封面单独一页」开关；旧 JSON 无此字段时为 false。 */
    val coverAlone: Boolean = false
)

object MangaItemPrefsLogic {
    /** 模式钳制到现有档位（0 单页 / 1 双页 / 2 条漫）。 */
    fun normalize(p: MangaItemPrefs): MangaItemPrefs = p.copy(mode = p.mode.coerceIn(0, 2))

    /** 按条目优先、全局默认兜底的恢复规则。 */
    fun resolve(stored: MangaItemPrefs?, global: MangaItemPrefs): MangaItemPrefs =
        normalize(stored ?: global)

    /** 第144批：全局 manga_prefs 的 mode 裸读恢复钳制（0 单页 / 1 双页 / 2 条漫），与 normalize 同口径。 */
    fun normalizeMode(rawMode: Int): Int = rawMode.coerceIn(0, 2)
}
