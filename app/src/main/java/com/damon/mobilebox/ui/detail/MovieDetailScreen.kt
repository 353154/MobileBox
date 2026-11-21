package com.damon.mobilebox.ui.detail

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import com.damon.mobilebox.ui.components.HapticHelper
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.damon.mobilebox.data.tmdb.TmdbClient
import com.damon.mobilebox.data.tmdb.TmdbEpisodeInfo
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbRelatedWork
import com.damon.mobilebox.data.tmdb.TmdbRepository
import com.damon.mobilebox.data.tmdb.TmdbSourceFinder
import com.damon.mobilebox.data.tmdb.TmdbVideo
import com.damon.mobilebox.data.tvbox.TvBoxRepository
import com.damon.mobilebox.data.watch.FavoriteItem
import com.damon.mobilebox.data.watch.WatchStore
import com.damon.mobilebox.ui.components.AmbientBackdrop
import com.damon.mobilebox.ui.components.PosterImage
import com.damon.mobilebox.ui.components.StandardDialog
import com.damon.mobilebox.ui.components.bouncyClickable
import com.damon.mobilebox.ui.components.toLoadableImageUrl
import com.damon.mobilebox.ui.components.rememberRetryableImageRequest
import com.damon.mobilebox.ui.components.detailHeroBandBottomFraction
import com.damon.mobilebox.ui.components.rememberPosterTone
import com.damon.mobilebox.ui.player.MobileVideoPlayer
import com.damon.mobilebox.ui.player.PipController
import com.damon.mobilebox.ui.player.VideoDetailData
import com.damon.mobilebox.ui.player.VideoEpisode
import com.damon.mobilebox.ui.player.VideoRoute
import com.damon.mobilebox.ui.player.displayName
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.input.pointer.pointerInput
import com.damon.mobilebox.data.tmdb.TmdbPerson
import com.damon.mobilebox.ui.theme.MotionTokens

private val HeroScrim = Color(0xFF080B12)
// B 层统一字色：整屏会随滚动变白，深色文字才可读；不跟随 MaterialTheme 的灰阶/主题蓝
private val BTextPrimary = Color(0xFF111418)
private val BTextSecondary = Color(0xFF5A616B)
// 深色主题下整屏遮罩是把海报压暗（surface 近黑），字色终点必须反过来变成浅色，
// 否则滚上去就是「黑底黑字」。
private val BTextPrimaryDark = Color(0xFFEDF1F7)
private val BTextSecondaryDark = Color(0xFFA9B2C0)
/** B 层动态字色：首屏压在深色海报上为白，随整屏变白平滑过渡到近黑 */
@Immutable
data class BTextColors(val primary: Color, val secondary: Color)
// 用 compositionLocalOf 而不是 staticCompositionLocalOf：字色阈值切换时只重组真正读取它的节点。
val LocalBTextColors = compositionLocalOf { BTextColors(BTextPrimary, BTextSecondary) }

/**
 * 法则 1（状态读取延迟化）：将高频滚动进度驱动的文字颜色插值延迟到 Draw 阶段执行。
 * 通过离屏混合层 + [BlendMode.SrcIn] 染色，滚动时仅重绘文字图层，彻底跳过 Composition 与 Layout 阶段。
 */
private fun Modifier.drawPhaseTextTint(colorProvider: () -> Color): Modifier =
    this
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            drawRect(color = colorProvider(), blendMode = BlendMode.SrcIn)
        }

/**
 * 法则 3（高性能高斯模糊替代 RenderEffect API）：
 * 使用 [graphicsLayer] 内部的 `renderEffect = BlurEffect(...)` 实现硬件加速高斯模糊；
 * 当 radius <= 0 时置为 null 以彻底跳过离屏模糊渲染层。
 */
fun Modifier.hardwareBlurLayer(radiusPx: () -> Float): Modifier =
    this.graphicsLayer {
        val r = radiusPx()
        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && r > 0f) {
            BlurEffect(r, r, TileMode.Clamp)
        } else {
            null
        }
    }

/**
 * 原地播放的一次观看会话。
 * 放普通类而不是 mutableStateOf：这两个字段只在播放器首帧回调与
 * DisposableEffect.onDispose 里读写，不需要触发重组；在 onDispose 里写 State
 * 还可能踩到「disposal 期间写状态」。与 GestureSession 同一套路。
 */
@Stable
private class PlaySession {
    var recordId: String? = null
    var startRealtime: Long = 0L
    // 播放器每 500ms 上报的最新位置 / 总时长，只在 dispose 时一次性落盘。
    // 放普通类而不是 State：每半秒改一次 State 会把整页拖进无意义重组。
    var positionMs: Long = 0L
    var durationMs: Long = 0L
}

/**
 * 沉浸式影视详情页（整页重写）。
 *
 * 层级模型（用户规范）：
 *  · A 层：只含海报本体与叠在其上的动态黑色 Scrim，别无其它内容。固定在底层，
 *    绝不随滚动做 Y 位移；Alpha 恒为 1f，不淡入淡出；上滑时只做 1.0 -> 1.06 的轻微放大
 *    （Crop 裁边，不会露底色）。变白由整屏白遮罩承担，海报本身不加黑 Scrim。
 *  · B 层：片名、年份、分类、评分、简介、选集等全部属于此层，随滚动一起上移。
 *    独立的全屏 verticalScroll 覆盖层，声明在 A 之后因此绘制在 A 之上；首块是 height(heroHeight)
 *    的透明 Box，文字底部对齐（scroll=0 时视觉上仍落在海报下缘）。B 层首块完全透明：
 *    文字不配任何暗底，绝不使用铺满首块或文字块的黑阶，否则矩形边界会切出水平硬线。
 *    进入时做一次性交错入场（淡入 + 自下而上位移，见 entranceMotion）；入场结束后
 *    Alpha 恒为 1f，之后只有滚动引起的 Y 轴位移，不随滚动变淡、也不做逐元素渐显。
 *
 * 组件：全部 Material 3 原生（TopAppBar / Button / IconButton / FilterChip / AssistChip /
 * TabRow / Surface），无自定义玻璃控件。整屏白遮罩 alpha 随滚动 0->1 均匀增长
 * （交叉淡入，复现参考视频 3.0s 深色 -> 4.2s 浅白）；无面板边界、空间渐变、暗底或羽化层。
 * 数据：演职员来自真实 actor/director；剧照数据源暂缺，用 surfaceVariant 占位，后续可接刮削。
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailScreen(
    movieId: String,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    initialTitle: String = "",
    posterUrl: String = "",
    videoData: VideoDetailData? = null,
    /** 非空表示从 TMDB 条目（首页轮播）进入：movie / tv。 */
    tmdbType: String? = null,
    /** 与 [tmdbType] 配对使用，>0 才认作 TMDB 入口。 */
    tmdbId: Int = 0,
    /** 从观看历史进入时的续播位置（毫秒），0 表示正常浏览态。 */
    resumePositionMs: Long = 0L,
    /** 从观看历史进入时要自动起播的集数；>0 才会触发自动播放。 */
    resumeEpisodeId: Int = 0,
    onShowToast: (String) -> Unit = {},
    /**
     * 点头像展开演员作品时间轴：`(personId, name)`。
     * 由导航层接走；详情页自己先查 TMDB，查不到就不调用（不展开空页面）。
     */
    onPersonClick: (Int, String) -> Unit = { _, _ -> },
    /** 相关作品卡片：由导航层接走，复用 `detail/tmdb/{type}/{id}` 进影片详情。 */
    onOpenRelated: (TmdbRelatedWork) -> Unit = {}
) {
    val context = LocalContext.current

    // ---- 演职人员 → 作品年表 ----
    // 点击后先预查一次 TMDB：查得到才展开时间轴页，顺便把资料填进进程缓存，
    // 让新页面首帧就有内容；查不到只弹一句提示，不留一个空壳页面。
    val personScope = rememberCoroutineScope()
    val personBusy = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var pendingPerson by remember { mutableStateOf<String?>(null) }
    fun openPerson(person: TmdbPerson) {
        if (!personBusy.compareAndSet(false, true)) return
        pendingPerson = person.name
        personScope.launch {
            try {
                val profile = runCatching {
                    TmdbRepository.personProfile(person.personId, person.name)
                }.getOrNull()
                if (profile != null) {
                    onPersonClick(profile.personId, profile.name.ifBlank { person.name })
                } else {
                    onShowToast("TMDB 暂无该演职人员的作品资料")
                }
            } finally {
                pendingPerson = null
                personBusy.set(false)
            }
        }
    }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current
    val heroHeight = (configuration.screenHeightDp.dp * 0.82f).coerceIn(420.dp, 640.dp)
    val heroHeightPx = with(density) { heroHeight.toPx() }

    // ---- 顶部安全区（ROADMAP Step 2.3）----
    // B 层是独立的全屏滚动视口。内容滚到顶时，正文会一直画到 y=0，钻进状态栏与挖孔区域。
    // 修法不是给内容加 padding（那会让首屏片名整体下移、脱离海报底部），
    // 而是把「视口本身」下移到状态栏下沿，再让首块高度减去同一数值 ——
    // 片名底部仍落在 heroHeight 处，首屏视觉零变化；而滚动止步于状态栏下沿。
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    // ---- TMDB 条目入口（首页 Hero 轮播）----
    // 从轮播进来只有 tmdbId，页面上的一切以 TMDB 为准；播放源靠片名回订阅源现搜。
    // 搜不到不算错误：简介 / 演职员 / 剧照都在，只是「播放资源」区块变成一句说明。
    val isTmdbEntry = tmdbType != null && tmdbId > 0
    // 轮播时已经拉过整份 meta，内存里那份直接拿来用；只有冷启动直达才等网络。
    var tmdbMeta by remember(movieId) {
        mutableStateOf(if (isTmdbEntry) TmdbRepository.peek(tmdbType!!, tmdbId) else null)
    }
    // 回源站找播放源的进度：UI 要区分「还在搜」和「确实没有」，否则用户不知道该等等还是换源。
    var sourceState by remember(movieId) { mutableStateOf(SourceLookup.Idle) }
    var sourcedDetail by remember(movieId) { mutableStateOf<VideoDetailData?>(null) }

    // 首帧直接透传真实数据，杜绝片名闪烁
    val finalData = remember(movieId, videoData, posterUrl, initialTitle, tmdbMeta, sourcedDetail) {
        val base = videoData ?: TvBoxRepository.selectedDetail?.takeIf { it.id.trim() == movieId.trim() }
        ?: TvBoxRepository.realVodList.value.find { it.id.trim() == movieId.trim() }
        ?: TvBoxRepository.categoryVodList.value.find { it.id.trim() == movieId.trim() }
        when {
            // 找到源了：底座用源站（线路 / 集数 / 演员名），文案与图覆盖成 TMDB 的。
            sourcedDetail != null -> sourcedDetail!!.withTmdbCopy(tmdbMeta)
            isTmdbEntry -> tmdbOnlyData(movieId, tmdbMeta, initialTitle, posterUrl)
            base != null ->
                if (base.title.isBlank() && initialTitle.isNotBlank()) base.copy(title = initialTitle) else base
            else -> VideoDetailData.createFromMovie(
                id = movieId,
                title = initialTitle.ifBlank { "影片详情" },
                subtitle = "高清原画",
                rating = "9.0",
                posterUrl = posterUrl
            )
        }
    }

    // TMDB 入口：补 meta（轮播那份不含演职员 / 剧照，要再拉一次详情）→ 拿片名回订阅源找可播条目。
    // 两步都是异步的：页面先把标题 / 海报 / 简介渲染出来，不要空等。
    LaunchedEffect(movieId, tmdbType, tmdbId) {
        if (!isTmdbEntry) return@LaunchedEffect
        // load 内部会判断「内存这份是否完整」：完整就直接返回，缺演职员/剧照才发请求。
        TmdbRepository.load(tmdbType!!, tmdbId)?.let { tmdbMeta = it }
        val meta = tmdbMeta ?: return@LaunchedEffect
        sourceState = SourceLookup.Searching
        val found = runCatching { TmdbSourceFinder.find(meta) }.getOrNull()
        sourcedDetail = found
        sourceState = if (found != null) SourceLookup.Found else SourceLookup.NotFound
    }

    // ---- TMDB 元数据增强（异步，不阻塞首屏）----
    // 订阅源数据先渲染，刮削结果回来只替换对应字段；失败就保持原样，不弹错误也不显示空态。
    // 电影/剧集共用同一条路径，类型由分类名与副标题推断（见 TmdbMatcher.guessType）。
    LaunchedEffect(movieId, finalData.title) {
        // TMDB 入口的 meta 是「本来就是 TMDB 的」，不要再按片名刮一遍（会刮成同名的另一部）。
        if (isTmdbEntry) return@LaunchedEffect
        tmdbMeta = null
        if (finalData.title.isBlank()) return@LaunchedEffect
        tmdbMeta = TmdbRepository.enrich(
            title = finalData.title,
            yearText = finalData.year,
            typeHint = finalData.category,
            subtitle = finalData.subtitle
        )
    }

    // TMDB 优先（海报除外）。上一版是「源数据优先」，结果源里只要有评分和简介，刮削就完全
    // 看不出效果 —— 采集源的评分多是随手填的，简介里还常带站点广告，用 TMDB 覆盖反而更好。
    // 海报保留源站：国内源是中文竖版，比 TMDB 的英文海报更贴合这一部。
    val enriched = remember(finalData, tmdbMeta) {
        val meta = tmdbMeta ?: return@remember finalData
        finalData.copy(
            // 票数太少时分数没有代表性：TMDB 上 1~2 票刷出的 10.0 会把源评分顶掉，
            // 用户反而觉得刮坏了。低于 10 票一律不采信，保留源评分。
            rating = meta.voteAverage.takeIf { it > 0.0 && meta.voteCount >= 10 }
                ?.let { "%.1f".format(it) } ?: finalData.rating,
            year = meta.year.takeIf { it.isNotBlank() } ?: finalData.year,
            category = finalData.category.takeIf { it.isNotBlank() && it != "影视" }
                ?: meta.genres.firstOrNull().orEmpty(),
            description = meta.overview.takeIf { it.isNotBlank() } ?: finalData.description,
            // TMDB 类型排前面：它是标准分类（科幻/恐怖/动作），比源站的运营标签更值得先看到。
            // 去重不能只靠字符串相等：源写「科幻片」、TMDB 写「科幻」，两者会并排出现，
            // 所以互相包含也算重复。
            tags = buildList<String> {
                meta.genres.forEach { genre ->
                    if (none { it.contains(genre) || genre.contains(it) }) add(genre)
                }
                finalData.tags.forEach { tag ->
                    if (none { it.contains(tag) || tag.contains(it) }) add(tag)
                }
            }.take(6),
            posterUrl = meta.posterUrl.takeIf { it.isNotBlank() } ?: finalData.posterUrl
        )
    }
    val effectivePosterUrl = remember(posterUrl, enriched.posterUrl, tmdbMeta?.posterUrl) {
        val tmdbPoster = tmdbMeta?.posterUrl?.takeIf { it.isNotBlank() }
        when {
            tmdbPoster != null -> tmdbPoster
            enriched.posterUrl.isNotEmpty() -> enriched.posterUrl
            else -> posterUrl
        }
    }

    // 剧照只在真的刮到时才出现。没有数据就整块隐藏 ——
    // 成品页里留一条「测试数据占位」比少一个区块更难解释。
    // 11-09 接回预告片：封面走 Worker 的 /yt/thumb 转发（img.youtube.com 国内不可达），
    // 点击优先 YouTube App → 浏览器，都不行会明确提示，不留「点了没反应」的卡片。
    val stills = tmdbMeta?.stills.orEmpty()
    // 剧照查看器：null = 关闭；非 null 表示「从第几张打开」，进全屏 HorizontalPager。
    var stillViewerStart by remember { mutableStateOf<Int?>(null) }
    // 简介正文只排 3 行，长简介必然被截断。点一下弹完整介绍，别让用户对着省略号猜。
    // 简介不再兜底假剧情：刮不到就整块不显示。编一段「病毒爆发后的城市」看着完整，
    // 但那是在给用户喂错信息，比少一段更糟。
    val descriptionText = enriched.description.trim()
    var showFullDescription by remember { mutableStateOf(false) }
    val loadablePosterUrl = effectivePosterUrl.toLoadableImageUrl()
    // 初始源站海报（从搜索页/分类页进入时首帧即存在）与异步刮削到的 TMDB 高清海报拆开：
    // 底层保持初始海报不动，上层在 TMDB 海报真正解码完成后做 420ms 柔和交叉淡入，消除突兀跳变。
    val basePosterUrl = remember(posterUrl, videoData?.posterUrl) {
        posterUrl.ifEmpty { videoData?.posterUrl.orEmpty() }.toLoadableImageUrl()
    }
    val tmdbOverlayUrl = remember(tmdbMeta?.posterUrl, basePosterUrl) {
        val candidate = tmdbMeta?.posterUrl?.takeIf { it.isNotBlank() }?.toLoadableImageUrl().orEmpty()
        if (candidate.isNotBlank() && candidate != basePosterUrl) candidate else ""
    }
    var tmdbOverlayReady by remember(tmdbOverlayUrl) { mutableStateOf(false) }
    val tmdbOverlayAlpha by animateFloatAsState(
        targetValue = if (tmdbOverlayUrl.isNotBlank() && tmdbOverlayReady) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "tmdbPosterCrossfade"
    )
    LaunchedEffect(loadablePosterUrl) {
        android.util.Log.d("MB-DETAIL", "poster=$loadablePosterUrl")
    }

    // ---- 跨站线路聚合 ----
    // 「播放源线路」原本只来自当前站点的 vod_play_url。这里按片名并发查其它可搜索站点，
    // 把同名影片的线路追加到 routes 末尾（每条线路自带 siteName，chip 统一显示站名前缀）。
    // 一条线路解码失败时可以直接换另一家站，不用退出去重新搜。
    // 异步追加不阻塞首屏：先展示当前站线路，查到再补。
    var mergedData by remember { mutableStateOf(finalData) }

    // ---- 详情页增强：相关作品 / 分集剧照与简介（异步，不阻塞首屏）----
    // 两份数据都不进 TmdbMeta / 磁盘缓存：只在进程内按 id 缓存 6h；
    // 拿不到就整块隐藏，选集 chips 照旧保留、播放逻辑完全不受影响。
    var relatedWorks by remember(movieId) { mutableStateOf(emptyList<TmdbRelatedWork>()) }
    var episodeInfos by remember(movieId) { mutableStateOf(emptyMap<Int, TmdbEpisodeInfo>()) }
    var trailers by remember(movieId) { mutableStateOf(emptyList<TmdbVideo>()) }
    val episodeCountForMeta = mergedData.routes.firstOrNull()?.episodes?.size ?: 0
    LaunchedEffect(tmdbMeta?.tmdbId, tmdbMeta?.mediaType) {
        val meta = tmdbMeta ?: return@LaunchedEffect
        relatedWorks = runCatching {
            TmdbRepository.relatedWorks(meta.mediaType, meta.tmdbId)
        }.getOrNull().orEmpty()
    }
    // 独立 effect 并行拉，不阻塞相关作品。videos 接口不能带 language，见 Repository 注释。
    LaunchedEffect(tmdbMeta?.tmdbId, tmdbMeta?.mediaType) {
        val meta = tmdbMeta ?: return@LaunchedEffect
        trailers = runCatching {
            TmdbRepository.videos(meta.mediaType, meta.tmdbId)
        }.getOrNull().orEmpty()
    }
    LaunchedEffect(tmdbMeta?.tmdbId, tmdbMeta?.mediaType, episodeCountForMeta) {
        val meta = tmdbMeta ?: return@LaunchedEffect
        // 电影 / 单集没有分集资料；只有 TV 且多集才去拉 season。
        if (meta.mediaType != "tv" || episodeCountForMeta <= 1) return@LaunchedEffect
        episodeInfos = runCatching {
            TmdbRepository.episodeInfos(meta.tmdbId, episodeCountForMeta)
        }.getOrNull().orEmpty()
    }

    LaunchedEffect(finalData) {
        mergedData = finalData
        if (finalData.routes.isNotEmpty()) {
            WatchStore.cacheDetail(finalData, movieId)
        }
        if (finalData.routes.isEmpty() || finalData.title.isBlank()) return@LaunchedEffect
        val extras = TvBoxRepository.searchCrossSiteRoutes(
            keyword = finalData.title,
            excludeSiteKey = TvBoxRepository.selectedSite.value?.key
        )
        if (extras.isEmpty()) return@LaunchedEffect
        val extraRoutes = extras.flatMap { (site, detail) ->
            detail.routes.map { route ->
                // 只标来源站点，不再把站名拼进 routeName —— 显示格式统一由 displayName() 决定，
                // 否则当前站的线路（FEIFAN/FFM3U8）没有前缀，跨站线路却有，用户看不懂归属。
                route.copy(
                    routeId = "${site.key}_${route.routeId}",
                    siteName = site.name
                )
            }
        }
        if (extraRoutes.isNotEmpty()) {
            val combined = finalData.copy(routes = finalData.routes + extraRoutes)
            mergedData = combined
            WatchStore.cacheDetail(combined, movieId)
            android.util.Log.d("MB-XSITE", "跨站聚合：+${extraRoutes.size} 条线路 / ${extras.size} 个站点")
        }
    }

    val scrollState = rememberScrollState()

    // ==========================================================
    // 原地播放（Anchor-Reset & Spatial-Adaptive In-Place Playback）
    // ----------------------------------------------------------
    // 三相位共用两个进度值，全部只在 layout / draw / graphicsLayer 的 lambda 里读取，
    // 动画期间不触发任何重组（详情页一次重组上百 ms，用 animateDpAsState 会直接卡死）。
    //   Phase 1  morph 未启动：animate() 驱动 scrollState 归零，视口回到视觉原点
    //   Phase 2  morph 0->1：A 层容器「整屏 -> 16:9」，B 层首块同进度收缩，
    //                        信息层因此整体上移补位（两者必须同源，否则片名与视频下沿错开）
    //   Phase 3  posterFade 0->1：容器定型后海报让位，画面换成播放器的加载态
    // ==========================================================
    val morph = remember { Animatable(0f) }
    // 海报让位进度：1f = 已让给播放器（露出黑底 + 加载态）。
    // 刻意不等首帧就淡出 —— 播放器挂上就显示 buffering 菊花，画面立刻进入「正在加载」，
    // 而不是让一张被裁切的海报在那儿顶着冒充视频。
    val posterFade = remember { Animatable(0f) }
    var playTarget by remember { mutableStateOf<VideoEpisode?>(null) }
    var morphBusy by remember { mutableStateOf(false) }
    val playbackScope = rememberCoroutineScope()
    // 观看会话：首帧落地才开，换集 / 换源 / 退出播放 / 页面销毁时结算时长。
    val playSession = remember { PlaySession() }
    // 续播位置只在「历史列表自动起播」时用一次；用户手动点任何播放入口都清零，
    // 否则换集后播放器会带着上一次的 seek 位置重新组合。
    var pendingResumeMs by remember { mutableStateOf(resumePositionMs) }

    // ---- 播放源自动接力 ----
    // attemptAnchor = 本轮起始线路下标；attemptCount = 本轮已尝试的条数（含当前）。
    // 失败就按 anchor + count 往下轮转，直到每条线路都试过才出终态失败提示。
    // 状态放详情页：只有这里持有 mergedData.routes（含异步追加的跨站线路）。
    var attemptAnchor by remember { mutableIntStateOf(0) }
    var attemptCount by remember { mutableIntStateOf(0) }
    var fatalPlaybackError by remember { mutableStateOf<String?>(null) }
    var loadingSourceHint by remember { mutableStateOf<String?>(null) }
    // 手动重试同一个源时 streamUrl 不变，靠它让播放器强制重新 prepare
    var reloadToken by remember { mutableIntStateOf(0) }
    // 氛围底只在「播放态 / 容器还在回弹」时组合：浏览态完全不组合，
    // 不给详情页首帧增加组合开销（首帧削峰是这里最敏感的性能点）。
    // 退出时 playTarget 立刻变 null，靠 morph>0 把这层留到 280ms 回弹跑完再撤，避免突然变黑。
    val ambientVisible by remember {
        derivedStateOf { playTarget != null || morph.value > 0.01f }
    }

    val statusBarPx = with(density) { statusBarTop.toPx() }
    // 播放态容器：标准 16:9。竖屏下即「上下不再有黑边」的电影比例
    val playingHeightPx = with(density) { (configuration.screenWidthDp.dp * 9f / 16f).toPx() }
    // 暗场底色：从「信息浏览态」过渡到「沉浸观影态」的全局压暗终点
    val playerBackdrop = Color(0xFF0A0E17)

    /** 进入原地播放：先归位视口，再收缩容器；已在播放则只换源 */
    // 注意：这两个函数必须声明在 selectedEpisodeId 之后 —— Kotlin 局部函数不允许前向引用
    // 后面声明的局部变量，放前面编译直接报 unresolved reference。

    // 法则 2（派生状态隔离 Use derivedStateOf）：
    // 将基于 scrollState.value 的滚动进度与阈值计算全部包裹在 remember { derivedStateOf { ... } } 中。
    // 同时遵循法则 1：不在 Composition 阶段读取连续浮点值，仅在 graphicsLayer / drawBehind / drawWithContent
    // 的 Draw 阶段读取 veilProgressState.value 与 heroScaleProgressState.value，彻底消除滚动期间的整页重组。
    val veilProgressState = remember(heroHeightPx) {
        derivedStateOf {
            (scrollState.value / (heroHeightPx * 0.65f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
    }
    val heroScaleProgressState = remember(heroHeightPx) {
        derivedStateOf {
            (scrollState.value / heroHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
    }
    // 顶部海报下拉阻尼拉伸与弹性回弹 (Rubber-Band Elastic Stretch)
    val pullOverScroll = remember { Animatable(0f) }
    val detailRubberBandConnection = remember(playTarget) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // 当处于下拉拉伸状态且手势往上回推时，优先消耗上推距离收缩海报
                if (playTarget == null && pullOverScroll.value > 0f && available.y < 0f && source == NestedScrollSource.UserInput) {
                    val current = pullOverScroll.value
                    val next = (current + available.y).coerceAtLeast(0f)
                    val consumedY = next - current
                    playbackScope.launch { pullOverScroll.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // 当列表已到顶 (scrollState.value == 0) 且手势继续下拉时，应用 Apple/Emil 物理阻尼拉伸
                if (playTarget == null && scrollState.value == 0 && available.y > 0f && source == NestedScrollSource.UserInput) {
                    val current = pullOverScroll.value
                    val damping = 1f / (1f + current / 260f)
                    val next = (current + available.y * damping * 0.52f).coerceIn(0f, 240f)
                    playbackScope.launch { pullOverScroll.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOverScroll.value > 0f) {
                    pullOverScroll.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                return Velocity.Zero
            }
        }
    }
    // 派生布尔阈值：仅在跨越 22% 高度时翻转一次，供下方静态区块切换终态字色，整个滚动过程最多触发 1 次更新
    val isVeilDominant by remember(heroHeightPx) {
        derivedStateOf {
            scrollState.value > (heroHeightPx * 0.22f).roundToInt()
        }
    }

    // ---- 海报明暗采样：首屏文字直接压在海报上，浅色海报必须换深色字 ----
    // 海报以 ContentScale.Crop 铺满整屏且只裁左右，所以图片纵向比例 == 屏幕纵向比例，
    // 片名所在的屏幕位置可以直接当作图片位置来采样。
    // 条带下沿取 hero 块高度（片名贴其底部对齐），向上覆盖片名 + 元信息两行。
    // 条带下沿与 hero 高度同源：列表卡片预热字色采样时必须算出完全相同的值，
    // 否则缓存键对不上，预热就白做了（见 PosterTone.detailHeroBandBottomFraction）。
    val heroFraction = remember(configuration.screenHeightDp) {
        detailHeroBandBottomFraction(configuration.screenHeightDp.toFloat())
    }
    val posterTone = rememberPosterTone(loadablePosterUrl, bandBottomFraction = heroFraction)

    // 遮罩色就是 colorScheme.surface：浅色主题下「变白」、深色主题下「压暗」。
    // 字色终点必须跟着遮罩走，否则深色模式下会滚成黑底黑字。
    val screenSurface = MaterialTheme.colorScheme.surface
    val lightVeil = screenSurface.luminance() > 0.5f
    val veilPrimary = if (lightVeil) BTextPrimary else BTextPrimaryDark
    val veilSecondary = if (lightVeil) BTextSecondary else BTextSecondaryDark

    // 条带偏亮时起手就用深色字；否则维持白字，随白遮罩一起过渡到近黑
    val heroTextStart = if (posterTone.prefersDarkText) BTextPrimary else Color.White
    val heroSubTextStart =
        if (posterTone.prefersDarkText) BTextSecondary else Color.White.copy(alpha = 0.92f)

    // ---- 交错式入场编排（Staggered Entrance）----
    // 海报由 sharedBounds 在 280ms 内从列表位置飞入放大；B 层文字不能等海报定格才出现，
    // 也不能与海报同速起步（会显得整页一起"贴"上来）。这里让文字在海报位移完成约 70%
    // （200ms）时接力：淡入 + 自下而上 34dp 位移 + easeOutCubic 收尾，按视觉顺序逐组铺开。
    // 进度只在 graphicsLayer 的绘制阶段读取（传 lambda 而不是值），滚动/动画都不会触发重组。
    val entrance = remember { Animatable(0f) }

    // 绘制层的硬兜底：remember 固定 lambda 引用，避免重组时因新建函数实例触发下游 modifier 更新
    val entranceClock: () -> Float = remember(scrollState, entrance) {
        { if (scrollState.value > 0) EntranceTotalMs else entrance.value }
    }

    LaunchedEffect(Unit) {
        // 以毫秒为单位的编排时钟：线性推进，缓动在各组切片内单独做，避免双重缓动糊掉层次
        entrance.animateTo(
            targetValue = EntranceTotalMs,
            animationSpec = tween(
                durationMillis = EntranceTotalMs.toInt(),
                delayMillis = EntranceStartDelayMs.toInt(),
                easing = LinearEasing
            )
        )
    }
    // 滚动打断必须独立成 effect
    LaunchedEffect(Unit) {
        snapshotFlow { scrollState.value }.first { it > 0 }
        entrance.snapTo(EntranceTotalMs)
    }
    // ---- 屏外内容预组合（消除首次下滑第一帧同步组合尖峰）----
    // 共享元素转场时长为 280ms，在 300ms 转场动画刚落定的静止帧立即完成屏外 4 个区块的预组合，
    // 避免用户随后开始手指滑动的第一帧才触发 4 个 LazyRow 同步组合测量而引起卡顿。
    var offscreenReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        offscreenReady = true
    }

    // 状态栏图标：深色海报上用浅色图标，背景转白后切成深色图标。
    // 使用 derivedStateOf 隔离布尔结果，仅在跨越 50% 遮罩阈值时翻转一次。
    val view = LocalView.current
    val insetsController = (view.context as? Activity)?.window
        ?.let { WindowCompat.getInsetsController(it, view) }
    val useDarkStatusIcons by remember(posterTone, lightVeil, playTarget) {
        derivedStateOf {
            if (playTarget != null) {
                false
            } else if (lightVeil) {
                posterTone.prefersDarkSystemBar || veilProgressState.value > 0.5f
            } else {
                posterTone.prefersDarkSystemBar && veilProgressState.value < 0.5f
            }
        }
    }
    DisposableEffect(Unit) {
        val original = insetsController?.isAppearanceLightStatusBars ?: true
        insetsController?.isAppearanceLightStatusBars = false
        onDispose { insetsController?.isAppearanceLightStatusBars = original }
    }
    LaunchedEffect(useDarkStatusIcons) {
        insetsController?.isAppearanceLightStatusBars = useDarkStatusIcons
    }

    var selectedRouteIndex by remember { mutableIntStateOf(0) }
    // TMDB 入口在搜到源之前 routes 是空的，这里必须给一个空线路兜底 ——
    // 直接 first() 会在「刚从轮播点进来」的那一帧抛 NoSuchElementException。
    val currentRoute = mergedData.routes.getOrNull(selectedRouteIndex)
        ?: mergedData.routes.firstOrNull()
        ?: EmptyRoute

    // 当刮削到 TMDB 分集资料（含剧照或简介）时，展示每集剧照卡片，并隐藏上方重复的胶囊选集条。
    // 若采集源集数超出 TMDB 单季集数（如跨年常青综艺《你好，星期六》），超出部分在 EpisodeCards 内
    // 自动使用该剧剧照/海报 + 采集源期数名生成同款分集卡片，不再出现「胶囊 + 卡片」双轨并存。
    val showEpisodeCards = remember(episodeInfos) {
        episodeInfos.isNotEmpty() &&
            episodeInfos.values.any { it.overview.isNotBlank() || it.stillUrl.isNotBlank() }
    }
    val hideEpisodeChips = showEpisodeCards

    // 刻意不以 selectedRouteIndex 作 remember key：自动换源是在组合之外的回调里写这个状态，
    // 带 key 的话下一次重组会重建 State、把刚写进去的「同一集」覆盖回第一集。
    // 切线路统一由 onSelect / startPlayback / onSourceFailed 显式重置。
    var selectedEpisodeId by remember {
        mutableIntStateOf(currentRoute.episodes.firstOrNull()?.episodeId ?: 1)
    }
    var showQuickEpisodeDialog by remember { mutableStateOf(false) }
    // TMDB 入口的线路是后到的（异步搜源），初值只能给 1；源站第一集未必是 1，
    // 这里在「当前集不在新线路里」时归位，否则选集条会一个都不高亮。
    LaunchedEffect(mergedData.routes) {
        val route = mergedData.routes.getOrNull(selectedRouteIndex) ?: return@LaunchedEffect
        if (route.episodes.none { it.episodeId == selectedEpisodeId }) {
            selectedEpisodeId = route.episodes.firstOrNull()?.episodeId ?: 1
        }
    }
    // 追剧改为真持久化：退出页面、切 Tab、重启都保留，两个播放页共用同一份收藏表。
    val favorites by WatchStore.favorites.collectAsState()
    // 同时比对 finalData.id、movieId 与归一化片名，防止 TMDB 入口异步搜到源后 id 变化导致收藏状态闪烁或与历史记录脱节。
    val isFavorite = favorites.any { fav ->
        WatchStore.isSameWork(fav.videoId, fav.title, finalData.id, finalData.title) ||
            (movieId.isNotBlank() && fav.videoId.trim() == movieId.trim())
    }

    // 「追剧」已从底部工具条上移：浏览态与「立即播放」并排，播放态在「选集」标题右侧，
    // 两处共用这一份点击逻辑与提示文案。
    val toggleFavorite = {
        if (mergedData.routes.isNotEmpty()) {
            WatchStore.cacheDetail(mergedData, movieId, finalData.id)
        }
        HapticHelper.toggle()
        WatchStore.toggleFavorite(
            item = FavoriteItem(
                videoId = finalData.id.ifBlank { movieId },
                title = finalData.title,
                posterUrl = effectivePosterUrl
            ),
            aliasId = movieId
        )
        // 这里读的是点击前的状态：true 表示本次操作是取消。
        onShowToast(if (isFavorite) "已取消追剧" else "已加入追剧清单")
    }

    val routeFallbackSiteName = remember { TvBoxRepository.selectedSite.value?.name.orEmpty() }
    /** 与播放源 chip 用同一个取名字函数，保证「正在尝试 X」里的 X 就是 chip 上那行字 */
    fun routeLabel(index: Int): String =
        mergedData.routes.getOrNull(index)
            ?.let { routeDisplayName(it, routeFallbackSiteName) }
            ?: "播放源"

    /**
     * 当前播放源失败：自动切到下一条还没试过的线路，尽量保持同一集。
     * 同一站的集数编号与跨站线路未必一致，按 episodeId → 集名 → 第一集依次兜底。
     * 所有线路都试完才置终态失败提示。
     */
    fun onSourceFailed() {
        val routes = mergedData.routes
        val currentId = playTarget?.episodeId
        val currentName = playTarget?.name
        var next = attemptCount + 1
        while (next < routes.size) {
            val index = (attemptAnchor + next) % routes.size
            val ep = routes[index].episodes.firstOrNull { it.episodeId == currentId }
                ?: routes[index].episodes.firstOrNull { it.name == currentName }
                ?: routes[index].episodes.firstOrNull()
            if (ep != null) {
                attemptCount = next
                selectedRouteIndex = index
                selectedEpisodeId = ep.episodeId
                playTarget = ep
                reloadToken++
                loadingSourceHint = "正在尝试 ${routeLabel(index)}"
                android.util.Log.d("MB-PLAY", "自动换源 ${next + 1}/${routes.size} -> ${routeLabel(index)}")
                return
            }
            next++
        }
        attemptCount = routes.size
        fatalPlaybackError = "播放失败，请更换播放源。"
        loadingSourceHint = null
    }

    /** 进入原地播放：先归位视口，再收缩容器；已在播放则只换源 */
    fun startPlayback(ep: VideoEpisode, keepResume: Boolean = false) {
        HapticHelper.tap()
        if (!keepResume) pendingResumeMs = 0L
        selectedEpisodeId = ep.episodeId
        // 任何手动播放动作（立即播放 / 选集 / 播放源 chip）都开启新一轮尝试。
        // 用户手动指定源后，之前失败的计数不该继续累计。
        attemptAnchor = selectedRouteIndex
        attemptCount = 0
        fatalPlaybackError = null
        loadingSourceHint = "正在尝试 ${routeLabel(selectedRouteIndex)}"
        reloadToken++
        if (morphBusy) return
        if (playTarget != null) {
            // 播放中直接换集/换线路：几何量不动，播放器内部会自己重载源
            playTarget = ep
            return
        }
        morphBusy = true
        playbackScope.launch {
            // 关键：滚动归位 与 容器收缩 必须同进度并行跑完。
            // 串行（先滚回顶部、再收缩）会让内容先回到「刚进详情页」的位置，再往上补位，
            // 中间那个中间态是多余的 —— 用户看到的就是「先一瞬回到初始位置，再往上过度」。
            // 并行之后内容从当前 offset 单调移动到「贴住播放器下沿」，方向由当前偏移决定：
            // 滚得太上（内容已跑到播放器区）就往下移，还没滚上来就靠首块收缩往上移。
            launch {
                scrollState.animateScrollTo(0, tween(320, easing = FastOutSlowInEasing))
                // 兜底：首块变矮时 scrollState 的 maxValue 会缩小、可能把动画打断在中途
                if (scrollState.value != 0) scrollState.scrollTo(0)
            }
            morph.animateTo(1f, tween(320, easing = FastOutSlowInEasing))

            // 动画全程不挂播放器：ExoPlayer.Builder 创建与 PlayerView 首次 inflate 是
            // 100~300ms 的主线程重活，塞进动画窗口一定掉帧。等容器定型（此时画面是静止的
            // 16:9 海报）再挂，这段一次性开销落在静止帧上，肉眼几乎看不出来。
            playTarget = ep
            // 挂上播放器后把海报让开：播放器自己会显示 loading 菊花，
            // 不需要等首帧（等首帧的这段时间海报裁切块看起来像「播错了」）。
            // 420ms + LinearOutSlowIn：起步快速离开亮部、尾段拖长，观感像灯光缓缓熄灭。
            // 之前 140ms 线性归零会有「啪」一下的硬切感。
            posterFade.animateTo(1f, tween(420, easing = LinearOutSlowInEasing))
            morphBusy = false
        }
    }

    /** 退出原地播放：逆过程。必须先等容器恢复再允许 pop，否则共享转场起止 bounds 对不上 */
    fun exitPlayback() {
        if (morphBusy || playTarget == null) return
        morphBusy = true
        playbackScope.launch {
            // 退出时先把海报盖回视频，再卸载播放器——顺序反过来会先露一帧黑屏。
            // 时长与进入对称收窄一档：进来是「灭灯」，出去要跟得上返回手势的节奏。
            posterFade.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            playTarget = null
            fatalPlaybackError = null
            loadingSourceHint = null
            attemptCount = 0
            // 等播放器卸载（release）这一帧过去，再回弹容器
            withFrameNanos { }
            morph.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
            morphBusy = false
        }
    }

    // 从观看历史进入：转场收尾后自动起播到记录的那一集，并把上次位置交给播放器。
    // LaunchedEffect(Unit) 只跑一次 —— 跨站线路异步追加导致 mergedData 变化不会二次起播；
    // delay 之后再读 mergedData 会拿到最新值，不必把 routes.size 放进 key。
    LaunchedEffect(Unit) {
        if (resumeEpisodeId <= 0) return@LaunchedEffect
        delay(360) // 共享元素转场 280ms，等它收尾再动容器，避免两段动画抢帧
        val routes = mergedData.routes
        if (routes.isEmpty()) return@LaunchedEffect
        var matchIndex = -1
        var matchEpisode: VideoEpisode? = null
        routes.forEachIndexed { index, route ->
            val ep = route.episodes.firstOrNull { it.episodeId == resumeEpisodeId }
            if (ep != null && matchEpisode == null) {
                matchIndex = index
                matchEpisode = ep
            }
        }
        val target = matchEpisode
        if (target != null && matchIndex >= 0) {
            selectedRouteIndex = matchIndex
            selectedEpisodeId = target.episodeId
            startPlayback(target, keepResume = true)
        } else {
            // 线路里已经没有这一集（换源 / 站点改了集数）：退回第一集从头播，
            // 绝不把 A 集的位置套到 B 集上。
            pendingResumeMs = 0L
            routes.firstOrNull()?.episodes?.firstOrNull()?.let { startPlayback(it) }
        }
    }

    // 观看会话结算：key 用 playTarget。换集 / 换源（ep 对象变化）与退出播放（变 null）
    // 都会先结算上一段；页面被 NavHost 移出时同样会 dispose，不会漏记。
    // 计时用 elapsedRealtime，不受用户改系统时间影响。
    DisposableEffect(playTarget) {
        onDispose {
            val id = playSession.recordId
            val start = playSession.startRealtime
            if (id != null && start > 0L) {
                WatchStore.finishSession(
                    id,
                    SystemClock.elapsedRealtime() - start,
                    playSession.positionMs,
                    playSession.durationMs
                )
            }
            playSession.recordId = null
            playSession.startRealtime = 0L
            playSession.positionMs = 0L
            playSession.durationMs = 0L
        }
    }

    BackHandler {
        // 播放中先退出原地播放（含 280ms 逆过程），不直接退页面
        if (playTarget != null) exitPlayback() else onBack()
    }

    with(sharedTransitionScope) {
        with(animatedVisibilityScope) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // 全局暗场：播放态把整页底色从「主题 surface」压到深色。
                    // 用 drawBehind 读 morph 进度，动画期间只重绘不重组。
                    .drawBehind {
                        val p = morph.value
                        if (p > 0f) {
                            drawRect(lerp(screenSurface, playerBackdrop, p.coerceIn(0f, 1f)))
                        }
                    }
            ) {
                // 播放态氛围底：视频画框下方原本是一整块纯黑，这里改成从海报 / Bing 壁纸取色铺满。
                // 图源逻辑与播放器首帧前的加载态共用 [AmbientBackdrop]（海报优先、失败回落壁纸）。
                // 关键约束：这层必须严格避开 16:9 画框。SurfaceView 的 surface 在窗口下方打洞，
                // 任何画在画框上的 Compose 内容（哪怕半透明）都会把视频挡住，所以这里用 layout
                // 把高度裁成「屏高 - 状态栏 - 视频高」并贴底对齐，只覆盖下方内容区。
                if (ambientVisible) {
                    AmbientBackdrop(
                        imageUrl = loadablePosterUrl,
                        dimAlpha = 0.40f,
                        wallpaperActive = false,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val cut = (statusBarPx + playingHeightPx).roundToInt()
                                val h = (constraints.maxHeight - cut).coerceAtLeast(0)
                                val placeable = measurable.measure(
                                    Constraints.fixed(constraints.maxWidth, h)
                                )
                                layout(constraints.maxWidth, h) { placeable.place(0, 0) }
                            }
                            // 顶部 120dp 用整页背景色不透明起步，往下才渐渐透出海报色彩。
                            // 画框现在是同一个 playerBackdrop 纯色，两边在视频下沿严丝合缝，
                            // 不会出现「上面一张模糊图、下面一张模糊图」的接缝。
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(playerBackdrop, Color.Transparent),
                                        endY = 120.dp.toPx().coerceAtMost(size.height)
                                    )
                                )
                            }
                            // 只在 lambda 里读 morph：收缩 / 回弹全程零重组
                            .graphicsLayer { alpha = morph.value }
                    )
                }

                // 1. 层级 A：海报固定底层（零 translationY），不随手势上移
                //    原地播放时容器高度被 morph 压缩到 16:9，并整体下移一个状态栏高度——
                //    用 layout 而非 animateDpAsState：测量阶段读进度，收缩全程零重组。
                    Box(
                        modifier = Modifier
                            // 播放态把播放层压到 B 层内容之上：否则上滑时详情内容会滚进视频区域，
                            // 和播放器/失败提示叠在一起，看起来像一块浮层压在页面上（用户 14:45 反馈）。
                            // 提升后内容滚到视频下沿就被视频挡住，视觉上是「滑进视频后面」。
                            .zIndex(if (playTarget != null) 1f else 0f)
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val p = morph.value.coerceIn(0f, 1f)
                                val pip = PipController.isInPip
                                // 横屏全屏播放：详情页原地播放不能再按竖屏 16:9 画框收缩，
                                // 否则 playingHeightPx 是按横屏屏宽算出来的、比横屏屏高还大，
                                // 播放层上下都会被裁（顶栏只剩半截、底部时间戳贴边）。
                                // 横屏一律铺满整个窗口，只留视频画面。
                                val fullscreenPlayback = isLandscape && playTarget != null
                                // 常态高度必须取父约束，不能取 configuration.screenHeightDp：
                                // 后者是「可用内容高度」，比窗口矮掉状态栏/导航栏那一段，
                                // 用它会让 A 层底部短一截、露出白条（2026-11-07 14:24 用户截图）。
                                // 取 maxHeight 才与原来的 fillMaxSize 完全等价，首屏零变化。
                                val fullH = constraints.maxHeight.toFloat()
                                // 画中画：整窗缩小，视频必须铺满小窗，否则下方会露出信息层
                                val top = if (pip || fullscreenPlayback) 0f else statusBarPx * p
                                val h = if (pip || fullscreenPlayback) fullH else fullH + (playingHeightPx - fullH) * p
                                val placeable = measurable.measure(
                                    Constraints.fixed(
                                        constraints.maxWidth,
                                        h.roundToInt().coerceAtLeast(1)
                                    )
                                )
                                val totalH = (top + h).roundToInt().coerceAtLeast(1)
                                layout(constraints.maxWidth, totalH) {
                                    placeable.place(0, top.roundToInt())
                                }
                            }
                            .sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "poster_${movieId.trim()}"),
                                animatedVisibilityScope = animatedVisibilityScope,
                                boundsTransform = { _, _ -> tween(280, easing = FastOutSlowInEasing) },
                                resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
                                clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(0.dp))
                            )
                            .clip(RoundedCornerShape(0.dp))
                            .graphicsLayer {
                                val p = heroScaleProgressState.value
                                val scrollScale = 1f + p * 0.06f
                                val overScrollStretch = 1f + (pullOverScroll.value / 240f) * 0.16f
                                val finalScale = if (pullOverScroll.value > 0.01f) overScrollStretch else scrollScale
                                scaleX = finalScale
                                scaleY = finalScale
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            }
                    ) {
                        // 图片加载前的深色占位底（随共享元素一起参与转场）
                        Box(modifier = Modifier.fillMaxSize().background(HeroScrim))

                        // 原地播放的视频层：垫在海报之下。
                        // SurfaceView 的 surface 位于窗口下方、Compose 内容绘制在其上（现有控制条
                        // 就是这样叠着显示的），所以上层海报可以直接盖住播放器做交叉淡入，
                        // 不需要把渲染介质换成 TextureView——那会动到播放链路，风险高一个量级。
                        playTarget?.let { ep ->
                            MobileVideoPlayer(
                                streamUrl = ep.streamUrl,
                                title = "${finalData.title} · ${ep.name}",
                                modifier = Modifier.fillMaxSize(),
                                // 加载态底色就是整页背景色：不再单独铺一张模糊海报，
                                // 画框与下方氛围底是同一种颜色连续下来的（用户 15:24）
                                backdrop = playerBackdrop,
                                showAmbientBackdrop = false,
                                onBackClick = { exitPlayback() },
                                // 只有真正出画面才算一次观看：加载失败与自动换源期间不落历史。
                                // 同一会话内 onRenderedFirstFrame 可能多次触发，用 recordId 幂等。
                                onFirstFrameRendered = {
                                    if (playSession.recordId == null) {
                                        if (mergedData.routes.isNotEmpty()) {
                                            WatchStore.cacheDetail(mergedData, movieId, finalData.id)
                                        }
                                        val epStill = episodeInfos[ep.episodeId]?.stillUrl.orEmpty()
                                        val landscapeBackdrop = epStill.ifBlank {
                                            tmdbMeta?.backdropUrl?.ifBlank { null }
                                                ?: tmdbMeta?.stills?.firstOrNull().orEmpty()
                                        }
                                        val id = WatchStore.recordPlayback(
                                            videoId = finalData.id.ifBlank { movieId },
                                            title = finalData.title,
                                            posterUrl = effectivePosterUrl,
                                            episodeId = ep.episodeId,
                                            episodeName = ep.name,
                                            sourceName = routeLabel(selectedRouteIndex),
                                            isSeries = mergedData.routes.any { it.episodes.size > 1 },
                                            backdropUrl = landscapeBackdrop
                                        )
                                        playSession.recordId = id
                                        playSession.startRealtime = SystemClock.elapsedRealtime()
                                    }
                                },
                                // 失败不弹播放器自己的错误卡片：交给详情页按顺序自动换播放源，
                                // 换源期间用真实线路名提示，全部失败才出终态图标 + 文案。
                                onSourceFailed = { onSourceFailed() },
                                loadingHint = loadingSourceHint,
                                fatalError = fatalPlaybackError,
                                reloadToken = reloadToken,
                                // 只写内存，不重组、不落盘；拖动进度条后的新位置会在
                                // 下一次 500ms 轮询里覆盖这里，退出时以最后值为准。
                                onProgressChanged = { position, total ->
                                    playSession.positionMs = position
                                    playSession.durationMs = total
                                },
                                // 历史列表续播：只有自动起播那一次非 0，播放器内部只消费一次。
                                initialPositionMs = pendingResumeMs,
                                // 全屏内选集 / 换线路 / 上下集：横屏时 B 层内容 alpha=0 完全不可达，
                                // 这组参数让播放层自己提供右侧抽屉，选完直接复用同一个 startPlayback。
                                episodeOptions = currentRoute.episodes,
                                routeOptions = mergedData.routes,
                                currentEpisodeId = selectedEpisodeId,
                                currentRouteIndex = selectedRouteIndex,
                                onSelectEpisode = { picked -> startPlayback(picked) },
                                onSelectRoute = { index ->
                                    selectedRouteIndex = index
                                    // 与详情页「播放源」chip 同一套逻辑：切线路后归到新线路第 1 集，
                                    // 播放中立刻换流，不沿用旧 episodeId。
                                    val firstEp = mergedData.routes.getOrNull(index)
                                        ?.episodes?.firstOrNull()
                                    selectedEpisodeId = firstEp?.episodeId ?: 1
                                    if (firstEp != null) startPlayback(firstEp)
                                }
                            )
                        }

                        AsyncImage(
                            model = rememberRetryableImageRequest(
                                context,
                                basePosterUrl.ifBlank { loadablePosterUrl }
                            ),
                            contentDescription = finalData.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                // 海报只负责「收缩过程」的视觉连续性，容器一定型就交给播放器加载态。
                                // 但不能 140ms 直接归零 —— 那是「彩色海报 → 一块纯黑」的亮度跳变。
                                // 分两段：前 35% 基本保持（只随收缩轻微推近），之后用 smoothstep
                                // 拖长尾段，配合底色同色，整体是「画面随灯光一起暗下去」而不是被切掉。
                                .graphicsLayer {
                                    val f = posterFade.value.coerceIn(0f, 1f)
                                    val t = ((f - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                    alpha = 1f - (t * t * (3f - 2f * t))
                                    // 轻微推近，和收缩阶段 Crop 窗口变小的方向一致，避免两段观感打架
                                    val s = 1f + f * 0.04f
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                        if (tmdbOverlayUrl.isNotBlank()) {
                            AsyncImage(
                                model = rememberRetryableImageRequest(context, tmdbOverlayUrl),
                                contentDescription = finalData.title,
                                contentScale = ContentScale.Crop,
                                onSuccess = { tmdbOverlayReady = true },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val f = posterFade.value.coerceIn(0f, 1f)
                                        val t = ((f - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                        val fadeOut = 1f - (t * t * (3f - 2f * t))
                                        alpha = tmdbOverlayAlpha * fadeOut
                                        val s = 1f + f * 0.04f
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                        }
                    }


                // 2. 整屏遮罩：法则 1（Draw 阶段读取 veilProgressState.value）
                //    全屏纯 surface 色矩形 alpha 随滚动 0->1 均匀增长，全程零重组、零重排。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val p = veilProgressState.value
                            // 播放态把遮罩一起撤掉：否则浅色主题下视频下方仍是白底，割裂成两半
                            drawRect(screenSurface.copy(alpha = p * (1f - morph.value)))
                        }
                )

                // 3. 层级 B：独立覆盖滚动层
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        // 画中画 / 横屏全屏：整窗缩小时只留画面。
                        .graphicsLayer {
                            alpha = if (PipController.isInPip || (isLandscape && playTarget != null)) 0f else 1f
                            translationY = pullOverScroll.value * 0.42f
                        }
                        // 视口下移到状态栏下沿：内容滚到顶时止步于此，不会钻进状态栏/挖孔
                        .padding(top = statusBarTop)
                        .nestedScroll(detailRubberBandConnection)
                        .verticalScroll(scrollState)
                ) {
                    // 法则 1 + 法则 2：
                    // 1) 首屏压在海报上的片名与 HeroMetaRow 通过 drawPhaseTextTint 在 Draw 阶段逐帧插值颜色，
                    //    滚动过程完全跳过 Composition 与 Layout；
                    // 2) LocalBTextColors 仅绑定派生布尔阈值 isVeilDominant，整段滚动最多翻转 1 次，
                    //    彻底消除此前每滚 1px 触发整页所有子组件重组的卡顿根源。
                    val playingNow = playTarget != null
                    val heroPrimaryColorProvider: () -> Color = remember(playingNow, heroTextStart, veilPrimary) {
                        {
                            if (playingNow) BTextPrimaryDark
                            else lerp(heroTextStart, veilPrimary, veilProgressState.value)
                        }
                    }
                    val heroSecondaryColorProvider: () -> Color = remember(playingNow, heroSubTextStart, veilSecondary) {
                        {
                            if (playingNow) BTextSecondaryDark
                            else lerp(heroSubTextStart, veilSecondary, veilProgressState.value)
                        }
                    }
                    val bColors = remember(playingNow, isVeilDominant, heroTextStart, heroSubTextStart, veilPrimary, veilSecondary) {
                        when {
                            playingNow -> BTextColors(BTextPrimaryDark, BTextSecondaryDark)
                            isVeilDominant -> BTextColors(veilPrimary, veilSecondary)
                            else -> BTextColors(heroTextStart, heroSubTextStart)
                        }
                    }
                    CompositionLocalProvider(LocalBTextColors provides bColors) {

                    // B 层首块：与 A 层等高的透明容器，片名/元信息底部对齐，随滚动上移
                    // 高度扣掉视口已下移的状态栏高度，片名底部仍与海报底部对齐（首屏不变）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            // 与 A 层共用同一份 morph 进度：首块高度从 heroHeight 收到视频高度，
                            // 下方的简介/播放资源/选集因此整体上移补位。
                            .layout { measurable, constraints ->
                                val p = morph.value.coerceIn(0f, 1f)
                                val browserH = (heroHeight - statusBarTop).toPx().coerceAtLeast(0f)
                                val h = browserH + (playingHeightPx - browserH) * p
                                val ph = h.roundToInt().coerceAtLeast(0)
                                val placeable = measurable.measure(
                                    Constraints.fixed(constraints.maxWidth, ph)
                                )
                                layout(constraints.maxWidth, ph) { placeable.place(0, 0) }
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                // 播放态片名淡出：视频控制条里已有标题，白字压在画面上反而难读
                                .graphicsLayer { alpha = 1f - morph.value }
                                .entranceMotion(entranceClock, order = 0, rise = 30.dp)
                                .padding(horizontal = 20.dp, vertical = 32.dp)
                        ) {
                            Text(
                                text = finalData.title,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawPhaseTextTint(heroPrimaryColorProvider)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HeroMetaRow(
                                data = enriched,
                                route = currentRoute,
                                primaryColorProvider = heroPrimaryColorProvider,
                                secondaryColorProvider = heroSecondaryColorProvider
                            )
                        }
                    }

                    // B 层内容面板完全透明：整屏变白由白遮罩负责
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 24.dp)
                        ) {
                            // 播放态：视频下方紧接「选集 → 播放源」，其余详情照常保留在后面。
                            // 只把「立即播放」按钮去掉（已经在播了），并把选集/播放源提到最前——
                            // 用户 14:45 的原话是「播放器下面紧跟着就是选集还有选择播放源」，
                            // 是要求这两块上提，不是要求删掉其它内容。
                            if (playingNow) {
                                // 单集（电影）也要有：只显示一个「正片」chip，不能让用户以为选集消失了
                                if (currentRoute.episodes.isNotEmpty()) {
                                    val episodeTrailing: @Composable () -> Unit = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (currentRoute.episodes.size > 4) {
                                                QuickEpisodeButton(
                                                    onClick = { showQuickEpisodeDialog = true }
                                                )
                                            }
                                            FavoriteToggle(
                                                contained = false,
                                                isFavorite = isFavorite,
                                                onClick = toggleFavorite
                                            )
                                        }
                                    }
                                    SectionTitle(
                                        text = "选集",
                                        trailing = episodeTrailing
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    if (!showEpisodeCards) {
                                        EpisodeChips(
                                            episodes = currentRoute.episodes,
                                            selectedId = selectedEpisodeId,
                                            onClick = { ep ->
                                                startPlayback(ep)
                                            }
                                        )
                                    } else {
                                        EpisodeCards(
                                            episodes = currentRoute.episodes,
                                            infos = episodeInfos,
                                            fallbackStillUrl = tmdbMeta?.backdropUrl?.takeIf { it.isNotBlank() }
                                                ?: effectivePosterUrl,
                                            selectedId = selectedEpisodeId,
                                            isFavorite = isFavorite,
                                            onToggleFavorite = toggleFavorite,
                                            onClick = { ep ->
                                                startPlayback(ep)
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(22.dp))
                                }
                                // 单线路也要显示：用户要能看出「当前用的是哪个站点/哪条源」，
                                // 原来 size > 1 会让只有一条线路的影片整块（连标题）消失。
                                if (mergedData.routes.isNotEmpty()) {
                                    SectionTitle("播放源")
                                    Spacer(modifier = Modifier.height(12.dp))
                                    RouteChips(
                                        routes = mergedData.routes,
                                        selectedIndex = selectedRouteIndex,
                                        onSelect = { index ->
                                            selectedRouteIndex = index
                                            // 切线路后集数显式归到新线路第 1 集：不同站的集数编号
                                            // 可能完全不同，沿用旧 episodeId 会落在错误的位置。
                                            // 播放中还要立刻换流，否则选集跳了画面还是旧线路的。
                                            val firstEp = mergedData.routes.getOrNull(index)
                                                ?.episodes?.firstOrNull()
                                            selectedEpisodeId = firstEp?.episodeId ?: 1
                                            if (playTarget != null && firstEp != null) {
                                                startPlayback(firstEp)
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                                if (descriptionText.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(20.dp))
                                    // 简介照旧保留，只是排在选集/播放源之后
                                    DescriptionText(
                                        text = descriptionText,
                                        modifier = Modifier.fillMaxWidth(),
                                        onExpand = { showFullDescription = true }
                                    )
                                }
                            } else {

                            // 1. 简介（居中，3 行；超出可点开全文）。没有简介就整块不出现，
                            //    order = 1 的空槽保留，不动后面的入场时间轴。
                            if (descriptionText.isNotBlank()) {
                                DescriptionText(
                                    text = descriptionText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .entranceMotion(entranceClock, order = 1),
                                    textColorProvider = heroPrimaryColorProvider,
                                    onExpand = { showFullDescription = true }
                                )
                                Spacer(modifier = Modifier.height(28.dp))
                            }

                            // 2. 播放资源：M3 原生按钮 + 选集 / 线路（入场第 3 组）
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .entranceMotion(entranceClock, order = 2)
                            ) {
                                SectionTitle("播放资源")
                                Spacer(modifier = Modifier.height(12.dp))
                                if (mergedData.routes.isEmpty()) {
                                    // TMDB 入口在搜到源之前 / 确实搜不到，都走这里。
                                    // 未搜完不叫「没有」，两者的文案必须分开，否则用户会以为坏了。
                                    // 搜索中额外挂一枚转圈：原来只有一行静态文字，看着像卡住了。
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp)
                                        ) {
                                            if (sourceState == SourceLookup.Searching) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = LocalBTextColors.current.primary.copy(alpha = 0.7f)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                            }
                                            Text(
                                                text = when (sourceState) {
                                                    SourceLookup.Searching -> "正在搜索播放源…"
                                                    SourceLookup.NotFound -> "订阅源里没找到这部片的播放地址"
                                                    else -> "暂时没有可用的播放源"
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = LocalBTextColors.current.primary.copy(alpha = 0.7f)
                                            )
                                        }
                                        if (sourceState == SourceLookup.NotFound) {
                                            Text(
                                                text = "换一个订阅源，或在首页搜索片名看看",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = LocalBTextColors.current.primary.copy(alpha = 0.5f),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                } else {
                                // 当未刮削到 TMDB 分集卡片时，显示「立即播放 + 追剧」操作行；
                                // 刮削到 TMDB 分集卡片（showEpisodeCards）时，隐藏「立即播放」按钮行，
                                // 并将追剧收藏按钮移入分集卡片框内的右上角。
                                if (!showEpisodeCards) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Button(
                                            onClick = {
                                                val firstEp = currentRoute.episodes.firstOrNull()
                                                if (firstEp != null) {
                                                    startPlayback(firstEp)
                                                }
                                            },
                                            shape = RoundedCornerShape(26.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                // 容器是固定的浅灰，与主题无关；文字必须固定用近黑，
                                                // 不能跟着 B 层动态字色走（深色主题下会变成白字压浅灰）。
                                                containerColor = Color(0xFFE4E7EE),
                                                contentColor = BTextPrimary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = BTextPrimary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "立即播放 · ${
                                                    currentRoute.episodes.firstOrNull()?.let { formatEpisodeName(it.name) }
                                                        ?: "第 1 集"
                                                }",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = BTextPrimary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        FavoriteToggle(
                                            contained = true,
                                            isFavorite = isFavorite,
                                            onClick = toggleFavorite
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                                if (currentRoute.episodes.size > 4) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "选集 · 共 ${currentRoute.episodes.size} 集",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LocalBTextColors.current.secondary
                                        )
                                        QuickEpisodeButton(onClick = { showQuickEpisodeDialog = true })
                                    }
                                }
                                // 02:40：有分集资料时胶囊与卡片重复，隐藏胶囊
                                if (!hideEpisodeChips) {
                                    EpisodeChips(
                                        episodes = currentRoute.episodes,
                                        selectedId = selectedEpisodeId,
                                        onClick = { ep ->
                                            startPlayback(ep)
                                        }
                                    )
                                }
                                // 有 TMDB 分集资料才出现：每集剧照 + 简介横滑卡片（右上角内置收藏按钮）。
                                if (showEpisodeCards) {
                                    EpisodeCards(
                                        episodes = currentRoute.episodes,
                                        infos = episodeInfos,
                                        fallbackStillUrl = tmdbMeta?.backdropUrl?.takeIf { it.isNotBlank() }
                                            ?: effectivePosterUrl,
                                        selectedId = selectedEpisodeId,
                                        isFavorite = isFavorite,
                                        onToggleFavorite = toggleFavorite,
                                        onClick = { ep ->
                                            startPlayback(ep)
                                        }
                                    )
                                }
                                // 与播放态一致：单线路也展示当前播放源，不要让它无故消失
                                if (mergedData.routes.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    RouteChips(
                                        routes = mergedData.routes,
                                        selectedIndex = selectedRouteIndex,
                                        onSelect = { index ->
                                            selectedRouteIndex = index
                                            // 切线路后集数显式归到新线路第 1 集：不同站的集数编号
                                            // 可能完全不同，沿用旧 episodeId 会落在错误的位置。
                                            // 播放中还要立刻换流，否则选集跳了画面还是旧线路的。
                                            val firstEp = mergedData.routes.getOrNull(index)
                                                ?.episodes?.firstOrNull()
                                            selectedEpisodeId = firstEp?.episodeId ?: 1
                                            if (playTarget != null && firstEp != null) {
                                                startPlayback(firstEp)
                                            }
                                        }
                                    )
                                }
                                } // routes.isEmpty() 的 else 结束
                            }
                            } // 浏览态专属内容到这里结束；以下 5 组播放态同样保留

                            // ---- 以下 5 组位于首屏之外，等入场跑完再组合（见 offscreenReady）----
                            if (offscreenReady) {

                            // 3. 演职人员（TMDB credits：导演在前 + 演员带头像，入场第 4 组）
                            Spacer(modifier = Modifier.height(28.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .entranceMotion(entranceClock, order = 3)
                            ) {
                                SectionTitle("演职人员")
                                Spacer(modifier = Modifier.height(12.dp))
                                CastRow(
                                    data = finalData,
                                    cast = tmdbMeta?.cast.orEmpty(),
                                    pendingName = pendingPerson,
                                    onPersonClick = { openPerson(it) }
                                )
                            }

                            // 4. 分类（M3 AssistChip 白底黑字，入场第 5 组）。标签为空整块隐藏，
                            //    不再拿「恐怖/科幻/冒险」这类假标签凑数。
                            if (enriched.tags.any { it.isNotBlank() }) {
                                Spacer(modifier = Modifier.height(28.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .entranceMotion(entranceClock, order = 4)
                                ) {
                                    SectionTitle("分类")
                                    Spacer(modifier = Modifier.height(12.dp))
                                    TagChips(tags = enriched.tags)
                                }
                            }

                            // 预告片：复用原本预留的 order = 5 空槽（分类与剧照之间），
                            // EntranceGroupCount 仍是 8，整条入场时间轴不动。
                            if (trailers.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(28.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .entranceMotion(entranceClock, order = 5)
                                ) {
                                    SectionTitle("预告片") {
                                        Text(
                                            text = "${trailers.size} 段",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LocalBTextColors.current.secondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    TrailerRow(trailers) { video -> openTrailer(context, video) }
                                }
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            // 剧照：TMDB backdrops 全量横滑，点任意一张进全屏查看器
                            //    （入场 order = 6，与相关作品同组）
                            if (stills.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(28.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .entranceMotion(entranceClock, order = 6)
                                ) {
                                    SectionTitle("剧照") {
                                        Text(
                                            text = "${stills.size} 张",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LocalBTextColors.current.secondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    StillsRow(stills) { index -> stillViewerStart = index }
                                }
                            }

                            // 6. 相关作品：剧照下方横滑，点卡片回 TMDB 详情路由。
                            //    与剧照共用 order = 6，不新增入场组；order = 7 保留空槽，
                            //    原来的「离线缓存 / DLNA投屏 / 分享」操作行已按用户要求整行删除。
                            if (relatedWorks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(28.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .entranceMotion(entranceClock, order = 6)
                                ) {
                                    SectionTitle("相关作品")
                                    Spacer(modifier = Modifier.height(12.dp))
                                    RelatedWorksRow(relatedWorks) { work -> onOpenRelated(work) }
                                }
                            }
                            }

                            Spacer(modifier = Modifier.height(48.dp))
                        }
                    }
                    }
                }

                // 剧照查看器：盖在整页最上层（含原地播放层之上），全屏黑底 + 左右滑动。
                stillViewerStart?.let { start ->
                    StillViewer(
                        urls = stills,
                        startIndex = start,
                        onClose = { stillViewerStart = null }
                    )
                }

                // 简介全文弹窗：正文 3 行放不下时才允许点开，见 DescriptionText
                if (showFullDescription) {
                    FullDescriptionDialog(
                        text = descriptionText,
                        onDismiss = { showFullDescription = false }
                    )
                }

                // 快速选集全量弹窗：当集数较多时提供网格选集与分段速查
                if (showQuickEpisodeDialog && currentRoute.episodes.isNotEmpty()) {
                    QuickEpisodeDialog(
                        episodes = currentRoute.episodes,
                        selectedId = selectedEpisodeId,
                        onSelect = { ep ->
                            startPlayback(ep)
                        },
                        onDismiss = { showQuickEpisodeDialog = false }
                    )
                }

                // 4. 顶部不再放可视化返回按钮：Android 有系统返回手势/返回键，
                // 返回统一由上面的 BackHandler 处理（播放器打开时先关播放器）。
                // 少一层 M3 TopAppBar 也顺手减掉首次组合与一层离屏绘制。

                // 5. 播放层已并入 A 层（原地播放）：不再弹出独立全屏播放页。
                //    旧的独立播放页壳 PlayerDetailScreen 已于 14:0x 全量收尾时删除（不可达死链）。
            }
        }
    }
}

// 演职人员无照片时的缺省头像底色：低饱和莫兰迪色系，按姓名 hash 稳定分配
private val MorandiPalette = listOf(
    Color(0xFF9FA8A3),
    Color(0xFFA9A2B5),
    Color(0xFFB6A79B),
    Color(0xFF9FAFBE),
    Color(0xFFBEA9A9),
    Color(0xFFAEB29A),
    Color(0xFFA3B8B5),
    Color(0xFFB5AEA0)
)
private fun avatarColor(name: String): Color {
    val size = MorandiPalette.size
    val idx = (name.hashCode() % size + size) % size
    return MorandiPalette[idx]
}
/** Hero 元信息：年份 / 分类 / 集数 / 评分，颜色在 Draw 阶段随白遮罩进度由白变黑（零重组） */
@Composable
private fun HeroMetaRow(
    data: VideoDetailData,
    route: VideoRoute,
    primaryColorProvider: () -> Color,
    secondaryColorProvider: () -> Color
) {
    val cleanYear = remember(data.year) {
        val y = data.year.filter { it.isDigit() }.take(4).toIntOrNull()
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        if (y != null && y in 1900..(currentYear + 1)) y.toString() else ""
    }
    val rating = remember(data.rating) {
        val v = data.rating.trim()
        if ((v.toDoubleOrNull() ?: 0.0) > 0.0) v else null
    }
    val subtitle = remember(data.subtitle, route.episodes.size) {
        if (data.subtitle.isNotBlank() && data.subtitle != "更新至最新") data.subtitle
        else if (route.episodes.size > 1) "共 ${route.episodes.size} 集" else "正片"
    }
    val metaItems = remember(cleanYear, data.category, subtitle) {
        listOfNotNull(
            cleanYear.takeIf { it.isNotEmpty() },
            data.category.takeIf { it.isNotBlank() && it != "影视" },
            subtitle
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        metaItems.forEachIndexed { index, item ->
            if (index > 0) {
                Text(
                    text = "·",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.drawPhaseTextTint(secondaryColorProvider)
                )
            }
            Text(
                text = item,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.drawPhaseTextTint(primaryColorProvider)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        if (rating != null) {
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                tint = Color(0xFFF5A623),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = rating,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.drawPhaseTextTint(primaryColorProvider)
            )
        }
    }
}

/** 统一分区标题：近黑、16sp、左对齐 */
@Composable
private fun SectionTitle(text: String, trailing: (@Composable () -> Unit)? = null) {
    val title: @Composable () -> Unit = {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = LocalBTextColors.current.primary
        )
    }
    if (trailing == null) {
        title()
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            title()
            Spacer(modifier = Modifier.weight(1f))
            trailing()
        }
    }
}

/**
 * 追剧开关（与「我的」页追剧清单共用 watch_prefs 里的同一张收藏表）。
 *
 * @param contained true：与「立即播放」并排的 48dp 圆形按钮，固定浅灰底与播放按钮同色，
 *   不跟随主题（B 层动态字色只作用于文字，容器色一旦跟主题走，深色模式下会浅底浅字）。
 *   false：播放态「选集」标题右侧的裸图标，交给 IconButton 的涟漪，字色跟 B 层。
 */
@Composable
private fun FavoriteToggle(contained: Boolean, isFavorite: Boolean, onClick: () -> Unit) {
    val icon = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder
    val label = if (isFavorite) "已追剧" else "追剧"
    var bounceTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(isFavorite) {
        if (isFavorite) {
            bounceTrigger = true
            delay(150)
        }
        // 复位放在 if 之外：追剧后 150ms 内取消收藏时，旧协程被取消也能由新协程归位，
        // 否则 bounceTrigger 永久为 true，图标一直停在 1.25f 放大态。
        bounceTrigger = false
    }
    val bounceScale by animateFloatAsState(
        targetValue = if (bounceTrigger) 1.25f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "favBounce"
    )

    if (contained) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = bounceScale
                    scaleY = bounceScale
                }
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(0xFFE4E7EE))
                .bouncyClickable(scaleDown = MotionTokens.PressScale) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isFavorite) MaterialTheme.colorScheme.primary else BTextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    } else {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = bounceScale
                    scaleY = bounceScale
                }
                .size(36.dp)
                .clip(CircleShape)
                .bouncyClickable(scaleDown = MotionTokens.PressScale) { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isFavorite) MaterialTheme.colorScheme.primary else LocalBTextColors.current.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 剧照横滑：一张约占屏宽 78% 的 16:9 大图，右边露出下一张一角提示可横滑（对齐参考图）。
 *
 * 不裁数量：TMDB 一部片通常给 10~30 张横版剧照，全部铺在横滑里比「只显示 3 张」有用得多，
 * 也让「看图」这个动作有明确入口（以前三张缩略图点了没反应）。
 * 缺图 / 死链统一走 `PosterImage` 骨架，别再留一块灰板。
 */
/**
 * 预告片横滑（分类与剧照之间，复用 `order = 5` 空槽）。
 *
 * 封面走 Worker 的 `/yt/thumb` 转发 —— `img.youtube.com` 在国内不可达，直接用原图
 * 只会剩一片骨架。点卡片优先唤起 YouTube App，没装就走浏览器；两者都失败时给明确
 * 提示，不做「点了没反应」的静默失败。关 ripple，避免整卡铺出选中框。
 */
@Composable
private fun TrailerRow(items: List<TmdbVideo>, onOpen: (TmdbVideo) -> Unit) {
    val primary = LocalBTextColors.current.primary
    val secondary = LocalBTextColors.current.secondary
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(
            items = items,
            key = { it.key },
            contentType = { "trailer_card" }
        ) { video ->
            Column(
                modifier = Modifier
                    .width(220.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onOpen(video) }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    // PosterImage 输出「骨架 + 真图」两个平级节点，必须放进 Box 叠放。
                    PosterImage(
                        url = trailerThumbUrl(video.key),
                        title = null,
                        seed = "trailer_${video.key}",
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .align(Alignment.Center),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "播放预告片",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = video.name.ifBlank { trailerTypeLabel(video.type) },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = trailerTypeLabel(video.type) + if (video.official) " · 官方" else "",
                    fontSize = 11.sp,
                    color = secondary,
                    maxLines = 1
                )
            }
        }
    }
}

/** Worker 转发 YouTube 缩略图（只转发 KB 级小图，不碰视频流）。 */
private fun trailerThumbUrl(key: String): String =
    "${TmdbClient.PROXY_BASE}/yt/thumb/$key?t=${TmdbClient.CLIENT_TOKEN}"

private fun trailerTypeLabel(type: String): String = when (type.lowercase()) {
    "trailer" -> "预告片"
    "teaser" -> "先导预告"
    "clip" -> "片段"
    "featurette" -> "幕后特辑"
    "behind the scenes" -> "幕后花絮"
    else -> type.ifBlank { "视频" }
}

/** 打开预告片：YouTube App → 浏览器 → 明确提示。国内 YouTube 可能不可达，如实告知用户。 */
private fun openTrailer(context: Context, video: TmdbVideo) {
    val webUrl = "https://www.youtube.com/watch?v=${video.key}"
    val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube://${video.key}"))
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
    val opened = runCatching {
        context.startActivity(appIntent)
        true
    }.getOrElse {
        runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }
    if (!opened) {
        Toast.makeText(context, "无法打开预告片，请检查是否能访问 YouTube", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun StillsRow(stills: List<String>, onOpen: (Int) -> Unit) {
    val cardWidth = LocalConfiguration.current.screenWidthDp.dp * 0.78f
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(
            items = stills,
            key = { index, url -> "$index|$url" },
            contentType = { _, _ -> "still_card" }
        ) { index, url ->
            // PosterImage 输出「骨架 + 真图」两个平级节点，必须放进 Box 叠放。
            Box(
                modifier = Modifier
                    .width(cardWidth)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onOpen(index) }
                    )
            ) {
                PosterImage(
                    url = url,
                    title = null,
                    seed = "still_$index|$url",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * 相关作品横滑（剧照下方）：左侧竖版海报，右侧片名 / 评分·年份 / 两行简介。
 * 点卡片由导航层接走，复用 `detail/tmdb/{type}/{id}`；关 ripple 避免选中框乱。
 */
@Composable
private fun RelatedWorksRow(items: List<TmdbRelatedWork>, onOpen: (TmdbRelatedWork) -> Unit) {
    val primary = LocalBTextColors.current.primary
    val secondary = LocalBTextColors.current.secondary
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(
            items = items,
            key = { "${it.mediaType}:${it.tmdbId}" },
            contentType = { "related_work_card" }
        ) { work ->
            Row(
                modifier = Modifier
                    .width(248.dp)
                    .height(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .bouncyClickable(
                        scaleDown = MotionTokens.PressScale,
                        onClick = { onOpen(work) }
                    )
                    .padding(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(54.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                ) {
                    PosterImage(
                        url = work.posterUrl,
                        title = work.title,
                        seed = "related_${work.mediaType}_${work.tmdbId}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Text(
                        text = work.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = buildString {
                            if (work.voteAverage > 0.0) append("★ %.1f  ".format(work.voteAverage))
                            append(work.year)
                        }.trim(),
                        fontSize = 11.sp,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = secondary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = work.overview,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 每集卡片横滑（**只在拿到 TMDB 分集资料时才显示**）：
 * 16:9 分集剧照 + 播出日期 + 集数·时长 + 集名 + 简介。
 *
 * 简介固定 2 行；放不下时**点简介文字本身**展开 / 收起，
 * 用户明确要求「不要有提示按钮」，所以这里没有「查看全文」之类任何额外控件。
 * 外层卡片点其它区域仍是播放该集（内层 clickable 优先消费简介上的点击）。
 */
@Composable
private fun EpisodeCards(
    episodes: List<VideoEpisode>,
    infos: Map<Int, TmdbEpisodeInfo>,
    fallbackStillUrl: String = "",
    selectedId: Int,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onClick: (VideoEpisode) -> Unit
) {
    val primary = LocalBTextColors.current.primary
    val secondary = LocalBTextColors.current.secondary
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(
            items = episodes,
            key = { _, ep -> ep.episodeId },
            contentType = { _, _ -> "episode_card" }
        ) { idx, ep ->
            // 采集站集号可能与 TMDB 连续编号错位：先按集号取，再按列表顺序兜底；
            // 若超出 TMDB 单季集数（如跨年综艺），用剧照/海报兜底生成分集卡片，保证所有期数都能在卡片行选集。
            val info = remember(ep.episodeId, ep.name, idx, infos, fallbackStillUrl) {
                infos[ep.episodeId]
                    ?: infos[idx + 1]
                    ?: TmdbEpisodeInfo(
                        episodeId = ep.episodeId,
                        name = formatEpisodeName(ep.name),
                        stillUrl = fallbackStillUrl
                    )
            }
            var expanded by remember(ep.episodeId) { mutableStateOf(false) }
            var overflow by remember(ep.episodeId) { mutableStateOf(false) }
            val still = info.stillUrl.ifBlank { fallbackStillUrl }
            Column(
                modifier = Modifier
                    .width(236.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (ep.episodeId == selectedId) Modifier.border(
                            width = 1.dp,
                            color = primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(12.dp)
                        ) else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onClick(ep) }
                    )
                    .padding(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    PosterImage(
                        url = still,
                        title = info.name.ifBlank { ep.name },
                        seed = "episode_${ep.episodeId}_$still",
                        modifier = Modifier.fillMaxSize()
                    )
                    // 分集卡片框内右上角：收藏/追剧书签按钮
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onToggleFavorite
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isFavorite) "已追剧" else "追剧",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(7.dp))
                if (info.airDate.isNotBlank()) {
                    Text(
                        text = info.airDate,
                        fontSize = 11.sp,
                        color = secondary,
                        maxLines = 1
                    )
                }
                Text(
                    text = buildString {
                        append("第 ${idx + 1} 集")
                        if (info.runtimeMinutes > 0) append(" · ${info.runtimeMinutes} 分钟")
                    },
                    fontSize = 11.sp,
                    color = secondary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = info.name.ifBlank { formatEpisodeName(ep.name) },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (info.overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = info.overview,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = secondary,
                        maxLines = if (expanded) 12 else 2,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { overflow = it.hasVisualOverflow },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                enabled = overflow || expanded,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { expanded = !expanded }
                            )
                    )
                }
            }
        }
    }
}

/**
 * 全屏剧照查看器。
 *
 * 黑底 + `HorizontalPager` 左右滑；点任意处或返回键关闭。
 * 不做缩放：竖屏宽度只有 400dp 左右，横版剧照用 `Fit` 已经看得很清楚，
 * 真要看细节可以点开系统图库（这里刻意不接管分享/下载）。
 */
@Composable
private fun StillViewer(
    urls: List<String>,
    startIndex: Int,
    onClose: () -> Unit
) {
    if (urls.isEmpty()) return
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, urls.lastIndex),
        pageCount = { urls.size }
    )
    // 后注册的 BackHandler 先拿到事件：查看器开着时返回键只关查看器，不退出详情页。
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // 必须全黑不透明：半透明时下面的「播放资源 / 演职人员」会透上来，
            // 看图时非常脏（实测 0xF2 黑底仍能明显看到整页内容）。
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { onClose() } }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = 8.dp
        ) { page ->
            AsyncImage(
                model = urls[page],
                contentDescription = "剧照 ${page + 1} / ${urls.size}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            text = "${pagerState.currentPage + 1} / ${urls.size}",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 4.dp, end = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "关闭",
                tint = Color.White
            )
        }
    }
}

/**
 * 简介正文：固定 3 行，超出才给「查看全文」。
 *
 * 之所以用 `hasVisualOverflow` 而不是按字符串长度猜：中英混排、不同字号、横竖屏换行点都不同，
 * 只有排版结果知道到底有没有被截。没被截断时整段不可点 —— 免得用户点了没反应。
 */
@Composable
private fun DescriptionText(
    text: String,
    modifier: Modifier = Modifier,
    textColorProvider: (() -> Color)? = null,
    onExpand: () -> Unit
) {
    var overflow by remember(text) { mutableStateOf(false) }
    val fallbackColor = LocalBTextColors.current.primary
    Column(modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (textColorProvider != null) Color.White else fallbackColor,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { overflow = it.hasVisualOverflow },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (textColorProvider != null) Modifier.drawPhaseTextTint(textColorProvider)
                    else Modifier
                )
                .clickable(enabled = overflow, onClick = onExpand)
        )
        if (overflow) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "查看全文",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/** 完整简介：统一弹窗容器，内容长时可滚（StandardDialog 自带 verticalScroll）。 */
@Composable
private fun FullDescriptionDialog(text: String, onDismiss: () -> Unit) {
    StandardDialog(onDismissRequest = onDismiss) {
        Text(
            text = "影片简介",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 22.sp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) {
                Text("关闭", fontWeight = FontWeight.Medium)
            }
        }
    }
}

/**
 * 快速选集药丸按钮：当集数大于 4 集时在选集标题旁展示。
 * 遵循 Emil Kowalski 微交互法则：按压反馈（scale: 0.94f）配合物理弹簧回弹。
 */
@Composable
private fun QuickEpisodeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) MotionTokens.PressScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "quickEpBtnScale"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
        modifier = modifier
            .height(30.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.GridView,
                contentDescription = "快速选集",
                modifier = Modifier.size(13.dp),
                tint = LocalBTextColors.current.primary
            )
            Text(
                text = "快速选集",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = LocalBTextColors.current.primary
            )
        }
    }
}

/**
 * 快速选集全量弹窗：展示所有集数网格，高亮当前播放集，并支持超大集数区间定位。
 */
@Composable
private fun QuickEpisodeDialog(
    episodes: List<VideoEpisode>,
    selectedId: Int,
    onSelect: (VideoEpisode) -> Unit,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    // 弹窗弹出时平滑定位到当前正在播放的集数
    LaunchedEffect(selectedId) {
        val targetIndex = episodes.indexOfFirst { it.episodeId == selectedId }
        if (targetIndex >= 0) {
            gridState.scrollToItem((targetIndex - 4).coerceAtLeast(0))
        }
    }

    StandardDialog(
        onDismissRequest = onDismiss,
        maxHeight = 560.dp,
        scrollable = false,
        contentPadding = 20.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "快速选集",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "共 ${episodes.size} 集 · 当前播放第 ${episodes.find { it.episodeId == selectedId }?.let { formatEpisodeName(it.name) } ?: selectedId} 集",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 当集数较多时（>30 集），提供区间分段快选（例如 1-30, 31-60...）
        if (episodes.size > 30) {
            val chunkSize = 30
            val chunks = remember(episodes.size) {
                (0 until episodes.size step chunkSize).map { start ->
                    val end = (start + chunkSize).coerceAtMost(episodes.size)
                    Pair(start, "${start + 1}-$end")
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            ) {
                items(chunks) { (startIndex, label) ->
                    val isCurrentChunk = gridState.firstVisibleItemIndex in startIndex until (startIndex + chunkSize)
                    Surface(
                        onClick = {
                            coroutineScope.launch {
                                gridState.animateScrollToItem(startIndex)
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCurrentChunk) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            width = 0.5.dp,
                            color = if (isCurrentChunk) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isCurrentChunk) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrentChunk) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 集数网格列表
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 64.dp),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            items(
                items = episodes,
                key = { it.episodeId }
            ) { ep ->
                val selected = ep.episodeId == selectedId
                val epText = formatEpisodeName(ep.name)
                val itemInteraction = remember { MutableInteractionSource() }
                val itemPressed by itemInteraction.collectIsPressedAsState()
                val itemScale by animateFloatAsState(
                    targetValue = if (itemPressed) MotionTokens.PressScale else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "epItemScale"
                )

                Surface(
                    onClick = {
                        onSelect(ep)
                        onDismiss()
                    },
                    interactionSource = itemInteraction,
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .height(44.dp)
                        .graphicsLayer {
                            scaleX = itemScale
                            scaleY = itemScale
                        }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = epText,
                            fontSize = if (epText.length > 5) 11.sp else 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * 演职人员：TMDB credits 优先（导演/主创在前，演员按戏份，带头像与角色名）。
 *
 * 刮不到 TMDB 时才退回订阅源里的 director / actor 字段 —— 只显示真实值，
 * 不再用假名字补齐：以前那 5 个假人名会让人以为数据是对的。
 */
@Composable
private fun CastRow(
    data: VideoDetailData,
    cast: List<TmdbPerson>,
    pendingName: String?,
    onPersonClick: (TmdbPerson) -> Unit
) {
    val members: List<TmdbPerson> = remember(data.director, data.actor, cast) {
        if (cast.isNotEmpty()) {
            cast
        } else {
            buildList {
                data.director.split(',', '/', '，', '、', ' ')
                    .map { it.trim() }.filter { it.isNotEmpty() }
                    .forEach { add(TmdbPerson(name = it, role = "导演")) }
                data.actor.split(',', '/', '，', '、', ' ')
                    .map { it.trim() }.filter { it.isNotEmpty() }
                    .forEach { add(TmdbPerson(name = it, role = "演员")) }
            }.distinctBy { it.name }.take(12)
        }
    }
    if (members.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(
            items = members,
            key = { "${it.personId}_${it.name}" },
            contentType = { "cast_member" }
        ) { person ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .bouncyClickable(
                        scaleDown = MotionTokens.PressScale,
                        onClick = { onPersonClick(person) }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(avatarColor(person.name)),
                    contentAlignment = Alignment.Center
                ) {
                    if (person.profileUrl.isNotBlank()) {
                        AsyncImage(
                            model = person.profileUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = person.name.take(1),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            // 头像底是固定的浅莫兰迪色，字必须固定近黑，不能跟 B 层动态字色走
                            color = BTextPrimary
                        )
                    }
                    // 预查 TMDB 的那几百毫秒给一个明确反馈，避免用户以为没点上。
                    if (pendingName == person.name) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.38f))
                        )
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalBTextColors.current.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = person.role,
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalBTextColors.current.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 中性胶囊：全部取 B 层文字色系，不引入任何主题色。
 *
 * 原来用 M3 FilterChip 的默认选中色（secondaryContainer，那抹粉紫）和 AssistChip 的白底，
 * 在一整页黑白灰里非常扎眼 —— 用户 14:45 要求「用演员名字那种取色方案」。
 * 未选中：透明底 + 极淡描边 + 次字色；选中：主字色 10% 底 + 主字色描边 + 主字色加粗。
 */
@Composable
private fun NeutralChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalBTextColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) c.primary.copy(alpha = 0.10f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) c.primary.copy(alpha = 0.45f) else c.primary.copy(alpha = 0.15f),
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            color = if (selected) c.primary else c.secondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** 选集：中性胶囊，选中只靠描边与字重区分，不铺彩色底（法则 4：显式提供唯一 key 与 contentType） */
@Composable
private fun EpisodeChips(episodes: List<VideoEpisode>, selectedId: Int, onClick: (VideoEpisode) -> Unit) {
    if (episodes.isEmpty()) {
        Text("暂无选集", style = MaterialTheme.typography.bodyMedium, color = LocalBTextColors.current.secondary)
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
            items = episodes,
            key = { it.episodeId },
            contentType = { "episode_chip" }
        ) { ep ->
            NeutralChip(
                text = formatEpisodeName(ep.name),
                selected = ep.episodeId == selectedId,
                onClick = { onClick(ep) }
            )
        }
    }
}

/**
 * 播放源真实名称：chip 与「正在尝试 X」提示共用这一个函数，逐字一致。
 * 占位数据/旧缓存没带站点名时，用当前激活站点补前缀（否则只会显示 FEIFAN 这种裸标识）。
 */
private fun routeDisplayName(route: VideoRoute, fallbackSiteName: String): String {
    val labeled = if (route.siteName.isBlank() && fallbackSiteName.isNotBlank()) {
        route.copy(siteName = fallbackSiteName)
    } else route
    return labeled.displayName()
}

/** 播放源（线路）：横向滚动，显式提供唯一 key 与 contentType 提升复用效率 */
@Composable
private fun RouteChips(routes: List<VideoRoute>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val fallbackSiteName = remember { TvBoxRepository.selectedSite.value?.name.orEmpty() }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(
            items = routes,
            key = { index, route -> "${index}_${route.routeId}_${route.siteName}" },
            contentType = { _, _ -> "route_chip" }
        ) { index, route ->
            NeutralChip(
                text = routeDisplayName(route, fallbackSiteName),
                selected = selectedIndex == index,
                onClick = { onSelect(index) }
            )
        }
    }
}

/** 分类标签：与选集/线路同一套中性取色 */
@Composable
private fun TagChips(tags: List<String>) {
    val clean = remember(tags) { tags.filter { it.isNotBlank() }.distinct().take(5) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        clean.forEach { tag ->
            NeutralChip(text = tag, selected = false, onClick = {})
        }
    }
}

/** 智能清洗剧集名（20261030先导片 → 10-30 先导片） */
private fun formatEpisodeName(rawName: String): String {
    val trimmed = rawName.trim()
    val match = Regex("""(\d{4})?(\d{2})(\d{2})(.+)""").find(trimmed)
    return if (match != null) {
        "${match.groupValues[2]}-${match.groupValues[3]} ${match.groupValues[4].trim()}"
    } else {
        trimmed
    }
}

// ---------- 交错式入场（Staggered Entrance） ----------
// 组数即 B 层视觉顺序：片名区、简介、播放资源、演职人员、分类、预告片、剧照、操作行。
// 操作行（离线缓存 / DLNA投屏 / 分享）已按用户要求整行删除，order = 7 保留为空槽：
// 不重排、不改常量，整条入场时间轴仍是 600ms（高频雷区，别顺手改）。
private const val EntranceGroupCount = 8
/** 共享元素海报转场 280ms，在它跑到约 72% 时文字接力，形成视觉接续而不是各做各的 */
private const val EntranceStartDelayMs = 200f
/** 单组淡入 + 上浮的时长 */
private const val EntranceRiseDurationMs = 320f
/** 相邻两组的启动间隔：首屏可见的四组之间层次最明显 */
private const val EntranceStaggerMs = 40f
/** 整段编排总时长（不含起始延迟）= 320 + 40*7 = 600ms */
private val EntranceTotalMs = EntranceRiseDurationMs + EntranceStaggerMs * (EntranceGroupCount - 1)

/**
 * 某组在编排时钟 [elapsedMs]（毫秒，从入场开始计）下的进度 0→1。
 * 组内用 easeOutCubic 收尾：起步跟手、末段减速落定，比线性更有物理惯性。
 */
private fun groupProgress(elapsedMs: Float, order: Int): Float {
    val start = order * EntranceStaggerMs
    val linear = ((elapsedMs - start) / EntranceRiseDurationMs).coerceIn(0f, 1f)
    val inv = 1f - linear
    return 1f - inv * inv * inv
}

/**
 * 入场动势：透明度 0→1，同时自下而上位移 [rise]，与海报的放大飞入形成空间接续。
 * 时钟用 lambda 而非值传入，在 graphicsLayer 的绘制阶段读取 —— 动画每帧只重绘，不触发重组。
 */
private fun Modifier.entranceMotion(elapsed: () -> Float, order: Int, rise: Dp = 34.dp): Modifier =
    this.graphicsLayer {
        val p = groupProgress(elapsed(), order)
        alpha = p
        translationY = (1f - p) * rise.toPx()
    }

// -------------------------------------------------------------------------------------
// TMDB 条目入口（首页 Hero 轮播 → 详情页）
// -------------------------------------------------------------------------------------

/** 回订阅源找播放源的三态。Idle 只在站内入口出现（那里本来就带着线路）。 */
private enum class SourceLookup { Idle, Searching, Found, NotFound }

/** 空线路兜底：routes 为空时所有 `currentRoute.episodes` 取值都靠它保持非空。 */
private val EmptyRoute = VideoRoute(routeId = "", routeName = "", tag = "", episodes = emptyList())

/** 只有 TMDB 数据、还没有播放源时的详情底座。绝不带测试流 —— 那会放错片。 */
private fun tmdbOnlyData(
    movieId: String,
    meta: TmdbMeta?,
    fallbackTitle: String,
    fallbackPoster: String
): VideoDetailData {
    val title = meta?.title?.takeIf { it.isNotBlank() }
        ?: fallbackTitle.ifBlank { "影片详情" }
    // 票数太少不采信评分（与详情页其它位置同一口径），这里先取出来避免 lambda 里 smart cast 失败。
    val vote = meta?.voteAverage ?: 0.0
    val voteCount = meta?.voteCount ?: 0
    return VideoDetailData(
        id = movieId,
        title = title,
        subtitle = if (meta?.mediaType == "tv") "剧集" else "电影",
        rating = if (vote > 0.0 && voteCount >= 10) "%.1f".format(vote) else "",
        year = meta?.year.orEmpty(),
        category = meta?.genres?.firstOrNull().orEmpty(),
        tags = meta?.genres.orEmpty(),
        description = meta?.overview.orEmpty(),
        posterUrl = meta?.posterUrl?.takeIf { it.isNotBlank() } ?: fallbackPoster,
        routes = emptyList()
    )
}

/**
 * 找到订阅源之后合成展示数据：线路 / 集数 / 演职员用源站，文案与年份评分用 TMDB。
 *
 * 为什么不整份用 TMDB：TMDB 没有可播地址；为什么不整份用源站：源站简介常带站点广告、
 * 评分随手填、也没有剧照。两边各取所长。
 */
private fun VideoDetailData.withTmdbCopy(meta: TmdbMeta?): VideoDetailData {
    val m = meta ?: return this
    return copy(
        title = m.title.takeIf { it.isNotBlank() } ?: title,
        description = m.overview.takeIf { it.isNotBlank() } ?: description,
        year = m.year.takeIf { it.isNotBlank() } ?: year,
        rating = m.voteAverage
            .takeIf { it > 0.0 && m.voteCount >= 10 }
            ?.let { "%.1f".format(it) }
            ?: rating,
        category = category.takeIf { it.isNotBlank() && it != "影视" }
            ?: m.genres.firstOrNull().orEmpty(),
        // TMDB 的类型是标准分类，比源站的运营标签（「高清」「抢看」）更值得占位。
        tags = m.genres.ifEmpty { tags },
        posterUrl = m.posterUrl.takeIf { it.isNotBlank() } ?: posterUrl
    )
}
