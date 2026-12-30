package me.zhanghai.android.files.util

import java.util.Locale

/** 第147批：新建/重命名重名与非法字符一致性纯逻辑（大小写不敏感卷与本地/保险箱共用口径）。
 *  本地 ext4 大小写敏感、SD 卡/FAT 大小写不敏感：两卷上对话重名判定必须统一按不敏感比较拦截，
 *  否则在不敏感卷上「A.txt 已存在时建 a.txt」绕过对话框、到 create 才抛 FileAlreadyExists 弹错误流。
 *  控制字符（<0x20）与保险箱批量重命名 VaultBatchRename.isValidName、本地 BatchRename 共口径拦截，
 *  含 tab/换行等不可见字符名（trim 不清除内嵌控制符）。纯逻辑无 Android 依赖。 */
object FileNameConflict {

    /** 与已有同级名称是否冲突：不敏感卷按小写比较（Locale.ROOT，避免土耳其 I 规则漂移）。 */
    fun hasCaseInsensitiveConflict(name: String, existingNames: List<String>): Boolean {
        val needle = name.lowercase(Locale.ROOT)
        return existingNames.any { it.lowercase(Locale.ROOT) == needle }
    }

    // 第314批：与已有同级名称是否冲突并排除自身一项（单文件改名口径）：排除后仅大小写变化不再自撞拦截，
    // 仍与其它同级名忽略大小写冲突。新建无自身可排除等价于 hasCaseInsensitiveConflict，回归逐值不变。
    fun hasCaseInsensitiveConflictExcluding(name: String, existingNames: List<String>, ownName: String): Boolean {
        val needle = name.lowercase(Locale.ROOT)
        return existingNames.any { it != ownName && it.lowercase(Locale.ROOT) == needle }
    }

    /** 是否含控制字符（<0x20，含 tab/U+0001 等），与 VaultBatchRename.isValidName 口径一致。 */
    fun hasControlChar(name: String): Boolean = name.any { it.code < 0x20 }
}
