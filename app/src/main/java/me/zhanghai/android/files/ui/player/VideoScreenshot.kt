package me.zhanghai.android.files.ui.player


/** 本地视频截图的纯逻辑：仅本地条目（非 v: 前缀）可截图导出到系统相册；
 *  保险箱视频禁止截图（菜单不执行导出，只弹明确提示），避免明文帧泄露。 */
object VideoScreenshot {
    /** 是否允许对该播放键截图。 */
    fun canScreenshot(key: String?): Boolean = !key.isNullOrEmpty() && !key.startsWith("v:")

    /** 第215批：是否应视为编码成功 - 流写入返回真才算成功，假视为失败须删半成品并报错。 */
    fun isEncodeSuccess(compressResult: Boolean): Boolean = compressResult

    /** 相册文件名：净化标题 + 播放毫秒戳 + 调用方序号，序号入名防同标题同位置二次截图同名覆盖相册旧图。 */
    fun displayName(title: String?, positionMs: Long): String = displayName(title, positionMs, 0)

    fun displayName(title: String?, positionMs: Long, sequence: Int): String {
        val base = sanitizeBase(title).ifBlank { "视频截图" }
        val stamp = if (positionMs < 0L) 0L else positionMs
        val seq = if (sequence <= 0) "" else "_" + sequence
        return base + "_" + stamp + seq + ".jpg"
    }

    fun sanitizeBase(title: String?): String {
        val cleaned = (title ?: "").replace(Regex("[\\/:*?\"<>|\u0000-\u001F]"), "_")
            .replace(Regex("\\s+"), " ").trim().trim('.')
        return cleaned.take(40)
    }

    fun isVaultKey(key: String?): Boolean = key != null && key.startsWith("v:")
}
