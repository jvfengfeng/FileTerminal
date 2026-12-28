/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.app

import androidx.core.content.edit
import me.zhanghai.android.files.BuildConfig

private const val KEY_VERSION_CODE = "key_version_code"

private const val VERSION_CODE_BELOW_1_1_0 = 17
private const val VERSION_CODE_1_1_0 = 18
private const val VERSION_CODE_1_2_0 = 22
private const val VERSION_CODE_1_3_0 = 24
private const val VERSION_CODE_1_4_0 = 26
private const val VERSION_CODE_1_5_0 = 29
private const val VERSION_CODE_1_6_0 = 32
private const val VERSION_CODE_LATEST = BuildConfig.VERSION_CODE

private var lastVersionCode: Int
    get() {
        if (defaultSharedPreferences.all.isEmpty()) {
            // This is a new install.
            lastVersionCode = VERSION_CODE_LATEST
            return VERSION_CODE_LATEST
        }
        return defaultSharedPreferences.getInt(KEY_VERSION_CODE, VERSION_CODE_BELOW_1_1_0)
    }
    set(value) {
        // 第184批：版本码用同步提交落盘，进程中途被杀重启后不重跑已完成迁移（apply 异步未落盘会重跑）。
        defaultSharedPreferences.edit(commit = true) { putInt(KEY_VERSION_CODE, value) }
    }

fun upgradeApp() {
    val storedVersionCode = lastVersionCode
    // 第184批：降级安装（已存码高于当前最新）不重跑升档迁移、不回写更低码，读新数据按缺省容错不崩。
    if (me.zhanghai.android.files.library.LibraryMigrationRules.shouldAdvanceVersionCode(storedVersionCode, VERSION_CODE_LATEST)) {
        upgradeAppFrom(storedVersionCode)
        removeUnsupportedRemoteStorages()
    }
    lastVersionCode = me.zhanghai.android.files.library.LibraryMigrationRules.resolvedVersionCode(storedVersionCode, VERSION_CODE_LATEST)
}

private fun upgradeAppFrom(lastVersionCode: Int) {
    if (lastVersionCode < VERSION_CODE_1_1_0) {
        upgradeAppTo1_1_0()
    }
    if (lastVersionCode < VERSION_CODE_1_2_0) {
        upgradeAppTo1_2_0()
    }
    if (lastVersionCode < VERSION_CODE_1_3_0) {
        upgradeAppTo1_3_0()
    }
    if (lastVersionCode < VERSION_CODE_1_4_0) {
        upgradeAppTo1_4_0()
    }
    if (lastVersionCode < VERSION_CODE_1_5_0) {
        upgradeAppTo1_5_0()
    }
    if (lastVersionCode < VERSION_CODE_1_6_0) {
        upgradeAppTo1_6_0()
    }
    // Continue with new `if`s on lastVersionCode instead of `else if`.
}
