package me.zhanghai.android.files.vault

// 第193批：弹窗窗口防截屏口径纯逻辑，与各对话框接线同源可单测。
// Compose Dialog 默认新建窗口不继承宿主 Activity 的 FLAG_SECURE，须按本次弹窗内容来源单独判定是否补防护。
object SecureDialogRules {

    /** 保险箱内弹窗恒补防护（文件名、路径、暗码输入均在此类弹窗中出现）。 */
    fun shouldSecureVaultDialog(): Boolean = true

    /** 分组弹窗按条目作用域：保险箱条目（keyScope 为 SCOPE_VAULT）补防护，本地条目不补（不误伤普通界面截图）。 */
    fun shouldSecureGroupDialog(keyScope: String): Boolean = keyScope == MediaLibrarySCOPE_VAULT

    /** 批量分组 / 添加到媒体库弹窗按当前媒体库作用域同口径判定。 */
    fun shouldSecureScopedDialog(scope: String): Boolean = scope == MediaLibrarySCOPE_VAULT

    // 与 library/MediaTypes 的 SCOPE_VAULT 真值对齐（MediaLibrary.SCOPE_VAULT 同源常量），避免 vault 包反向依赖 library。
    const val MediaLibrarySCOPE_VAULT = "vault"
}
