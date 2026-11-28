package com.damon.mobilebox.data.tvbox

import com.damon.mobilebox.core.model.VideoDetailData
import java.util.concurrent.ConcurrentHashMap

/** 分类行的进程快照：返回页面时同步恢复首帧，刷新按站点清理。 */
internal class CategoryRowCache(private val elapsedRealtime: () -> Long) {
    private companion object {
        const val TTL_MS = 30 * 60 * 1000L
    }
    private data class Key(val siteKey: String, val typeId: Int)
    private data class Entry(val at: Long, val items: List<VideoDetailData>)

    private val rows = ConcurrentHashMap<Key, Entry>()

    fun clear() = rows.clear()

    fun peek(siteKey: String, typeId: Int): List<VideoDetailData>? {
        val key = Key(siteKey, typeId)
        val entry = rows[key] ?: return null
        if (elapsedRealtime() - entry.at > TTL_MS) {
            rows.remove(key, entry)
            return null
        }
        return entry.items
    }

    fun put(siteKey: String, typeId: Int, items: List<VideoDetailData>) {
        rows[Key(siteKey, typeId)] = Entry(elapsedRealtime(), items)
    }

    fun invalidate(siteKey: String) {
        rows.keys.toList().forEach { if (it.siteKey == siteKey) rows.remove(it) }
    }
}
