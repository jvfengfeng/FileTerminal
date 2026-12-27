package me.zhanghai.android.files.ui.reader

/** 小说预计阅读速度档位纯逻辑：300 / 500 / 800 / 1200 字每分钟四档，默认 500（与旧版估算口径一致）。
 *  仅作为 ReadingTimeEstimate 的 cpm 入参，改变预计/剩余时长，不影响正文排版与进度。
 *  档位由调用方持久化到 reader_prefs 的 reading_speed 键（新可选键，旧数据回退默认 500）；
 *  restoreIndex 非法回退默认档，step 钳制在档位范围内不回绕。 */
object ReadingSpeed {
    const val PREF_KEY = "reading_speed"
    val VALUES_CPM = listOf(300, 500, 800, 1200)
    const val DEFAULT_INDEX = 1
    val DEFAULT_CPM: Int = VALUES_CPM[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in VALUES_CPM.indices) raw else DEFAULT_INDEX

    fun cpmOf(index: Int): Int = VALUES_CPM[restoreIndex(index)]

    fun label(index: Int): String = cpmOf(index).toString() + " 字/分"

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(VALUES_CPM.indices)

    fun next(index: Int): Int = step(index, 1)
}
