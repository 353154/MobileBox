package com.damon.mobilebox.data.tmdb

import android.os.SystemClock
import okhttp3.Dns
import java.net.InetAddress

/**
 * TMDB API 与海报 CDN 的专用 DNS。
 *
 * 国内网络环境下：
 * - 系统解析 `api.themoviedb.org` 容易被投毒到无关网段；
 * - 系统解析 `image.tmdb.org` 在国内各运营商（如移动蜂窝 5G）下常被 DNS 污染或 CDN 阻断；
 * - 本 DNS 内置真实 A 记录优选列表，原域名（SNI）不变直接向优选 Anycast 节点发起 TLS 握手，
 *   绕过 DNS 投毒与阻断，实测可直接稳定获取 JSON 数据与海报图片。
 *
 * 当内置节点出现网络波动时，自动退回系统解析或重试其它节点，确保容灾高可用。
 */
object TmdbDns : Dns {
    private const val API_HOST = "api.themoviedb.org"
    private const val IMAGE_HOST = "image.tmdb.org"

    /** 真实 API A 记录（AWS Anycast 节点）。 */
    private val API_BUILTIN = listOf("3.169.231.17", "3.169.231.97", "3.169.231.116", "3.169.231.119")

    /**
     * 真实海报 CDN Anycast 优选节点（覆盖亚太/全球 BunnyCDN 节点，经实测 200 OK 握手验证）。
     * OkHttp 遇到多 IP 时会自动使用 Happy Eyeballs 算法在毫秒级故障转移。
     */
    private val IMAGE_BUILTIN = listOf(
        "143.244.49.183",
        "169.150.249.168",
        "143.244.50.82",
        "143.244.50.86",
        "143.244.49.178",
        "143.244.50.88",
        "143.244.49.179",
        "143.244.50.214",
        "143.244.49.177",
        "143.244.50.84",
        "143.244.50.90",
        "169.150.249.164",
        "169.150.249.163",
        "169.150.249.162"
    )

    private const val RESTORE_MS = 30L * 60 * 1000

    @Volatile
    private var disabledAt = 0L

    /** 内置表当前是否在用。网络层据此决定失败后要不要重试一轮系统解析。 */
    fun isBuiltinActive(): Boolean =
        disabledAt == 0L || SystemClock.elapsedRealtime() - disabledAt > RESTORE_MS

    fun markBuiltinFailed() {
        if (isBuiltinActive()) disabledAt = SystemClock.elapsedRealtime()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        when (hostname) {
            API_HOST -> {
                if (isBuiltinActive()) {
                    val addrs = API_BUILTIN.mapNotNull(::literal)
                    if (addrs.isNotEmpty()) return addrs
                }
                return runCatching { Dns.SYSTEM.lookup(hostname) }
                    .getOrElse { API_BUILTIN.mapNotNull(::literal) }
            }
            IMAGE_HOST -> {
                // 优先使用实测可达的高速 CDN 优选 IP 列表，系统解析若可用则附在末尾作为备选
                val builtinAddrs = IMAGE_BUILTIN.mapNotNull(::literal)
                val systemAddrs = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrDefault(emptyList())
                val combined = (builtinAddrs + systemAddrs).distinct()
                if (combined.isNotEmpty()) return combined
                return builtinAddrs
            }
            else -> return Dns.SYSTEM.lookup(hostname)
        }
    }

    /** 字面量 IP 不会触发 DNS 查询，这里只是转换成 InetAddress。 */
    private fun literal(ip: String): InetAddress? =
        runCatching { InetAddress.getByName(ip) }.getOrNull()
}
