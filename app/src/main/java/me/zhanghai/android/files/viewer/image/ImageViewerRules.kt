package me.zhanghai.android.files.viewer.image

/**
 * 图片查看器纯逻辑（第 150 批）：大图判定与删除后索引钳制，不触 Android，便于单测。
 * EXIF 旋转口径在 reader.ImageDecodeRules（保险箱预览与本地查看器共用同一映射）。
 */
object ImageViewerRules {

    /** ARGB_8888 每像素字节数（与既有口径一致）。 */
    const val BYTES_PER_PIXEL: Long = 4L

    /** 解码内存上限 100 MiB（与 RecordingCanvas 既有口径一致，Long 乘法防溢出）。 */
    const val MAX_BITMAP_SIZE_BYTES: Long = 100L * 1024L * 1024L

    /** 长边超过此值且宽高比悬殊时改走大图视图（与既有 2048、0.5 至 2 口径一致）。 */
    const val LONG_EDGE_PX: Int = 2048

    /**
     * 是否走可缩放分块大图视图：GIF 恒 false（需动图帧，由 Coil 播放）；
     * 尺寸非正（bounds 未读出）恒 false；解码字节超上限 true；
     * 长边超 2048 且宽高比小于 0.5 或大于 2（长图）true；其余 false。
     * 像素乘法全程 Long：旧 Int 乘法在约 23170 乘 23170 时溢出为负而漏判大图。
     */
    fun shouldUseLargeImageView(widthPx: Int, heightPx: Int, isGif: Boolean): Boolean {
        if (isGif) return false
        if (widthPx <= 0 || heightPx <= 0) return false
        val decodedBytes = widthPx.toLong() * heightPx.toLong() * BYTES_PER_PIXEL
        if (decodedBytes > MAX_BITMAP_SIZE_BYTES) return true
        if (maxOf(widthPx, heightPx) > LONG_EDGE_PX) {
            val ratio = widthPx.toFloat() / heightPx.toFloat()
            if (ratio < 0.5f || ratio > 2f) return true
        }
        return false
    }

    /**
     * 删除后当前页索引钳制：新列表为空返回 -1（调用方应关闭查看器）；
     * 否则把原索引钳到新范围。删最后一页时回退到新末页，删中间页时原索引指向下一页不变。
     */
    fun clampIndexAfterDelete(currentItem: Int, newSize: Int): Int {
        if (newSize <= 0) return -1
        return currentItem.coerceIn(0, newSize - 1)
    }
}
