package me.zhanghai.android.files.library

/** 第197批：时间戳可用性与排序键纯逻辑（不依赖 Android、不读系统时钟）。
 *  未知时间口径与既有 formatModified 一致：<=0 为未知（1970 前不可信或缺失）；负值同理。
 *  超大时间戳上限取 9999 年末毫秒：1970..9999 恰为 ReadingCalendar.parseDay 接受的年份区间，
 *  超过该区间 SimpleDateFormat 显示年份位数膨胀、自然日归属无意义，按未知处理避免误导显示与分组。 */
object DateBoundRules {

    /** 9999-12-31 23:59:59.999 的毫秒值 = 253402300799999（手工核算见单测注释）。 */
    const val MAX_KNOWN_EPOCH_MS: Long = 253402300799999L

    /** 是否为已知时间：0 < t <= 上限；<=0 或超上限为未知。 */
    fun isKnown(epochMs: Long): Boolean = epochMs > 0L && epochMs <= MAX_KNOWN_EPOCH_MS

    /** 行时间是否应显示：已知才显示格式化结果，未知返回空串由调用方省略该段（与 VaultRowInfo.baseLine 空段省略衔接）。 */
    fun shouldShowTime(epochMs: Long): Boolean = isKnown(epochMs)

    /** 排序键归一：已知时间原样；未知（<=0 或超上限）钳到 -1，排在所有已知时间之前（ascending 语义下）且互为同键由后续名称与路径键决定。 */
    fun sortKey(epochMs: Long): Long = if (isKnown(epochMs)) epochMs else -1L

    /** 排序键文本（FileListAdapter 预计算键用定长十进制）：已知时间与未知均补齐 20 位，使字典序与数值序一致。 */
    fun sortKeyText(epochMs: Long): String = sortKey(epochMs).toString().padStart(20, '0')
}
