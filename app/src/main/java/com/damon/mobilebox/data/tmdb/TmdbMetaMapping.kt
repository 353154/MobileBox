package com.damon.mobilebox.data.tmdb

/**
 * 榜单/搜索接口的列表项 [TmdbSearchItem] → App 内部统一的卡片模型 [TmdbMeta]。
 *
 * 这段映射原先逐字段抄了四份：`TmdbListFeed.list`、`TmdbListFeed.listPaged`、
 * `TmdbHomeRows.trending` 与 `TmdbSearch.searchCatalog` 里的 `mapSearchItems`。四份内容相同，
 * 只有 `mediaType` 的兜底写法不同（`discover` 的响应不带 `media_type`，要用调用方给的类型；
 * `trending` 的响应一定带，所以那边写成了 `?: "movie"` 的死分支）。
 *
 * 后果是「加一个字段」要改四处，漏一处就变成某个页面的卡片少一项——这不是假设，
 * D-16 就是同一形状的漏抄：三份人物身份映射里有一份少了 `Production`。
 *
 * 判空与过滤留在调用方：各族的门槛本来就不同（横滑要求有竖版海报、搜索页要求标题非空、
 * trending 要求有 `backdrop`），把它们并进来会得到一个参数越来越多的函数。
 */
internal fun TmdbSearchItem.toTmdbMeta(fallbackMediaType: String): TmdbMeta = TmdbMeta(
    tmdbId = id,
    mediaType = mediaType ?: fallbackMediaType,
    title = displayTitle.trim(),
    overview = overview.orEmpty().trim(),
    voteAverage = voteAverage ?: 0.0,
    voteCount = voteCount ?: 0,
    year = yearText,
    releaseDate = dateText,
    genres = TmdbGenreZh.fromIds(genreIds),
    posterUrl = TmdbImage.poster(posterPath),
    backdropUrl = TmdbImage.backdrop(backdropPath),
    updatedAt = System.currentTimeMillis()
)
