/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.coil

import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.annotation.ColorInt
import androidx.annotation.IntRange
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.DecodeUtils
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.ImageRequest
import coil.request.Options
import coil.request.Parameters
import kotlin.math.roundToInt

fun ImageRequest.Builder.pdfBackgroundColor(@ColorInt backgroundColor: Int): ImageRequest.Builder =
    setParameter(PdfPageFetcher.PDF_BACKGROUND_COLOR_KEY, backgroundColor)

fun ImageRequest.Builder.pdfPageIndex(@IntRange(from = 0) pageIndex: Int): ImageRequest.Builder {
    require(pageIndex >= 0) { "pageIndex must be >= 0." }
    return setParameter(PdfPageFetcher.PDF_PAGE_INDEX_KEY, pageIndex)
}

@ColorInt
fun Parameters.pdfBackgroundColor(): Int? = value(PdfPageFetcher.PDF_BACKGROUND_COLOR_KEY) as Int?

@IntRange(from = 0)
fun Parameters.pdfPageIndex(): Int? = value(PdfPageFetcher.PDF_PAGE_INDEX_KEY) as Int?

/** 第206批：PDF 页面取数边界纯逻辑——页索引钳制到当前总页数内、源尺寸与目标尺寸须为正。
 *  总页数未知或为 0 时页索引返回 null，调用方据此显式失败而非让 PdfRenderer.openPage 抛越界异常；
 *  目标尺寸不足 1px 时返回 null，避免 createBitmap(0 高宽) 崩溃。 */
object PdfPageBounds {
    fun pageIndex(requested: Int, pageCount: Int): Int? {
        if (pageCount <= 0) return null
        return requested.coerceIn(0, pageCount - 1)
    }

    fun srcSize(srcWidth: Int, srcHeight: Int): Pair<Int, Int>? =
        if (srcWidth > 0 && srcHeight > 0) srcWidth to srcHeight else null

    fun dstSize(srcWidth: Int, srcHeight: Int, scale: Double): Pair<Int, Int>? {
        if (srcWidth <= 0 || srcHeight <= 0 || !scale.isFinite() || scale <= 0.0) return null
        val w = (scale * srcWidth).roundToInt()
        val h = (scale * srcHeight).roundToInt()
        return if (w >= 1 && h >= 1) w to h else null
    }
}

class PdfPageFetcher(
    private val options: Options,
    private val openParcelFileDescriptor: () -> ParcelFileDescriptor
) : Fetcher {
    override suspend fun fetch(): FetchResult =
        openParcelFileDescriptor().use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                // 第206批：openPage 越界会抛异常且页数未知时不可回退到第 0 页——先按当前总页数钳制，无法确定时显式失败
                val pageIndex = PdfPageBounds.pageIndex(options.parameters.pdfPageIndex() ?: 0, renderer.pageCount)
                    ?: throw IllegalArgumentException("PDF page count is unknown")
                renderer.openPage(pageIndex).use { page ->
                    val srcSize = PdfPageBounds.srcSize(page.width, page.height)
                        ?: throw IllegalArgumentException("PDF page $pageIndex size ${page.width}x${page.height} is invalid")
                    val srcWidth = srcSize.first
                    val srcHeight = srcSize.second
                    val dstWidth = options.size.widthPx(options.scale) { srcWidth }
                    val dstHeight = options.size.heightPx(options.scale) { srcHeight }
                    val rawScale = DecodeUtils.computeSizeMultiplier(
                        srcWidth = srcWidth,
                        srcHeight = srcHeight,
                        dstWidth = dstWidth,
                        dstHeight = dstHeight,
                        scale = options.scale
                    )
                    val scale = if (options.allowInexactSize) {
                        rawScale.coerceAtMost(1.0)
                    } else {
                        rawScale
                    }
                    // 第206批：缩放后尺寸须为正才创建位图，极小目标尺寸回退显式失败而非 createBitmap 抛错
                    val dstSize = PdfPageBounds.dstSize(srcWidth, srcHeight, scale)
                        ?: throw IllegalArgumentException("PDF page $pageIndex target size is invalid")
                    val width = dstSize.first
                    val height = dstSize.second
                    val config = options.config.toSoftware()
                    val bitmap = createBitmap(width, height, config)
                    val backgroundColor = options.parameters.pdfBackgroundColor() ?: Color.WHITE
                    bitmap.eraseColor(backgroundColor)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    DrawableResult(
                        drawable = bitmap.toDrawable(options.context.resources),
                        isSampled = scale < 1.0,
                        dataSource = DataSource.DISK
                    )
                }
            }
        }

    companion object {
        const val PDF_BACKGROUND_COLOR_KEY = "coil#pdf_background_color"
        const val PDF_PAGE_INDEX_KEY = "coil#pdf_page_index"
    }

    abstract class Factory<T : Any> : Fetcher.Factory<T> {
        override fun create(data: T, options: Options, imageLoader: ImageLoader): Fetcher =
            PdfPageFetcher(options) { openParcelFileDescriptor(data) }

        protected abstract fun openParcelFileDescriptor(data: T): ParcelFileDescriptor
    }
}
