package me.zhanghai.android.files.filejob

import java.util.Locale

/** 文件任务空间与目标文件系统上限纯逻辑（第 173 批）：不作 Android 调用、不读盘。
 *  调用方在真正写入前注入扫描总字节、目标卷可用字节（未知给负数）与目标文件系统类型字符串；
 *  本对象只做比较与文案拼接，真实系统调用仍由执行层负责。 */
object FileJobSpaceRules {

    /** FAT32 单文件上限：4 GiB - 1 字节（4294967295）。恰等可写、超出必失败。 */
    const val FAT32_MAX_FILE_BYTES: Long = 4294967295L

    /** FAT32 文件系统类型名（Android 挂载表 mnt_type 常见取值）：小写比较、含 fat 即视为 FAT 系。 */
    fun isFatFileSystem(fsType: String?): Boolean {
        val t = fsType?.lowercase(Locale.ROOT)?.trim().orEmpty()
        return t.contains("fat") && !t.contains("exfat")
    }

    /** 单文件是否超过 FAT32 上限：非 FAT 文件系统恒 false；大小恰等上限不算超。 */
    fun exceedsFat32Limit(fileSizeBytes: Long, fsType: String?): Boolean =
        isFatFileSystem(fsType) && fileSizeBytes.coerceAtLeast(0L) > FAT32_MAX_FILE_BYTES

    /** 目标卷可用空间是否明确不足：可用为负表示未知（不判不足）；所需恰等可用不算不足。 */
    fun isSpaceInsufficient(neededBytes: Long, availableBytes: Long): Boolean =
        availableBytes >= 0L && neededBytes.coerceAtLeast(0L) > availableBytes

    // 第211批：移动成功登记与媒体库迁移同口径——仅源与目标不同路径且实测已移动成功才同步；跳过或失败不迁移（上限防误迁回退字节）。
    fun moveShouldSync(sourcePath: String, targetPath: String, moved: Boolean): Boolean =
        moved && sourcePath != targetPath

    // 第211批：跨卷移动是否需要空间预检——同卷原子移动不需要；跨卷且两卷标识不同、所需明确大于可用才需要；未知可用不判。
    fun needsCrossVolumeSpacePrecheck(sameVolumeAtomic: Boolean, sourceVolumeId: Int, targetVolumeId: Int, neededBytes: Long, availableBytes: Long): Boolean =
        !sameVolumeAtomic && sourceVolumeId != targetVolumeId && isSpaceInsufficient(neededBytes, availableBytes)

    // 第313批：错误对话框动作口径纯逻辑。弹窗由 onCancel 或 onFinish 回传 CANCELED 时，用户实际意图是中止整批，
    // 不是跳过当前一项；仅当同一错误上有明确的跳过按钮动作才计跳过。本判定供复制删除等错误分支区分两种动作，
    // 空白动作名按中止处理避免兜底错位。
    fun shouldAbortOnDismiss(actionName: String?): Boolean = actionName.isNullOrBlank() || actionName.trim().uppercase(Locale.ROOT) == "CANCELED"

    // 第313批：批量任务部分跳过汇总纯逻辑。跳过数是任务账本减法结果，负数归零；全跳过、部分跳过、
    // 无跳过三口径由调用方按此值选汇总文案，本函数只保证非负与上限钳制不溢出。
    fun clampedSkippedCount(skippedCount: Int, totalCount: Int): Int {
        val total = totalCount.coerceAtLeast(0)
        return skippedCount.coerceIn(0, total)
    }

    /** 空间不足预检文案（字节数直显，与保险箱导入预检同口径，非空保证调用方不显空白）。 */
    fun insufficientSpaceMessage(neededBytes: Long, availableBytes: Long): String =
        "磁盘空间不足：需要约 " + neededBytes.coerceAtLeast(0L) + " 字节，可用 " + availableBytes.coerceAtLeast(0L) + " 字节，目标文件未写入"

    // 第496批：复制中断半成品清理判定纯逻辑。拷贝单文件写入中途失败或取消时目标已创建的残缺副本须删除，
    // 但用户选替换既有目标后重试的失败不能误删原有完整目标（替换已覆盖后目标已是本批半成品才可删）；
    // 目录合并目标原已存在或本批新建目录的中断清理只删本批新建空目录、不递归删已存在内容。
    // 本判定只在目标确为本批新建（写入前不存在）且非目录合并既有根时返回 true，交执行层删残缺副本。
    fun shouldDeletePartialTarget(targetExistedBeforeStart: Boolean, replaceExisting: Boolean, isDirectoryMergeRoot: Boolean): Boolean =
        !targetExistedBeforeStart && !replaceExisting && !isDirectoryMergeRoot

    // 第496批：批量复制/移动汇总口径纯逻辑。扫描文件数与实际遍历节点数可不一致（读失败、子树跳过），
    // 汇总钳制复用 clampedSkippedCount 上限后再与扫描总数取小，并保证已处理数不小于跳过数；
    // 跳过为零时不报汇总（调用方不弹 Toast），与第313批「有跳过才报」同口径。
    fun batchSkippedSummary(scanFileCount: Int, skippedCount: Int): Int =
        clampedSkippedCount(skippedCount, scanFileCount)

    fun shouldShowSkippedSummary(skippedCount: Int): Boolean = skippedCount > 0

    /** FAT32 单文件超限文案：指明文件名与上限依据，调用方据此在写入前整批拒绝或逐项提示。 */
    fun fat32LimitMessage(fileName: String): String =
        fileName + "：目标存储为 FAT32，单文件最大约 4 GiB，文件超出该上限无法写入"

    /** 异常消息是否属空间/单文件上限类（ENOSPC/EFBIG 及中文关键词）：供已写入半成品的上层清理文案区分原因。 */
    fun isSpaceErrorMessage(message: String?): Boolean {
        val m = message.orEmpty()
        val lower = m.lowercase(Locale.ROOT)
        return lower.contains("no space") || lower.contains("enospc") ||
            lower.contains("file too large") || lower.contains("efbig") ||
            m.contains("空间不足") || m.contains("超出") && m.contains("上限")
    }
}
