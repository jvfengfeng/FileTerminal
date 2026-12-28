package me.zhanghai.android.files.ui

/** 第 111 批：长任务重复启动纯判定：同一备份任务运行中拒绝再次启动（与界面 busy 文案/取消钮同口径）。 */
object VaultTaskGuard {
    fun canStartBackupExport(busyText: String?): Boolean = busyText == null
    fun canStartBackupImport(busyText: String?): Boolean = busyText == null
    fun canValidateBackup(busyText: String?): Boolean = busyText == null
    fun backupBusyLabel(exporting: Boolean): String = if (exporting) "正在导出加密备份…" else "正在处理备份…"
}
