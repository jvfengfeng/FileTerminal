package me.zhanghai.android.files.filelist

// 大目录排序纯逻辑（第 160 批）：排序键预计算供比较器复用，避免每次比较重算前缀与路径文本。
// 本对象不排序、不读盘；调用方以预计算键排序并保持既有比较顺序与降序反转口径不变。
object LargeDirSortRules {

    /** 万级目录阈值：达到该量级后排序键预计算收益显著；小目录沿用原 comparator 直排。 */
    const val LARGE_LIST_THRESHOLD: Int = 2000

    /** 是否走预计算键排序：列表大小达到阈值时为 true。 */
    fun usePrecomputedKeys(listSize: Int): Boolean = listSize.coerceAtLeast(0) >= LARGE_LIST_THRESHOLD

    /** 名称次序位：以点号或井号开头不重要前缀排后的判据（与 FileSortOptions 既有 Nautilus 口径一致）。 */
    fun isUnimportantName(name: String): Boolean = name.startsWith(".") || name.startsWith("#")

    /** 预计算键：主键由调用方按选项取值，次键为名称重要性位与原始路径文本兜底。
     *  键数组与输入列表同序一一对应，比较时只读键不再调用 name/path 的转换。 */
    data class SortKey(
        val unimportantRank: Int,
        val isDirectoryRank: Int,
        val pathText: String
    )

    fun buildKey(isUnimportant: Boolean, isDirectory: Boolean, pathText: String): SortKey = SortKey(
        unimportantRank = if (isUnimportant) 1 else 0,
        isDirectoryRank = if (isDirectory) 0 else 1,
        pathText = pathText
    )

    /** 两键比较：先名称重要性位、再目录位、最后路径文本，返回升序结论供调用方组合方向反转。 */
    fun compareKeys(a: SortKey, b: SortKey): Int {
        if (a.unimportantRank != b.unimportantRank) return a.unimportantRank - b.unimportantRank
        if (a.isDirectoryRank != b.isDirectoryRank) return a.isDirectoryRank - b.isDirectoryRank
        return a.pathText.compareTo(b.pathText)
    }

    /** 方向应用：降序时整链反转（与既有 reversedCompat 口径一致），其余原样。 */
    fun applyOrder(raw: Int, descending: Boolean): Int = when {
        !descending -> raw
        raw == Int.MIN_VALUE -> Int.MAX_VALUE
        else -> -raw
    }
}
