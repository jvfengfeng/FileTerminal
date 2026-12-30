package me.zhanghai.android.files.reader

import java.util.Locale

/**
 * Manga auto-trim pure logic (batch 60).
 * Caller supplies row/col non-blank counts per pixel sampling; this file only
 * turns counts into a crop rect. It never touches Bitmap/Android.
 * Blank-pixel thresholding happens in the Activity layer; a row or column whose
 * non-blank count reaches its content ratio counts as content. Full-white pages,
 * tiny images, mismatched sample sizes and over-aggressive rects fall back to full.
 * Coloured borders are non-blank by definition, so they are kept (only near-white
 * borders are trimmed). The original bitmap is never modified; the Activity layer
 * creates a sub-bitmap for display and keeps it in a separate crop cache.
 */
object MangaAutoCrop {
    const val PREF_KEY = "auto_crop_trim"
    const val DEFAULT_ENABLED = false
    const val MIN_DIM_PX = 8
    const val MIN_SIZE_RATIO = 0.12f
    const val MIN_AREA_RATIO = 0.05f
    const val DEFAULT_ROW_CONTENT_RATIO = 0.005f
    const val DEFAULT_COL_CONTENT_RATIO = 0.005f

    fun restore(hasValue: Boolean, stored: Boolean): Boolean = if (hasValue) stored else DEFAULT_ENABLED
    fun next(enabled: Boolean): Boolean = !enabled
    fun shouldCrop(enabled: Boolean): Boolean = enabled
    fun label(enabled: Boolean): String = if (enabled) "Whitetrim on" else "Whitetrim off"

    data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)

    data class CropInput(
        val width: Int,
        val height: Int,
        val nonBlankRows: IntArray,
        val nonBlankCols: IntArray,
        val rowContentRatio: Float = DEFAULT_ROW_CONTENT_RATIO,
        val colContentRatio: Float = DEFAULT_COL_CONTENT_RATIO,
        val minSizeRatio: Float = MIN_SIZE_RATIO,
        val minAreaRatio: Float = MIN_AREA_RATIO
    )

    fun isFullRect(rect: CropRect, width: Int, height: Int): Boolean =
        rect.left == 0 && rect.top == 0 && rect.width == width && rect.height == height

    fun computeCrop(input: CropInput): CropRect {
        val w = input.width
        val h = input.height
        val full = CropRect(0, 0, w.coerceAtLeast(0), h.coerceAtLeast(0))
        if (w < MIN_DIM_PX || h < MIN_DIM_PX) return full
        if (input.nonBlankRows.size != h || input.nonBlankCols.size != w) return full
        val rowNeed = (w * input.rowContentRatio).toInt().coerceAtLeast(1)
        val colNeed = (h * input.colContentRatio).toInt().coerceAtLeast(1)
        var top = -1
        var bottom = -1
        for (y in 0 until h) {
            if (input.nonBlankRows[y] >= rowNeed) { if (top < 0) top = y; bottom = y }
        }
        if (top < 0) return full
        var left = -1
        var right = -1
        for (x in 0 until w) {
            if (input.nonBlankCols[x] >= colNeed) { if (left < 0) left = x; right = x }
        }
        if (left < 0) return full
        val cw = right - left + 1
        val ch = bottom - top + 1
        // Batch 321: a rect keeping almost the whole frame is a scan border, not
        // meaningful margin; trimming a 1-2px sliver only shifts the page and can
        // clip edge art. Keep the full frame when both dimensions keep >=95%.
        if (cw >= w * 0.95f && ch >= h * 0.95f) return full
        if (cw < w * input.minSizeRatio || ch < h * input.minSizeRatio) return full
        if (cw.toLong() * ch.toLong() < w.toLong() * h.toLong() * input.minAreaRatio) return full
        return CropRect(left, top, cw, ch)
    }

    fun isValid(rect: CropRect, width: Int, height: Int): Boolean =
        width > 0 && height > 0 &&
            rect.left >= 0 && rect.top >= 0 && rect.width > 0 && rect.height > 0 &&
            rect.left + rect.width <= width && rect.top + rect.height <= height

    fun cacheKey(index: Int, width: Int, height: Int, rect: CropRect): String =
        String.format(Locale.ROOT, "crop-%d-%dx%d-%d,%d,%dx%d", index, width, height, rect.left, rect.top, rect.width, rect.height)

    fun croppedFraction(rect: CropRect, width: Int, height: Int): Float {
        if (width <= 0 || height <= 0) return 0f
        val keep = rect.width.toFloat() * rect.height.toFloat() / (width.toFloat() * height.toFloat())
        return (1f - keep).coerceIn(0f, 1f)
    }
}
