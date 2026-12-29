package me.zhanghai.android.files.filejob

// 后台文件任务通知纯逻辑（第 158 批）：ZIP 通知节流与进度缩放、结构化失败反馈判定。
// 不作 Android 调用、不读盘，调用方负责真实的系统调用。
object FileJobNotificationRules {

    const val ZIP_NOTIFICATION_INTERVAL_MILLIS: Long = 500L

    fun shouldPostZipNotification(lastMillis: Long, nowMillis: Long, intervalMillis: Long): Boolean {
        val interval = intervalMillis.coerceAtLeast(0L)
        val last = lastMillis.coerceAtLeast(0L)
        val now = nowMillis.coerceAtLeast(0L)
        return last == 0L || now - last >= interval
    }

    fun scaledProgress(total: Long, transferred: Long): Pair<Int, Int> {
        val safeTotal = total.coerceAtLeast(0L)
        val safeTransferred = transferred.coerceIn(0L, safeTotal)
        if (safeTotal <= Int.MAX_VALUE.toLong()) {
            return Pair(safeTotal.toInt(), safeTransferred.toInt())
        }
        var maxLong = safeTotal
        var progressLong = safeTransferred
        while (maxLong > Int.MAX_VALUE.toLong()) {
            maxLong /= 2L
            progressLong /= 2L
        }
        return Pair(maxLong.toInt(), progressLong.toInt())
    }

    // 第230批：服务启动口径（纯判定）：优先走 startForegroundService 满足 Android 12 后台前台服务时限，
    // 调用点对 SecurityException/RemoteServiceException 降级普通 startService（权限拒绝时服务仍可靠 notify 驱动）。
    fun shouldStartForegroundService(sdkInt: Int): Boolean = sdkInt >= 26

    // 第230批：通知权限拒绝时的降级口径：前台服务 startForeground 仍须发出（系统通知由系统吸收），
    // 进度通知仅以通知管理器旁路投递；故 job 照跑、失败有 Toast 兜底，本批不因权限拒绝停任务。
    fun shouldRunJobWithoutNotificationPermission(granted: Boolean): Boolean = !granted

    // 第230批：ZIP 路径节流的单调钟口径与通用节流同源（此前 ZIP 两处仍用墙钟，改系统时间可绕过狂发或冻结永不发）。
    fun shouldPostZipNotificationMonotonic(lastElapsedMs: Long, nowElapsedMs: Long, intervalMillis: Long): Boolean =
        BackgroundPowerRules.shouldPostNotification(lastElapsedMs, nowElapsedMs, intervalMillis)

    // 第243批：本地解压进度通知文本纯逻辑。原以「idx/总数 + 相对路径全量」拼文本，标题已含归档名与目标目录名，
    // 长相对路径使单行通知不可见且与标题目录信息重复；此口径文本仅保留当前条目末段名（相对路径尾段），
    // 计数仍由通知进度条的 max/progress 承载不另拼文本避免同数双显，空名回退空串不悬空分隔。
    fun extractProgressText(relativePath: String?): String {
        val raw = relativePath.orEmpty().replace('\\', '/').trim('/')
        if (raw.isEmpty()) return ""
        return raw.substringAfterLast('/').ifEmpty { raw }
    }

    fun isStructuredFeedback(text: String?): Boolean {
        val safe = text.orEmpty()
        return safe.contains("失败")
    }
}
