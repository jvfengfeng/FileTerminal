package me.zhanghai.android.files.filelist

// 第 162 批：状态恢复纯逻辑口径（无 Android 依赖，供单测与调用点共用）。
object RestoreStateRules {

    // 保险箱多选恢复：已不在当前目录存活集中的 id 一律丢弃；筛选后为空则多选模式关闭。
    fun restoreVaultSelection(restoredIds: Set<String>, aliveIdsInCurrentDir: Set<String>): Pair<Set<String>, Boolean> {
        val kept = restoredIds.filter { it in aliveIdsInCurrentDir }.toSet()
        return Pair(kept, kept.isNotEmpty())
    }

    // 保险箱目录恢复：恢复的 currentDirId 不在存活目录 id 集时回落根目录（null）；previewNodeId 同理清空。
    fun restoreVaultDirId(restoredDirId: String?, aliveDirIds: Set<String>): String? =
        if (restoredDirId == null || restoredDirId in aliveDirIds) restoredDirId else null

    // 文件列表重建：argsPath 为空且 trail 无值时回落默认目录；args 路径已不存在且非默认时回落默认。
    fun resolveInitialPath(argsPathText: String?, defaultPathText: String, argsPathExists: Boolean): String =
        when {
            argsPathText.isNullOrEmpty() -> defaultPathText
            !argsPathExists -> defaultPathText
            else -> argsPathText
        }

    // 压缩半成品判定委托 ZipArchiveRules 同口径实现，避免两处口径漂移（此处仅转发供 filelist 侧复用）。
    fun isStaleZipTmpName(fileName: String, archiveFileName: String): Boolean =
        me.zhanghai.android.files.filejob.ZipArchiveRules.isStaleZipTmpForTest(fileName, archiveFileName)

    // 搜索词恢复：进程重建后若搜索未展开则丢弃残留查询；已展开则保留（与 Vault 搜索同口径由调用方决定展开态）。
    fun restoredSearchQuery(isExpanded: Boolean, query: String): String =
        if (isExpanded) query else ""
}