/*
 * 标准文件夹的自定义地址：一个标准文件夹可对应一个或多个目录地址（用户自定义优先，否则用默认地址）。
 * 持久化为字符串设置：每行一条 "key\t绝对路径"（key 即标准文件夹的 relativePath，如 DCIM）。
 */

package me.zhanghai.android.files.navigation

import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.util.valueCompat

object StandardDirectoryPaths {
    private const val FIELD_SEPARATOR = '\t'

    fun defaultPath(key: String): String = getExternalStorageDirectory(key).trimEnd('/')

    fun parse(raw: String): LinkedHashMap<String, MutableList<String>> {
        val result = LinkedHashMap<String, MutableList<String>>()
        for (line in raw.split('\n')) {
            if (line.isEmpty()) continue
            val index = line.indexOf(FIELD_SEPARATOR)
            if (index <= 0 || index >= line.length - 1) continue
            // 第311批：键两端空白（备份往返或手改行尾带空格）视为同键归一，路径尾随回车（CRLF 换行）一并剥离；
            // 同键同路径重复行只留首条，避免导航层出现重复地址行。
            val key = line.substring(0, index).trim()
            if (key.isEmpty()) continue
            val path = line.substring(index + 1).trim().trimEnd('\r')
            if (path.isEmpty()) continue
            val list = result.getOrPut(key) { ArrayList() }
            if (path !in list) list.add(path)
        }
        return result
    }

    fun format(map: Map<String, List<String>>): String =
        map.entries.filter { it.value.isNotEmpty() }
            .joinToString("\n") { entry ->
                entry.value.joinToString("\n") { path ->
                    entry.key + FIELD_SEPARATOR + path
                }
            }

    /** 某标准文件夹当前生效的地址列表。 */
    fun getPaths(
        key: String,
        raw: String = Settings.STANDARD_DIRECTORY_PATHS.valueCompat
    ): List<String> {
        val custom = parse(raw)[key]
        return if (custom.isNullOrEmpty()) listOf(defaultPath(key)) else custom.toList()
    }

    // 第336批：设置行摘要纯逻辑——多地址用「 · 」拼接，超 40 字保留尾段以省略号开头截断（与书签副行同界）。
    // 摘要单行省略由绑定层负责，此函数保证多行地址拼接进单行前即收口为一段可读尾段。
    fun displaySummary336(paths: List<String>): String {
        val flat = paths.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")
        if (flat.length <= 40) return flat
        return '…' + flat.takeLast(39)
    }

    /** 把用户输入的地址规范化为绝对路径；不以 "/" 开头时视为相对内部存储根目录。 */
    fun normalizeInput(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("/")) {
            trimmed.trimEnd('/').ifEmpty { "/" }
        } else {
            val base = getExternalStorageDirectory("").trimEnd('/')
            "$base/${trimmed.trimStart('/')}".trimEnd('/')
        }
    }

    // 第336批：编辑对话框标题纯逻辑——标题后缀长名超 28 字截尾（与分组标题同界），空名只显前缀。
    fun dialogTitle336(prefix: String, name: String?): String {
        val safePrefix = prefix.trim()
        val safeName = name?.trim().orEmpty()
        if (safeName.isEmpty()) return safePrefix
        if (safePrefix.isEmpty()) return if (safeName.length <= 28) safeName else safeName.take(27) + "…"
        return safePrefix + " · " + if (safeName.length <= 28) safeName else safeName.take(27) + "…"
    }

    /** 保存某标准文件夹的自定义地址；为空或与默认地址一致时移除自定义项。 */
    fun setPaths(key: String, paths: List<String>) {
        val map = parse(Settings.STANDARD_DIRECTORY_PATHS.valueCompat)
        val cleaned = paths.map { normalizeInput(it) }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty() || cleaned == listOf(defaultPath(key))) {
            map.remove(key)
        } else {
            map[key] = cleaned.toMutableList()
        }
        Settings.STANDARD_DIRECTORY_PATHS.putValue(format(map))
    }
}
