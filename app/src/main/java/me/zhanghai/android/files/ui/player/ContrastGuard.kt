package me.zhanghai.android.files.ui.player

/** 第121批：深/浅色对比度守护纯逻辑（与 AppTheme 的 isSystemInDarkTheme+动态色口径配合）。
 *  硬编码色块（黑栏白字/彩色封面/徽章）不随主题切换，调用方按「是否浅色面」选文字色：浅色面用深字、深色面用白字；
 *  工具栏等始终黑底半透明层不依赖该口径（白字对黑 0.6 叠白底对比度约 5.7，见文档复算）。
 *  本对象只做纯数值判定，供单测手工复算锁定，不引入 Android/Compose 依赖、不读系统主题（主题分支由调用方以 isSystemInDarkTheme 注入）。 */
object ContrastGuard {
    /** ARGB 相对亮度（WCAG）：通道 sRGB 线性化后加权 0.2126/0.7152/0.0722，alpha 通道忽略。 */
    fun luminance(argb: Long): Double {
        fun lin(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.04045) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val a = ((argb shr 24) and 0xFF).toInt()
        if (a == 0) return 0.0
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    /** 两色对比度比 (hi+0.05)/(lo+0.05)，范围 1..21。 */
    fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
        val l1 = luminance(fgArgb)
        val l2 = luminance(bgArgb)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** 前景按 alpha 叠到背景上的有效色（RGB 通道线性混合，alpha 钳 0..1），供半透明层复算。 */
    fun blendedArgb(fgArgb: Long, alpha: Double, bgArgb: Long): Long {
        val a = alpha.coerceIn(0.0, 1.0)
        fun chan(shift: Int): Int {
            val f = ((fgArgb shr shift) and 0xFF).toInt()
            val b = ((bgArgb shr shift) and 0xFF).toInt()
            return (f * a + b * (1.0 - a) + 0.5).toInt().coerceIn(0, 255)
        }
        return (0xFFL shl 24) or ((chan(16).toLong()) shl 16) or ((chan(8).toLong()) shl 8) or chan(0).toLong()
    }

    /** 浅色面判定（亮度 >= 0.5 为浅）：浅色面上应改用深色文字（0xFF000000 系），深色面上用白色系。 */
    fun isLightSurface(bgArgb: Long): Boolean = luminance(bgArgb) >= 0.5

    /** 推荐文字色：浅色面深字、深色面白字（与 MangaBackground.isLight 的 onBackground 口径一致）。 */
    fun recommendedOnColor(bgArgb: Long): Long = if (isLightSurface(bgArgb)) 0xFF000000L else 0xFFFFFFFFL

    /** 是否达到给定最低对比度（默认正文 4.5）。 */
    fun meets(fgArgb: Long, bgArgb: Long, minRatio: Double = 4.5): Boolean = contrastRatio(fgArgb, bgArgb) >= minRatio
}

/** 第121批：彩色徽章/封面的文字色选择纯逻辑（硬编码色块底恒定，白字已够用时不变）。
 *  白字对比不足 4.5 的浅彩底改深字（如浅绿徽章、浅黄封面），深彩底保持白字。 */
object BadgeTextColor {
    const val WHITE_ARGB: Long = 0xFFFFFFFFL
    const val DARK_ARGB: Long = 0xFF212121L
    const val MIN_RATIO: Double = 4.5

    fun textArgbFor(bgArgb: Long): Long =
        if (ContrastGuard.contrastRatio(WHITE_ARGB, bgArgb) >= MIN_RATIO) WHITE_ARGB else DARK_ARGB
}
