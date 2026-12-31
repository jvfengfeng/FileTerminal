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

    // 第223批：动图单帧上限与普通图同口径。GIF 恒走 Coil 不走大图视图，
    // 若单帧无上限，超大 GIF 会以 ORIGINAL 全尺寸解码每帧触发 OOM；调用方超上限时对 Coil 限请求尺寸。
    const val MAX_GIF_FRAME_BYTES: Long = MAX_BITMAP_SIZE_BYTES

    /** 超大动图限尺寸请求上限边长（像素）：2048 见方单帧约 16 MiB，远低于 100 MiB 上限。 */
    const val GIF_REQUEST_MAX_EDGE_PX: Int = 2048

    /** 动图单帧是否超上限（尺寸非正 false 交解码失败口径；Long 乘防溢出）。 */
    fun gifFrameExceedsLimit(widthPx: Int, heightPx: Int): Boolean {
        if (widthPx <= 0 || heightPx <= 0) return false
        return widthPx.toLong() * heightPx.toLong() * BYTES_PER_PIXEL > MAX_GIF_FRAME_BYTES
    }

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

    // 第240批：加载错误短文案纯逻辑。showError 原直接 throwable.toString() 上屏，
    // Coil 与 IO 异常串常含长路径与堆摘要，居中大字全量上屏挤压图片区且与顶栏文件名信息重复；
    // 此口径仅取简单类名加首行截断（路径含斜杠时只留文件名段），未知异常回通用失败文案。
    fun errorShortText(throwable: Throwable?): String {
        if (throwable == null) return "图片加载失败"
        val message = throwable.message?.trim().orEmpty()
        val firstLine = message.lineSequence().firstOrNull()?.trim().orEmpty()
        if (firstLine.isEmpty()) {
            return throwable.javaClass.simpleName.ifEmpty { "图片加载失败" }
        }
        val lastSegment = firstLine.substringAfterLast('/').substringAfterLast('\\')
        val candidate = if (lastSegment.isNotEmpty() && lastSegment.length < firstLine.length) lastSegment else firstLine
        return if (candidate.length > 80) candidate.substring(0, 80) else candidate
    }

    // 第240批：顶栏标题单行省略门控纯逻辑。Toolbar 标题默认可换行或截断方式随主题，
    // 长文件名可能折成两行挤压副标题页码与右侧菜单；此口径判定标题是否需要省略处理（超 4 字才处理，
    // 短文件名原样），界面据此设置 ellipsize END 与 maxLines 1，短名零影响。
    fun titleNeedsEllipsize(title: String?): Boolean {
        return (title?.trim()?.length ?: 0) > 4
    }

    // 第263批：顶栏标题截断纯逻辑。标题门控（titleNeedsEllipsize）只决定是否处理，
    // 截断长度与省略号统一由本函数口径，避免界面侧字面量与门控阈值漂移；
    // 短名原样返回，长名保留前 23 字加省略号共 24 字。
    const val TITLE_MAX_LENGTH: Int = 24

    fun ellipsizedTitle(title: String?): String {
        val text = title?.trim().orEmpty()
        if (!titleNeedsEllipsize(text)) return text
        if (text.length <= TITLE_MAX_LENGTH) return text
        // 第335批：长名保留扩展名（与文本编辑器第241批 displayTitle 同口径），
        // 避免尾截把 .jpg/.png 等格式信息一并截掉、两查看器长标题口径不一致；
        // 无扩展名或扩展名过长时按原尾截口径保留前段。
        val dotIndex = text.lastIndexOf('.')
        val extLength = if (dotIndex > 0) text.length - dotIndex else 0
        if (extLength in 1..12 && TITLE_MAX_LENGTH - 1 - extLength > 0) {
            return text.take(TITLE_MAX_LENGTH - 1 - extLength) + "…" + text.substring(text.length - extLength)
        }
        return text.take(TITLE_MAX_LENGTH - 1) + "…"
    }

    // 第263批：副标题页码显隐纯逻辑。仅多于一张时顶栏副标题显示当前位置与总数，
    // 单张不设副标题（页码 1/1 与文件名标题同为单图上下文，唯一价口径在此锁定）。
    fun shouldShowSubtitle(totalCount: Int): Boolean = totalCount > 1

    // 第374批：查看器操作危险级分类纯逻辑——删除为危险操作（移入回收站），分享为普通操作；
    // 此口径仅按菜单项 id 归类，界面据此把危险项排到溢出菜单末位并用危险色区分，普通项原样。
    fun isDangerousAction374(itemId: Int, deleteItemId: Int): Boolean = itemId == deleteItemId

    /** 第374批：查看器操作菜单项排序纯逻辑——普通项在前、危险项殿后（稳定排序保持同级相对序），供菜单定义顺序对齐。 */
    fun sortActions374(itemIds: List<Int>, deleteItemId: Int): List<Int> =
        itemIds.sortedWith(compareBy({ isDangerousAction374(it, deleteItemId) }, { itemIds.indexOf(it) }))

    // 第286批：双击缩放上限钳制纯逻辑。大图视图 onReady 后把双击缩放设为 cropScale（填充屏）；
    // 长图贴边填充时 cropScale 可能远小于 1，SubsamplingScaleImageView 默认上限 2 倍经其内部
    // 按 minScale 相对放大，长图双击可被放大到脱离整图可读范围且无回钳；此口径把双击倍率
    // 钳在 [1, MAX_DOUBLE_TAP_ZOOM]：不小于 1（双击必有放大动作）、不超上限（长图不脱离整图）。
    // cropScale 非正或非有限回退 1（与未就绪口径一致，调用方随后 onReady 仍会按真实 cropScale 重设）。
    const val MAX_DOUBLE_TAP_ZOOM: Float = 3f

    fun clampDoubleTapZoomScale(cropScale: Float): Float {
        if (!cropScale.isFinite() || cropScale <= 0f) return 1f
        return cropScale.coerceIn(1f, MAX_DOUBLE_TAP_ZOOM)
    }

    // 第286批：翻页到首尾提示纯逻辑。ViewPager2 翻到已在首尾再滑时无任何反馈（无回弹提示），
    // 本口径仅在拖拽翻页落回同页且当前页为首或末页时给出提示，其余（含单页）返空串不弹。
    // 提示文案后续统一由调用方 showToast 呈现，纯逻辑只判类别与文案常量，便于单测锁定。
    const val BOUNDARY_NOTICE_FIRST: String = "已经是第一张"
    const val BOUNDARY_NOTICE_LAST: String = "已经是最后一张"

    fun boundaryPagerHint(currentItem: Int, totalCount: Int, draggedEndedSamePage: Boolean): String {
        if (!draggedEndedSamePage || totalCount <= 1) return ""
        if (currentItem <= 0) return BOUNDARY_NOTICE_FIRST
        if (currentItem >= totalCount - 1) return BOUNDARY_NOTICE_LAST
        return ""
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
