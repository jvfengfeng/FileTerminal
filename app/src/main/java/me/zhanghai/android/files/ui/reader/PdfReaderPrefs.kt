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
        // 第322批 acceptsInput 注释口径为「空、非数字、溢出或总页数未知」不可提交：
        // 溢出判定以 Long 解析为准（超过 Long 的数字串仍回 null 与既有 9999999999 口径对齐），
        // 下界先在 Long 域减 1 再钳制，避免 Int.MIN_VALUE 减 1 回绕到末页（与目标页钳制契约相反）。
        val n = input?.trim()?.toLongOrNull() ?: return null
        if (n < Int.MIN_VALUE.toLong() || n > Int.MAX_VALUE.toLong()) return null
        return (((n.coerceIn(0L, totalPages.toLong()) - 1L).coerceAtLeast(0L)).toInt())
    }

    /** 第322批：跳转输入是否可提交（可解析为数字且总页数已知）。不可提交时对话框保持打开，
     *  不再静默关闭 dialog 让用户误以为已跳转；与 targetPage 同口径：空、非数字、溢出或总页数未知均为假。 */
    fun acceptsInput(input: String?, totalPages: Int): Boolean = targetPage(input, totalPages) != null

    // 第332批：顶栏页码行与实测统计行同权重挤标题的消解纯逻辑——窄屏时统计行收起只留页码，标题列保底取剩余宽；
    // 本函数只判统计行是否让位，不改页码行与统计行的任何文案口径。
    fun shouldShowMeasuredTopLine332(screenWidthDp: Int, titleMinWidthDp: Int): Boolean {
        val width = screenWidthDp.coerceAtLeast(0)
        val minTitle = titleMinWidthDp.coerceAtLeast(0)
        // 顶栏常驻图标与页码行约占 460dp，标题保底按行宽减该占用判定
        return width - 460 >= minTitle
    }

    // 第332批：设置对话框宽行横滑门控纯逻辑——标签列加控件行总宽超对话框可用宽时整行横滑触达远端按钮；本函数只判是否需要横滑。
    fun shouldScrollSettingRow332(rowContentWidthDp: Int, panelWidthDp: Int): Boolean =
        rowContentWidthDp.coerceAtLeast(0) > panelWidthDp.coerceAtLeast(0) && panelWidthDp > 0

    /** 钳制后的 1 基页码展示（供输入框回填）。 */
    fun displayPage(zeroBasedIndex: Int, totalPages: Int): Int =
        if (totalPages <= 0) 1 else zeroBasedIndex.coerceIn(0, totalPages - 1) + 1

    // 第365批：页码跳转共用提交闸纯逻辑。键盘 Done 与跳转按钮为并列确认入口（与 363 批解锁同病），
    // 此前键盘 Done 在输入可解析即派发、按钮亦可同帧连按触发第二次 jumpTo；
    // 此口径须输入可提交且未在途才放行，调用方派发瞬间先置在途再走本口径，不满足只跳过。acceptsInput 已含总页数与可解析校验同口径。
    fun shouldSubmitJump365(input: String?, totalPages: Int, inFlight: Boolean): Boolean =
        !inFlight && acceptsInput(input, totalPages)

    // 第379批：页码标签点击打开跳页对话框的入口判定纯逻辑。PDF 底层库无页面文本提取 API
    // （android-pdf-viewer 4.0.0 经 PdfTextCopy 核查结论），故本批不实现命中搜索栏，标题栏页码标签
    // 既有读不出搜索入口、亦无跳页触发点——showPageJump 此前全仓无置真处，对话框本身不可达。
    // 修法为页码标签可点直开（与漫画阅读器同口径），本函数只判总页数已知且页码栏显示时可开，
    // 不改 shouldSubmitJump365 与 acceptsInput 既有提交闸口径。
    fun canOpenJump379(pageCount: Int, barVisible: Boolean): Boolean =
        PdfBarVisible.shouldShow(barVisible) && pageCount > 0

    // 第379批：跳页输入框提交按钮启用判定纯逻辑。输入空或不可解析、总页数未知或已在途时禁用，
    // 与 shouldSubmitJump365 同口径（后者再过在途闸防键盘与按钮双入口同帧派发）；此前按钮恒可点、
    // 点后静默无反应（对话框保持打开），现改禁用态明确不可提交，键盘 Done 拒绝路径不变。
    fun jumpConfirmEnabled379(input: String?, totalPages: Int, inFlight: Boolean): Boolean =
        !inFlight && acceptsInput(input, totalPages)

    // 第388批：顶栏页码行无障碍状态描述纯逻辑。页码标签自第379批起可点开跳页对话框，
    // 但仅靠可点外观、屏幕阅读器只读页码文本读不出可跳转入口（底部滑杆已有第351批状态描述同口径）；
    // 此口径可开时报点击打开跳页，不可开时回空串不报误导状态，页码文本口径不变。
    fun pageLineStateDesc388(canOpen: Boolean): String = if (canOpen) "点击打开跳页" else ""

    // 第388批：跳页输入框标签纯逻辑。字段标签报页码（1..总页数）即为唯一范围口径（总页未知回页码两字），
    // 说明行不再复报范围与点跳转按钮的自明动作、只保留超出范围的钳制行为说明，范围只报一处。
    fun jumpFieldLabel388(totalPages: Int): String =
        if (totalPages > 0) "页码（1.." + totalPages + "）" else "页码"

    // 第388批：跳页说明行纯逻辑。只报钳制行为（输入越界落到首尾页）；点跳转按钮的动作由按钮文案自明不再复报。
    // Batch448 PDF settings on-off row a11y state pure logic; matches nightMode state wording pattern.
    fun settingsOnOffStateDesc448(on: Boolean): String = if (on) "已开" else "已关"
    // Batch448 PDF text selection unsupported hint pure logic; vault copy stays blocked by PdfTextCopy.
    fun textSelectHint448(isVault: Boolean): String = if (isVault) "保险箱 PDF 禁止提取文本，页面文字不可选不可复制。" else "所用 PDF 库无页面文本提取接口，页面文字不可选不可复制；双指缩放与双击缩放可用。"
    // 第571批：PDF 设置面板文本提示行读屏纯逻辑——448 提示行在设置面板底部 maxLines=3 尾截，
    // 本地句尾「双指缩放与双击缩放可用」在小宽屏第三行即被截、读屏经行文本仅剩可见截断段（尾句不可达）；
    // 此口径读屏回 448 整句不截断（可见行口径不变），与设置面板其余行读屏整句同分工。
    fun textSelectHintContentDescription571(isVault: Boolean): String = textSelectHint448(isVault)
    // 第571批：PDF 阅读区（PDFView 本体）读屏/长按说明纯逻辑——阅读区 AndroidView 无任何 semantics 或手势拦截，
    // 页面文字长按无选区无复制入口却也无提示，读屏聚焦阅读区只得空白/不可达，与设置面板底部深埋的一行提示同面分叉；
    // 此口径给阅读区补不可选说明（保险箱回禁止提取句、本地回无接口句，同 448 词不另造），
    // 仅作语义说明不拦截手势（双指/双击缩放与滑动翻页仍走库本体），调用方并入阅读区 contentDescription。
    fun pdfPageAreaContentDescription571(isVault: Boolean): String =
        if (isVault) "PDF 页面，保险箱禁止提取文本，页面文字不可选不可复制" else "PDF 页面，所用 PDF 库无页面文本提取接口，页面文字不可选不可复制"
    fun jumpHelperText388(): String = "超出范围会自动钳到第一页或最后一页。"
    // 第521批：PDF 设置面板枚举钮选中态读屏纯逻辑——滚动方向/休息提醒/亮度三组 TextButton 此前只靠圆点前缀与 primary 字色标选中、无 selected 语义，
    // 与页面适应组（415 已接 selected）分叉，读屏不知当前选中哪档；此口径选中回已选中、未选回未选中，与 NovelTopInfo 395/460 同词。
    fun pdfOptionStateDesc521(selected: Boolean): String = if (selected) "已选中" else "未选中"

    // 第521批：PDF 页间距步进端点纯逻辑——页间距以 normalize 钳 0..32 的连续值步进（±2）而非档位下标，
    // 到 0/32 仍恒可用狂点无反馈；此口径当前值已在端点回真（钳后比较，越界就近钳端），界面据此禁用减/加钮，未到端点回假。
    fun pdfSpacingIsMin521(spacing: Int): Boolean = spacing.coerceIn(PdfReaderPrefsLogic.MIN_SPACING, PdfReaderPrefsLogic.MAX_SPACING) <= PdfReaderPrefsLogic.MIN_SPACING

    fun pdfSpacingIsMax521(spacing: Int): Boolean = spacing.coerceIn(PdfReaderPrefsLogic.MIN_SPACING, PdfReaderPrefsLogic.MAX_SPACING) >= PdfReaderPrefsLogic.MAX_SPACING

}


// 第415批：夜间反色与页面适配提示纯逻辑（无 Android 依赖，可单测）——顶栏夜间读数、适配钮文案、切适配后页码对账三处同源判定。
object PdfFitNight415 {
    fun nightLabel415(nightOn: Boolean): String = if (nightOn) "夜间" else "日间"
    fun nightStateDesc415(nightOn: Boolean): String = if (nightOn) "夜间反色已开" else "夜间反色已关"
    fun fitLabel415(fitIndex: Int): String = when (fitIndex.coerceIn(0, 2)) {
        1 -> "适应高度"
        2 -> "适应页面"
        else -> "适应宽度"
    }
    fun normalizeFit415(fitIndex: Int): Int = fitIndex.coerceIn(0, 2)
    fun fitOptionText415(fitIndex: Int, selected: Boolean): String =
        if (selected) "● " + fitLabel415(fitIndex) else fitLabel415(fitIndex)
    fun pageAfterFitChange415(currentPage: Int, totalPages: Int): Int =
        PdfPageJump.displayPage(currentPage, totalPages) - 1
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
