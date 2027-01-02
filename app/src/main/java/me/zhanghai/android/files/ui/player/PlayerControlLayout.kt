package me.zhanghai.android.files.ui.player

/** 第 82 批播放器布局纯逻辑：底栏常驻/溢出分组、拖动预览与底栏时间去重、字幕避开控制栏的底部留白。
 *  只决定显示分组与文案，不改播放逻辑与数据格式。 */
object PlayerControlLayout {

    // 第238批：字幕底部留白按底栏实高档位口径换算——旧固定 96dp 对紧凑行高档过抬而离画面底过远、宽松档可能不足被底栏压住；底栏实高 = 滑条行约 48dp + 键位行高档位值 + 上下内边距 8dp，留白取实高再加 8dp 间隔
    fun subtitleBottomPaddingDp(controlsVisible: Boolean, inPip: Boolean, settingRowHeightDp: Int): Int {
        if (!controlsVisible || inPip) return 0
        val rowDp = settingRowHeightDp.coerceAtLeast(0)
        return 48 + rowDp + 8 + 8
    }

    // 第366批：下拉菜单互斥纯逻辑。倍速/睡眠/字幕延迟/轨道/底栏更多/顶栏更多原为六个独立布尔，开一菜单不关他菜单，不同锚点菜单可在同行互相遮挡；此口径同一时刻至多展开一个（NONE 为无展开）；
    // 收起回调仅当本菜单仍为当前展开时才清空，避免收起迟到覆盖刚打开的新菜单。
    const val MENU_NONE366 = 0
    const val MENU_SPEED366 = 1
    const val MENU_SLEEP366 = 2
    const val MENU_DELAY366 = 3
    const val MENU_TRACK366 = 4
    const val MENU_BOTTOM_MORE366 = 5
    const val MENU_TOP_MORE366 = 6

    fun isMenuExpanded366(menu: Int, openMenu: Int): Boolean = openMenu == menu && menu != MENU_NONE366

    fun dismissMenu366(menu: Int, openMenu: Int): Int = if (openMenu == menu) MENU_NONE366 else openMenu

    // 第238批：中央提示与中央播放钮同位叠放门控——提示在显期间播放钮隐藏（提示本身即当前反馈），避免加速中/亮度音量提示与播控钮同位读两遍
    fun shouldShowCenterPlayButton(hintShowing: Boolean, seekPreviewShowing: Boolean): Boolean = !hintShowing && !seekPreviewShowing

    // 第264批：中央播控钮显隐纯逻辑（缓冲接入）。缓冲指示（PlayerView 的 SHOW_BUFFERING_WHEN_PLAYING）
    // 与中央播控钮同居中央：缓冲期间播控钮须隐藏（缓冲指示即当前反馈），且缓冲为播放中态与暂停双显冲突时只保留缓冲一处。
    fun shouldShowCenterPlayButton(hintShowing: Boolean, seekPreviewShowing: Boolean, buffering: Boolean): Boolean =
        !hintShowing && !seekPreviewShowing && !buffering

    // 第413批：画中画内中央播控钮与底栏显隐统一纯逻辑——顶栏与中央提示在 PiP 内已门控（第177批），
    // 但中央播控钮与底栏 Column 原无 PiP 门控，小窗内可点无反馈钮与普通态同框重叠误导。
    // 此口径：PiP 内两钮全隐，仅普通态按既有三参门控显示；旧三参重载保留供旧测试回归对照不变。
    fun shouldShowCenterPlayButton413(hintShowing: Boolean, seekPreviewShowing: Boolean, buffering: Boolean, inPip: Boolean): Boolean =
        !inPip && shouldShowCenterPlayButton(hintShowing, seekPreviewShowing, buffering)

    // 底栏在普通态为常驻控件行（第238批口径不变，随 controlsVisible 显隐的仅顶栏），本口径只在 PiP 内整栏隐藏避免与系统小窗钮重叠。
    fun shouldShowBottomBar413(inPip: Boolean): Boolean = !inPip
    // 第369批：竖滑亮度音量提示归属纯逻辑——松手或取消只清本手势自己置的那条提示，
    // 不清长按加速/菜单反馈等同槽其它归属文案（原竖滑 onDragEnd 无条件清 hint 会把长按加速提示一并抹掉）；
    // 当前提示非竖滑归属（亮度/音量前缀）时保留原样，空回空串。
    // 第558批：中央提示长文本收口纯逻辑——居中单行提示此前无 maxLines/省略/宽度收口且无读屏整行，长串（如队列移除说明）贴边溢出且读屏只读被截面；
    // 此口径可见文案超 40 字尾截加省略号（与解锁错误行423同上限防撑高），未截断整行经 contentDescription 供读屏（控制字符折单行空格、trim、空回空）。
    fun centerHintText558(hint: String?): String = (hint ?: "").let { if (it.length <= 40) it else it.take(39) + "…" }

    fun centerHintContentDescription558(hint: String?): String = (hint ?: "").replace(Regex("[\r\n\t\u0000-\u001F\u007F]+"), " ").trim()

    fun hintAfterVerticalDrag369(currentHint: String?): String? {
        if (currentHint == null) return null
        return if (currentHint.startsWith("亮度 ") || currentHint.startsWith("音量 ")) null else currentHint
    }

    // 第369批：横滑进度预览与竖滑亮度音量手势同区共存门控——横滑进行中预览气泡在显时，竖滑层竖滑判定
    // 须让位预览（预览即用户当前操作口径），避免一根手指竖滑同时改亮度/音量在预览下方再产第二反馈条同框；
    // 纯口径与 GestureSwipeGate.userSeeking 门控同源，本函数只判预览在显与否。
    fun verticalGestureBlockedBySeekPreview369(seekPreviewShowing: Boolean): Boolean = seekPreviewShowing

    /** 字幕底部留白（dp）：控制栏可见且非画中画时把字幕抬到底栏上方，避免被控制栏遮挡；其余情况 0。 */
    // 第402批：字幕底部留白补系统栏底距——底栏实高含 navigationBars 与 displayCutout 底距（调用方传入），
    // 原留白未计底距，底距大于间隔时末行字幕会被底栏压住；隐藏与小窗仍回零不变。
    fun subtitleBottomPaddingDp402(controlsVisible: Boolean, inPip: Boolean, settingRowHeightDp: Int, bottomInsetDp: Int): Int {
        if (!controlsVisible || inPip) return 0
        val rowDp = settingRowHeightDp.coerceAtLeast(0)
        val insetDp = bottomInsetDp.coerceAtLeast(0)
        return 48 + rowDp + 8 + 8 + insetDp
    }

    fun subtitleBottomPaddingDp(controlsVisible: Boolean, inPip: Boolean): Int =
        if (controlsVisible && !inPip) 96 else 0

    /** 底栏常驻控件（按出现顺序）：队列相关与倍速/睡眠/画面/字幕开关等高频项常驻，其余收进「更多设置」菜单。 */
    fun residentBottomKeys(hasQueue: Boolean, pipSupported: Boolean): List<String> {
        val keys = mutableListOf<String>()
        if (hasQueue) { keys.add("上一个"); keys.add("下一个") }
        if (pipSupported) keys.add("小窗")
        keys.addAll(listOf("倍速", "睡眠定时", "画面比例", "设A", "设B", "字幕开关", "搜索字幕", "字幕延迟", "轨道"))
        return keys
    }

    /** 底栏溢出「更多设置」菜单项（原常驻文字按钮，入口不变只是收进菜单）。 */
    fun overflowBottomKeys(): List<String> =
        listOf("循环", "片段标签", "字幕字号", "片尾跳过", "片头跳过", "设置行高", "连播")

    /** 顶栏溢出「更多」菜单项：书签列表与加入分组自顶栏收进菜单，其余高频图标常驻。 */
    fun topOverflowKeys(): List<String> = listOf("书签列表", "加入分组")

    /** 拖动进度时的中央预览文案去重：控制栏可见时底栏已显示完整时间行，中央只显示目标位置时间；
     *  控制栏隐藏时中央显示完整「已播 / 总时长 · 剩余」行（与既有 RemainingTime.controlLine 同口径）。 */
    fun previewLine(seekMs: Long, durationMs: Long, speed: Float, controlsVisible: Boolean): String {
        val pos = seekMs.coerceAtLeast(0L)
        return if (controlsVisible) RemainingTime.format(pos)
        else RemainingTime.controlLine(pos, durationMs, speed)
    }
}
