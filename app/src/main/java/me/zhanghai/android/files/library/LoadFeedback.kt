package me.zhanghai.android.files.library

/** 长任务进度反馈纯逻辑：决定进度条是确定型还是不确定型、取消是否可用、封面占位文案与预览状态文案，
 *  供保险箱批量删除/导出、备份导出等以「忙碌文案+计数」驱动的对话框共用，避免各调用点手算除零或进度不动。
 *  口径：total<=0 或 done<0 时视为未知总量（不确定型进度）；fraction 钳到 0..1；done 超过 total 按满额；
 *  正在取消时取消按钮禁用并提示正在取消。无 Android 依赖，可单测。 */
object LoadFeedback {

    /** 确定型进度比例：total<=0 或 done<=0 返回 null（界面用不确定型进度条）；done 超过 total 返回 1f。 */
    fun fraction(done: Long, total: Long): Float? {
        if (total <= 0L || done <= 0L) return null
        return (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    /** 进度条是否确定型（有已知总量且已完成至少一项/字节）。 */
    fun isDeterminate(done: Long, total: Long): Boolean = fraction(done, total) != null

    /** 取消按钮是否可用：任务为空闲或已在请求取消时不可用。 */
    fun cancelEnabled(running: Boolean, cancelling: Boolean): Boolean = running && !cancelling

    /** 取消按钮文案。 */
    fun cancelLabel(cancelling: Boolean): String = if (cancelling) "正在取消…" else "取消"

    /** 封面占位文案：加载中与失败都显示类型短名（与既有 PlaceholderCover 口径一致），
     *  失败时追加可重试的后端口径由界面决定，此处只给短名。 */
    fun placeholderLabel(type: String): String = when (type) {
        MediaLibrary.TYPE_MANGA -> "漫"
        MediaLibrary.TYPE_PDF -> "PDF"
        MediaLibrary.TYPE_VIDEO -> "视频"
        else -> "媒体"
    }

    // 第362批：封面占位状态文案纯逻辑。加载中与加载失败此前共用同一类型短名占位（无从分辨是转圈中还是已失败须等重试窗），
    // 此口径失败时在短名后追加失败字样（与类型标识合为一行不另加图标），加载中仍只显短名（转圈由界面承载）。
    // 第600批：封面占位失败读屏纯逻辑——362 视觉行失败回短名加加载失败（单行省略短圆角内可读），
    // 但 Text 无整句读屏时依次聚焦只能听到短名，失败语义不可达；此口径失败回加载失败整句（类型短名由卡片标题承载不双报）、
    // 加载中回空串由界面不设讲解名（转圈与类型短名计数不变）。
    fun placeholderFailureDescription600(failed: Boolean): String = if (failed) "封面加载失败" else ""

    fun placeholderStateLabel(type: String, failed: Boolean): String {
        val label = placeholderLabel(type)
        return if (failed) label + " \u00b7 \u52a0\u8f7d\u5931\u8d25" else label
    }

    // 第362批：小说文字封面标题口径纯逻辑。书架卡片封面（CoverWithBadge）下方紧跟同名 CardTitle，
    // 封面内再印同一标题即同文双报；此口径调用方传 showCoverTitle=false 时封面只显类型字样不印标题，
    // 拼贴格等无下方标题的界面传 true 仍印标题（空标题回退未命名）。
    fun novelCoverTitleText(title: String, showCoverTitle: Boolean): String =
        if (showCoverTitle) title.trim().ifEmpty { "\u672a\u547d\u540d" } else "\u5c0f\u8bf4"

    /** 保险箱预览状态：三选一文案（已失败 / 图片加载中 / 文本加载中）。
     *  failed=true 优先（加载失败不转圈）；isImage 区分图片与文本通道。 */
    fun previewStateLabel(failed: Boolean, isImage: Boolean): String = when {
        failed -> "无法解密或打开该文件"
        isImage -> "正在解码图片…"
        else -> "正在解密文本…"
    }

    // 第256批：备份导出进度当前名纯逻辑。进度回调条目名为相对路径长串，直接拼入忙碌文案
    // 会撑爆对话框单行，此口径超 28 字手动截尾（与 DialogText LONG_NAME_LIMIT 同值取行），
    // 短名与恰界原样，空回空串。完整相对路径仍由备份清单承载不变。
    fun backupProgressNameText(name: String?): String {
        val raw = name?.trim().orEmpty()
        val limit = 28
        if (raw.length <= limit) return raw
        return raw.take(limit - 1) + "\u2026"
    }
    // 第341批：备份导出忙碌文案纯逻辑——此前文案内拼原始已处理与总字节数（done/total），与对话框内同一进度条重复报同一进度且长数字串挤压当前名；
    // 此口径只留动词与当前条目短名（进度比例由 LoadFeedback.fraction 驱动的进度条承载），当前名沿用 backupProgressNameText 的 28 字截尾，空名只留动词。
    fun backupProgressText341(currentName: String?): String {
        val name = backupProgressNameText(currentName)
        return if (name.isEmpty()) "正在导出加密备份…" else "正在导出加密备份… $name"
    }

    /** 批量进度文案：done/total 在文本未出现前为 0/0 时只显示动词短语，避免「已处理 0/0」。 */
    fun batchProgressLabel(verb: String, done: Int, total: Int, currentName: String): String {
        if (total <= 0) return verb
        // 第344批：批量忙碌文案当前名此前原串直拼（节点长名可撑高忙碌对话框），改沿用第256批 28 字截尾口径
        val name = backupProgressNameText(currentName)
        return if (name.isEmpty()) "$verb $done/$total 项" else "$verb $done/$total 项 · $name"
    }
}
