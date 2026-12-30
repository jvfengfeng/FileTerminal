package me.zhanghai.android.files.ui

// 第190批：桌面快捷与外部打开入口纯判定（目标存活与标题占位），与启动链同口径可单测。
object ShortcutEntryRules {

    // 外部打开（OpenFile）与快捷入口启动：路径非空、目标存活（归档内部路径由 FileJobService 处理）才放行；
    // 目标已删或移动时不启动查看器，给明确失效提示而非系统空页。
    fun shouldOpenExternalTarget(pathText: String?, exists: Boolean, isArchivePath: Boolean): Boolean =
        shouldOpenExternalTarget(pathText, exists, isArchivePath, true)

    // 第315批：外部打开入口路径校验纯逻辑。OpenFileActivity 为导出组件，任意应用可带任意路径加类型调起；
    // 若不区分路径类型，非 Linux 路径（归档、远程或构造路径）直走 fileProviderUri 铸 URI 打开会落到系统空页或底层失败。
    // 含归档内部路径时仅归档路径可走提取打开，非归档须为 Linux 路径且存活；桌面快捷由本应用自建恒为 Linux 路径逐值不变。
    fun shouldOpenExternalTarget(pathText: String?, exists: Boolean, isArchivePath: Boolean, isLinuxPath: Boolean): Boolean =
        !pathText.isNullOrBlank() && (if (isArchivePath) true else isLinuxPath && exists)

    // 保险箱阅读器深链（key 为 v 作用域）：未解锁时标题一律占位，不凭 EXTRA 携带的明文名展示；
    // 已解锁用真名，本地文件用真名。
    // 第297批：APK 默认打开失效回退纯逻辑。记忆的默认动作在目标已删或为归档内路径时，
    // 原调用点不经校验直达空页或底层失败；此口径目标不可走对应路径则回退询问（ASK），
    // 不静默改记忆值本身。动作枚举与 OpenApkDefaultAction 同名同序，由调用方按名映射。
    enum class OpenApkDefaultActionKind { INSTALL, VIEW, ASK }

    fun effectiveApkAction(remembered: OpenApkDefaultActionKind, targetExists: Boolean, isArchivePath: Boolean): OpenApkDefaultActionKind {
        if (!targetExists || isArchivePath) return OpenApkDefaultActionKind.ASK
        return remembered
    }

    fun displayName(key: String, rawName: String, vaultUnlocked: Boolean): String {
        val isVaultKey = key.startsWith("v:")
        return if (isVaultKey && !vaultUnlocked) "保险箱文件" else rawName
    }
}
