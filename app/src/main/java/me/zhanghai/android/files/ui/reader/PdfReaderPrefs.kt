package me.zhanghai.android.files.ui.reader

/** PDF 阅读器设置的纯逻辑与持久化键（存 pdf_prefs；夜间键沿用既有 "night" 保持向后兼容）。 */
data class PdfReaderSettings(
    val night: Boolean = false,
    /** 页面适应：0=适应宽度 1=适应高度 2=适应页面（对应 AndroidPdfViewer FitPolicy）。 */
    val fitPolicy: Int = 0,
    val fitEachPage: Boolean = true,
    val swipeHorizontal: Boolean = false,
    val pageSnap: Boolean = false,
    /** 页间距（dp 语义的像素值），钳制到 0..32。 */
    val spacing: Int = 8
)

object PdfReaderPrefsLogic {
    const val KEY_NIGHT = "night"
    const val KEY_FIT_POLICY = "fit_policy"
    const val KEY_FIT_EACH_PAGE = "fit_each_page"
    const val KEY_SWIPE_HORIZONTAL = "swipe_horizontal"
    const val KEY_PAGE_SNAP = "page_snap"
    const val KEY_SPACING = "spacing"

    const val MIN_SPACING = 0
    const val MAX_SPACING = 32

    fun normalize(s: PdfReaderSettings): PdfReaderSettings = s.copy(
        fitPolicy = s.fitPolicy.coerceIn(0, 2),
        spacing = s.spacing.coerceIn(MIN_SPACING, MAX_SPACING)
    )

    fun restore(stored: PdfReaderSettings?): PdfReaderSettings = normalize(stored ?: PdfReaderSettings())
}

/** PDF 页码直接跳转的纯逻辑：把用户输入（1 基页码文本）钳到合法页并转 0 基索引。 */
object PdfPageJump {
    /** 输入为空/非数字/总页数未知时返回 null（不跳转）；否则返回钳制后的 0 基索引。 */
    fun targetPage(input: String?, totalPages: Int): Int? {
        if (totalPages <= 0) return null
        val n = input?.trim()?.toIntOrNull() ?: return null
        return (n - 1).coerceIn(0, totalPages - 1)
    }

    /** 第322批：跳转输入是否可提交（可解析为数字且总页数已知）。不可提交时对话框保持打开，
     *  不再静默关闭 dialog 让用户误以为已跳转；与 targetPage 同口径：空、非数字、溢出或总页数未知均为假。 */
    fun acceptsInput(input: String?, totalPages: Int): Boolean = targetPage(input, totalPages) != null

    /** 钳制后的 1 基页码展示（供输入框回填）。 */
    fun displayPage(zeroBasedIndex: Int, totalPages: Int): Int =
        if (totalPages <= 0) 1 else zeroBasedIndex.coerceIn(0, totalPages - 1) + 1
}

/** PDF 滚动方向纯逻辑：纵向连续滚动（默认）与横向翻页的切换口径。
 *  底层仍由 swipeHorizontal 布尔持久化（KEY_SWIPE_HORIZONTAL），本对象只提供方向语义与档位恢复，避免 UI 误读布尔含义。 */
object PdfScrollDirection {
    enum class Direction { VERTICAL, HORIZONTAL }

    fun fromStored(swipeHorizontal: Boolean): Direction =
        if (swipeHorizontal) Direction.HORIZONTAL else Direction.VERTICAL

    fun toStored(direction: Direction): Boolean = direction == Direction.HORIZONTAL

    fun toggle(direction: Direction): Direction =
        if (direction == Direction.HORIZONTAL) Direction.VERTICAL else Direction.HORIZONTAL

    fun label(direction: Direction): String = when (direction) {
        Direction.VERTICAL -> "纵向滚动"
        Direction.HORIZONTAL -> "横向翻页"
    }

    /** 无存量(prefs 缺键)时默认纵向；有存量按布尔恢复。 */
    fun restore(hasValue: Boolean, storedSwipeHorizontal: Boolean): Direction =
        if (!hasValue) Direction.VERTICAL else fromStored(storedSwipeHorizontal)
}
