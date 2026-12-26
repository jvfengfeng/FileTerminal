package me.zhanghai.android.files.ui.player

import androidx.media3.ui.AspectRatioFrameLayout

/** 视频画面比例三档纯逻辑（适应/填充/拉伸），映射到 Media3 AspectRatioFrameLayout 常量并持久化档位序号。
 *  FIT=适应（黑边完整显示）、ZOOM=填充（裁剪铺满）、FILL=拉伸（填满画布可能变形）。 */
object VideoResizeMode {
    const val PREF_KEY = "__resize_mode__"
    const val MODE_FIT = 0
    const val MODE_FILL_CROP = 1
    const val MODE_STRETCH = 2
    val MODES = listOf(MODE_FIT, MODE_FILL_CROP, MODE_STRETCH)

    fun restore(raw: Int): Int = if (raw in MODES) raw else MODE_FIT

    fun next(current: Int): Int = when (restore(current)) {
        MODE_FIT -> MODE_FILL_CROP
        MODE_FILL_CROP -> MODE_STRETCH
        else -> MODE_FIT
    }

    fun toMedia3(mode: Int): Int = when (restore(mode)) {
        MODE_FILL_CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        MODE_STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    fun label(mode: Int): String = when (restore(mode)) {
        MODE_FILL_CROP -> "填充"
        MODE_STRETCH -> "拉伸"
        else -> "适应"
    }

    /** 给定画布与视频宽高比，计算显示尺寸（像素）：适应=完整包含留黑边，填充=覆盖裁剪，拉伸=填满画布（可能变形）。
     *  非正尺寸回退画布尺寸/原尺寸，保证纯函数全 defined。 */
    fun displaySize(canvasW: Float, canvasH: Float, videoAspect: Float, mode: Int): Pair<Float, Float> {
        if (canvasW <= 0f || canvasH <= 0f || !canvasW.isFinite() || !canvasH.isFinite()) return 0f to 0f
        if (!videoAspect.isFinite() || videoAspect <= 0f) return canvasW to canvasH
        val canvasAspect = canvasW / canvasH
        return when (restore(mode)) {
            MODE_STRETCH -> canvasW to canvasH
            MODE_FILL_CROP -> if (videoAspect > canvasAspect) (canvasH * videoAspect) to canvasH else canvasW to (canvasW / videoAspect)
            else -> if (videoAspect > canvasAspect) canvasW to (canvasW / videoAspect) else (canvasH * videoAspect) to canvasH
        }
    }
}
