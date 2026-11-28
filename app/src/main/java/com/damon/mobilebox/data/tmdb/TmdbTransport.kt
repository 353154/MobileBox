package com.damon.mobilebox.data.tmdb

import android.os.SystemClock

/**
 * TMDB 的「一次请求怎么发」：路线顺序、熔断冷却、以及 401 后停手。
 *
 * 为什么单独成文件：`TmdbRepository` 里其余成员都是某个业务动作（首页、搜索、详情…），
 * 只有这一块是它们共用的传输层。改它的理由是「换路线、调冷却时间」，和改某个榜单的
 * 请求参数不是一回事；分开后业务文件只写自己那份参数，不必再看见熔断状态。
 *
 * 路线顺序：先直连官方 API，失败再退到内置 Worker。
 *
 * 直连是主路：`api.themoviedb.org` 在国内只被 DNS 污染、链路本身通畅，
 * [TmdbDns] 提供真实 A 记录后实测 0.7 秒可达，不需要用户挂代理。
 * Worker 是后备：`workers.dev` 是 SNI 阻断，只有开了代理才通。
 */
internal object TmdbTransport {
    private const val COOLDOWN_MS = 10L * 60 * 1000

    // ---------------- 熔断 ----------------

    private class Health {
        @Volatile
        private var cooldownUntil = 0L

        fun available(): Boolean = SystemClock.elapsedRealtime() >= cooldownUntil

        fun trip() {
            cooldownUntil = SystemClock.elapsedRealtime() + COOLDOWN_MS
        }

        fun reset() {
            cooldownUntil = 0L
        }
    }

    private val proxyHealth = Health()
    private val directHealth = Health()

    private fun healthOf(route: TmdbClient.Route): Health = when (route) {
        TmdbClient.Route.PROXY -> proxyHealth
        TmdbClient.Route.DIRECT -> directHealth
    }

    /** 用户改了 TMDB Key：旧的熔断结论一并作废，两条路线重新给一次机会。 */
    fun resetCooldowns() {
        proxyHealth.reset()
        directHealth.reset()
    }

    private fun routes(): List<TmdbClient.Route> =
        listOf(TmdbClient.Route.DIRECT, TmdbClient.Route.PROXY)
            .filter { TmdbClient.isRouteConfigured(it) }

    /**
     * 按路线顺序请求，命中即返回明文 JSON。
     *
     * 熔断规则：
     * - IO 异常 / 429 / 5xx → 该路线冷却 10 分钟，换下一条；
     * - 401 / 403 → 内置 token 失效（或 Worker 侧 token 被撤），标记后立即终止，
     *   因为两条路线用的是同一份凭据，换路线也是同一个结果；
     * - 全部路线都在冷却 → 半开一次，只试第一条，避免网络恢复后要等满 10 分钟。
     */
    suspend fun request(path: String, params: Map<String, String>): String? {
        if (!TmdbConfig.isConfigured || TmdbConfig.tokenInvalid) return null

        val routes = routes()
        if (routes.isEmpty()) return null
        val usable = routes.filter { healthOf(it).available() }
        val attempts = if (usable.isNotEmpty()) usable else routes.take(1)

        for (route in attempts) {
            when (val outcome = TmdbClient.get(route, path, params, TmdbConfig.ACCESS_TOKEN)) {
                is HttpOutcome.Success -> return outcome.body
                is HttpOutcome.Failure -> {
                    if (outcome.isAuthError) {
                        TmdbConfig.markInvalid()
                        android.util.Log.w("MB-TMDB", "token rejected (${outcome.code}), scraping disabled")
                        return null
                    }
                    if (outcome.isRetryableElsewhere) {
                        healthOf(route).trip()
                        continue
                    }
                    return null
                }
            }
        }
        return null
    }
}
