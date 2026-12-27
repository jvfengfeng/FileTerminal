package me.zhanghai.android.files.ui.player

import androidx.media3.ui.AspectRatioFrameLayout

/** 视频画面比例档位纯逻辑：适配/填充/16:9/4:3 四档，默认适配（完整显示）。适配经 Media3 RESIZE_MODE_FIT（完整显示不裁剪）；填充经 RESIZE_MODE_ZOOM（裁剪铺满，保留比例不拉伸）；16:9/4:3 经容器 aspectRatio 按比例居中（FIT 完整显示在指定比例框内，不拉伸变形）。本批刻意不再提供「拉伸」（既有 VideoResizeMode 拉伸档可形变画面，与本批「不拉伸变形」约束冲突，故新档位体系替代其按钮入口，拉伸档不再可选）。
 *  持久化键 __aspect_index__ 存 player_progress（可选新键，旧数据回退适配）。纯判定不直接控制播放器。 */
object VideoAspect {
    const val PREF_KEY = "__aspect_index__"
    val LABELS = listOf("适配", "填充", "16:9", "4:3")
    const val DEFAULT_INDEX = 0
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun next(index: Int): Int = (restoreIndex(index) + 1) % LABELS.size
    fun label(index: Int): String = LABELS[restoreIndex(index)]
    fun media3Mode(index: Int): Int = when (restoreIndex(index)) { 1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM; else -> AspectRatioFrameLayout.RESIZE_MODE_FIT }
    fun aspectRatio(index: Int): Float? = when (restoreIndex(index)) { 2 -> 16f / 9f; 3 -> 4f / 3f; else -> null }
}
