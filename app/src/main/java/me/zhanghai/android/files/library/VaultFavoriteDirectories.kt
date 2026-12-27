package me.zhanghai.android.files.library

import android.content.Context

object VaultFavoriteDirectories {
    private const val PREFS = "vault_favorite_dirs"
    private const val KEY_ENTRIES = "entries"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): List<FavoriteDirectories.Entry> {
        val raw = prefs(context).getString(KEY_ENTRIES, "") ?: ""
        if (raw.isEmpty()) return emptyList()
        val out = ArrayList<FavoriteDirectories.Entry>()
        for (line in raw.split("\n")) {
            if (line.isEmpty()) continue
            val parts = line.split("\t")
            if (parts.size < 2) continue
            val at = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            out.add(FavoriteDirectories.Entry(parts[0], parts[1], at))
        }
        return FavoriteDirectories.sorted(out)
    }

    fun save(context: Context, list: List<FavoriteDirectories.Entry>) {
        val text = FavoriteDirectories.sorted(list).joinToString("\n") {
            it.id + "\t" + it.displayName.replace("\t", " ") + "\t" + it.addedAt
        }
        prefs(context).edit().putString(KEY_ENTRIES, text).apply()
    }

    fun add(context: Context, displayName: String, nodeId: String): Boolean {
        val current = load(context)
        val next = FavoriteDirectories.add(current, FavoriteDirectories.Entry(nodeId, displayName, System.currentTimeMillis()))
        val added = next.size > current.size || next.any { it.id == FavoriteDirectories.normalizeId(nodeId) && current.none { c -> c.id == it.id } }
        if (next == current) return false
        save(context, next)
        return added
    }

    fun remove(context: Context, id: String): Boolean {
        val current = load(context)
        val next = FavoriteDirectories.remove(current, id)
        if (next == current) return false
        save(context, next)
        return true
    }

    fun rename(context: Context, id: String, newName: String): Boolean {
        val current = load(context)
        val next = FavoriteDirectories.rename(current, id, newName)
        if (next == current) return false
        save(context, next)
        return true
    }
}
