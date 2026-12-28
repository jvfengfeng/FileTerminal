package me.zhanghai.android.files.ui

// 第190批：桌面快捷与外部打开入口纯判定（目标存活与标题占位），与启动链同口径可单测。
object ShortcutEntryRules {

    // 外部打开（OpenFile）与快捷入口启动：路径非空、目标存活（归档内部路径由 FileJobService 处理）才放行；
    // 目标已删或移动时不启动查看器，给明确失效提示而非系统空页。
    fun shouldOpenExternalTarget(pathText: String?, exists: Boolean, isArchivePath: Boolean): Boolean =
        !pathText.isNullOrBlank() && (exists || isArchivePath)

    // 保险箱阅读器深链（key 为 v 作用域）：未解锁时标题一律占位，不凭 EXTRA 携带的明文名展示；
    // 已解锁用真名，本地文件用真名。
    fun displayName(key: String, rawName: String, vaultUnlocked: Boolean): String {
        val isVaultKey = key.startsWith("v:")
        return if (isVaultKey && !vaultUnlocked) "保险箱文件" else rawName
    }
}
