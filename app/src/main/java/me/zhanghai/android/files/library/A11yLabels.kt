package me.zhanghai.android.files.library

/** 第 90 批：无障碍状态文案纯逻辑：把「选中/当前/已置顶/已收藏」等状态拼成可朗读文本，
 *  避免仅靠颜色区分（色盲/大字体/读屏下颜色不可靠）。口径：
 *  - 档位按钮：选中在文案后加「（当前）」，未选原样（视觉上由界面同步加粗/主题色或下划线？见 UI 接入）；
 *  - 卡片更多按钮：描述须带条目标题/分组名，否则读屏只听见「更多」不知对谁操作；
 *  - 播放队列行：当前集在标题前加「正在播放：」，且序号与标题合成为一行朗读；
 *  - 评分星：每颗星描述带当前已选星数（如「3 星，当前评分 2 星」），选中态不只靠实心星形；
 *  - 保险箱行：置顶/文件夹类型在名称朗读中点明（文件夹图标原为装饰 null）。 */
object A11yLabels {

    /** 档位/选项文本：selected=true 时追加「（当前）」。 */
    fun optionLabel(label: String, selected: Boolean): String =
        if (selected) label + "（当前）" else label

    /** 条目「更多」按钮描述：标题空时回退通用「更多选项」，避免空白朗读。 */
    fun itemMoreLabel(title: String?): String {
        val t = itemMoreTitle351(title)
        return if (t.isEmpty()) "更多选项" else "更多选项：" + t
    }

    // 第351批：卡片更多按钮描述里的条目标题钳制纯逻辑——长标题原串进读屏描述逐字朗读数十秒且与卡片可见标题同义重复播报；
    // trim 后超 28 字首 13 加省略号加尾 14 共 28 字，短标题与空标题口径不变，实际条目不变。
    const val MAX_ITEM_MORE_TITLE_CHARS: Int = 28
    fun itemMoreTitle351(title: String?): String {
        val raw = title?.trim().orEmpty()
        if (raw.length <= MAX_ITEM_MORE_TITLE_CHARS) return raw
        val head = (MAX_ITEM_MORE_TITLE_CHARS - 1) / 2
        val tail = MAX_ITEM_MORE_TITLE_CHARS - 1 - head
        return raw.substring(0, head) + "…" + raw.substring(raw.length - tail)
    }


    /** 分组「更多」按钮描述。 */
    fun groupMoreLabel(groupName: String?): String {
        val t = itemMoreTitle351(groupName)
        return if (t.isEmpty()) "分组更多选项" else "分组更多选项：" + t
    }

    /** 保险箱节点行更多按钮描述：点明对象名，与置顶/类型朗读口径一致。 */
    fun vaultNodeMoreLabel(nodeName: String?): String {
        val t = itemMoreTitle351(nodeName)
        return if (t.isEmpty()) "更多选项" else "更多选项：" + t
    }

    /** 播放队列行朗读：当前集加前缀，序号与标题合并。 */
    fun episodeLine(index: Int, title: String, isCurrent: Boolean): String {
        val no = index + 1
        val t = title.trim()
        val base = if (t.isEmpty()) "第" + no + "集" else "第" + no + "集：" + t
        return if (isCurrent) "正在播放：" + base else base
    }

    /** 评分星朗读：星数 + 当前已选总评（0 时读「未评分」）。 */
    fun ratingStarLabel(star: Int, currentRating: Int): String {
        val cur = currentRating.coerceIn(0, 5)
        return if (cur == 0) star.toString() + " 星" else star.toString() + " 星，当前评分 " + cur + " 星"
    }

    /** 保险箱行名称朗读：文件夹点明类型，置顶点明已置顶。 */
    fun vaultNodeLabel(name: String, isDirectory: Boolean, pinned: Boolean): String {
        val t = name.trim()
        val kind = if (isDirectory) "文件夹：" else ""
        val pin = if (pinned) "，已置顶" else ""
        return kind + t + pin
    }

    /** 第154批：小说阅读底色圆点朗读——档位名加当前底色后缀（选中由语义 selected 另报，此处文案点明底色名）。 */
    fun readerThemeLabel(themeName: String, selected: Boolean): String =
        if (selected) themeName + "（当前底色）" else themeName

    /** 第154批：播放进度朗读——已播与总时长格式化为分秒，时长未知读「时长未知」。入参为毫秒（调用方已钳非负）。 */
    fun playbackProgressLabel(positionMs: Long, durationMs: Long): String {
        val pos = formatClock(positionMs.coerceAtLeast(0L))
        return if (durationMs > 0L) "已播 " + pos + "，共 " + formatClock(durationMs)
        else "已播 " + pos + "，时长未知"
    }

    // 第351批：页码滑杆状态朗读纯逻辑——标准 Slider 只报百分比，PDF 与漫画页码滑杆补「第X页，共Y页」口径；
    // 当前页越界钳到页数内，总页为空（0 或负）时只读当前页，总页为已读口径不变。
    fun pageSliderLabel351(currentPage: Int, totalPages: Int): String {
        val total = totalPages.coerceAtLeast(0)
        val current = if (total > 0) (currentPage + 1).coerceIn(1, total) else (currentPage + 1).coerceAtLeast(1)
        return if (total > 0) "第" + current + "页，共" + total + "页" else "第" + current + "页"
    }


    private fun formatClock(ms: Long): String {
        val totalSeconds = ms / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return minutes.toString() + "分" + seconds.toString() + "秒"
    }

    /** 第199批：开关状态朗读——checked 为真读「已开启」、为假读「已关闭」；标签为空时只读状态，避免读屏只听见开关声。 */
    fun switchStateLabel(label: String, checked: Boolean): String {
        val state = if (checked) "已开启" else "已关闭"
        val t = label.trim()
        return if (t.isEmpty()) state else t + "，" + state
    }

    /** 第199批：进度条状态朗读——确定型读百分比（整数向下取整并钳 0..100），不确定型读进行中文案。 */
    fun progressStateLabel(fraction: Float?, indeterminateLabel: String): String {
        if (fraction == null) return indeterminateLabel.trim()
        val pct = (fraction.coerceIn(0f, 1f) * 100f).toInt()
        return "已完成 " + pct + "%"
    }

    // 第298批：分组详情显示选项行朗读纯逻辑。行头文本与各档位按钮同为可聚焦节点，
    // 读屏逐个停在「圆角 中」后又停在「中（当前）」，类别与值被拆成两段重复播报；
    // 此口径类别行文案为「圆角选项，当前为中」单段，档位按钮仅读档位名加当前标记，
    // 由调用方把行头设为不可聚焦的纯文本语义（或合并），焦点只落在档位按钮上。
    // 纯函数仅拼装两段文案，不触 Android。
    fun optionGroupLabel(groupName: String, currentLabel: String): String {
        val g = groupName.trim()
        val c = currentLabel.trim()
        return if (g.isEmpty()) c else if (c.isEmpty()) g else g + "选项，当前为" + c
    }

    /** 档位按钮与行头合并前的去重判定：行头已读类别且当前值与按钮文案同值时，按钮只读当前标记。 */
    fun optionButtonLabel(groupName: String, label: String, selected: Boolean): String =
        optionLabel(label, selected)

    /** 第154批：触控目标是否达标（纯判定）——边长小于 48dp 且间距小于 8dp 时需放大或加间距。 */
    fun touchTargetOk(sizeDp: Int, spacingDp: Int): Boolean = sizeDp >= 48 || spacingDp >= 8
}
