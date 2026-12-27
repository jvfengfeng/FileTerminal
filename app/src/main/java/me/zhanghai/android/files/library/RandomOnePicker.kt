package me.zhanghai.android.files.library

object RandomOnePicker {
    fun candidates(entries: List<MediaEntry>, scope: String): List<MediaEntry> =
        entries.filter { MediaLibrary.keyScope(it.item.key) == scope && it.readState != MediaReadState.FINISHED }

    fun pick(entries: List<MediaEntry>, scope: String, random: kotlin.random.Random = kotlin.random.Random.Default): MediaEntry? {
        val pool = candidates(entries, scope)
        if (pool.isEmpty()) return null
        return pool[random.nextInt(pool.size)]
    }

    fun emptyMessage(entries: List<MediaEntry>, scope: String): String {
        val scoped = entries.filter { MediaLibrary.keyScope(it.item.key) == scope }
        return if (scoped.isEmpty()) "当前媒体库是空的" else "都已读完啦，没有未读完的条目"
    }
}
