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
    // Batch450 extract progress entry name display pure logic; long last segment keeps extension tail visible.
    fun extractProgressText450(relativePath: String?): String {
        val tail450 = extractProgressText(relativePath)
        if (tail450.isEmpty()) return ""
        return displaySourceName(tail450)
    }
    // Batch450 archive password input gate pure logic; password value itself is never logged or persisted.
    fun passwordInputNotice450(passwordLength: Int): String = if (passwordLength <= 0) "空密码不可继续，请输入密码" else ""
    fun extractProgressText(relativePath: String?): String {
        val raw = relativePath.orEmpty().replace('\\', '/').trim('/')
        if (raw.isEmpty()) return ""
        return raw.substringAfterLast('/').ifEmpty { raw }
    }

    // 第250批：多文件进度去重纯逻辑。标题 plurals 已含总数（fileCount），正文再拼当前序号与总数
    // 与进度条 max/progress 三处同数叠床且当前文件名无处可读；此口径多文件正文只报当前文件尾段名
    // （复用 extractProgressText）、总数只由标题一处承载，进度条仍承载完成度；单文件正文分支不走此口径。
    fun multiFileProgressText(currentName: String?, fileCount: Int, transferredFileCount: Int): String =
        if (fileCount <= 1) "" else displaySourceName(extractProgressText(currentName))

    // 第361批：单文件字节正文与进度条同源口径。原正文已传与总量未钳（已传超总量时正文大于总量而进度条钳满，
    // 两数打架分辨不清）；此口径已传钳到总量内、总量负数归零，正文与条同用钳后字节（格式化由调用方承接）。
    fun clampedByteText(totalBytes: Long, transferredBytes: Long): Pair<Long, Long> {
        val total = totalBytes.coerceAtLeast(0L)
        val done = transferredBytes.coerceIn(0L, total)
        return Pair(done, total)
    }

    // 第361批：多文件标题总数口径纯逻辑。跳过文件时分母 fileCount 已扣减，若标题直接用当前分母，
    // 通知标题总数会中途从扫描总数回退（如 10 变 9），与扫描标题和用户预期不一致误以为任务重启；
    // 此口径标题总数恒取扫描原始总数与当前分母的较大者（原始非正回退当前，负数归零），
    // 进度条分母仍用扣减后口径保满格可达，标题与进度条分工不同不强求同数。
    fun transferTitleTotal(originalFileCount: Int, currentFileCount: Int): Int =
        maxOf(originalFileCount.coerceAtLeast(0), currentFileCount.coerceAtLeast(0))

    // 第361批：字节进度单调口径纯逻辑。scaledProgress 只缩放不防倒退，源增长或跳过扣字节时已传/总量
    // 可短暂回退使通知条倒退；此口径先缩放再经 monotonicProgress 托住上次已报值，分母因跳过缩小后
    // 再钳回新上限（已报超新上限按上限计满不溢出），负上次按 0。调用方须逐次回传上次已得 progress。
    fun byteProgressMonotonic(totalBytes: Long, transferredBytes: Long, previousReported: Int): Pair<Int, Int> {
        val scaled = scaledProgress(totalBytes, transferredBytes)
        val held = monotonicProgress(previousReported, scaled.second)
        return Pair(scaled.first, held.coerceIn(0, scaled.first))
    }

    // 第361批：计数进度单调口径纯逻辑（与字节进度同源）。已完成计数本身不倒退，但跳过扣分母后
    // 比例跳变与上次已报值需统一托底，调用方逐次回传上次 progress；总数非正回 0 且进度归 0。
    fun countProgressMonotonic(totalCount: Int, transferredCount: Int, previousReported: Int): Pair<Int, Int> {
        val total = totalCount.coerceAtLeast(0)
        val done = transferredCount.coerceIn(0, total)
        val held = monotonicProgress(previousReported, done)
        return Pair(total, held.coerceIn(0, total))
    }

    // B438_ERROR_NAME：错误对话框文件名纯逻辑——第346批已钳异常详情120字但多数错误弹窗调用方仍直拼
    // getFileName 原名与 e.toString() 全串，长名与长异常撑高弹窗；此口径委托既有二十八字截断保扩展名，
    // 供全部 showErrorDialog 标题与正文文件名参数统一走（短名与恰界原样，空回空串）。
    fun errorDisplayName438(name: String?): String = displaySourceName(name)

    // B438_APPLY_ALL_LABEL：冲突弹窗应用于全部按钮回显纯逻辑——勾选已勾与否原仅勾选框自身可见，
    // 正钮（替换/合并）与负钮（跳过）不回显作用范围，点了全部与仅当前分不清；此口径勾选时基础钮文
    // 后加分隔与全部后缀（后缀文案由调用方以既有资源传入），改名态忽略勾选恒回基础文，空白不悬空分隔。
    fun conflictButtonLabel438(baseLabel: String?, applyAll: Boolean, hasNewName: Boolean, allSuffix: String?): String {
        val base438 = baseLabel?.trim().orEmpty()
        val suffix438 = allSuffix?.trim().orEmpty()
        return if (applyAll && !hasNewName && base438.isNotEmpty() && suffix438.isNotEmpty()) base438 + " · " + suffix438 else base438
    }

    // 第250批：通知标题长名纯逻辑。单文件标题同时拼源名与目标目录名，长源名全量进标题使标题行
    // 省略截去尾段目标目录名不可分任务去向；此口径只截源名（省略号开头保留短扩展名，与第246批命中名同口径），
    // 目标名由调用方原样保留在标题尾段；短名与恰界原样，空名回空串。
    fun displaySourceName(name: String?): String {
        val raw = name?.trim().orEmpty()
        val limit = 28
        if (raw.length <= limit) return raw
        val dot = raw.lastIndexOf('.')
        val extLength = if (dot > 0) raw.length - dot - 1 else 0
        if (extLength in 1..8) {
            val ext = raw.substring(dot)
            val headLength = limit - ext.length - 1
            if (headLength >= 1) {
                return "\u2026" + raw.substring(0, dot).takeLast(headLength) + ext
            }
        }
        return "\u2026" + raw.takeLast(limit - 1)
    }

    // 第296批：进度条钳制纯逻辑。大文件字节数直转 Int 时超 2GiB 溢出为负、进度条 max 为负系统行为未定义；
    // 已传字节超总量（如扫描后源文件增长）时进度超 100 同样异常。此口径把 max 与 progress 钳到 [0, Int.MAX]
    // 且 progress 不超 max，负值归零；与 scaledProgress 同源供所有按字节进度通知复用。
    fun clampedProgress(totalBytes: Long, transferredBytes: Long): Pair<Int, Int> {
        val total = totalBytes.coerceIn(0L, Int.MAX_VALUE.toLong())
        val done = transferredBytes.coerceIn(0L, total)
        return Pair(total.toInt(), done.toInt())
    }

    // 第296批：进度单调不倒退纯逻辑。源文件扫描总数与已传在多线程或跳过子树后可能短暂回退，
    // 通知进度条倒退会误导用户以为任务重启；此口径返回不小于上次已报进度的值（上次为负按 0）。
    fun monotonicProgress(previousReported: Int, currentProgress: Int): Int =
        maxOf(previousReported.coerceAtLeast(0), currentProgress.coerceAtLeast(0))

    // 第346批：任务错误对话框技术细节纯逻辑——创建与压缩失败此前把异常全串直拼进消息，长异常可撑高对话框挤压按钮；
    // 此口径 trim 后超 120 字首尾省略连（与第341批失败钳制同口径），短串与空串口径不变，完整异常仍在日志中可查。
    const val MAX_JOB_ERROR_CHARS: Int = 120
    fun jobErrorDetail346(message: String?): String {
        val raw = message?.trim().orEmpty()
        if (raw.length <= MAX_JOB_ERROR_CHARS) return raw
        val head = (MAX_JOB_ERROR_CHARS - 1) / 2
        val tail = MAX_JOB_ERROR_CHARS - 1 - head
        return raw.substring(0, head) + "…" + raw.substring(raw.length - tail)
    }

    // 第553批：单文件字节正文百分比纯逻辑——正文只报「已传 / 总量」两数、进度条只给视觉比例，两者须心算才知完成度；
    // 标准通知无独立百分比位。此口径正文后拼「（P%）」同源：P 由已钳字节（clampedByteText 口径）按
    // 四舍五入到整数后 Summary 百分比口径计算，总量非正回 0%、已传超总量钳满 100%，不另读盘不改进度条缩放。
    fun transferPercentText(totalBytes: Long, transferredBytes: Long): String {
        val clamped553 = clampedByteText(totalBytes, transferredBytes)
        val done553 = clamped553.first
        val total553 = clamped553.second
        if (total553 <= 0L) return "0%"
        val pct553 = ((done553 * 100L + total553 / 2L) / total553).coerceIn(0L, 100L)
        return pct553.toString() + "%"
    }

    // 第553批：任务完成提醒留痕纯逻辑——FileJob.runOn 的 finally 无条件 cancel(id) 会把正在进行的进度通知直接撤销，
    // 用户回看通知栏只剩任务消失不知成败（成功无任何留痕、失败仅靠一闪 Toast）。此口径任务正常结束时通知管理器外
    // 发一条可下滑关闭的完成通知再撤销进度通知；中断（用户取消）与异常不发完成留痕（失败仍走既有 Toast 结构化反馈）。
    // 调用方须在 cancel(id) 前调用本判定决定是否发完成通知，通知内容只含任务种类与结果词不含文件名。
    sealed class Completion553 {
        object None : Completion553()
        data class Notify(val kindLabel: String) : Completion553()
    }

    fun completion553(succeeded: Boolean, kindLabel: String?): Completion553 {
        if (!succeeded) return Completion553.None
        val kind553 = kindLabel?.trim().orEmpty()
        return if (kind553.isEmpty()) Completion553.None else Completion553.Notify(kind553)
    }

    fun completionTitle553(c: Completion553): String = when (c) {
        is Completion553.Notify -> c.kindLabel + "已完成"
        Completion553.None -> ""
    }

    fun isStructuredFeedback(text: String?): Boolean {
        val safe = text.orEmpty()
        return safe.contains("失败")
    }
}
