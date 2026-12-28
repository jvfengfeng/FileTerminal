package me.zhanghai.android.files.ui.player

/**
 * 深色模式对比度修复纯逻辑（第 153 批）：选中强调色与禁用灰在播放器黑栏上、小说标题色在阅读底色上，
 * 以及媒体库热力图空格在明暗面上的取值判定。不触 Android/Compose，便于单测手工复算（WCAG 亮度口径同 ContrastGuard）。
 */
object ContrastFix153 {

    /** 播放器黑栏叠加最坏亮视频（白）后的有效底色等价灰阶：alpha 0.6 黑叠白得 666666（0.6*0+0.4*255=102）。 */
    const val PLAYER_BAR_EFFECTIVE_OVER_WHITE: Long = 0xFF666666L

    /** 播放器选中强调色（旧 8AB4F8 对有效底仅约 2.7 不达大字 3.0；新 A8C7FA 对白字底约 3.3 达标且与白区分）。 */
    const val PLAYER_SELECTED_BLUE: Long = 0xFFA8C7FAL

    /** 禁用灰（旧 BDBDBD 对有效底约 1.8 与正常白难区分；新 E0E0E0 对有效底约 4.35、可读且明显次于白）。 */
    const val PLAYER_DISABLED_GRAY: Long = 0xFFE0E0E0L

    /** 小说阅读底色标题色三档修正值（羊皮纸 7A4E26、夜间 A8A8C8、纯黑 9A9AC0），其余两档原值已达标。 */
    val NOVEL_TITLE_FIX: Map<String, Long> = mapOf(
        "羊皮纸" to 0xFF7A4E26L,
        "夜间" to 0xFFA8A8C8L,
        "纯黑" to 0xFF9A9AC0L
    )

    /** 热力图空格色按面明暗选择：浅面沿用 E8E8E8（白面比 1.23 作装饰块既有）；深面改 49454F（M3 深色面变体灰、与深面比约 1.83 可见为块而非亮白扎眼块）。 */
    fun heatmapEmptyCellArgb(isDarkSurface: Boolean): Long =
        if (isDarkSurface) 0xFF49454FL else 0xFFE8E8E8L

    /** 黑栏有效底是否达正文对比度（白字 4.5）：供单测与文档复算共用同一判定。 */
    fun meetsWhiteTextOnPlayerBar(alpha: Double): Boolean =
        ContrastGuard.contrastRatio(0xFFFFFFFFL, effectiveBarOverWhite(alpha)) >= 4.5

    fun effectiveBarOverWhite(alpha: Double): Long =
        ContrastGuard.blendedArgb(0xFF000000L, alpha, 0xFFFFFFFFL)
}
