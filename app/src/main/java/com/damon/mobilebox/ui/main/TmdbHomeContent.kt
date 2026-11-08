package com.damon.mobilebox.ui.main

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.damon.mobilebox.data.tmdb.HomeCache
import com.damon.mobilebox.data.tmdb.TmdbConfig
import com.damon.mobilebox.ui.main.TmdbApiKeyConfigDialog
import com.damon.mobilebox.ui.main.TmdbKeyGuideDialog
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbPerson
import com.damon.mobilebox.data.tmdb.TmdbRegionFilter
import com.damon.mobilebox.data.tmdb.TmdbRepository
import com.damon.mobilebox.data.watch.PlaybackSettings
import com.damon.mobilebox.ui.components.HeroBlurBackdrop
import com.damon.mobilebox.ui.components.HeroHeadline
import com.damon.mobilebox.ui.components.HeroPosterPager
import com.damon.mobilebox.ui.components.HomeBaseColor
import com.damon.mobilebox.ui.components.HomeScrim
import com.damon.mobilebox.ui.components.HomeTextColors
import com.damon.mobilebox.ui.components.PosterImage
import com.damon.mobilebox.ui.components.StandardPullToRefreshBox
import com.damon.mobilebox.ui.components.homeTextColors
import com.damon.mobilebox.ui.components.posterParallax3D
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 首页一行横滑。[key] 用于快照回写时把三行对应回磁盘字段，别用标题去匹配 ——
 * 文案随时可能改，key 是稳定的。
 */
@androidx.compose.runtime.Immutable
private data class HomeRow(val key: String, val title: String, val items: List<TmdbMeta>)

/** 首屏两行（正在热映 / 正在播出）按固定顺序组装，空行剔除。原来的高分佳作已改版为分类浏览下方的「高分剧集 / 高分电影」海报墙大卡。 */
private fun buildRows(
    hot: List<TmdbMeta>,
    airing: List<TmdbMeta>
): List<HomeRow> = listOf(
    HomeRow("hot", "正在热映", hot),
    HomeRow("airing", "正在播出", airing)
).filter { it.items.isNotEmpty() }

/** 判断新旧列表条目 ID 序列是否一致：一致时不重复触发 UI 状态赋值，避免后台静默刷新打断用户正在进行的滚动。 */
private fun List<TmdbMeta>.sameIds(other: List<TmdbMeta>): Boolean {
    if (size != other.size) return false
    for (i in indices) {
        if (this[i].tmdbId != other[i].tmdbId || this[i].mediaType != other[i].mediaType) return false
    }
    return true
}

/** 轮播挂掉时的兜底：从「正在热映」里挑有大图 + 简介的条目。 */
private fun heroFallback(hot: List<TmdbMeta>): List<TmdbMeta> =
    hot.filter { it.backdropUrl.isNotBlank() && it.overview.isNotBlank() }.take(8)

/**
 * 网络结果覆盖前，把旧数据里已经查到的 logo 搬过来。
 *
 * `/trending` 与榜单接口都不带 `images`，每次网络刷新拿到的新对象 `logoUrl` 是空的。
 * 直接覆盖会让已经显示成艺术字的片名退回文本、等 `logoOf` 再查一次 —— 肉眼就是闪一下。
 * 请求本身有 `logoCache`（含负结果），但那次闪没必要。
 */
private fun List<TmdbMeta>.keepLogos(old: List<TmdbMeta>): List<TmdbMeta> {
    if (old.isEmpty() || isEmpty()) return this
    val byId = old.associateBy { "${it.mediaType}:${it.tmdbId}" }
    return map { meta ->
        if (meta.logoUrl.isNotBlank()) return@map meta
        val prev = byId["${meta.mediaType}:${meta.tmdbId}"] ?: return@map meta
        if (prev.logoUrl.isBlank()) meta
        else meta.copy(logoUrl = prev.logoUrl, logoAspect = prev.logoAspect)
    }
}

/** Hero 占屏高比例：提升至 0.74f，营造参考图里大尺寸全幅海报的沉浸感。 */
internal const val HERO_SCREEN_FRACTION = 0.74f

/** 遮罩走完所需的滚动距离（占 hero 高度的比例），与详情页 0.65 对齐。 */
internal const val VEIL_FRACTION = 0.65f

/** 下拉刷新整体超时：任何一个请求挂住都不能让转圈停不下来。 */
private const val REFRESH_TIMEOUT_MS = 15_000L

/** 自动轮播间隔。用户手动滑过之后会重新计时（见下），不会刚松手就被切走。 */
private const val AUTO_PLAY_MS = 5_000L

/**
 * 首页（第 1 页）：纯 TMDB 内容。
 *
 * **层级模型沿用详情页（用户 22:04 定义，22:19 补充背景与遮罩）**：
 *  · A 层 = 固定不动的视觉底层，三块自下而上：
 *      1. 大海报（`HeroPosterPager`）：不位移、不淡出，滚动只放大 1.0 → 1.06；
 *      2. 海报的模糊延续（`HeroBlurBackdrop`）：同一张 backdrop 全屏高斯模糊，
 *         用竖向 alpha 遮罩从 0 渐到 1 —— **标题/简介下方不再是纯黑**；
 *      3. 整屏压暗（`HomeScrim`）：海报区压到 0.86，榜单区回落到 0.56 让模糊纹理透出来。
 *  · 遮罩层 = `colorScheme.surface`，alpha 随滚动 0 → 1（[VEIL_FRACTION] 内走完）：
 *    浅色主题就是「逐渐变白」，深色主题就是「逐渐压暗」，与详情页同一套。
 *  · B 层 = 片名 / 简介 / 圆点 / 三行横滑，独立 `verticalScroll` 覆盖层。
 *
 * 上一版把「海报 + 文案」整体放进列表随滚动淡出、露出底下另一张模糊图 ——
 * 两张图的亮度永远对不上，22:01 截图里就是一条明显断层。
 * **不要退回那个方案**：模糊层必须画在同一张海报之上、用 alpha 遮罩接管。
 *
 * B 层首块上的手势层（见下方透明 Box）负责代理横向翻页和点击：A 层的 Pager
 * 关掉了 `userScrollEnabled`，因为它永远收不到指针事件 —— 整屏滚动层在它上面。
 */
@Composable
fun TmdbHomeContent(
    onEntryClick: (TmdbMeta) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 由外层持有：底部导航栏要读它算「该透明还是该变白」。
     * 放在这里而不是内部 remember，就是为了让导航栏和遮罩共用同一个进度。
     */
    scrollState: ScrollState = rememberScrollState(),
    /** 底部导航栏高度。首页内容铺到它下面（沉浸），但最后一行必须能被滚出来。 */
    bottomInset: Dp = 0.dp,
    /** 点击「本周趋势 >」、专题大卡上半部、「热门人物 >」或「分类浏览」时展开新页面。 */
    onOpenSection: (sectionKey: String, sectionTitle: String) -> Unit = { _, _ -> },
    /** 点击「热门人物」头像时进入演员作品年表页。 */
    onPersonClick: (personId: Int, personName: String) -> Unit = { _, _ -> },
    /** 当 TMDB Key 未配置或失效时，打开 TMDB Key 配置弹窗。 */
    onOpenTmdbKeyDialog: () -> Unit = {}
) {
    val playPrefs by PlaybackSettings.prefsFlow.collectAsState()
    val activeLangKey = remember(playPrefs.tmdbLanguage) {
        playPrefs.tmdbLanguage.resolve().name
    }
    val hasTmdbKey = TmdbConfig.isConfigured && !TmdbConfig.tokenInvalid
    // 只有在已配置有效 Key 时才读快照；未配置时直接为空白，绝不用旧缓存冒充
    val warmSnapshot = remember(activeLangKey, hasTmdbKey) {
        if (!hasTmdbKey) null
        else HomeCache.peek()?.takeIf { it.languageKey.isNullOrBlank() || it.languageKey == activeLangKey }
    }
    var heroEntries by remember(activeLangKey, hasTmdbKey) {
        val snap = warmSnapshot
        mutableStateOf(if (snap == null) emptyList() else snap.trending.ifEmpty { heroFallback(snap.hot) })
    }
    var rows by remember(activeLangKey, hasTmdbKey) {
        val snap = warmSnapshot
        mutableStateOf(if (snap == null) emptyList() else buildRows(snap.hot, snap.airing))
    }
    var topMovieItems by remember(activeLangKey, hasTmdbKey) {
        mutableStateOf(warmSnapshot?.top.orEmpty())
    }
    var topTvItems by remember(activeLangKey, hasTmdbKey) {
        mutableStateOf(warmSnapshot?.topTv.orEmpty())
    }
    var weeklyTrend by remember(activeLangKey, hasTmdbKey) {
        mutableStateOf(warmSnapshot?.weeklyTrend.orEmpty())
    }
    var varietyItems by remember(activeLangKey, hasTmdbKey) {
        mutableStateOf(warmSnapshot?.variety.orEmpty())
    }
    var hotTvItems by remember(activeLangKey, hasTmdbKey) {
        mutableStateOf(warmSnapshot?.hotTv.orEmpty())
    }
    var popularMovieItems by remember(activeLangKey, hasTmdbKey) {
        mutableStateOf(warmSnapshot?.popularMovie.orEmpty())
    }
    var popularPeople by remember(activeLangKey, hasTmdbKey) {
        mutableStateOf(warmSnapshot?.popularPeople.orEmpty())
    }
    var firstLoad by remember(activeLangKey) { mutableStateOf(heroEntries.isEmpty() && rows.isEmpty()) }
    var refreshing by remember { mutableStateOf(false) }
    var failed by remember(activeLangKey) { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var showLangMenu by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    // 松手后的吸附动画。手指再次落下时必须先掐掉它，
    // 否则动画每帧都把 offset 写回去，用户会觉得「拖不动」。
    var snapJob by remember { mutableStateOf<Job?>(null) }
    // pager 的页数取 size*1000，起点必须落在中段才能左右都能翻；
    // 当首帧已有快照数据（warmSnapshot != null）时直接把 initialPage 设在中段，
    // 避免首帧在 page=0 渲染并启动图片解码、第二帧又 scrollToPage(4000) 取消并重来造成的冷启动卡顿与灰框。
    var centered by remember(activeLangKey) { mutableStateOf(heroEntries.size > 1) }

    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val heroHeight = (configuration.screenHeightDp.dp * HERO_SCREEN_FRACTION)
        .coerceIn(480.dp, 780.dp)
    val heroHeightPx = with(density) { heroHeight.toPx() }
    // 状态栏高度：B 层视口从状态栏下沿开始，滚上去的内容不会钻进挖孔/时间旁边。
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)
    val statusBarTop = with(density) { statusBarTopPx.toDp() }

    val pageCount = heroEntries.size.coerceAtLeast(1) * 1000
    val pagerState = rememberPagerState(
        initialPage = if (heroEntries.size > 1) heroEntries.size * 500 else 0,
        pageCount = { pageCount }
    )

    // ---- 遮罩进度：整屏变白 / 字色 / 状态栏图标三件事共用同一份进度，保证永远同拍 ----
    val veilProgress = remember(heroHeightPx) {
        derivedStateOf {
            (scrollState.value / (heroHeightPx * VEIL_FRACTION).coerceAtLeast(1f))
                .coerceIn(0f, 1f)
        }
    }
    val surface = MaterialTheme.colorScheme.surface
    val lightSurface = surface.luminance() > 0.5f
    // 下半页模块（本周趋势、热门人物、分类浏览等）滚入视口时遮罩已完全达到 surface 色，
    // 直接使用静态终态字色，避免首屏向下滑动时全页 8 个大模块跟着滚动进度反复重组。
    val settledTextColors = remember(lightSurface) { homeTextColors(1f, lightSurface) }
    // 状态栏图标：压在暗海报上要浅色，整屏变白之后要深色。深色主题整屏只会更暗，恒浅色。
    val darkStatusIcons by remember(lightSurface) {
        derivedStateOf { !lightSurface || veilProgress.value > 0.5f }
    }

    // ---- 状态栏图标 ----
    // AppTheme 里有一个祖先 SideEffect 也在写这个开关（按主题设置）。子节点的 SideEffect
    // 晚于祖先执行，所以这里总能拿到最后一次写入权 —— 用 DisposableEffect 会被它覆盖，
    // 就是 22:18 截图里「深色图标压在暗海报上看不见」的原因。
    val view = LocalView.current
    val insetsController = (view.context as? Activity)?.window
        ?.let { WindowCompat.getInsetsController(it, view) }
    val appliedIcons = remember { intArrayOf(-1) }
    SideEffect {
        val want = if (darkStatusIcons) 1 else 0
        if (appliedIcons[0] != want) {
            appliedIcons[0] = want
            insetsController?.isAppearanceLightStatusBars = darkStatusIcons
        }
    }
    DisposableEffect(Unit) {
        val original = insetsController?.isAppearanceLightStatusBars ?: true
        onDispose {
            appliedIcons[0] = -1
            insetsController?.isAppearanceLightStatusBars = original
        }
    }

    LaunchedEffect(reloadTick, activeLangKey, playPrefs.customTmdbKey) {
        val configured = TmdbConfig.isConfigured && !TmdbConfig.tokenInvalid
        if (!configured) {
            heroEntries = emptyList()
            rows = emptyList()
            topMovieItems = emptyList()
            topTvItems = emptyList()
            weeklyTrend = emptyList()
            varietyItems = emptyList()
            hotTvItems = emptyList()
            popularMovieItems = emptyList()
            popularPeople = emptyList()
            firstLoad = false
            refreshing = false
            failed = true
            return@LaunchedEffect
        }
        val force = reloadTick > 0
        if (force) refreshing = true
        failed = false
        try {
            // ① 快照先行。读盘几十毫秒，比网络快一到两个数量级：
            //    冷启动进来先看到上次的海报墙，网络回来再原地替换，基本看不到骨架屏。
            //    只在当前为空且快照语言一致时读 —— 切换语言或下拉刷新不拿旧语言快照覆盖。
            if (heroEntries.isEmpty()) {
                val snap = safe({ HomeCache.load() }, null)
                    ?.takeIf { it.languageKey == activeLangKey }
                if (snap != null) {
                    heroEntries = snap.trending.ifEmpty { heroFallback(snap.hot) }
                    rows = buildRows(snap.hot, snap.airing)
                    topMovieItems = snap.top
                    topTvItems = snap.topTv.orEmpty()
                    weeklyTrend = snap.weeklyTrend.orEmpty()
                    varietyItems = snap.variety.orEmpty()
                    hotTvItems = snap.hotTv.orEmpty()
                    popularMovieItems = snap.popularMovie.orEmpty()
                    popularPeople = snap.popularPeople.orEmpty()
                    if (heroEntries.isNotEmpty() || rows.isNotEmpty()) firstLoad = false
                }
            }

            // 若首帧已有快照缓存，先让出 320ms 给窗口打开动画与首屏磁盘缓存图片解码，避免 10 路并发网络请求抢占主线程与 IO
            if (!force && heroEntries.isNotEmpty()) {
                delay(320)
            }

            // ② 网络。榜单并发，但**轮播先到就先替换首屏**；
            withTimeoutOrNull(REFRESH_TIMEOUT_MS) {
                coroutineScope {
                    val trendingTask = async { safe({ TmdbRepository.trending(8, force) }, emptyList()) }
                    val hotTask = async { safe({ TmdbRepository.nowPlaying(14, force) }, emptyList()) }
                    val airingTask = async { safe({ TmdbRepository.onTheAir(14, force) }, emptyList()) }
                    val topMovieTask = async { safe({ TmdbRepository.topRated(18, force) }, emptyList()) }
                    val topTvTask = async { safe({ TmdbRepository.topRatedTv(18, force) }, emptyList()) }
                    val weekTrendTask = async { safe({ TmdbRepository.trendingWeek(16, force) }, emptyList()) }
                    val varietyTask = async { safe({ TmdbRepository.recentHotVariety(12, force) }, emptyList()) }
                    val hotTvTask = async { safe({ TmdbRepository.recentHotTv(12, force) }, emptyList()) }
                    val popMovieTask = async { safe({ TmdbRepository.popularMovies(12, force) }, emptyList()) }
                    val peopleTask = async { safe({ TmdbRepository.popularPeople(1, force) }, emptyList()) }

                    val trending = trendingTask.await()
                    val hot = hotTask.await()
                    val airing = airingTask.await()
                    val topMovie = topMovieTask.await()
                    val topTv = topTvTask.await()
                    val weekTrend = weekTrendTask.await()
                    val variety = varietyTask.await()
                    val hotTv = hotTvTask.await()
                    val popMovie = popMovieTask.await()
                    val people = peopleTask.await()

                    // 若用户正在手指滑动首页，等滑动停下再合并网络结果，绝不在滑动中途触发重组卡顿
                    while (scrollState.isScrollInProgress) {
                        delay(80)
                    }

                    if (trending.isNotEmpty()) {
                        val merged = trending.keepLogos(heroEntries)
                        if (!merged.sameIds(heroEntries)) {
                            heroEntries = merged
                        }
                        firstLoad = false
                    }
                    if (topMovie.isNotEmpty() && !topMovie.sameIds(topMovieItems)) topMovieItems = topMovie
                    if (topTv.isNotEmpty() && !topTv.sameIds(topTvItems)) topTvItems = topTv
                    if (weekTrend.isNotEmpty() && !weekTrend.sameIds(weeklyTrend)) weeklyTrend = weekTrend
                    if (variety.isNotEmpty() && !variety.sameIds(varietyItems)) varietyItems = variety
                    if (hotTv.isNotEmpty() && !hotTv.sameIds(hotTvItems)) hotTvItems = hotTv
                    if (popMovie.isNotEmpty() && !popMovie.sameIds(popularMovieItems)) popularMovieItems = popMovie
                    if (people.isNotEmpty() && people.map { it.personId } != popularPeople.map { it.personId }) {
                        popularPeople = people
                    }

                    // 一条都没回来（离线 / 超时）：保留快照内容，别把好画面冲成空白。
                    if (hot.isEmpty() && airing.isEmpty() && topMovie.isEmpty()) return@coroutineScope
                    // 轮播挂了（榜单还通）且手上没有 hero 时，用「正在热映」有图有条目的顶上，
                    // 否则首屏会顶着一个空的黑块。
                    if (heroEntries.isEmpty()) heroEntries = heroFallback(hot)
                    val newRows = buildRows(hot, airing)
                    val oldHot = rows.firstOrNull { it.key == "hot" }?.items.orEmpty()
                    val oldAiring = rows.firstOrNull { it.key == "airing" }?.items.orEmpty()
                    if (!hot.sameIds(oldHot) || !airing.sameIds(oldAiring)) {
                        rows = newRows
                    }
                }
            }
        } finally {
            firstLoad = false
            refreshing = false
            // 超时 / 取消都可能跳过上面的赋值，这里补一次判定，
            // 免得落到 `else ->` 分支显示一片空白（既没有空态也没有内容）。
            failed = heroEntries.isEmpty() && rows.isEmpty()
        }

        // 透明 PNG 片名逐条补：谁先查回来就先换谁。
        // 攒成一批（原来的 withLogos）意味着首页那条要等最慢的一条，白等好几秒。
        heroEntries.forEach { meta ->
            launch {
                val updated = safe({ TmdbRepository.logoOf(meta) }, meta)
                if (updated.logoUrl != meta.logoUrl) {
                    heroEntries = heroEntries.map {
                        if (it.tmdbId == meta.tmdbId && it.mediaType == meta.mediaType) updated else it
                    }
                }
            }
        }
    }

    // ③ 快照回写：hero / 榜单任一变化就存一次。连续变化（八条 logo 陆续到）
    //    由 HomeCache 内部合并成一次写盘，这里不用自己做 debounce。
    LaunchedEffect(heroEntries, rows, topMovieItems, topTvItems, weeklyTrend, varietyItems, hotTvItems, popularMovieItems, popularPeople, activeLangKey) {
        if (heroEntries.isEmpty() && rows.isEmpty()) return@LaunchedEffect
        HomeCache.save(
            trending = heroEntries,
            hot = rows.firstOrNull { it.key == "hot" }?.items.orEmpty(),
            airing = rows.firstOrNull { it.key == "airing" }?.items.orEmpty(),
            top = topMovieItems,
            topTv = topTvItems,
            weeklyTrend = weeklyTrend,
            variety = varietyItems,
            hotTv = hotTvItems,
            popularMovie = popularMovieItems,
            popularPeople = popularPeople,
            languageKey = activeLangKey
        )
    }

    LaunchedEffect(heroEntries.size) {
        if (!centered && heroEntries.size > 1) {
            centered = true
            pagerState.scrollToPage(heroEntries.size * 500)
        }
    }

    // 自动轮播：停 5 秒切下一页。
    // 两个条件缺一不可 —— `dragging` 管「手指按着」，`isScrollInProgress` 管
    // 「上一轮滑动 / 吸附动画还没停」，任一成立就重新计时。
    // 少了后者，4.5s 的定时器会正好在用户拖到一半时 animateScrollToPage，
    // 把 pager 从手指底下抢走：这就是「banner 很难滑」的一半原因。
    LaunchedEffect(pagerState, heroEntries.size) {
        if (heroEntries.size <= 1) return@LaunchedEffect
        while (true) {
            delay(AUTO_PLAY_MS)
            if (dragging || pagerState.isScrollInProgress) continue
            pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = tweenPage)
        }
    }

    val settledEntry = heroEntries.getOrNull(
        if (heroEntries.isEmpty()) -1 else pagerState.settledPage % heroEntries.size
    )

    Box(modifier = modifier.fillMaxSize().background(HomeBaseColor)) {
        // 当滚动超过 65% heroHeight、上层 surface 遮罩已 100% 不透明时，将底层 A 层 alpha 置 0，
        // 让 GPU 在浏览下半页时彻底跳过大海报与 68dp 离屏高斯模糊渲染。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (veilProgress.value >= 0.999f) 0f else 1f
                }
        ) {
            // ---- A 层 1：固定海报（不位移、不淡出）----
            if (heroEntries.isNotEmpty()) {
                HeroPosterPager(
                    entries = heroEntries,
                    pagerState = pagerState,
                    height = heroHeight,
                    // 滚动进度在 draw 阶段读，不在组合阶段读：否则每滚一帧整页重组一次。
                    zoom = { scrollState.value / heroHeightPx }
                )
            }

            // ---- A 层 2：海报的模糊延续（从海报中下部平滑接管，并将海报色彩一直延续到「正在热映」及下方区域）----
            HeroBlurBackdrop(
                entries = heroEntries,
                pagerState = pagerState,
                fadeFromPx = heroHeightPx * 0.50f,
                fadeToPx = heroHeightPx * 0.82f,
                decayFromPx = heroHeightPx * 1.35f,
                decayToPx = heroHeightPx * 1.95f,
                decayAlpha = 0.82f,
                modifier = Modifier.fillMaxSize()
            )

            // ---- A 层 3：整屏压暗（海报区压狠、榜单区回落，让模糊纹理透出来）----
            HomeScrim(
                heroFraction = configuration.screenHeightDp
                    .let { heroHeight.value / it.coerceAtLeast(1) },
                modifier = Modifier.fillMaxSize()
            )
        }

        // ---- 遮罩：A 之上、B 之下。滚到 65% hero 高度时整屏变成 surface 色 ----
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = (scrollState.value / (heroHeightPx * VEIL_FRACTION).coerceAtLeast(1f))
                        .coerceIn(0f, 1f)
                    drawRect(surface.copy(alpha = p))
                }
        )

        // ---- B 层：全屏滚动内容 ----
        StandardPullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                if (!refreshing) reloadTick++
            },
            indicatorTopPadding = statusBarTop + 10.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                firstLoad -> HomeSkeleton(heroHeight)
                failed -> HomeEmptyState(
                    onRetry = {
                        if (!TmdbConfig.isConfigured || TmdbConfig.tokenInvalid) {
                            onOpenTmdbKeyDialog()
                        } else {
                            reloadTick++
                        }
                    },
                    onOpenTmdbKeyDialog = onOpenTmdbKeyDialog
                )
                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        // 视口从状态栏下沿开始：内容滚到顶时止步于此，不会钻进状态栏。
                        .padding(top = statusBarTop)
                        .verticalScroll(scrollState)
                ) {
                    if (heroEntries.isNotEmpty()) {
                        Box(
                            // 高度扣掉状态栏，片名底部仍与海报底部对齐（首屏观感不变）
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((heroHeight - statusBarTop).coerceAtLeast(0.dp)),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            HeroHeadline(
                                entries = heroEntries,
                                pagerState = pagerState,
                                // 遮罩变白之前先退场：白字/白 logo 糊在白底上就是一片空白。
                                fadeAlpha = {
                                    val p = (scrollState.value /
                                        (heroHeightPx * 0.55f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                                    (1f - p * 1.15f).coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
                            )
                            // 手势层压在文案上（透明）：整块海报都能点开详情、都能左右滑。
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { settledEntry?.let(onEntryClick) }
                                    .heroSwipe(
                                        pagerState = pagerState,
                                        onTouchDown = {
                                            // 手指一落下就暂停自动轮播，并掐掉上一轮吸附动画：
                                            // 等拖过 touchSlop 再停，定时器正好在这个空档切页。
                                            dragging = true
                                            snapJob?.cancel()
                                            snapJob = null
                                        },
                                        onTouchUp = { dragging = false },
                                        onSnap = { target ->
                                            snapJob = scope.launch {
                                                pagerState.animateScrollToPage(
                                                    target,
                                                    animationSpec = tweenPage
                                                )
                                            }
                                        }
                                    )
                            )
                        }
                    }
                    rows.forEachIndexed { idx, row ->
                        HomeRowSection(
                            row = row,
                            veilProgress = veilProgress,
                            lightSurface = lightSurface,
                            topPadding = if (idx == 0) 10.dp else 24.dp,
                            onEntryClick = onEntryClick,
                            onOpenMore = { onOpenSection(row.key, row.title) }
                        )
                    }

                    // ---- 本周趋势（16:9 横滑大卡 + 右侧 > 展开三列新页面）----
                    val effectiveWeeklyTrend = weeklyTrend.ifEmpty { heroEntries }
                    if (effectiveWeeklyTrend.isNotEmpty()) {
                        WeeklyTrendRowSection(
                            items = effectiveWeeklyTrend,
                            colors = settledTextColors,
                            onEntryClick = onEntryClick,
                            onOpenMore = { onOpenSection("weekly_trend", "本周趋势") }
                        )
                    }

                    // ---- 三大专题合集横滑卡（近一月·热门综艺 / 近一月·热门剧集 / 备受欢迎电影）----
                    val collections = remember(varietyItems, hotTvItems, popularMovieItems, lightSurface) {
                        buildList {
                            if (varietyItems.isNotEmpty()) {
                                add(
                                    TopicCollectionSpec(
                                        key = "variety",
                                        title = "近一月 · 热门综艺",
                                        items = varietyItems,
                                        containerColor = if (lightSurface) Color(0xFFE7E4DC) else Color(0xFF21201D)
                                    )
                                )
                            }
                            if (hotTvItems.isNotEmpty()) {
                                add(
                                    TopicCollectionSpec(
                                        key = "hot_tv",
                                        title = "近一月 · 热门剧集",
                                        items = hotTvItems,
                                        containerColor = if (lightSurface) Color(0xFFDDD5D0) else Color(0xFF251E1D)
                                    )
                                )
                            }
                            if (popularMovieItems.isNotEmpty()) {
                                add(
                                    TopicCollectionSpec(
                                        key = "popular_movie",
                                        title = "备受欢迎电影",
                                        items = popularMovieItems,
                                        containerColor = if (lightSurface) Color(0xFFD8E0E8) else Color(0xFF1C232B)
                                    )
                                )
                            }
                        }
                    }
                    if (collections.isNotEmpty()) {
                        TopicCollectionsRowSection(
                            collections = collections,
                            lightSurface = lightSurface,
                            onOpenSection = onOpenSection,
                            onEntryClick = onEntryClick
                        )
                    }

                    // ---- 热门人物（圆形头像横滑 + 右侧 > 展开热门人物列表页）----
                    if (popularPeople.isNotEmpty()) {
                        PopularPeopleRowSection(
                            people = popularPeople,
                            colors = settledTextColors,
                            onPersonClick = onPersonClick,
                            onOpenMore = { onOpenSection("popular_people", "热门人物") }
                        )
                    }

                    // ---- 分类浏览（3 张错落叠放小海报 + 分类名胶囊，点击展开支持 5 种排序的分类网格页）----
                    val allHomePool = remember(
                        heroEntries,
                        rows,
                        topMovieItems,
                        topTvItems,
                        weeklyTrend,
                        varietyItems,
                        hotTvItems,
                        popularMovieItems
                    ) {
                        (heroEntries +
                            rows.flatMap { it.items } +
                            topMovieItems +
                            topTvItems +
                            weeklyTrend +
                            varietyItems +
                            hotTvItems +
                            popularMovieItems)
                            .filter { it.posterUrl.isNotBlank() }
                            .distinctBy { "${it.mediaType}:${it.tmdbId}" }
                    }
                    if (allHomePool.isNotEmpty()) {
                        GenreBrowseRowSection(
                            homePool = allHomePool,
                            activeLangKey = activeLangKey,
                            colors = settledTextColors,
                            lightSurface = lightSurface,
                            onOpenGenre = { genreId, genreName ->
                                onOpenSection("genre_$genreId", genreName)
                            }
                        )
                    }

                    // ---- 分类浏览下方：高分剧集 + 高分电影（三行交错海报墙大卡，同行左右滑动）----
                    if (topTvItems.isNotEmpty() || topMovieItems.isNotEmpty()) {
                        TopRatedWallRowSection(
                            topTvItems = topTvItems.ifEmpty { hotTvItems },
                            topMovieItems = topMovieItems.ifEmpty { popularMovieItems },
                            lightSurface = lightSurface,
                            onOpenSection = onOpenSection
                        )
                    }

                    // 首页内容铺到导航栏下面（沉浸），所以底部留白要把导航栏高度算进去，
                    // 否则最后一行海报永远被它压住一截。
                    Spacer(Modifier.height(76.dp + bottomInset))
                }
            }
        }

        // ---- 底部渐隐：仅在用户上滑（遮罩逐渐变白/变纯色）时跟着 p 显现，
        //      首屏 p = 0 时完全透明，绝不用 HomeBaseColor 黑底盖住「正在热映」与海报延续色彩 ----
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = (scrollState.value / (heroHeightPx * VEIL_FRACTION).coerceAtLeast(1f))
                        .coerceIn(0f, 1f)
                    if (p > 0.01f) {
                        val tint = surface.copy(alpha = p)
                        val h = size.height.coerceAtLeast(1f)
                        val barTopPx = with(density) { bottomInset.toPx() }
                        val solid = ((h - barTopPx) / h).coerceIn(0f, 1f)
                        val from = ((h - barTopPx - 110.dp.toPx()) / h).coerceIn(0f, 1f)
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                from to Color.Transparent,
                                solid to tint,
                                1f to tint
                            )
                        )
                    }
                }
        )

        // ---- 首页右上角语言切换入口：无背景、无描边的极低存在感半透明小图标，与状态栏图标视觉权重一致 ----
        val scheme = MaterialTheme.colorScheme
        val langButtonVisible by remember {
            derivedStateOf { veilProgress.value < 0.72f || showLangMenu }
        }
        if (langButtonVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = statusBarTop + 4.dp, end = 14.dp)
                    .graphicsLayer {
                        alpha = if (showLangMenu) 1f else (1f - veilProgress.value * 1.4f).coerceIn(0f, 1f)
                    }
                    .size(32.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showLangMenu = !showLangMenu },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = "切换数据来源语言",
                    tint = Color.White.copy(alpha = if (showLangMenu) 0.88f else 0.50f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // ---- 点击地球图标弹出的 Material 3 动态取色语言切换卡片 ----
        AnimatedVisibility(
            visible = showLangMenu,
            enter = fadeIn(tween(160)) + scaleIn(
                animationSpec = tween(180),
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(0.9f, 0.05f)
            ),
            exit = fadeOut(tween(140)) + scaleOut(
                animationSpec = tween(140),
                targetScale = 0.92f,
                transformOrigin = TransformOrigin(0.9f, 0.05f)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showLangMenu = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = statusBarTop + 50.dp, end = 16.dp)
                        .width(220.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* 拦截内部点击不关闭 */ }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 10.dp)
                    ) {
                        Text(
                            text = "TMDB 数据来源语言",
                            color = scheme.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
                        )
                        TmdbRegionFilter.entries.forEach { option ->
                            val selected = option == playPrefs.tmdbLanguage
                            val displayLabel = if (option == TmdbRegionFilter.FOLLOW) {
                                "${option.settingsTitle} (${option.resolve().label})"
                            } else {
                                option.settingsTitle
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) scheme.primary.copy(alpha = 0.12f)
                                        else Color.Transparent
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        PlaybackSettings.setTmdbLanguage(option)
                                        showLangMenu = false
                                    }
                                    .padding(vertical = 9.dp, horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.width(24.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = displayLabel,
                                    color = if (selected) scheme.primary else scheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val tweenPage = androidx.compose.animation.core.tween<Float>(320)

/** 吸附阈值：拖过一页的 25% 就翻过去。原来用 0.5（半屏）才有反应，手感像「滑不动」。 */
private const val SNAP_FRACTION = 0.25f

/**
 * Hero 区域的横向翻页手势。
 *
 * 为什么不用 `detectHorizontalDragGestures`：
 *  1. 它只在「横向先撞到 touchSlop」时才成立。斜着划一下就被外层 `verticalScroll`
 *     抢走，用户手感就是「banner 很难滑」；而且它没有方向判定，没法主动把
 *     纵向手势让回去。
 *  2. 原实现抬手要 `currentPageOffsetFraction > 0.5` 才翻页 —— 等于必须拖过半屏。
 *
 * 这里自己判主轴：横向占优才消费并驱动 Pager，纵向占优一个事件都不消费、
 * 立刻退出把控制权交还 `verticalScroll`；抬手按「甩动速度 + 25% 位移」吸附。
 *
 * @param onTouchDown 手指落下（早于 touchSlop）—— 自动轮播必须在这一刻暂停。
 * @param onSnap 需要吸附到的目标页，由调用方负责 launch 动画（并保存 Job 以便下次打断）。
 */
private fun Modifier.heroSwipe(
    pagerState: PagerState,
    onTouchDown: () -> Unit,
    onTouchUp: () -> Unit,
    onSnap: (Int) -> Unit
): Modifier = pointerInput(pagerState) {
    val slop = viewConfiguration.touchSlop
    // 甩动判定阈值：400dp/s。低于它只按位移比例吸附（25% 一页）。
    val minFling = 400.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onTouchDown()
        var totalX = 0f
        var totalY = 0f
        var horizontal: Boolean? = null
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                // 抬手（无论有没有超过 slop）都要立刻退出，否则会在事件流上挂死，
                // 点击也永远等不到后续事件。
                if (!change.pressed) break
                val dx = change.positionChangeIgnoreConsumed().x
                val dy = change.positionChangeIgnoreConsumed().y
                tracker.addPosition(change.uptimeMillis, change.position)

                if (horizontal == null) {
                    totalX += dx
                    totalY += dy
                    if (abs(totalX) > slop || abs(totalY) > slop) {
                        horizontal = abs(totalX) > abs(totalY)
                        // 纵向占优：一个事件都不消费，原样交还给外层滚动
                        if (horizontal == false) break
                    }
                    continue
                }
                change.consume()
                pagerState.dispatchRawDelta(-dx)
            }
        } finally {
            onTouchUp()
        }
        if (horizontal == true) {
            val velocityX = tracker.calculateVelocity().x
            val fraction = pagerState.currentPageOffsetFraction
            val target = pagerState.currentPage + when {
                velocityX < -minFling -> 1
                velocityX > minFling -> -1
                fraction > SNAP_FRACTION -> 1
                fraction < -SNAP_FRACTION -> -1
                else -> 0
            }
            onSnap(target)
        }
    }
}

/** 单个请求兜底：异常吞掉返回空表，但**必须放行 CancellationException**，
 *  否则整体超时会失效（withTimeoutOrNull 等不到子协程真正结束）。 */
private suspend fun <T> safe(block: suspend () -> T, fallback: T): T =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        fallback
    }

/** 一行：小标题 + 右侧 > 更多 + 横滑海报。左右 20dp 与 Hero 的文案边距对齐。 */
@Composable
private fun HomeRowSection(
    row: HomeRow,
    veilProgress: State<Float>,
    lightSurface: Boolean,
    onEntryClick: (TmdbMeta) -> Unit,
    topPadding: Dp = 26.dp,
    onOpenMore: () -> Unit = {}
) {
    // 仅在 HomeRowSection 内部按 6 档量化读取遮罩进度，避免驱动外层 TmdbHomeContent 整页重组
    val step by remember { derivedStateOf { (veilProgress.value * 6f).roundToInt() } }
    val colors = remember(step, lightSurface) { homeTextColors(step / 6f, lightSurface) }
    Column(Modifier.fillMaxWidth().padding(top = topPadding)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onOpenMore() }
                .padding(start = 20.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.title,
                // 跟着整屏遮罩走：首屏压在模糊图上用白字，滚到白底上变近黑，不会白底白字。
                color = colors.primary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "更多",
                tint = colors.secondary,
                modifier = Modifier.size(20.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                count = row.items.size,
                key = { index -> "${row.items[index].mediaType}:${row.items[index].tmdbId}" },
                contentType = { "poster_tile" }
            ) { index ->
                PosterTile(
                    entry = row.items[index],
                    colors = colors,
                    onClick = onEntryClick
                )
            }
        }
    }
}

/** 海报卡：2:3 竖版 + 居中标题 + 年份，带陀螺仪 3D 视差倾斜与动态流光。 */
@Composable
private fun PosterTile(
    entry: TmdbMeta,
    colors: HomeTextColors,
    onClick: (TmdbMeta) -> Unit
) {
    val width = 112.dp
    Column(
        modifier = Modifier
            .width(width)
            // 外层 Column 不做 clip，避免 3D 视差倾斜时海报四角被外框裁平
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick(entry) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .posterParallax3D(12.dp)
                .background(Color(0xFF1B2028))
        ) {
            // 海报缺失 / 挂掉时用占位图顶上，避免留一块纯色板
            PosterImage(
                url = entry.posterUrl,
                title = entry.title,
                seed = "${entry.mediaType}:${entry.tmdbId}",
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = entry.title,
            color = colors.primary.copy(alpha = 0.92f),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        if (entry.year.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.year,
                color = colors.secondary,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}

private fun formatYearGenres(entry: TmdbMeta): String {
    val genrePart = entry.genres.take(2).joinToString(" / ").ifBlank {
        if (entry.mediaType == "tv") "剧集" else "电影"
    }
    return listOf(entry.year, genrePart).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * 本周趋势：标题行（含右侧 `>` 更多入口） + 16:9 横滑剧照卡片（下方展示片名与「年份 · 类型」）。
 */
@Composable
private fun WeeklyTrendRowSection(
    items: List<TmdbMeta>,
    colors: HomeTextColors,
    onEntryClick: (TmdbMeta) -> Unit,
    onOpenMore: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 26.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onOpenMore() }
                .padding(start = 20.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "本周趋势",
                color = colors.primary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "查看全部本周趋势",
                tint = colors.secondary,
                modifier = Modifier.size(20.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                count = items.size,
                key = { index -> "trend:${items[index].mediaType}:${items[index].tmdbId}:$index" },
                contentType = { "weekly_trend_card" }
            ) { index ->
                val entry = items[index]
                Column(
                    modifier = Modifier
                        .width(204.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onEntryClick(entry) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .posterParallax3D(12.dp)
                            .background(Color(0xFF1B2028))
                    ) {
                        PosterImage(
                            url = entry.backdropUrl.ifBlank { entry.posterUrl },
                            title = entry.title,
                            seed = "trend:${entry.mediaType}:${entry.tmdbId}",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = entry.title,
                        color = colors.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatYearGenres(entry),
                        color = colors.secondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Immutable
private data class TopicCollectionSpec(
    val key: String,
    val title: String,
    val items: List<TmdbMeta>,
    val containerColor: Color
)

/**
 * 本周趋势下方的三大专题合集横滑卡：
 * - 近一月 · 热门综艺
 * - 近一月 · 热门剧集
 * - 备受欢迎电影
 *
 * 每张大卡上半部为焦点剧照 + 麦穗徽章标题（点击展开该专题的 3 列新页面），
 * 下半部并排展示 2 枚 16:9 精选子卡片（点击直接进入对应影片详情）。
 */
@Composable
private fun TopicCollectionsRowSection(
    collections: List<TopicCollectionSpec>,
    lightSurface: Boolean,
    onOpenSection: (sectionKey: String, sectionTitle: String) -> Unit,
    onEntryClick: (TmdbMeta) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(
            count = collections.size,
            key = { index -> collections[index].key },
            contentType = { "topic_collection_card" }
        ) { index ->
            val spec = collections[index]
            TopicCollectionCard(
                spec = spec,
                lightSurface = lightSurface,
                onHeaderClick = { onOpenSection(spec.key, spec.title) },
                onEntryClick = onEntryClick
            )
        }
    }
}

@Composable
private fun TopicCollectionCard(
    spec: TopicCollectionSpec,
    lightSurface: Boolean,
    onHeaderClick: () -> Unit,
    onEntryClick: (TmdbMeta) -> Unit
) {
    val lead = spec.items.firstOrNull() ?: return
    val subItems = spec.items
    val primaryTextColor = if (lightSurface) Color(0xFF1F2328) else Color(0xFFF0F3F6)
    val secondaryTextColor = if (lightSurface) Color(0xFF656D76) else Color(0xFF9EA7B3)

    Column(
        modifier = Modifier
            .width(304.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(spec.containerColor)
    ) {
        // 上半部：焦点大图 + 底部暗罩 + 左右麦穗桂冠 + 专题主标题与代表作名（点击展开专题三列页）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(158.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onHeaderClick() }
        ) {
            PosterImage(
                url = lead.backdropUrl.ifBlank { lead.posterUrl },
                title = lead.title,
                seed = "topic-hero:${spec.key}:${lead.tmdbId}",
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.38f to Color.Black.copy(alpha = 0.16f),
                            1f to Color.Black.copy(alpha = 0.66f)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                LaurelBranchGlyph(isLeft = true)
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = spec.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = lead.title,
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LaurelBranchGlyph(isLeft = false)
            }
        }

        // 下半部：可左右滑动的 16:9 剧照子卡列表
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                count = subItems.size,
                key = { idx -> "topic-sub:${spec.key}:${subItems[idx].mediaType}:${subItems[idx].tmdbId}:$idx" }
            ) { idx ->
                val item = subItems[idx]
                Column(
                    modifier = Modifier
                        .width(134.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onEntryClick(item) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1B2028))
                    ) {
                        PosterImage(
                            url = item.backdropUrl.ifBlank { item.posterUrl },
                            title = item.title,
                            seed = "topic-sub:${item.mediaType}:${item.tmdbId}",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        color = primaryTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatYearGenres(item),
                        color = secondaryTextColor,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 热门人物：标题行（含右侧 `>` 入口） + 圆形头像横向列表（人名 + 职业身份）。
 */
@Composable
private fun PopularPeopleRowSection(
    people: List<TmdbPerson>,
    colors: HomeTextColors,
    onPersonClick: (personId: Int, personName: String) -> Unit,
    onOpenMore: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 26.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onOpenMore() }
                .padding(start = 20.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "热门人物",
                color = colors.primary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "查看全部热门人物",
                tint = colors.secondary,
                modifier = Modifier.size(20.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(
                count = people.size,
                key = { idx -> "person:${people[idx].personId}:$idx" },
                contentType = { "popular_person_item" }
            ) { idx ->
                val person = people[idx]
                Column(
                    modifier = Modifier
                        .width(76.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPersonClick(person.personId, person.name) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B2028))
                    ) {
                        PosterImage(
                            url = person.profileUrl,
                            title = person.name,
                            seed = "person:${person.personId}",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = person.name,
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = person.role.ifBlank { "演员" },
                        color = colors.secondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Immutable
private data class GenreBrowseItem(val id: Int, val name: String)

private val GENRE_BROWSE_LIST = listOf(
    GenreBrowseItem(37, "西部"),
    GenreBrowseItem(9648, "悬疑"),
    GenreBrowseItem(28, "动作"),
    GenreBrowseItem(878, "科幻"),
    GenreBrowseItem(35, "喜剧"),
    GenreBrowseItem(16, "动画"),
    GenreBrowseItem(80, "犯罪"),
    GenreBrowseItem(27, "恐怖"),
    GenreBrowseItem(10749, "爱情"),
    GenreBrowseItem(12, "冒险"),
    GenreBrowseItem(14, "奇幻"),
    GenreBrowseItem(18, "剧情"),
    GenreBrowseItem(53, "惊悚"),
    GenreBrowseItem(99, "纪录片")
)

/**
 * 分类浏览：标题 + 横滑圆角胶囊卡（左侧 3 张错落叠放的小竖版海报 + 右侧分类名）。
 * 分类列表优先通过 TMDB `/3/genre/movie/list` 动态拉取，并结合当前语言片池热度排序；离线时以 [GENRE_BROWSE_LIST] 兜底。
 */
@Composable
private fun GenreBrowseRowSection(
    homePool: List<TmdbMeta>,
    activeLangKey: String,
    colors: HomeTextColors,
    lightSurface: Boolean,
    onOpenGenre: (genreId: Int, genreName: String) -> Unit
) {
    val cardBg = if (lightSurface) Color(0xFFF2F1EC) else Color(0xFF1E2229)
    val cardBorder = if (lightSurface) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.07f)
    val titleColor = if (lightSurface) Color(0xFF1F2328) else Color(0xFFF0F3F6)

    var dynamicGenres by remember(activeLangKey) { mutableStateOf<List<GenreBrowseItem>>(emptyList()) }
    LaunchedEffect(activeLangKey) {
        val fetched = safe({ TmdbRepository.genres("movie", false) }, emptyList())
        if (fetched.isNotEmpty()) {
            dynamicGenres = fetched.mapNotNull { g ->
                val name = g.name?.trim().orEmpty()
                if (g.id > 0 && name.isNotEmpty()) GenreBrowseItem(g.id, name) else null
            }
        }
    }
    val displayGenres = remember(dynamicGenres, GENRE_BROWSE_LIST) {
        if (dynamicGenres.isEmpty()) GENRE_BROWSE_LIST
        else {
            // 保留参考图优先顺序并将 TMDB 接口拉到的其余全部动态分类合并进来
            val preferredIds = GENRE_BROWSE_LIST.map { it.id }.toSet()
            val orderedPreferred = GENRE_BROWSE_LIST.mapNotNull { def ->
                dynamicGenres.firstOrNull { it.id == def.id } ?: def
            }
            val extraDynamic = dynamicGenres.filter { it.id !in preferredIds }
            orderedPreferred + extraDynamic
        }
    }

    Column(Modifier.fillMaxWidth().padding(top = 26.dp)) {
        Text(
            text = "分类浏览",
            color = colors.primary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, bottom = 12.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                count = displayGenres.size,
                key = { idx -> "genre:${displayGenres[idx].id}" },
                contentType = { "genre_pill_card" }
            ) { idx ->
                val genre = displayGenres[idx]
                GenreBrowsePillCard(
                    genre = genre,
                    activeLangKey = activeLangKey,
                    homePool = homePool,
                    index = idx,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    titleColor = titleColor,
                    onClick = { onOpenGenre(genre.id, genre.name) }
                )
            }
        }
    }
}

/**
 * 分类浏览下方同行横滑的「高分剧集」与「高分电影」三层错落海报墙大卡（严格还原参考图排版）。
 */
@Composable
private fun TopRatedWallRowSection(
    topTvItems: List<TmdbMeta>,
    topMovieItems: List<TmdbMeta>,
    lightSurface: Boolean,
    onOpenSection: (sectionKey: String, sectionTitle: String) -> Unit
) {
    val cards = remember(topTvItems, topMovieItems) {
        buildList {
            if (topTvItems.isNotEmpty()) {
                add(Triple("top_tv", "高分剧集", topTvItems))
            }
            if (topMovieItems.isNotEmpty()) {
                add(Triple("top", "高分电影", topMovieItems))
            }
        }
    }
    if (cards.isEmpty()) return

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(
            count = cards.size,
            key = { idx -> "top-wall:${cards[idx].first}" },
            contentType = { "top_rated_wall_card" }
        ) { idx ->
            val (key, title, items) = cards[idx]
            TopRatedPosterWallCard(
                sectionKey = key,
                title = title,
                items = items,
                lightSurface = lightSurface,
                onClick = { onOpenSection(key, title) }
            )
        }
    }
}

@Composable
private fun TopRatedPosterWallCard(
    sectionKey: String,
    title: String,
    items: List<TmdbMeta>,
    lightSurface: Boolean,
    onClick: () -> Unit
) {
    if (items.isEmpty()) return
    val cardBg = if (lightSurface) Color(0xFFF6F6F9) else Color(0xFF1B1F26)
    val cardBorder = if (lightSurface) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.07f)
    val titleColor = if (lightSurface) Color(0xFF1F2328) else Color(0xFFF0F3F6)

    // 准备 18 张海报（3 行 × 每行 6 张循环传送带），不足 18 张时循环取用避免空缺
    val colsPerRow = 6
    val wallItems = remember(items) {
        List(3 * colsPerRow) { i -> items[i % items.size] }
    }

    // 与演员背景墙同款的无限匀速时间动画 + 逐格取模传送带：
    // 在 layout 阶段读 drift.value，只重放 offset，不触发每帧重组。
    val transition = rememberInfiniteTransition(label = "topRatedWall:$sectionKey")
    val drift = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "topRatedWallDrift:$sectionKey"
    )

    val tileWidth = 56.dp
    val tileHeight = 80.dp
    val gap = 8.dp
    val density = LocalDensity.current
    val stepXPx = with(density) { (tileWidth + gap).toPx() }
    val cyclePx = stepXPx * colsPerRow

    Column(
        modifier = Modifier
            .width(304.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(0.6.dp, cardBorder, RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 上半部：3 行动态流动的竖版迷你海报墙（第 1、3 行向左匀速流动，第 2 行向右错位反向流动）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (rowIdx in 0 until 3) {
                val direction = if (rowIdx == 1) 1f else -1f
                val phaseOffsetPx = when (rowIdx) {
                    0 -> 0f
                    1 -> stepXPx * 0.5f
                    else -> stepXPx * 0.28f
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(tileHeight)
                        .clipToBounds()
                ) {
                    for (colIdx in 0 until colsPerRow) {
                        val itemIdx = rowIdx * colsPerRow + colIdx
                        val entry = wallItems[itemIdx]
                        val baseX = colIdx * stepXPx + phaseOffsetPx
                        Box(
                            modifier = Modifier
                                // 在绘制阶段（graphicsLayer.translationX）而非布局阶段（Modifier.offset）更新位移：
                                // 彻底消除 36 张子卡每帧触发外层 verticalScroll 布局树重排造成的下滑卡顿。
                                .graphicsLayer {
                                    val shifted = baseX + direction * drift.value * cyclePx
                                    val wrapped = ((shifted % cyclePx) + cyclePx) % cyclePx - stepXPx
                                    translationX = wrapped
                                }
                                .size(tileWidth, tileHeight)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFF232830))
                        ) {
                            PosterImage(
                                url = entry.posterUrl,
                                title = entry.title,
                                seed = "wall:$sectionKey:$itemIdx:${entry.tmdbId}",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // 下半部：居中粗体标题（高分剧集 / 高分电影）
        Text(
            text = title,
            color = titleColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 14.dp)
        )
    }
}

@Composable
private fun GenreBrowsePillCard(
    genre: GenreBrowseItem,
    activeLangKey: String,
    homePool: List<TmdbMeta>,
    index: Int,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    onClick: () -> Unit
) {
    // 优先使用首页已加载片单中匹配该分类的海报，并在后台按分类补齐真实代表作海报
    var fetchedPosters by remember(genre.id, activeLangKey) { mutableStateOf<List<TmdbMeta>>(emptyList()) }
    val matchedFromPool = remember(genre.name, homePool, index) {
        val exact = homePool.filter { genre.name in it.genres }
        if (exact.size >= 3) {
            exact.take(3)
        } else {
            val needed = 3 - exact.size
            val fallback = homePool
                .filter { it !in exact }
                .let { rest ->
                    if (rest.isEmpty()) emptyList()
                    else List(needed) { i -> rest[(index * 3 + i) % rest.size] }
                }
            (exact + fallback).take(3)
        }
    }

    LaunchedEffect(genre.id, activeLangKey) {
        val list = safe({ TmdbRepository.discover("movie", genre.id, 4, false) }, emptyList())
        if (list.isNotEmpty()) {
            fetchedPosters = list.take(3)
        }
    }

    val posters = fetchedPosters.ifEmpty { matchedFromPool }

    Row(
        modifier = Modifier
            .width(142.dp)
            .height(68.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(0.6.dp, cardBorder, RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧：3 张前中后错落叠放的竖版小海报
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(52.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val p2 = posters.getOrNull(2)
            val p1 = posters.getOrNull(1)
            val p0 = posters.getOrNull(0)

            if (p2 != null) {
                Box(
                    modifier = Modifier
                        .offset(x = 13.dp, y = 2.dp)
                        .graphicsLayer {
                            rotationZ = 6f
                            scaleX = 0.84f
                            scaleY = 0.84f
                        }
                        .width(35.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF2B313B))
                ) {
                    PosterImage(
                        url = p2.posterUrl,
                        title = p2.title,
                        seed = "genre-p2:${genre.id}:${p2.tmdbId}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (p1 != null) {
                Box(
                    modifier = Modifier
                        .offset(x = 6.5.dp, y = 1.dp)
                        .graphicsLayer {
                            rotationZ = 3f
                            scaleX = 0.92f
                            scaleY = 0.92f
                        }
                        .width(35.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF232830))
                ) {
                    PosterImage(
                        url = p1.posterUrl,
                        title = p1.title,
                        seed = "genre-p1:${genre.id}:${p1.tmdbId}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (p0 != null) {
                Box(
                    modifier = Modifier
                        .width(35.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1B2028))
                ) {
                    PosterImage(
                        url = p0.posterUrl,
                        title = p0.title,
                        seed = "genre-p0:${genre.id}:${p0.tmdbId}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = genre.name,
                color = titleColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 专题卡上的左右麦穗/桂冠枝叶装饰。 */
@Composable
private fun LaurelBranchGlyph(isLeft: Boolean) {
    Canvas(modifier = Modifier.size(width = 18.dp, height = 30.dp)) {
        val w = size.width
        val h = size.height
        val tint = Color.White.copy(alpha = 0.90f)
        withTransform({
            if (!isLeft) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(w / 2f, h / 2f))
            }
        }) {
            val stem = Path().apply {
                moveTo(w * 0.72f, h * 0.90f)
                quadraticTo(w * 0.18f, h * 0.52f, w * 0.66f, h * 0.10f)
            }
            drawPath(
                path = stem,
                color = tint,
                style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
            )
            val leafYs = listOf(0.22f, 0.38f, 0.54f, 0.70f, 0.84f)
            leafYs.forEachIndexed { idx, frac ->
                val cy = h * frac
                val cx = w * (0.42f - 0.06f * kotlin.math.sin(frac * Math.PI).toFloat())
                val angle = -28f + idx * 10f
                withTransform({ rotate(angle, pivot = Offset(cx, cy)) }) {
                    drawOval(
                        color = tint,
                        topLeft = Offset(cx - 3.2.dp.toPx(), cy - 1.4.dp.toPx()),
                        size = Size(6.4.dp.toPx(), 2.8.dp.toPx())
                    )
                }
            }
        }
    }
}

/** 首屏骨架：一块大图 + 两行占位，避免首帧直接黑屏。 */
@Composable
private fun HomeSkeleton(heroHeight: Dp) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(heroHeight).background(Color(0xFF141A22)))
        repeat(2) {
            Column(Modifier.fillMaxWidth().padding(top = 26.dp)) {
                Box(
                    Modifier
                        .padding(start = 20.dp)
                        .width(88.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(6) {
                        Box(
                            Modifier
                                .width(112.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.07f))
                        )
                    }
                }
            }
        }
    }
}

/** TMDB 未成功加载时的空态：区分未配置密钥 vs 网络连接不可用，未配置时不展示无意义的重试按钮。 */
@Composable
private fun HomeEmptyState(
    onRetry: () -> Unit,
    onOpenTmdbKeyDialog: () -> Unit = {}
) {
    val isNotConfigured = !TmdbConfig.isConfigured
    val isInvalid = TmdbConfig.tokenInvalid
    val isKeyIssue = isNotConfigured || isInvalid

    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when {
                    isNotConfigured -> "未配置 TMDB API 密钥"
                    isInvalid -> "TMDB 密钥已失效"
                    else -> "TMDB 网络连接不可用"
                },
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    isNotConfigured -> "首页影视数据依赖 TMDB 服务，请先配置您的专属 API Key 后开始使用"
                    isInvalid -> "当前 TMDB Key 访问凭据已失效（HTTP 401），请更换或重新配置密钥"
                    else -> "无法连接至 TMDB 服务，请检查网络连接或科学上网环境后重试"
                },
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isKeyIssue) {
                    Button(
                        onClick = onOpenTmdbKeyDialog,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text(text = "配置 TMDB Key", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                // 未配置 TMDB Key 时不展示重试按钮；仅在已配置但网络不可用/加载失败时提供重试
                if (!isNotConfigured) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f))
                    ) {
                        Text(text = "重试", color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
