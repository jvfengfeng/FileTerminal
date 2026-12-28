package me.zhanghai.android.files.library

/** 媒体库条目打开前可用性纯判定（第 107 批）：保险箱锁定 > 保险箱节点不存在 > 本地文件不存在。
 *  判定结果供 MediaLibraryActivity.openItem 在启动阅读器/播放器前拦截并给准确 Snackbar，
 *  避免已删源文件仍被启动到阅读器靠其内部错误页兜底（白绕一趟 Activity 且提示晚到）。 */
object LibraryOpenGuard {

    enum class Reason { NONE, VAULT_LOCKED, VAULT_NODE_MISSING, LOCAL_FILE_MISSING }

    fun reason(key: String, vaultUnlocked: Boolean, vaultNodeExists: Boolean, localFileExists: Boolean): Reason {
        if (key.startsWith("v:")) {
            if (!vaultUnlocked) return Reason.VAULT_LOCKED
            if (!vaultNodeExists) return Reason.VAULT_NODE_MISSING
            return Reason.NONE
        }
        return if (localFileExists) Reason.NONE else Reason.LOCAL_FILE_MISSING
    }

    fun message(reason: Reason): String = when (reason) {
        Reason.NONE -> ""
        Reason.VAULT_LOCKED -> "保险箱已上锁，请先解锁后再打开"
        Reason.VAULT_NODE_MISSING -> "该条目已不在保险箱中，可能已被删除"
        Reason.LOCAL_FILE_MISSING -> "源文件不存在，可能已被移动或删除"
    }
}
