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

    fun isStructuredFeedback(text: String?): Boolean {
        val safe = text.orEmpty()
        return safe.contains("失败")
    }
}
