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

    // 第418批：放大后平移与翻页冲突纯逻辑——ViewPager2 在放大页上横滑平移时仍可能把已到边但未回正的拖动
    // 当作翻页起点，旧代码无任何倍率门控，放大态横滑既耗在平移又被 pager 截走翻页，用户看不到原因；
    // 本口径以放大倍率（非法倍率回退 1）判定：倍率大于 1 时 pager 横滑应让位平移、翻页入口禁用，
    // 倍率回到 1（含小 epsilon 内）恢复翻页。Subsampling 与 PhotoView 两路大图共用同判定。
    const val ZOOM_EPSILON418: Float = 0.001f

    fun isZoomed418(scale: Float): Boolean =
        scale.isFinite() && scale > 1f + ZOOM_EPSILON418

    fun shouldAllowPagerSwipe418(scale: Float): Boolean = !isZoomed418(scale)

    // 第418批：缩放倍率短提示纯逻辑——双指与双击放大回正后用户看不到当前倍率，旧实现无倍率文案；
    // 本口径倍率非法或不大于 1 回空串（回正不弹），放大中显一位小数值（如 1.5 倍），
    // 与漫画阅读器倍率短提示同量级口径（居中短显由界面侧承载，本函数只拼文案）。
    fun scaleHintText418(scale: Float): String {
        if (!scale.isFinite() || scale <= 1f) return ""
        val rounded = kotlin.math.round(scale * 10f) / 10f
        val text = java.util.Locale.ROOT.let { String.format(it, "%.1f", rounded) }
        return text + " 倍"
    }

    // 第418批：页码指示拼接纯逻辑——顶栏副标题当前页为 1 基显示，越界当前页钳到合法范围后拼字，
    // 单张回空串（与 shouldShowSubtitle 同口径），计数格式化由调用方用既有资源承担，此处只定钳制后口径供单测锁定。
    fun subtitlePage418(currentItem: Int, totalCount: Int): Int =
        if (totalCount <= 0) 0 else currentItem.coerceIn(0, totalCount - 1) + 1

    // B435_SUBTITLE_PAGE435: clamped one based page for the toolbar subtitle with the same
    // single image suppression as shouldShowSubtitle; the format resource stays UI side.
    fun subtitlePage435(currentItem: Int, totalCount: Int): Int =
        if (!shouldShowSubtitle(totalCount)) 0 else subtitlePage418(currentItem, totalCount)


    // 第509批：查看器初始页钳制纯逻辑——启动 intent 的 EXTRA_POSITION 与当前 paths 列表可能不同源
    // （文件列表过滤/选择变化、旋转恢复旧 intent、外部有序列表调整），旧实现 setCurrentItem(position) 直入，
    // 越界时 ViewPager2 钳到末页但 updateTitle 按越界下标取 currentPath（亦经钳制），标题与 pager 落位页
    // 实际一致而副标题页码已是钳制口径，用户感知为「打开某张却跳到别张」无从核对。此口径启动入页先钳
    // 到当前列表合法范围（同 clampIndexAfterDelete 单一口径复用），列表为空回 0 由空列表门控关闭承接。
    fun clampInitialIndex509(position: Int, totalCount: Int): Int =
        if (totalCount <= 0) 0 else position.coerceIn(0, totalCount - 1)

    // 第509批：删除后页码与标题同帧同步纯逻辑——删当前图后 paths 缩小，旧实现 adapter.replace 后
    // 若 clamp 改变 currentItem，ViewPager2 异步 onPageSelected 才刷新 updateTitle，期间标题副标题仍旧
    // 计数（delete 内已显式 updateTitle 兜底，但 page 变化回调可能重复触发）。此口径给定删后 currentItem
    // 与新总数，返回应显的 1 基页码（同 subtitlePage435：单张不显、多张钳制），供删后刷新与翻页回调同源，
    // 列表为空回 0（界面关闭）。
    fun subtitlePageAfterDelete509(currentItem: Int, newTotalCount: Int): Int =
        if (newTotalCount <= 0) 0 else subtitlePage435(currentItem, newTotalCount)

    // 第509批：加载/失败/空三态纯逻辑——单页三态（进度、错误短文案、图片可见）此前散在 Adapter 各回调，
    // 空图路径列表由片段 finish 关闭。口径：错误已置位 -> ERROR（错误短文案显、进度隐）；进度中且错误空
    // -> LOADING；其余 -> READY。已就绪后迟到错误回调仍归 ERROR 不被进度覆盖，与 showError 同序。
    enum class PageState509 { LOADING, ERROR, READY }

    fun pageState509(loading: Boolean, hasError: Boolean): PageState509 = when {
        hasError -> PageState509.ERROR
        loading -> PageState509.LOADING
        else -> PageState509.READY
    }

    // 第509批：大图缩放倍率短提示纯逻辑——418 仅对普通图（PhotoView）接线倍率回调，大图
    // （Subsampling）缩放后无倍率短提示且 pager 横滑恢复依赖同一回调缺失，大图放大态横滑仍被 pager 截走。
    // 此口径倍率文案与 418 同源（非法或不大于 1 回空串、放大显一位小数），翻页门控与 418 同源复用，
    // 大图 onScaleChanged 回调接线同一入口后两路行为一致。
    fun largeImageScaleHint509(scale: Float): String = scaleHintText418(scale)

    fun largeImageShouldAllowPagerSwipe509(scale: Float): Boolean = shouldAllowPagerSwipe418(scale)

    // 第536批：顶栏长标题读屏纯逻辑——标题经 ellipsizedTitle 截为24字保扩展（263/335），读屏只剩省略形；
    // 此口径读屏回完整文件名（trim 整值），视觉截断不变（与 529/534/535 长行读屏同分工）。
    fun titleContentDescription536(fileName: String?): String = fileName?.trim().orEmpty()
    // 第536批：错误行读屏纯逻辑——错误文案经 errorShortText 截为80字入 maxLines=2 椭圆 TextView，
    // 读屏只剩可见尾；此口径读屏回该行全文（trim），视觉两行省略不变。
    fun errorContentDescription536(shortText: String?): String = shortText?.trim().orEmpty()
    // 第578批：图片本体读屏纯逻辑——PhotoView/大图视图此前均无 contentDescription（布局亦未声明），
    // 读屏浏览图片区只停在空白图片控件上、听不到当前图片；标题（536）只报文件名、错误行（536）只在失败时报，
    // 成功态下图片本体与标题/副标题页码脱节。此口径以当前页文件名同源回「图片：<完整原名>」（标题副行另行播报页码），
    // 空名回「图片」供加载中/未就绪挡位不误报为空；调用方在普通图与大图两路绑定时同设，布局 XML 不设（文件名运行期才知）。
    fun imageContentDescription578(fileName: String?): String {
        val name578 = fileName?.trim().orEmpty()
        return if (name578.isEmpty()) "图片" else "图片：" + name578
    }
    // 第578批：加载进度圈读屏纯逻辑——ProgressBar 此前无 contentDescription，读屏聚焦只听无名进度圈不知在加载；
    // 此口径恒回「图片加载中」（与错误行「图片加载失败」同前缀分档），加载圈显隐本体不变，调用方绑定图片时挂同一讲解名。
    fun loadingContentDescription578(): String = "图片加载中"
    // B435_DANGER_MENU_ORDER: overflow menu ids in display order. Sharing stays first and the
    // dangerous delete stays last, matching the menu XML orderInCategory intent, so menu code
    // can gate on this single source instead of relying on declaration order alone.
    fun overflowMenuOrder435(shareItemId: Int, deleteItemId: Int): List<Int> =
        sortActions374(listOf(shareItemId, deleteItemId), deleteItemId)
}
