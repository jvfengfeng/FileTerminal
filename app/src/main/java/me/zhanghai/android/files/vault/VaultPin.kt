package me.zhanghai.android.files.vault

import java.util.Locale

/** 保险箱条目置顶排序纯逻辑（第 66 批）：置顶项在同目录最前，多个置顶按置顶时间倒序
 *  （最近置顶在前）、时间相同按名称稳定排序；非置顶保持既有口径（文件夹在前、名称升序）。
 *  pinnedAt<=0 视为未置顶；旧索引无该字段读为 0（向后兼容）。 */
object VaultPin {

    fun isPinned(pinnedAt: Long): Boolean = pinnedAt > 0L

    /** 置顶时间戳：置顶时取当前时间，取消置顶清 0。 */
    fun toggleStamp(currentPinnedAt: Long, nowMs: Long): Long = if (isPinned(currentPinnedAt)) 0L else nowMs.coerceAtLeast(1L).coerceAtLeast(0L)

    fun clampedPinnedAt(raw: Long): Long = if (raw > 0L) raw else 0L

    /** 第201批：同组同名（仅大小写有别）次级键：原文精确比较定终局，防大小写双生名靠插入序跳动。 */
    fun tieBreakName(aName: String, bName: String): Int = aName.compareTo(bName)

    /** 同目录排序比较器：置顶组（按 pinnedAt 倒序、再名称）在文件/文件夹分组之前；
     *  非置顶组保持既有「文件夹优先、名称升序」。大小写仅差一字的同名对子由 tieBreakName 定终局。 */
    fun compareNodes(
        aPinnedAt: Long, aIsDirectory: Boolean, aName: String,
        bPinnedAt: Long, bIsDirectory: Boolean, bName: String
    ): Int {
        val aP = clampedPinnedAt(aPinnedAt)
        val bP = clampedPinnedAt(bPinnedAt)
        val aPin = aP > 0L
        val bPin = bP > 0L
        if (aPin != bPin) return if (aPin) -1 else 1
        if (aPin && bPin) {
            if (aP != bP) return bP.compareTo(aP)
            // 第142批：同置顶时间先文件夹优先（与非置顶一致），再名称升序，防同长两项靠插入序跳动
            if (aIsDirectory != bIsDirectory) return if (aIsDirectory) -1 else 1
            val pinnedNameCmp = aName.lowercase(Locale.ROOT).compareTo(bName.lowercase(Locale.ROOT))
            return if (pinnedNameCmp != 0) pinnedNameCmp else tieBreakName(aName, bName)
        }
        if (aIsDirectory != bIsDirectory) return if (aIsDirectory) -1 else 1
        val nameCmp = aName.lowercase(Locale.ROOT).compareTo(bName.lowercase(Locale.ROOT))
        return if (nameCmp != 0) nameCmp else tieBreakName(aName, bName)
    }
}
