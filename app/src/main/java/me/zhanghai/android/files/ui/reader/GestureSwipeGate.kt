package me.zhanghai.android.files.ui.reader

/**
 * 漫画翻页滑动与缩放的冲突门禁（第 98 批纯逻辑）：
 * 双击放大后页面以 graphicsLayer 倍率显示，但 HorizontalPager 的
 * userScrollEnabled 未随倍率关闭，横滑会同时翻页、把放大页拖走。
 * 门禁口径：仅当倍率未放大（isZoomed=false）时允许翻页滑动；
 * 放大状态下横滑不翻页（待后续平移手势接入前先止血）。
 */
object GestureSwipeGate {

    /** 当前倍率下是否允许 HorizontalPager 的用户横滑翻页。 */
    fun allowPagerSwipe(scale: Float): Boolean = !MangaZoomLock.isZoomed(scale)

    /** 供 HorizontalPager.userScrollEnabled 直接绑定（与 allowPagerSwipe 同口径）。 */
    fun pagerUserScrollEnabled(scale: Float): Boolean = allowPagerSwipe(scale)
}
