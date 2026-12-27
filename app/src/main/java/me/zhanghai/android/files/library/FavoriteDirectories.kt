package me.zhanghai.android.files.library

object FavoriteDirectories {
    const val MAX_FAVORITES = 100

    data class Entry(
        val id: String,
        val displayName: String,
        val addedAt: Long = 0L
    )

    enum class Validity { VALID, MISSING, LOCKED }

    fun normalizeId(raw: String): String = raw.trim()

    fun normalizeName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun dedupById(entries: List<Entry>): List<Entry> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<Entry>()
        for (e in entries) {
            val id = normalizeId(e.id)
            if (id.isEmpty()) continue
            if (!seen.add(id)) continue
            out.add(e.copy(id = id, displayName = normalizeName(e.displayName)))
        }
        return out
    }

    fun add(list: List<Entry>, entry: Entry): List<Entry> {
        val n = entry.copy(id = normalizeId(entry.id), displayName = normalizeName(entry.displayName))
        if (n.id.isEmpty()) return list
        if (list.any { normalizeId(it.id) == n.id }) return list
        return (listOf(n) + dedupById(list)).take(MAX_FAVORITES)
    }

    fun remove(list: List<Entry>, id: String): List<Entry> {
        val t = normalizeId(id)
        return list.filterNot { normalizeId(it.id) == t }
    }

    fun rename(list: List<Entry>, id: String, newName: String): List<Entry> {
        val t = normalizeId(id)
        val name = normalizeName(newName)
        if (name.isEmpty()) return list
        return list.map { if (normalizeId(it.id) == t) it.copy(displayName = name) else it }
    }

    fun sorted(list: List<Entry>): List<Entry> =
        dedupById(list).sortedWith(compareBy({ it.addedAt }, { it.displayName.lowercase(java.util.Locale.ROOT) }, { it.id }))

    fun validityOf(exists: Boolean, unlocked: Boolean): Validity = when {
        !unlocked -> Validity.LOCKED
        !exists -> Validity.MISSING
        else -> Validity.VALID
    }

    fun displayFor(entry: Entry, validity: Validity): String = when (validity) {
        Validity.LOCKED -> "保险箱目录（已锁定）"
        Validity.MISSING -> entry.displayName.ifBlank { "已失效的收藏" } + "（已失效）"
        Validity.VALID -> entry.displayName
    }
}
