package com.damon.mobilebox.data.tmdb

import android.os.SystemClock

private class CacheEntry<T>(val at: Long, val value: T)

/**
 * TMDB 各处的「有过期 + 有上限」内存缓存：首页行与分类行（[TmdbListFeed]）、
 * 详情页三个附加块（[TmdbDetailExtras]）。
 *
 * 这些位置原本各自是一个裸 `ConcurrentHashMap`，注释都写着「不需要淘汰」。
 * 那个说法只对「key 是固定几个枚举值」的缓存成立，而这里的 key 是
 * 「请求参数」或「用户看过的片」——后者随浏览历史单调增长。更糟的是 TTL 只用于
 * 「不返回」而从不清理：过期条目要等下一次撞上同一个 key 才被覆盖，于是内存
 * 一直涨到进程结束。首页行那一处曾估算过 700 多个 key（B46），详情页三块则是
 * 「看过多少部片就有多少条」。
 *
 * 两道闸门各管一件事：
 * - **过期即清**：[ttlMs] 之外的条目已不可能被当作新鲜值返回，留着纯属占内存；
 *   写入时扫一遍（几百个 key，代价可忽略）。
 * - **硬上限**：`accessOrder` 的 `LinkedHashMap`，超过 [maxRows] 按最久未用淘汰。
 *   TTL 之内疯狂翻页也不该把内存推高；被淘汰最多让下一次访问多打一次网络请求。
 *
 * 时钟是构造参数，不是直接调 `SystemClock`：后者在 JVM 单测里是抛
 * "not mocked" 的桩，不注入就没法给过期与淘汰写用例（B27 在时间解析上踩过同一个坑）。
 * 生产路径走默认值。
 */
internal class TmdbMemoryCache<T>(
    private val ttlMs: Long,
    private val maxRows: Int,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() }
) {

    private val map = object : LinkedHashMap<String, CacheEntry<T>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry<T>>?): Boolean =
            size > maxRows
    }

    /**
     * 新鲜值；过期返回 null，但**不在这里删除**。
     *
     * 删掉看似干净，实际会切断 [getLastKnown]：调用方是先 [get] 判新鲜、走网络、失败再兜底，
     * 若 [get] 顺手删了，兜底那一步就永远拿不到过期值，「失败时返回上一次的缓存」随之失效
     * （B46 的第一版就是这么红的）。规模化清理交给 [put] —— 那里本来就要为新值算一次时间。
     */
    @Synchronized
    fun get(key: String): T? {
        val entry = map[key] ?: return null
        return if (clock() - entry.at < ttlMs) entry.value else null
    }

    /**
     * 网络失败时的兜底：过期值也比空结果强（上一次的榜单总好过一屏空白），所以这里不看 TTL。
     * 与 [get] 分开是刻意的 —— 合成一个「过期也能用」的函数，等于把「新鲜」这个语义取消掉。
     */
    @Synchronized
    fun getLastKnown(key: String): T? = map[key]?.value

    @Synchronized
    fun put(key: String, value: T) {
        val now = clock()
        map.entries.removeAll { now - it.value.at >= ttlMs }
        map[key] = CacheEntry(now, value)
    }

    /** 当前存活 key 数。测试用来钉住淘汰与过期清理，排查时也可以看一眼。 */
    @Synchronized
    fun size(): Int = map.size
}
