package me.zhanghai.android.files.library

/** 分组条目 key 列表读侧去重纯逻辑（第 108 批）：保持首次出现顺序、去除重复/空 key。
 *  写入路径（setGroupItems/addToLibrary）本就防重，此 helper 仅作损坏数据读侧兜底，
 *  避免分组页重复 key 导致 Lazy items 闪退与统计双计。 */
object GroupItemKeys {
    fun deduped(keys: List<String>): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        for (k in keys) {
            if (k.isEmpty()) continue
            if (seen.add(k)) out.add(k)
        }
        return out
    }
}
