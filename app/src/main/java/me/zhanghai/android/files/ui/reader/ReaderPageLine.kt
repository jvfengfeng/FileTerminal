package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.MangaPaging

/** 第 84 批漫画/PDF 阅读器布局纯逻辑：底栏页码行合并、顶栏次要按钮溢出分组。只决定显示文案与分组。 */
object ReaderPageLine {

    /** 底栏/顶栏页码行合并：页码「当前 / 总页」为基准，剩余页数与预计剩余时间同优先级时只保留预计时间（两者都表达还剩多少，叠显重复），无预计时用剩余页数；无总页（total<=0）返回空串。
     *  pageIndex 为 0 基页码，内部钳制到 0..total-1 后显示 1 基。 */
    fun merged(pageIndex: Int, total: Int, remainingPagesLine: String, remainingTimeLine: String): String {
        if (total <= 0) return ""
        val current = pageIndex.coerceIn(0, total - 1) + 1
        val tail = when {
            remainingTimeLine.isNotBlank() -> remainingTimeLine.trim()
            remainingPagesLine.isNotBlank() -> remainingPagesLine.trim()
            else -> ""
        }
        return if (tail.isEmpty()) current.toString() + " / " + total else current.toString() + " / " + total + " · " + tail
    }

    // 第236批：顶栏模式标记——单页双页条漫在顶栏以短标签区分，关掉设置面板后仍可辨认当前模式；模式值钳到 0..2（0 单页、1 双页、2 条漫，与界面 mode 取值一致）
    fun modeLabel(mode: Int): String = when (mode) {
        1 -> "双页"
        2 -> "条漫"
        else -> "单页"
    }

    // 第266批：设置面板打开时顶栏模式短标签与面板内当前模式按钮同显同义，面板在显期抑制顶栏标签；其余时候保留顶栏标签供关面板后辨认（单页双页条漫）
    fun shouldShowModeLabel(mode: Int, settingsOpen: Boolean): Boolean = !settingsOpen

    // 第331批：单页加载失败行的完整文案纯逻辑——错误原因过长时只保留前段并省略，避免单页或条漫占位撑出画面；
    // 原因缺失时只显页码失败头。调用方对结果加单行省略渲染，本函数只拼文案不截断权威错误对象。
    fun pageFailureText(pageIndex: Int, error: String?): String {
        val head = "第 " + (pageIndex.coerceAtLeast(0) + 1) + " 页加载失败"
        val detail = error?.trim().orEmpty()
        return if (detail.isEmpty()) head else head + "：" + detail
    }

    // 第519批：漫画设置面板步进端点判定纯逻辑——13 行步进「－/＋」钮此前恒可用且色不变，
    // 到首/末档狂点无反馈误以为失效，且与小说面板 460 已禁用端点钮分叉；此口径与 NovelTopInfo
    // stepIndexIsMin/Max460 逐值同源委托（当前下标已恢复合法值域，越界就近钳端），总数非正回假防误禁用。
    fun mangaStepIsMin519(currentIndex: Int, indexCount: Int): Boolean =
        me.zhanghai.android.files.ui.reader.NovelTopInfo.stepIndexIsMin460(currentIndex, indexCount)

    fun mangaStepIsMax519(currentIndex: Int, indexCount: Int): Boolean =
        me.zhanghai.android.files.ui.reader.NovelTopInfo.stepIndexIsMax460(currentIndex, indexCount)

    // 第519批：漫画步进钮读屏文案纯逻辑——「－/＋」单字钮读屏只听符号不知调哪项、当前值多少；
    // 此口径拼「{行标签}减小/增大，当前{当前值}」，端点禁用时后缀「（已是最小/最大）」直报（与 460 端点禁用同源）。
    fun mangaStepButtonLabel519(rowLabel: String, direction: Int, currentLabel: String, isMin: Boolean, isMax: Boolean): String {
        val head519 = rowLabel.trim() + (if (direction < 0) "减小" else "增大") + "，当前" + currentLabel.trim()
        return when {
            direction < 0 && isMin -> head519 + "（已是最小）"
            direction > 0 && isMax -> head519 + "（已是最大）"
            else -> head519
        }
    }
    // 第331批：设置面板宽行横滑门控纯逻辑——标签列 84dp 加控件行总宽超面板可用宽时整行横滑触达远端按钮；本函数只判是否需要横滑。
    fun shouldScrollSettingRow331(rowContentWidthDp: Int, panelWidthDp: Int): Boolean =
        rowContentWidthDp.coerceAtLeast(0) > panelWidthDp.coerceAtLeast(0) && panelWidthDp > 0

    // 第266批：末页页码尾收口——末页时合并行尾巴必为剩余为空或零分钟（与页码同义的空转尾巴），直接只显页码；非末页原样返回既有合并行，total<=0 恒空串
    fun lastPageLine(pageIndex: Int, total: Int, mergedLine: String): String {
        if (mergedLine.isBlank()) return mergedLine
        if (total <= 0) return mergedLine
        val cur = pageIndex.coerceIn(0, total - 1)
        if (cur != total - 1) return mergedLine
        return (cur + 1).toString() + " / " + total
    }
    // 第367批：双页页码口径——可见跨页两页时页码显区间（如 3-4 / 20）而非仅首页，
    // 与单页 merged 同尾口径（预计时间优先于剩余页数），末跨页尾巴收口只显页码（第266批末页口径推广到末跨页）；
    // 单页或跨页仅一页时回落 merged 原样，total<=0 回空串。
    fun spreadPageLabel367(pageIndex: Int, total: Int, perSpread: Int, coverAlone: Boolean, remainingPagesLine: String, remainingTimeLine: String): String {
        if (total <= 0) return ""
        val per = perSpread.coerceAtLeast(1)
        val spread = MangaPaging.spreadOfPage(pageIndex.coerceIn(0, total - 1), per, coverAlone)
        val pages = MangaPaging.pagesOfSpread(spread, per, total, coverAlone)
        if (pages.size < 2) return merged(pageIndex, total, remainingPagesLine, remainingTimeLine)
        val first = pages.first()
        val last = pages.last()
        val head = (first + 1).toString() + "-" + (last + 1).toString() + " / " + total
        if (last >= total - 1) return head
        val tail = when {
            remainingTimeLine.isNotBlank() -> remainingTimeLine.trim()
            remainingPagesLine.isNotBlank() -> remainingPagesLine.trim()
            else -> ""
        }
        return if (tail.isEmpty()) head else head + " · " + tail
    }

    // 第414批：切模式后底栏页码纯逻辑——进度基点由 currentPage 统一（单页与条漫逐页、双页跨页首页），
    // 双页时页码行须显跨页区间而非仅首页（与滑杆按 spread 步进、保存按跨页进度第367批同口径）；
    // 本函数 mask 掉 mode 的 perSpread 与 coverAlone 内部细节，只收当前页、总页与双页两尾巴参数供调用方拼区间。
    fun pageLabelAfterModeSwitch414(currentPage: Int, total: Int, perSpread: Int, coverAlone: Boolean, remainingPagesLine: String, remainingTimeLine: String): String =
        spreadPageLabel367(currentPage, total, perSpread, coverAlone, remainingPagesLine, remainingTimeLine)

    // 第414批：方向感知页码气泡fraction纯逻辑——RTL 时拖动气泡位置镜像（从右起量），与双击翻页 zoneOf 的 RTL 镜像同口径，
    // 避免 RTL 下拇指在右气泡贴左与翻页方向读反；fraction 钳 0..1，非 RTL 原样，total<=0 回 0。
    fun bubbleFraction414(currentPage: Int, total: Int, rtl: Boolean): Float {
        if (total <= 0) return 0f
        val f = ((currentPage.coerceIn(0, total - 1) + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        return if (rtl) 1f - f else f
    }

    // 第414批：顶栏模式标签可见性纯逻辑（收口第266批口径）——设置面板开时抑制顶栏标签防同义双显，关面板后恢复。
    fun shouldShowModeLabel414(mode: Int, settingsOpen: Boolean): Boolean = shouldShowModeLabel(mode, settingsOpen)

    /** 漫画顶栏溢出菜单项：导出本页与加入分组收进「更多」，收藏/书签列表/设置常驻。 */
    fun mangaTopOverflowKeys(): List<String> = listOf("导出本页", "加入分组")

    /** PDF 顶栏溢出菜单项：大纲与缩略图收进「更多」，添加书签/书签列表/夜间切换/设置常驻。 */
    fun pdfTopOverflowKeys(): List<String> = listOf("大纲目录", "页面缩略图")

    // 第417批：双页拖动态页码气泡口径——旧气泡恒按单页 current 加一拼字，与静止页码行的跨页区间不一致，
    // 双页时用户拖动看气泡误以为只停在该页。静止行走 pageLabelAfterModeSwitch414，气泡只报当前跨页区间头回落 merged 单页口径。
    fun bubblePageText417(currentPage: Int, total: Int, perSpread: Int, coverAlone: Boolean): String {
        if (total <= 0) return ""
        val per = perSpread.coerceAtLeast(1)
        val cur = currentPage.coerceIn(0, total - 1)
        val spread = MangaPaging.spreadOfPage(cur, per, coverAlone)
        val pages = MangaPaging.pagesOfSpread(spread, per, total, coverAlone)
        return if (pages.size >= 2) (pages.first() + 1).toString() + "-" + (pages.last() + 1).toString() + " / " + total.toString()
        else (cur + 1).toString() + " / " + total.toString()
    }

    // 第417批：条漫当前页口径——条漫列表首可见项按视口中线落在哪个条目内计当前页，
    // 长页占满整屏时首可见项恒为该长页但用户已读到页尾，底栏页码应报已读到的那一页；
    // 中线落在条目上半部取该条目、下半部取下一条目（仍在视口内时），无可见项回首可见项，有下项未进视口回中线所在项。
    fun stripCurrentPage417(firstVisibleIndex: Int, visibleIndices: List<Int>, middleIndex: Int, total: Int): Int {
        if (total <= 0) return 0
        val first = firstVisibleIndex.coerceIn(0, total - 1)
        if (visibleIndices.isEmpty()) return first
        val mid = middleIndex.coerceIn(0, total - 1)
        val visible = visibleIndices.map { it.coerceIn(0, total - 1) }.toSortedSet()
        return if (visible.contains(mid)) mid else first
    }

    // 第417批：条漫底栏页码行口径——当前页为条漫当前页后走既有合并行（剩余与预计尾口径不变），
    // 本函数只做 mode 到 perSpread 的映射收口：双页恒 2，其余（单页与条漫）恒 1，避免调用方漏传双页档位时区间消失。
    fun perSpreadOfMode417(mode: Int): Int = if (mode == 1) 2 else 1

    // 第528批：跳转输入有效性纯逻辑——弹窗此前恒可点，清空输入点跳转时 pageFromInput 回 null 只静默关窗、
    // 页码不变且无任何反馈，用户误以为已跳转（与组弹窗零勾选假成功同类）；此口径以权威解析同源判定：
    // 能解析出合法页（钳后在范围内）才可跳转，空/非法/无总页恒不可点，输入修正后即恢复。
    fun jumpCanSubmit528(input: String?, totalPages: Int): Boolean =
        MangaPaging.pageFromInput(input, totalPages) != null
    // 第528批：跳转弹窗当前行纯逻辑——下方说明行此前只报越界钳制口径，当前页仅靠回填值与标签 1..总页间接可知；
    // 此口径把当前页与总页并入说明行（与底栏页码行当前/总页同源），回填失效时弹窗内仍可核对当前位置。
    fun jumpCurrentLine528(currentPage: Int, totalPages: Int): String {
        if (totalPages <= 0) return ""
        val cur528 = currentPage.coerceIn(0, totalPages - 1) + 1
        return "当前第 " + cur528 + " / " + totalPages + " 页"
    }
    // 第576批：双页跳转落点预告纯逻辑——跳转弹窗输入框回填当前展示页与钳制说明此前均按单页页码报，
    // 双页模式提交指定页号时实际落点由 MangaPaging.spreadOfPage 按跨页吸附（指定第二页时回落跨页首页），
    // 弹窗内看不到将落哪一跨页区间，与底栏静止行/气泡的跨页区间口径（367/417）分叉；
    // 此口径以目标页索引同源算跨页区间文案（pagesOfSpread 同源），单页/条漫与仅一页跨页回落单页区间文案，
    // 总页非法回空串供调用方门控不显；输入不可解析回空串禁止预告误导页。
    fun jumpTargetLine576(input: String?, totalPages: Int, perSpread: Int, coverAlone: Boolean): String {
        val target576 = MangaPaging.pageFromInput(input, totalPages) ?: return ""
        val per576 = perSpread.coerceAtLeast(1)
        val spread576 = MangaPaging.spreadOfPage(target576, per576, coverAlone)
        val pages576 = MangaPaging.pagesOfSpread(spread576, per576, totalPages, coverAlone)
        if (pages576.size < 2) return "将跳转到第 " + (target576 + 1).toString() + " 页"
        return "将跳转到第 " + (pages576.first() + 1).toString() + "-" + (pages576.last() + 1).toString() + " 页"
    }

    // 第576批：跳转弹窗说明行读屏整句纯逻辑——当前行（528）与钳制说明行（432）为两独立 Text 无语义，
    // 小宽对话框下两行 labelSmall 单行无 maxLines 即自然折行，但读屏依次聚焦只听两截碎文、当前页与总页与钳制口径分置两格；
    // 此口径读屏合并一条「当前第 X / N 页。超出范围会自动钳到第一页或最后一页。」（当前行空回仅钳制句），
    // 双页预告行 576 由调用方并入其尾（另立行调用时以句号拼入同条，空回当前整句），可见三行文案本体不变。
    fun jumpDialogContentDescription576(currentPage: Int, totalPages: Int): String {
        val cur576 = jumpCurrentLine528(currentPage, totalPages)
        val hint576 = jumpHelperText432()
        return if (cur576.isEmpty()) hint576 else cur576 + "。" + hint576
    }

    // B432_JUMP_FIELD_LABEL
    fun jumpFieldLabel432(totalPages: Int): String =
        if (totalPages > 0) "页码（1.." + totalPages + "）" else "页码"

    // B432_JUMP_HELPER
    fun jumpHelperText432(): String = "超出范围会自动钳到第一页或最后一页。"
}