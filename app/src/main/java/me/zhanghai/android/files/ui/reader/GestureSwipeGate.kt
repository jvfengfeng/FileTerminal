package me.zhanghai.android.files.ui.reader

/**
 * 漫画翻页滑动与缩放的冲突门禁（第 98 批纯逻辑）：
 * 双击放大后页面以 graphicsLayer 倍率显示，但 HorizontalPager 的
 * userScrollEnabled 未随倍率关闭，横滑会同时翻页、把放大页拖走。
 * 门禁口径：仅当倍率未放大（isZoomed=false）时允许翻页滑动；
 * 放大状态下横滑不翻页（待后续平移手势接入前先止血）。
 */
object GestureSwipeGate {

    // 第274批：播放器视频层与控制层手势门禁纯逻辑——拖滑杆期间底层横滑 seek 与竖滑亮度音量不响应，单击显隐在滑杆拖动中不触发；滑杆未拖时三层协同不变。
    fun playerDragAllowsLayerGesture(userSeeking: Boolean): Boolean = !userSeeking

    fun playerTapAllowsToggle(userSeeking: Boolean): Boolean = !userSeeking

    fun playerSeekAllowsScrub(userSeeking: Boolean): Boolean = !userSeeking

    // 第274批：漫画双击延迟纯逻辑——双击等待窗内单击先执行翻页会与随后双击缩放叠加误触；本口径持双击等待时单击不翻页仅显隐，等待窗后翻页恢复。
    fun mangaTapAllowsPageTurn(zoomed: Boolean, doubleTapPending: Boolean): Boolean = !zoomed && !doubleTapPending

    // 第274批：漫画边缘单击归显隐纯逻辑——边缘热区单击在放大或双击等待中不翻页，统一走显隐分支与翻页门禁同源。
    fun mangaEdgeTapTogglesBars(zoomed: Boolean, doubleTapPending: Boolean): Boolean = zoomed || doubleTapPending

    /** 当前倍率下是否允许 HorizontalPager 的用户横滑翻页。 */
    fun allowPagerSwipe(scale: Float): Boolean = !MangaZoomLock.isZoomed(scale)

    fun allowPagerSwipeWithDoubleTap(scale: Float, doubleTapPending: Boolean): Boolean = allowPagerSwipe(scale) && !doubleTapPending

    /** 供 HorizontalPager.userScrollEnabled 直接绑定（与 allowPagerSwipe 同口径）。 */
    fun pagerUserScrollEnabled(scale: Float): Boolean = allowPagerSwipe(scale)
}
