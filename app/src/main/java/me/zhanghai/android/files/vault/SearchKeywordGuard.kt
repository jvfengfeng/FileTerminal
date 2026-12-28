package me.zhanghai.android.files.vault

/** 第123批：搜索词隐私清理纯逻辑（三处搜索入口共用口径，不落盘）。
 *  规范化走既有 trim 口径；空/纯空格视为无查询（界面显示空状态文案、不触发搜索）；锁定或页面销毁时返回清空后的空串，
 *  调用方以返回结果覆盖状态变量，杜绝经 rememberSaveable/系统保存的 Bundle 把保险箱内搜索词带出锁定态。
 *  无历史存储：全仓无搜索历史/建议表，本批不新增强制记忆，只收紧内存态清零口径。 */
object SearchKeywordGuard {
    /** 归一：null 与纯空格归空串，两端空白去除（与 VaultSearch.normalizeKeyword / NoteSearch 口径一致）。 */
    fun normalized(raw: String?): String = (raw ?: "").trim()

    /** 是否为空查询：归一后为空即无词（纯空格不触发搜索、不显示搜不到文案）。 */
    fun isBlankQuery(raw: String?): Boolean = normalized(raw).isEmpty()

    /** 锁定清理后的状态值：保险箱作用域且未解锁恒返回空串；本地作用域或已解锁原样返回归一结果。 */
    fun clearedOnLock(scope: String, unlocked: Boolean, current: String?): String =
        if (scope == "vault" && !unlocked) "" else normalized(current)

    /** 页面销毁清理：恒返回空串（退出搜索/收起搜索框/返回上级时调用，搜索词不外带）。 */
    fun cleared(): String = ""
}
