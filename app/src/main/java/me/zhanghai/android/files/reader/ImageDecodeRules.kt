package me.zhanghai.android.files.reader

/**
 * 图片解码采样纯逻辑（第 95 批）：由像素尺寸算采样倍数（inSampleSize 语义，2 的幂），
 * 供漫画大页/封面/保险箱预览三处已有的 bounds-first 解码共用同一口径与上限保护。
 * 不触 Bitmap/Android，便于单测；解码仍由各调用方用 BitmapFactory bounds 先行判定后执行。
 */
object ImageDecodeRules {

    /** 漫画页解码后最长边上限（与漫画阅读器既有 2400 口径一致，1920p 屏整页刚好覆盖）。 */
    const val MAX_PAGE_EDGE_PX: Int = 2400

    /** 封面/缩略图最长边上限（与媒体库封面既有 420 口径一致）。 */
    const val MAX_THUMB_EDGE_PX: Int = 420

    /** 保险箱图片预览最长边上限（与保险箱预览既有 2048 口径一致）。 */
    const val MAX_PREVIEW_EDGE_PX: Int = 2048

    /** 采样下限（不采样）。 */
    const val MIN_SAMPLE: Int = 1

    /**
     * 计算采样倍数：满足 maxDim/sample <= maxEdge 的最小 2 的幂（sample 从 1 起倍增），
     * 与 BitmapFactory 期望的 inSampleSize（非 2 的幂会被向下对齐）口径一致。
     * 尺寸 <=0（bounds 未读出/损坏）回退 MIN_SAMPLE，由调用方按解码失败处理；
     * maxEdge <=0 回退 MIN_SAMPLE（不采样）。纯整数除法，手算可验。
     * 例：8000x6000、maxEdge 2400：8000/1>2400 ->2，8000/2=4000>2400 ->4，8000/4=2000<=2400 -> 4。
     */
    fun sampleSize(widthPx: Int, heightPx: Int, maxEdgePx: Int): Int {
        if (widthPx <= 0 || heightPx <= 0) return MIN_SAMPLE
        val edge = maxEdgePx.coerceAtLeast(1)
        val maxDim = maxOf(widthPx, heightPx)
        var sample = MIN_SAMPLE
        while (maxDim / sample > edge) {
            sample *= 2
        }
        return sample
    }

    /** 条漫解码总像素预算（第128批）：条漫长图最长边口径会把超宽长图压到不可读宽度或单页巨幅内存，改按像素预算采样。8MP ≈ 32MB ARGB。 */
    const val MAX_STRIP_PIXELS: Long = 8_000_000L

    /**
     * 条漫模式采样倍数：最小 2 的幂使采样后总像素 <= maxPixels（Long 乘法防溢出）。
     * 例：1200x20000（24MP）预算 8MP：sample1=24M>8M ->2（600x10000=6M<=8M）=2；旧最长边 2400 口径对该图回 16（75px 宽不可读）。
     * 尺寸 <=0 回退 MIN_SAMPLE；maxPixels<=0 钳 1。分页模式不用此函数（仍走 sampleSize 最长边口径）。
     */
    fun sampleSizeForStripPixels(widthPx: Int, heightPx: Int, maxPixels: Long = MAX_STRIP_PIXELS): Int {
        if (widthPx <= 0 || heightPx <= 0) return MIN_SAMPLE
        val budget = maxPixels.coerceAtLeast(1L)
        var sample = MIN_SAMPLE
        while (sample < (1 shl 20) && (widthPx / sample).toLong() * (heightPx / sample).toLong() > budget) {
            sample *= 2
        }
        return sample
    }

    /** 采样后尺寸（整数除法向下，至少 1px）：与 BitmapFactory 实际解码尺寸口径一致（向上取整由解码器处理，此处供缓存字节估算）。 */
    fun sampledSize(widthPx: Int, heightPx: Int, sample: Int): Pair<Int, Int> {
        val s = sample.coerceAtLeast(1)
        val w = (widthPx / s).coerceAtLeast(1)
        val h = (heightPx / s).coerceAtLeast(1)
        return w to h
    }

    /** 解码后 ARGB_8888 字节估算（宽*高*4，Long 防溢出）：供 LRU 缓存占用预估与上限判定。 */
    fun decodedBytes(widthPx: Int, heightPx: Int, sample: Int): Long {
        val (w, h) = sampledSize(widthPx, heightPx, sample)
        return w.toLong() * h.toLong() * 4L
    }

    /**
     * EXIF 朝向到顺时针旋转角度（纯映射）：朝向值由调用方读出后传入，流转与镜像类归并为旋转。
     * 映射：6 与 5 转 90 度，3 转 180 度，8 与 7 转 270 度，其余（含 1 正常、2 镜像、0 未定义）0 度。
     * 镜像类（5 转置、7 横转置）的镜像分量在此不还原，仅方向正确，供保险箱预览旋转校正使用。
     */
    fun exifRotationDegrees(orientation: Int): Int = when (orientation) {
        6, 5 -> 90
        3 -> 180
        8, 7 -> 270
        else -> 0
    }

    // 第223批：EXIF 镜像分量纯判定。朝向 2 水平镜像、4 垂直镜像、5 转置、7 横转置含镜像，
    // 只旋转不翻转会把这四类显示成镜像错误方向的图；旋转侧仍用上面的角度映射保持旧口径。
    fun exifNeedsHorizontalFlip(orientation: Int): Boolean = orientation == 2 || orientation == 5 || orientation == 7

    fun exifNeedsVerticalFlip(orientation: Int): Boolean = orientation == 4

    /** 矩阵变换计划（纯逻辑）：顺时针旋转角、旋转后再水平翻转、旋转后再垂直翻转。无镜像朝向与旧口径逐值一致。 */
    fun exifTransformPlan(orientation: Int): Triple<Int, Boolean, Boolean> =
        Triple(exifRotationDegrees(orientation), exifNeedsHorizontalFlip(orientation), exifNeedsVerticalFlip(orientation))

    /** 旋转后宽高是否互换（90 与 270 度）。 */
    fun exifSwapsDimensions(rotationDegrees: Int): Int = if (rotationDegrees == 90 || rotationDegrees == 270) 1 else 0

    /** 采样后最长边是否在上限内（纯判定）。尺寸 <=0 视为不在上限内（损坏，回退失败处理）。 */
    fun withinEdge(widthPx: Int, heightPx: Int, maxEdgePx: Int): Boolean {
        if (widthPx <= 0 || heightPx <= 0) return false
        val sample = sampleSize(widthPx, heightPx, maxEdgePx)
        val (w, h) = sampledSize(widthPx, heightPx, sample)
        return maxOf(w, h) <= maxEdgePx.coerceAtLeast(1)
    }
    /** 第281批：封面缩略图总像素预算（420 边内约 176400 整数预算取 200000，约 0.8MB ARGB）：采样须同时满足最长边与像素预算，防极端宽高比长图仍解出巨幅位图。 */
    const val MAX_THUMB_PIXELS: Long = 200_000L
    fun sampleSizeForThumb(widthPx: Int, heightPx: Int, maxEdgePx: Int, maxPixels: Long = MAX_THUMB_PIXELS): Int {
        if (widthPx <= 0 || heightPx <= 0) return MIN_SAMPLE
        val byEdge = sampleSize(widthPx, heightPx, maxEdgePx)
        val byPixels = sampleSizeForStripPixels(widthPx, heightPx, maxPixels.coerceAtLeast(1L))
        return maxOf(byEdge, byPixels)
    }
}
