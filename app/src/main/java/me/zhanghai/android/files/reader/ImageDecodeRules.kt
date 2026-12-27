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

    /** 采样后最长边是否在上限内（纯判定）。尺寸 <=0 视为不在上限内（损坏，回退失败处理）。 */
    fun withinEdge(widthPx: Int, heightPx: Int, maxEdgePx: Int): Boolean {
        if (widthPx <= 0 || heightPx <= 0) return false
        val sample = sampleSize(widthPx, heightPx, maxEdgePx)
        val (w, h) = sampledSize(widthPx, heightPx, sample)
        return maxOf(w, h) <= maxEdgePx.coerceAtLeast(1)
    }
}
