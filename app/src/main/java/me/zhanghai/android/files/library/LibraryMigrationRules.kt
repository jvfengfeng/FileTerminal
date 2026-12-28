package me.zhanghai.android.files.library

// 第184批：数据迁移容错纯逻辑（不作 Android 调用）：媒体库坏元素跳行口径与版本码提交口径。
object LibraryMigrationRules {

    /** 媒体库条目行是否可用：key 与 type 都非空才入册，坏行跳过不整库回滚（分组行同口径见解析层既有跳行）。 */
    fun isUsableItemRow(key: String?, type: String?): Boolean =
        !key.isNullOrEmpty() && !type.isNullOrEmpty()

    /** 进度行是否可用：type 非空才入册（旧版缺失归一空串跳行），key 由外层字典键保证非空另行校验。 */
    fun isUsableProgressRow(key: String?, type: String?): Boolean =
        !key.isNullOrEmpty() && !type.isNullOrEmpty()

    /** 版本码应否推进到最新：已有值大于等于最新（降级安装读新值）不回写、不重跑迁移（升档迁移只在旧码小于最新时执行）。 */
    fun shouldAdvanceVersionCode(storedVersionCode: Int, latestVersionCode: Int): Boolean =
        storedVersionCode < latestVersionCode

    /** 迁移后落码新值：降级时保留更高已存码；正常升档落最新；新装已在读时置最新。 */
    fun resolvedVersionCode(storedVersionCode: Int, latestVersionCode: Int): Int =
        if (storedVersionCode > latestVersionCode) storedVersionCode else latestVersionCode
}
