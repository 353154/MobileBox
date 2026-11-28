package com.damon.mobilebox.data.tmdb

import com.google.gson.Gson

/**
 * 片名 logo（透明 PNG）：挑图规则（[pickLogo]）、按 id 单独查（[fetchLogo]）、以及
 * 给单条轮播补图（[logoOf]）。
 *
 * 为什么单独成文件：它服务的对象只有首页片名这一处，但规则很细（只收 PNG、语言优先级、
 * 宽高比门槛）且有自己的永久缓存。放进详情那条链路里，改裁切的人会误以为它在管剧照；
 * 放进首页那行里，又会让人以为它只对轮播有效——详情页同样会用到 [pickLogo]。
 */
internal object TmdbLogos {

    private val gson = Gson()

    /** logo 选中结果：URL + 宽高比。宽高比用来在 UI 里定宽，避免拉伸。 */
    private class Logo(val url: String, val aspect: Float)

    /**
     * 从 `images.logos` 里挑一张。
     *
     *  · 语言优先级 zh > en > 无语言（纯图形标识）> 其它；
     *  · **只收 `.png`**：TMDB 的 logos 里混着 `.svg`，Coil 没有 SVG 解码器，收进来就是空白；
     *  · 同语言取最宽的一张（分辨率越高越清楚）；
     *  · 宽高比 < 1.1 的竖版 / 方形 logo 直接跳过 —— 贴在海报左下角会变成一个矮方块。
     */
    fun pickLogo(images: TmdbImages?): Pair<String, Float>? {
        val logos = images?.logos.orEmpty().filter {
            val path = it.filePath
            !path.isNullOrBlank() &&
                path.endsWith(".png", ignoreCase = true) &&
                (it.aspectRatio ?: 0.0) >= 1.1
        }
        if (logos.isEmpty()) return null
        val rank = { lang: String? ->
            when (lang) {
                "zh" -> 0
                "en" -> 1
                null, "" -> 2
                else -> 3
            }
        }
        val best = logos.minWithOrNull(
            compareBy({ rank(it.language) }, { -(it.width ?: 0) })
        ) ?: return null
        val url = TmdbImage.logo(best.filePath)
        if (url.isBlank()) return null
        return url to (best.aspectRatio ?: 0.0).toFloat()
    }

    /** 每个条目的 logo 只查一次（含「确实没有」的负结果），进程内永久缓存。 */
    private val logoCache = java.util.concurrent.ConcurrentHashMap<String, Logo>()

    /**
     * 给单条轮播补片名 logo，查到就返回新对象、没有就原样返回。
     *
     * 轮播数据来自 `/trending`（列表接口，**不带 images**），所以只能按 id 单独查
     * `/3/{type}/{id}/images`。**刻意只做单条**：调用方并发跑八条，谁先回来谁先换，
     * 不攒批 —— 原来 `withLogos` 要等最慢的一条，片名（尤其首屏那一条）就得陪着一起等。
     */
    suspend fun logoOf(meta: TmdbMeta): TmdbMeta {
        if (meta.logoUrl.isNotBlank()) return meta
        val key = TmdbMetaIndex.indexKey(meta.mediaType, meta.tmdbId)
        val logo = logoCache[key]
            ?: fetchLogo(meta.mediaType, meta.tmdbId).also { logoCache[key] = it }
        return if (logo.url.isBlank()) meta
        else meta.copy(logoUrl = logo.url, logoAspect = logo.aspect)
    }

    private suspend fun fetchLogo(mediaType: String, tmdbId: Int): Logo {
        val body = TmdbTransport.request(
            "/3/$mediaType/$tmdbId/images",
            mapOf("include_image_language" to "zh,en,null")
        ) ?: return Logo("", 0f)
        val parsed = runCatching { gson.fromJson(body, TmdbImages::class.java) }.getOrNull()
        val pick = pickLogo(parsed) ?: return Logo("", 0f)
        return Logo(pick.first, pick.second)
    }
}
