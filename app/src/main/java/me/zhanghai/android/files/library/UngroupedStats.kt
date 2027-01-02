package me.zhanghai.android.files.library

/** 媒体库未分组条目统计纯逻辑：已加入媒体库但未加入任何分组的条目数（与 MediaLibrary.ungroupedItems 同口径）。
 *  groupedKeys 由调用方按作用域传入（分组内全部条目 key 集合）；scopedCounts 额外按作用域隔离：
 *  scope="vault" 只计保险箱条目（v: key），其余（含本地）只计非保险箱条目。
 *  调用方在统计总览中以 dataScope 传入（overview==null 时不展示，保险箱锁定时不显示保险箱统计）。
 *  纯内存计算，不解密、不落盘。 */
object UngroupedStats {
    data class Count(val total: Int, val ungrouped: Int)

    fun counts(entries: List<MediaEntry>, groupedKeys: Set<String>): Count =
        Count(total = entries.size, ungrouped = entries.count { it.item.key !in groupedKeys })

    fun scopedCounts(entries: List<MediaEntry>, scope: String, groupedKeys: Set<String>): Count {
        val wantVault = scope == "vault"
        return counts(entries.filter { it.item.key.startsWith("v:") == wantVault }, groupedKeys)
    }

    /** 文案：总数为 0 时只显示「未分组 0 项」；有条目时附总数对照。 */
    fun lineOf(c: Count): String =
        if (c.total <= 0) "未分组 0 项" else "未分组：" + c.ungrouped + " 项（共 " + c.total + " 项）"

    fun summaryLine(c: Count): String = lineOf(c)

    // 第456批：统计弹窗同屏去重纯逻辑。弹窗首行已报作用域总数，lineOf 的括号总数在同屏重复同数；
    // 此口径弹窗行只报未分组数（总数为零仍回零值短行），导出文本与 lineOf/summaryLine 原口径不变。
    fun dialogLine456(c: Count): String =
        if (c.total <= 0) "未分组 0 项" else "未分组：" + c.ungrouped + " 项"
}
