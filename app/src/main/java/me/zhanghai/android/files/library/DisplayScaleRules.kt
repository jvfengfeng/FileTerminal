package me.zhanghai.android.files.library

// 第187批：字体缩放与系统显示纯逻辑（不作 Android 调用）：行高随系统字号放大、密度触控下限、深色主题建议。
object DisplayScaleRules {

    /** 系统字号缩放钳制下限：小于 1.0 不缩小（防极小字号看不清），大于上限钳上限防面板溢出。 */
    const val MIN_FONT_SCALE = 1.0f
    const val MAX_FONT_SCALE = 2.0f

    /** 触控目标下限 dp（无障碍口径 48）。 */
    const val MIN_TOUCH_TARGET_DP = 48

    /** 字体缩放归一：NaN/Inf/零负回 1.0；小于 1.0 回 1.0；大于 2.0 钳 2.0；其余原样。 */
    fun normalizeFontScale(rawFontScale: Float): Float =
        if (rawFontScale.isNaN() || rawFontScale.isInfinite() || rawFontScale < MIN_FONT_SCALE) MIN_FONT_SCALE
        else minOf(rawFontScale, MAX_FONT_SCALE)

    /** 有效行高（dp）：存档行高乘归一字体缩放并向上取整钳到下限；字体未放大量级不变。例：44dp 与缩放 1.3 得 58（57.2 上取整）。 */
    fun effectiveRowHeightDp(storedDp: Int, fontScale: Float): Int {
        val base = storedDp.coerceAtLeast(1)
        val scaled = (base.toFloat() * normalizeFontScale(fontScale) + 0.999f).toInt()
        return scaled.coerceAtLeast(base)
    }

    /** 触控尺寸下限：请求值钳到不小于 48dp（密度极端值下图标按钮不小于可达下限）。 */
    fun touchTargetDp(requestedDp: Int): Int =
        if (requestedDp < MIN_TOUCH_TARGET_DP) MIN_TOUCH_TARGET_DP else requestedDp

    /** 是否达标：边长不小于 48dp。 */
    fun isTouchTargetOk(sizeDp: Int): Boolean = sizeDp >= MIN_TOUCH_TARGET_DP

    /** 深色模式下亮底阅读主题是否应建议切夜间：当前主题为亮底档（纸上白与护眼与羊皮纸）且系统深色时建议；夜间与纯黑与浅色模式不建议。 */
    fun suggestsDarkReaderTheme(systemDark: Boolean, isDarkReaderTheme: Boolean): Boolean =
        systemDark && !isDarkReaderTheme

    // 第353批：顶栏双行标题副行显隐纯逻辑——标题主行(16sp/行高24sp)加副行(11sp/行高16sp)共40sp，
    // CenterAlignedTopAppBar 容器固定64dp：归一字号1.5时60dp可容、1.6时64dp临界、2.0时80dp溢出裁切副行
    // 与图标重叠；归一超1.5只留主行单行省略（24sp乘2.0=48dp仍在容器内），副行容量信息改由空间分析对话框
    // 同数据可达（根目录统计与空间分析同源 VaultManager.stats 与 spaceAnalysis 的占用口径），不新增设置项。
    /** 顶栏副行是否可显：归一字号不超1.5且确有副行内容时显；NaN与零负归一1.0按可显，超上限钳2.0按不可显。 */
    fun topBarSubtitleVisible353(fontScale: Float, hasSubtitle: Boolean): Boolean =
        hasSubtitle && normalizeFontScale(fontScale) <= 1.5f

    // 第354批：RTL 图标镜像纯逻辑——返回箭头与上一页与上一集等方向性图标在 RTL 下需水平镜像（当前 Compose
    // 侧 Icons.Filled.ArrowBack 与 KeyboardArrowLeft 与 KeyboardArrowRight 均无自动镜像，LTR 原样不翻）；
    // 调用方读 LocalLayoutDirection 判定后以 scaleX -1 翻转已导入图标（不新增图标符号），非方向图标与滑杆不走此口径。
    /** 当前布局是否为 RTL（调用方以 LocalLayoutDirection 是否 Rtl 传入），决定方向图标是否镜像。 */
    fun mirroringNeeded354(isRtl: Boolean): Boolean = isRtl

    /** 镜像后的水平缩放因子：需镜像取 -1（翻转），否则 1（原样），供 graphicsLayer scaleX 使用。 */
    fun mirrorScaleX354(isRtl: Boolean): Float = if (mirroringNeeded354(isRtl)) -1f else 1f
}
