package com.damon.mobilebox.ui.main

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.damon.mobilebox.ui.components.bouncyClickable
import com.damon.mobilebox.ui.components.HapticHelper
import com.damon.mobilebox.ui.components.HapticStrength
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.*
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import com.damon.mobilebox.ui.player.findActivity
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.damon.mobilebox.data.watch.PlaybackSettings
import com.damon.mobilebox.data.watch.WebDavConfig
import com.damon.mobilebox.ui.theme.ThemeManager
import com.damon.mobilebox.ui.theme.ThemePreference
import com.damon.mobilebox.ui.theme.ThemeColorMode
import com.damon.mobilebox.ui.theme.AppThemeState
import com.damon.mobilebox.ui.components.HomeBaseColor
import com.damon.mobilebox.ui.components.NavGlyph
import com.damon.mobilebox.ui.components.NavGlyphIcon
import com.damon.mobilebox.ui.components.ModernToastMessage
import com.damon.mobilebox.ui.components.CupertinoSwitch
import com.damon.mobilebox.ui.components.ColorPickerDialog
import com.damon.mobilebox.ui.components.StandardDialog
import com.damon.mobilebox.ui.components.WebDavSyncDialog
import com.damon.mobilebox.ui.components.StandardPullToRefreshBox
import com.damon.mobilebox.ui.components.ModernBackgroundContainer
import com.damon.mobilebox.ui.components.LocalParallaxAngles
import com.damon.mobilebox.ui.components.LocalParallaxEnabled
import com.damon.mobilebox.ui.components.rememberParallaxAngles
import com.damon.mobilebox.ui.components.animateItem
import com.damon.mobilebox.ui.components.horizontalScrollFadingEdge
import com.damon.mobilebox.ui.components.LiveStreamPreview
import com.damon.mobilebox.ui.components.BingWallpaperBackdrop
import com.damon.mobilebox.ui.components.BingWallpaperStore
import com.damon.mobilebox.ui.components.GlassControlButton
import com.damon.mobilebox.ui.components.ChannelLogo
import com.damon.mobilebox.ui.category.CategoryScreen
import com.damon.mobilebox.ui.category.SourceCategoryScreen
import com.damon.mobilebox.ui.category.TmdbCategoryScreen
import com.damon.mobilebox.ui.profile.ProfileScreen
import com.damon.mobilebox.ui.profile.WatchListType
import com.damon.mobilebox.ui.search.SearchScreen
import com.damon.mobilebox.ui.player.MobileVideoPlayer
import com.damon.mobilebox.ui.player.VideoDetailData
import com.damon.mobilebox.ui.components.TvBoxSubscriptionDialog
import com.damon.mobilebox.data.tvbox.TvBoxRepository
import com.damon.mobilebox.data.tvbox.EpgPrograms
import com.damon.mobilebox.data.tvbox.EpgSlot
import com.damon.mobilebox.data.tvbox.LiveChannel
import com.damon.mobilebox.data.tvbox.TvBoxSite
import com.damon.mobilebox.data.watch.WatchStore
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbRegionFilter

/** 直播的一次观看会话：首帧落地才开，换台 / 关闭播放时结算墙上时长。 */
private class LiveWatchSession {
    var recordId: String? = null
    var startRealtime: Long = 0L
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun AnimatedMainScreen(
    themeManager: ThemeManager,
    initialPage: Int = 0,
    onPageChanged: (Int) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onNavigateToDetail: (VideoDetailData) -> Unit = {},
    onNavigateToTmdbDetail: (TmdbMeta) -> Unit = {},
    onNavigateToTmdbSection: (String, String) -> Unit = { _, _ -> },
    onNavigateToPerson: (Int, String) -> Unit = { _, _ -> },
    onNavigateToSearch: () -> Unit = {},
    onNavigateToWatchList: (WatchListType) -> Unit = {}
) {
    val safeInitialPage = initialPage.coerceIn(0, 3)
    val pagerState = rememberPagerState(initialPage = safeInitialPage, pageCount = { 4 })
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // 首页滚动状态提升到这里（而不是留在 TmdbHomeContent 内部）：
    // 底部导航栏要靠它判断「现在是不是压在海报上」。顺带的好处是切 Tab 再回来，
    // 首页的滚动位置还在。
    val homeScrollState = rememberScrollState()
    val homeHeroHeightPx = with(LocalDensity.current) {
        (LocalConfiguration.current.screenHeightDp.dp * HERO_SCREEN_FRACTION)
            .coerceIn(480.dp, 780.dp)
            .toPx()
    }

    // 从详情页 / 观影列表返回时，home 会被 NavHost 重新组合，`rememberPagerState` 自带的
    // saveable 恢复并不总能命中，实测会落回第 0 页（首页）。这里以上层保存的 Tab 为准
    // 显式对齐一次，保证「在哪个 Tab 进详情，就回到哪个 Tab」。
    LaunchedEffect(Unit) {
        if (pagerState.currentPage != safeInitialPage) pagerState.scrollToPage(safeInitialPage)
    }
    // 反向同步：用户点底部导航切 Tab 时，把当前页写给上层保存。
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { onPageChanged(it) }
    }

    // 当前激活的 TVBox 站点状态 (从 TvBoxRepository 实时订阅与响应)
    val selectedSite by TvBoxRepository.selectedSite.collectAsState()
    var showSourceDialog by remember { mutableStateOf(false) }
    var showTmdbKeyDialog by remember { mutableStateOf(false) }
    var showTmdbKeyGuideDialog by remember { mutableStateOf(false) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var searchFocusTrigger by remember { mutableIntStateOf(0) }

    // 首页（第 1 页）现在是纯 TMDB 内容：轮播 / 榜单的加载与下拉刷新全部由
    // TmdbHomeContent 自己持有，这里不保存任何首页状态，也不再渲染顶部栏。
    // 详情页与点播播放统一走 NavHost 路由；此处不再保留沉浸式详情 / 独立播放页状态。
    // 旧的 PlayerDetailScreen + selectedMovieDetail / currentPlayingEpisode 死链已于 14:0x 清除，见 HANDOVER 8.43。

    // 全局自适应极简提示弹窗状态
    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        TvBoxRepository.initFromCache(context)
        // 客户端启动即后台拉取 Bing 壁纸并更新本地缓存（只有成功才替换）
        BingWallpaperStore.prefetch(context)
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000)
            toastMessage = null
        }
    }

    ModernBackgroundContainer {
        val mainConfig = LocalConfiguration.current
        val isMainLandscape = mainConfig.orientation == Configuration.ORIENTATION_LANDSCAPE

        Scaffold(
            containerColor = Color.Transparent,
                        bottomBar = {
                            if (!isMainLandscape) {
                                AnimatedBottomNavigationBar(
                                    selectedIndex = pagerState.currentPage,
                                    onTabSelected = { index ->
                                        if (index != pagerState.currentPage) {
                                            HapticHelper.selection()
                                        }
                                        coroutineScope.launch {
                                            // 直接定帧跳转，禁止水平滚动动画。
                                            // animateScrollToPage 会让 Pager 物理滚过中间所有页面：
                                            // 跨 Tab 点击时会串场闪过无关页面、两页同时露出一条竖向接缝，
                                            // 且 currentPage 沿途逐格变化导致底部胶囊“跑马灯”式跳变。
                                            // 本 Pager 已关闭用户滑动，底部导航语义下应为瞬时切换。
                                            pagerState.scrollToPage(index)
                                        }
                                    },
                                    // 首页的滚动状态由这里持有：底部导航栏要读它决定
                                    // 「透明压在海报上」还是「白底」。
                                    homeScrollState = homeScrollState,
                                    heroHeightPx = homeHeroHeightPx
                                )
                            }
                        }
                    ) { paddingValues ->
                        val bottomBarInset =
                            if (!isMainLandscape) paddingValues.calculateBottomPadding() else 0.dp
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = false,
                            // 保持底部 4 个主 Tab 常驻组合树：切到「我的 / 搜索 / 直播」再切回「主页」时，
                            // 首页滚动位置（homeScrollState 及各横滑行 LazyRow 状态）与已解码的海报位图 100% 保持，
                            // 绝不销毁重建或出现图片空白重刷。
                            beyondViewportPageCount = 3,
                            // 不再统一 padding(bottom)：首页必须铺到导航栏底下才有沉浸感
                            // （导航栏透明时透出的就是海报下方的模糊延续）。
                            // 其它页在下面的 else 分支里自己让出这段高度，观感与之前一致。
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            if (page == 0) {
                                // 首页纯 TMDB：沉浸式大图 + 正在热映 / 正在播出 / 高分佳作横滑。
                                // 不再有顶部栏（数据源名、搜索按钮），也不再混入采集源海报网格。
                                Box(modifier = Modifier.fillMaxSize()) {
                                    TmdbHomeContent(
                                        isActive = (pagerState.currentPage == 0 && !showSettingsScreen),
                                        onEntryClick = { meta -> onNavigateToTmdbDetail(meta) },
                                        scrollState = homeScrollState,
                                        bottomInset = bottomBarInset,
                                        onOpenSection = onNavigateToTmdbSection,
                                        onPersonClick = onNavigateToPerson,
                                        onOpenTmdbKeyDialog = { showTmdbKeyDialog = true }
                                    )
                                }
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(bottom = bottomBarInset)
                                ) {
                                    when (page) {
                                        1 -> Box(Modifier.fillMaxSize()) {
                                            SearchScreen(
                                                onMovieClick = { hit ->
                                                    TvBoxRepository.selectedDetail = hit.detail
                                                    onNavigateToDetail(hit.detail)
                                                },
                                                onTmdbClick = { meta ->
                                                    onNavigateToTmdbDetail(meta)
                                                },
                                                sharedTransitionScope = sharedTransitionScope,
                                                animatedVisibilityScope = animatedVisibilityScope,
                                                showBackButton = false,
                                                autoFocusTrigger = searchFocusTrigger,
                                                onConfigureSource = { showSourceDialog = true },
                                                onShowToast = { toastMessage = it }
                                            )
                                        }
                                        2 -> Box(Modifier.fillMaxSize().let { if (!isMainLandscape) it.statusBarsPadding() else it }) {
                                            LiveScreenContent(
                                                onConfigureSubscription = { showSourceDialog = true },
                                                onShowToast = { toastMessage = it }
                                            )
                                        }
                                        3 -> Box(Modifier.fillMaxSize()) {
                                            ProfileScreen(
                                                onOpenList = onNavigateToWatchList,
                                                onOpenSettings = { showSettingsScreen = true }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

        // 全屏设置页面（带顺滑的视差推进动效与状态栏沉浸）
        AnimatedVisibility(
            visible = showSettingsScreen,
            enter = slideInHorizontally(
                initialOffsetX = { (it * 0.32f).toInt() },
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(260)),
            exit = slideOutHorizontally(
                targetOffsetX = { (it * 0.32f).toInt() },
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeOut(tween(220))
        ) {
            BackHandler { showSettingsScreen = false }
            Box(Modifier.fillMaxSize()) {
                ModernSettingsScreen(
                    themeManager = themeManager,
                    selectedSite = selectedSite,
                    onOpenSourceDialog = { showSourceDialog = true },
                    onBack = { showSettingsScreen = false }
                )
            }
        }

        // 浮层极简提示框 (ModernToastMessage，遵循 Emil Kowalski Sonner 仿生弹簧与微景深)
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(160)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = slideOutVertically(
                targetOffsetY = { it / 3 },
                animationSpec = tween(160, easing = FastOutLinearInEasing)
            ) + fadeOut(tween(140)) + scaleOut(
                targetScale = 0.95f,
                animationSpec = tween(160)
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 76.dp)
        ) {
            toastMessage?.let { msg ->
                ModernToastMessage(message = msg)
            }
        }
    }

    // TVBox 真实订阅与源配置弹窗
    if (showSourceDialog) {
        TvBoxSubscriptionDialog(
            onDismiss = { showSourceDialog = false },
            onShowToast = { toastMessage = it }
        )
    }

    if (showTmdbKeyDialog) {
        val playPrefs by PlaybackSettings.prefsFlow.collectAsState()
        TmdbApiKeyConfigDialog(
            initialKey = playPrefs.customTmdbKey,
            hasBuiltInDefault = com.damon.mobilebox.data.tmdb.TmdbRepository.hasBuiltInKey(),
            onDismiss = { showTmdbKeyDialog = false },
            onOpenGuide = { showTmdbKeyGuideDialog = true },
            onSave = { newKey ->
                PlaybackSettings.setCustomTmdbKey(newKey)
                showTmdbKeyDialog = false
            }
        )
    }

    if (showTmdbKeyGuideDialog) {
        TmdbKeyGuideDialog(onDismiss = { showTmdbKeyGuideDialog = false })
    }
}

// -------------------------------------------------------------------------------------
// 4. 电视直播中心
// -------------------------------------------------------------------------------------
@Composable
fun LiveScreenContent(
    onConfigureSubscription: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val liveGroups by TvBoxRepository.liveGroups.collectAsState()
    val liveChannels by TvBoxRepository.liveChannels.collectAsState()

    var isRefreshing by remember { mutableStateOf(false) }

    // 默认选中的电视频道（优先选 CCTV-1 或首个可用频道）
    var selectedChannel by remember(liveChannels) {
        mutableStateOf(liveChannels.find { it.name.contains("CCTV-1") } ?: liveChannels.firstOrNull())
    }

    // 是否开启播放：唯一入口是中间的大播放按钮，选台不会触发播放
    var isPlayerActive by remember { mutableStateOf(false) }

    // 直播观看会话：频道名变化即换台，重建会话对象；关闭播放时由播放器所在 if 块移除来结算。
    // 直播没有「集数 / 播放进度」，只记墙上时长，供统计卡片里的直播时长使用。
    val activeChannelName = selectedChannel?.name.orEmpty()
    val liveSession = remember(activeChannelName) { LiveWatchSession() }

    val epgPrograms by TvBoxRepository.epgPrograms.collectAsState()
    // 模板就绪是异步的：作为查询触发条件之一，避免 initFromCache 完成前组合导致的漏查
    val epgTemplate by TvBoxRepository.epgTemplate.collectAsState()
    // 节目按时间推进，每分钟重算一次「正在播 / 稍后」，无需重新拉取 EPG
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowTick = System.currentTimeMillis()
        }
    }
    // 顶部当前选中的频道也触发一次节目单查询（列表可能尚未滚到它）
    LaunchedEffect(selectedChannel?.name, epgTemplate) {
        selectedChannel?.let { TvBoxRepository.ensureChannelEpg(it) }
    }

    // 频道分组：直接把 liveGroups 展开成「分组名 + 频道」，一行一组、组内横滑。
    // 不再设「全部」这一档 —— 分组本身就是全集，再铺一行「全部」等于把所有频道重复一遍。
    // 少数源只给平铺列表、不给分组，这时兜一行「全部频道」。
    val liveRows = remember(liveGroups, liveChannels) {
        val rows = liveGroups
            .map { it.groupName.ifBlank { "未分组" } to it.channels }
            .filter { it.second.isNotEmpty() }
        if (rows.isNotEmpty()) rows
        else if (liveChannels.isNotEmpty()) listOf("全部频道" to liveChannels)
        else emptyList()
    }

    StandardPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            coroutineScope.launch {
                isRefreshing = true
                val result = TvBoxRepository.refreshLiveStreams(context)
                isRefreshing = false
                if (result.isSuccess) {
                    onShowToast("已为您刷新最新电视直播列表")
                } else {
                    val ex = result.exceptionOrNull()
                    if (ex !is CancellationException && ex?.message?.contains("coroutine scope", ignoreCase = true) != true) {
                        onShowToast("刷新直播失败: ${ex?.message}")
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        if (liveChannels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "暂无电视频道直播源",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "可下拉刷新重新抓取，或在 TVBox 订阅中配置直播源",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onConfigureSubscription,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = "配置订阅源")
                    }
                }
            }
        } else {
            // 渐隐终点色：drawWithContent 的 lambda 不是 composable，主题色得先取出来。
            val pageBg = MaterialTheme.colorScheme.background
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isLandscape) Color.Black else pageBg)
                    // ---- 底部渐隐：与首页 / 分类页同一套「化开」----
                    // 导航栏没有托底面板，图标直接浮在页面上；频道行滚到底部时如果不淡进底色，
                    // 最后一行台标会在图标上方被切出一条硬边。横屏是满屏播放器，不叠这一层。
                    // 画在内容之上而不是下层，所以必须走 drawWithContent。
                    .drawWithContent {
                        drawContent()
                        if (!isLandscape) {
                            val h = size.height.coerceAtLeast(1f)
                            val from = ((h - LIVE_FADE_HEIGHT.toPx()) / h).coerceIn(0f, 1f)
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    from to Color.Transparent,
                                    1f to pageBg
                                )
                            )
                        }
                    }
            ) {
                // 1. 顶部播放框 (竖屏为 16:9 黑色圆角卡片；横屏为 100% 满屏影院直播，同一个 MobileVideoPlayer 节点不被销毁)
                Box(
                    modifier = if (isLandscape) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0F0F0F))
                    }
                ) {
                    // 静音模糊实时预览：进入页面 / 换台即预拉当前频道。
                    // 声明在正式播放器之前（下层），点击播放后正式画面立即盖上来，
                    // 不会出现「点了按钮还被模糊层挡 400ms」的迟滞感。
                    LiveBlurPreview(
                        visible = !isPlayerActive,
                        streamUrl = selectedChannel?.url,
                        modifier = Modifier.fillMaxSize()
                    )

                    // 上层：只有点击大播放按钮才挂载正式播放器
                    if (isPlayerActive && selectedChannel != null) {
                        // 换台（key 变化）或关闭播放（整个 if 块被移除）都会走到 onDispose，
                        // 把这一段观看时长补进历史；首帧没出来就不会有 recordId，不记失败会话。
                        DisposableEffect(activeChannelName) {
                            onDispose {
                                val id = liveSession.recordId
                                val start = liveSession.startRealtime
                                if (id != null && start > 0L) {
                                    WatchStore.finishSession(
                                        id,
                                        SystemClock.elapsedRealtime() - start,
                                        0L,
                                        0L
                                    )
                                }
                                liveSession.recordId = null
                                liveSession.startRealtime = 0L
                            }
                        }
                        MobileVideoPlayer(
                            streamUrl = selectedChannel!!.url,
                            title = selectedChannel!!.name,
                            modifier = Modifier.fillMaxSize(),
                            isLive = true,
                            // 同一频道的其余线路：起播超时 / 卡顿超时 / 报错时自动切换
                            liveStreamUrls = selectedChannel!!.urls,
                            channelGroups = liveGroups,
                            currentChannel = selectedChannel,
                            onSelectChannel = { channel ->
                                selectedChannel = channel
                            },
                            onFirstFrameRendered = {
                                if (liveSession.recordId == null) {
                                    liveSession.recordId = WatchStore.recordPlayback(
                                        videoId = "live_$activeChannelName",
                                        title = activeChannelName.ifBlank { "电视直播" },
                                        posterUrl = selectedChannel?.logo.orEmpty(),
                                        episodeId = 0,
                                        episodeName = "直播",
                                        sourceName = "电视直播",
                                        isSeries = false,
                                        isLive = true
                                    )
                                    liveSession.startRealtime = SystemClock.elapsedRealtime()
                                }
                            },
                            onBackClick = {
                                if (isLandscape) {
                                    findActivity(context)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    isPlayerActive = false
                                }
                            }
                        )
                    }

                    // 预览态覆盖信息（播放态交给播放器自己的控制层）
                    if (!isPlayerActive) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // 毛玻璃蒙版：明显加深让预览层更「实」，再叠一层极淡主题蓝，
                            // 避免大半径模糊把画面洗成灰白半透明
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0B1220).copy(alpha = 0.38f))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF1E88E5).copy(alpha = 0.08f))
                            )
                            // 内嵌 LIVE 胶囊徽章 (内嵌于播放器内部留足 16dp 呼吸边距，杜绝切角贴片感)
                            Surface(
                                color = Color(0xFFE50914),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(22.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(Color.White, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "LIVE",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            // 播放按钮独立居中：与播放器控制层的暂停按钮共用同一中心点。
                            // 旧实现把按钮和文字放在同一个居中 Column 里，按钮被下方文字顶偏了。
                            GlassControlButton(
                                onClick = {
                                    if (selectedChannel != null) {
                                        isPlayerActive = true
                                    } else {
                                        onShowToast("暂无可用电视频道")
                                    }
                                },
                                icon = Icons.Default.PlayArrow,
                                contentDescription = "播放",
                                modifier = Modifier.align(Alignment.Center)
                            )

                            // 标题与节目信息下移到按钮下方：用 offset 平移，不参与按钮的居中计算
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset(y = 72.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "正在直播: ${selectedChannel?.name ?: "CCTV-1 综合 4K"}",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                val headerEpg = remember(epgPrograms, selectedChannel, nowTick) {
                                    selectedChannel?.let { EpgPrograms.lookup(epgPrograms, it, nowTick) }
                                }
                                if (headerEpg != null) {
                                    Text(
                                        text = EpgPrograms.formatHeader(headerEpg),
                                        color = Color(0xFF42A5F5),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. 频道分类：与分类页同一套版式 —— 一行一个分组，组内横向滑频道卡。
                //    播放器那一段一行没动，分类与频道列表只是接在它下面。
                if (!isLandscape) {
                    LiveChannelRows(
                        rows = liveRows,
                        selectedChannel = selectedChannel,
                        isPlayerActive = isPlayerActive,
                        epgPrograms = epgPrograms,
                        epgTemplate = epgTemplate,
                        nowTick = nowTick,
                        onChannelClick = { selectedChannel = it }
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------
// 4.1 频道分组列表（直播页下半屏，版式与分类页同一套）
// -------------------------------------------------------------------------------------

/**
 * 一行一个频道分组：行标题 = 分组名，行内横向滑动台标卡。
 *
 * **为什么不是「分类胶囊 + 一个纵向列表」**：找台的路径是「先定位分类（央视/卫视/地方），
 * 再在这一类里横扫」，横滑比逐行纵向扫更快；而且和首页 / 分类页的手感统一，
 * 三个页面用的是同一组边距（20dp）与间距（12dp）。
 *
 * 播放器那一段不在这个函数里，也没有被改动 —— 它仍然是 `LiveScreenContent` 顶部的
 * 16:9 圆角卡片，选台只切换它的预览源。
 */
@Composable
private fun LiveChannelRows(
    rows: List<Pair<String, List<LiveChannel>>>,
    selectedChannel: LiveChannel?,
    isPlayerActive: Boolean,
    epgPrograms: Map<String, List<EpgSlot>>,
    epgTemplate: String?,
    nowTick: Long,
    onChannelClick: (LiveChannel) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // 底部留白必须 ≥ 渐隐高度：否则最后一行永远停在渐变里，频道名和节目名
        // 会淡到几乎看不见（00:44 截图「地方卫视」那行）。留够之后向上滚一屏
        // 就能把任意一行完整推到渐隐之上。渐隐本身是首页 / 分类页同一套，不动。
        contentPadding = PaddingValues(top = 2.dp, bottom = LIVE_FADE_HEIGHT + 16.dp)
    ) {
        items(count = rows.size) { rowIndex ->
            val (groupName, channels) = rows[rowIndex]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
            ) {
                Text(
                    text = groupName,
                    color = scheme.onBackground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        count = channels.size,
                        // 同一分组里偶尔会有同名频道（不同清晰度 / 备用线路），
                        // 只用名字做 key 会撞车，索引一起带上。
                        key = { i -> "$groupName#$i#${channels[i].name}" }
                    ) { i ->
                        val channel = channels[i]
                        // 只查询真正可见的频道，结果由 Repository 按「频道 + 日期」去重缓存
                        LaunchedEffect(channel.name, epgTemplate) {
                            TvBoxRepository.ensureChannelEpg(channel)
                        }
                        // 判定当前台必须用「分组 + 频道名」，不能用 url：
                        // 直播源里不同频道共用同一条主线路很常见（CGTN 法语 / 西语 / 阿语三台
                        // 的主线路完全一致，只有备用线路不同），按 url 比对会一次点亮三行。
                        val isCurrent = selectedChannel?.let {
                            it.name == channel.name && it.group == channel.group
                        } == true
                        val epg = remember(epgPrograms, channel, nowTick) {
                            EpgPrograms.lookup(epgPrograms, channel, nowTick)
                        }
                        LiveChannelCard(
                            channel = channel,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && isPlayerActive,
                            // 卡片只有 112dp 宽，塞不下「正在播: X | 稍后: Y」整串，
                            // 只取当前节目名；当前档还没解析出来时退回下一档。
                            epgText = epg?.current?.title ?: epg?.next?.title,
                            onClick = { onChannelClick(channel) }
                        )
                    }
                }
            }
        }
    }
}

/** 单个频道卡：尺寸 / 比例 / 圆角 / 标题字号与分类页 `SourcePoster` 逐项对齐。 */
@Composable
private fun LiveChannelCard(
    channel: LiveChannel,
    isCurrent: Boolean,
    isPlaying: Boolean,
    epgText: String?,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val logoShape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(112.dp)
            .clip(RoundedCornerShape(12.dp))
            .bouncyClickable(scaleDown = 0.94f) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(logoShape)
                .background(scheme.onSurface.copy(alpha = 0.06f))
                .border(
                    width = if (isCurrent) 2.dp else 0.5.dp,
                    color = if (isCurrent) scheme.primary
                    else scheme.outlineVariant.copy(alpha = 0.35f),
                    shape = logoShape
                )
        ) {
            // 有台标用台标，没有 / 加载失败用占位图（占位垫底，不露灰板）
            ChannelLogo(
                url = channel.logo,
                name = channel.name,
                modifier = Modifier.fillMaxSize()
            )
            if (isPlaying) {
                Surface(
                    color = Color(0xFF1E88E5),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "播放中",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = channel.name,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = if (isCurrent) scheme.primary else scheme.onBackground.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!epgText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = epgText,
                fontSize = 11.sp,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// -------------------------------------------------------------------------------------
// 5. 设置页面与主题模式切换 (集成 TVBox 订阅、ThemeManager、HSV 色盘与 DataStore 持久化)
// -------------------------------------------------------------------------------------
@Composable
fun ModernSettingsScreen(
    themeManager: ThemeManager,
    selectedSite: TvBoxSite?,
    onOpenSourceDialog: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val themeState by themeManager.appThemeStateFlow.collectAsState()
    // 播放行为开关：共享 StateFlow，切 Tab 不会先渲染一帧默认值
    val playPrefs by PlaybackSettings.prefsFlow.collectAsState()
    // WebDAV 配置：共享 StateFlow，切 Tab 不会先渲染一帧空配置
    val webDavState by WebDavConfig.stateFlow.collectAsState()
    val currentTheme = themeState.themePreference
    val selectedWarehouse by TvBoxRepository.selectedWarehouse.collectAsState()
    val savedSubscriptionUrl by TvBoxRepository.savedSubscriptionUrl.collectAsState()
    val hapticPrefs by HapticHelper.prefsFlow.collectAsState()
    var showHapticDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showTmdbLangDialog by remember { mutableStateOf(false) }
    var showTmdbKeyDialog by remember { mutableStateOf(false) }
    var showTmdbKeyGuideDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showWebDavDialog by remember { mutableStateOf(false) }

    val view = LocalView.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val pageBackgroundColor = if (isLight) Color(0xFFF2F2F7) else MaterialTheme.colorScheme.background

    DisposableEffect(isLight) {
        val window = (view.context as? Activity)?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        val prev = insetsController?.isAppearanceLightStatusBars ?: true
        insetsController?.isAppearanceLightStatusBars = isLight
        onDispose {
            insetsController?.isAppearanceLightStatusBars = prev
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackgroundColor)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = statusBarTop + 62.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
        // 数据源订阅管理分组
        item {
            SettingSectionHeader("影视数据源")
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingRowItem(
                        icon = Icons.Default.Storage,
                        title = "TVBox 订阅与站源配置",
                        subtitle = when {
                            selectedWarehouse != null && selectedSite != null ->
                                "多仓: ${selectedWarehouse!!.name} · 站点: ${selectedSite.name}"
                            selectedSite != null ->
                                "当前激活: ${selectedSite.name} · 点击配置订阅或切换"
                            savedSubscriptionUrl.isNotBlank() ->
                                "已配置订阅 · 点击切换站源"
                            else ->
                                "暂未添加 TVBox 订阅 · 点击配置"
                        },
                        onClick = onOpenSourceDialog
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    val tmdbLang = playPrefs.tmdbLanguage
                    val resolvedLangLabel = remember(tmdbLang) { tmdbLang.resolve().label }
                    SettingRowItem(
                        icon = Icons.Default.Language,
                        title = "TMDB 数据来源语言",
                        subtitle = if (tmdbLang == TmdbRegionFilter.FOLLOW) {
                            "跟随系统语言 (当前: $resolvedLangLabel)"
                        } else {
                            "当前: ${tmdbLang.settingsTitle}"
                        },
                        onClick = { showTmdbLangDialog = true }
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    val customTmdbKey = playPrefs.customTmdbKey
                    val hasBuiltInKey = remember { com.damon.mobilebox.data.tmdb.TmdbRepository.hasBuiltInKey() }
                    val maskedCustomKey = remember(customTmdbKey) {
                        val trimmed = customTmdbKey.trim()
                        when {
                            trimmed.isEmpty() -> ""
                            trimmed.length <= 8 -> "${trimmed.take(2)}***${trimmed.takeLast(2)}"
                            else -> "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTmdbKeyDialog = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingLeadingIcon(Icons.Default.Key)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TMDB API 密钥配置",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = when {
                                    customTmdbKey.isNotBlank() ->
                                        "当前: 优先使用自定义 Key ($maskedCustomKey)"
                                    hasBuiltInKey ->
                                        "未填写 · 当前使用内置默认 Key"
                                    else ->
                                        "未配置 · 点击填入自定义 TMDB Key"
                                },
                                color = if (customTmdbKey.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showTmdbKeyGuideDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HelpOutline,
                                    contentDescription = "如何获取 TMDB Key",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "如何获取",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 主题个性化分组
        item {
            SettingSectionHeader("外观与主题")
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // 1. 深浅色模式切换
                    SettingRowItem(
                        icon = Icons.Default.DarkMode,
                        title = "深浅色主题模式",
                        subtitle = "当前: ${currentTheme.title}",
                        onClick = { showThemeDialog = true }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(vertical = 12.dp))

                    // 2. 主题色与色盘选择入口
                    SettingRowItem(
                        icon = Icons.Default.ColorLens,
                        title = "应用主题色",
                        subtitle = if (themeState.colorMode == ThemeColorMode.CUSTOM) {
                            val hex = String.format("#%06X", 0xFFFFFF and themeState.customColorInt)
                            "自定义 ($hex)"
                        } else {
                            themeState.colorMode.title
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onClick = { showColorDialog = true }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(vertical = 12.dp))

                    // 3. 陀螺仪 3D 视差海报开关
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingLeadingIcon(Icons.Default.ScreenRotation)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "陀螺仪 3D 视差海报",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (themeState.parallaxEnabled) "已开启手持 3D 悬浮与动态流光" else "已关闭硬件传感器视差",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        CupertinoSwitch(
                            checked = themeState.parallaxEnabled,
                            onCheckedChange = { isChecked ->
                                coroutineScope.launch {
                                    themeManager.saveParallaxEnabled(isChecked)
                                }
                            }
                        )
                    }
                }
            }
        }

        // 播放行为（画中画 / 后台播放）
        item {
            SettingSectionHeader("播放设置")
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // 解码内核固定为 Media3 ExoPlayer，不是可配置项，故不在设置页占位。
                    // 双核 IJK / MPV 属 Step 3.1，用户已明确跳过。

                    // 画中画：关掉后按 Home 不再缩成小窗，是否继续出声交给「后台播放」开关
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingLeadingIcon(Icons.Default.PictureInPictureAlt)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "画中画小窗",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (playPrefs.pipEnabled) "已开启 · 按 Home 自动缩成悬浮小窗继续播放"
                                else "已关闭 · 按 Home 直接退到后台",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        CupertinoSwitch(
                            checked = playPrefs.pipEnabled,
                            onCheckedChange = { PlaybackSettings.setPipEnabled(it) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(vertical = 12.dp))

                    // 后台播放：关 = 切后台暂停、回前台恢复；开 = 不干预，锁屏继续出声
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingLeadingIcon(Icons.Default.Headphones)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "后台播放",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (playPrefs.backgroundPlayEnabled) "已开启 · 切后台或锁屏继续播放声音"
                                else "已关闭 · 切后台自动暂停，返回后继续",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        CupertinoSwitch(
                            checked = playPrefs.backgroundPlayEnabled,
                            onCheckedChange = { PlaybackSettings.setBackgroundPlayEnabled(it) }
                        )
                    }
                }
            }
        }

        // 交互与触觉微反馈设置（默认关闭，支持跟随系统与自定义强度档位）
        item {
            SettingSectionHeader("交互与触觉")
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // 1. 触觉反馈总开关
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingLeadingIcon(Icons.Default.Vibration)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "触觉震动反馈",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (hapticPrefs.enabled) "已开启 · 导航切换、收藏追剧与关键操作提供微震触感"
                                else "已关闭 · 无震动触感（默认）",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        CupertinoSwitch(
                            checked = hapticPrefs.enabled,
                            onCheckedChange = { isChecked ->
                                HapticHelper.setEnabled(isChecked)
                            }
                        )
                    }

                    if (hapticPrefs.enabled) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        // 2. 震动强度与档位（跟随系统 / 轻微 / 中等 / 较强）
                        SettingRowItem(
                            icon = Icons.Default.Tune,
                            title = "震动强度档位",
                            subtitle = "${hapticPrefs.strength.title} · ${hapticPrefs.strength.subtitle}",
                            onClick = { showHapticDialog = true }
                        )
                    }
                }
            }
        }

        // 云端同步（WebDAV）
        item {
            SettingSectionHeader("云端同步")
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingRowItem(
                        icon = Icons.Default.Cloud,
                        title = "WebDAV 云端同步",
                        subtitle = if (webDavState.isConfigured) {
                            "已配置 · ${webDavState.baseUrl.trim().trimEnd('/')}"
                        } else {
                            "未配置 · 点击填写服务地址与应用密码"
                        },
                        onClick = { showWebDavDialog = true }
                    )
                }
            }
        }

        // 系统信息
        item {
            SettingSectionHeader("系统关于")
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingRowItem(
                        icon = Icons.Default.Info,
                        title = "关于 MobileBox",
                        subtitle = null, // 移除版本号副标题，保持绝对清爽
                        onClick = { showAboutDialog = true }
                    )
                }
            }
        }
        }

        // 顶部悬浮毛玻璃标题栏：全屏沉浸，设置列表在下方滑动透穿，状态栏区域受到良好保护
        Surface(
            color = pageBackgroundColor.copy(alpha = 0.94f),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBarTop)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "返回",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    } else {
                        Spacer(modifier = Modifier.width(16.dp))
                    }
                    Text(
                        text = "设置",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                )
            }
        }
    }

    // 触觉反馈强度选择对话框（支持即时试震体验）
    if (showHapticDialog) {
        StandardDialog(onDismissRequest = { showHapticDialog = false }) {
            Text(
                "触觉震动强度",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Column(modifier = Modifier.padding(top = 8.dp)) {
                HapticStrength.entries.forEach { st ->
                    val selected = (st == hapticPrefs.strength)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                HapticHelper.setStrength(st)
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = st.title,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = st.subtitle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.align(Alignment.End)) {
                TextButton(onClick = { showHapticDialog = false }) {
                    Text("完成", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    // 主题模式单选对话框 (完全按照用户提供代码规范)
    if (showThemeDialog) {
        StandardDialog(onDismissRequest = { showThemeDialog = false }) {
            Text(
                "选择主题",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Column {
                    ThemePreference.entries.forEach { themeOpt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    coroutineScope.launch { themeManager.saveThemePreference(themeOpt) }
                                    showThemeDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (themeOpt == currentTheme),
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = themeOpt.title,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            Row(modifier = Modifier.align(Alignment.End)) {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("取消", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    // 主题色选择与 HSV 色盘弹窗
    if (showColorDialog) {
        ColorPickerDialog(
            initialColor = Color(themeState.customColorInt),
            initialMode = themeState.colorMode,
            onDismiss = { showColorDialog = false },
            onSave = { mode, colorInt ->
                coroutineScope.launch {
                    themeManager.saveColorMode(mode, colorInt)
                }
                showColorDialog = false
            }
        )
    }

    // 独立的“关于 MobileBox”信息展示弹窗
    if (showAboutDialog) {
        AboutAppDialog(onDismiss = { showAboutDialog = false })
    }

    // WebDAV 云端同步：配置与上传 / 下载 / 双向同步
    if (showWebDavDialog) {
        WebDavSyncDialog(onDismiss = { showWebDavDialog = false })
    }

    // TMDB 首页数据来源语言选择对话框
    if (showTmdbLangDialog) {
        StandardDialog(onDismissRequest = { showTmdbLangDialog = false }) {
            Text(
                text = "TMDB 数据来源语言",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Column {
                TmdbRegionFilter.entries.forEach { langOpt ->
                    val selected = langOpt == playPrefs.tmdbLanguage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                PlaybackSettings.setTmdbLanguage(langOpt)
                                showTmdbLangDialog = false
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (langOpt == TmdbRegionFilter.FOLLOW) {
                                "${langOpt.settingsTitle} (${langOpt.resolve().label})"
                            } else {
                                langOpt.settingsTitle
                            },
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Row(modifier = Modifier.align(Alignment.End)) {
                TextButton(onClick = { showTmdbLangDialog = false }) {
                    Text("取消", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    // TMDB API Key 自定义配置对话框（优先使用用户填入的 Key，未填时回退到编译期默认 Key）
    if (showTmdbKeyDialog) {
        TmdbApiKeyConfigDialog(
            initialKey = playPrefs.customTmdbKey,
            hasBuiltInDefault = com.damon.mobilebox.data.tmdb.TmdbRepository.hasBuiltInKey(),
            onDismiss = { showTmdbKeyDialog = false },
            onOpenGuide = { showTmdbKeyGuideDialog = true },
            onSave = { newKey ->
                PlaybackSettings.setCustomTmdbKey(newKey)
                showTmdbKeyDialog = false
            }
        )
    }

    // 为什么要配置 TMDB Key & 如何获取 Key 说明与官网跳转弹窗
    if (showTmdbKeyGuideDialog) {
        TmdbKeyGuideDialog(
            onDismiss = { showTmdbKeyGuideDialog = false }
        )
    }
}

/**
 * 设置项左侧图标的统一容器：固定 24dp 占位、22dp 绘制、统一 primary 着色。
 * Material 各图标内部留白不同，用统一容器保证每行文字起始位置与图标视觉尺寸一致。
 */
@Composable
private fun SettingLeadingIcon(imageVector: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun SettingSectionHeader(title: String) {
    // 分组标题此前为 14.sp，反而小于列表项标题的 15.sp，层级是倒挂的，
    // 因此提升到 16.sp Bold 并使用最高对比度的 onSurface，拉开区块层级。
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = title,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.2.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
    )
}

@Composable
fun SettingRowItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingLeadingIcon(icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrEmpty()) {
                Text(text = subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * 独立的关于信息展示弹窗 (AboutAppDialog)
 * 采用 Material 3 标准弹窗规范，结构化展示版本、开发者、邮箱与开源项目地址
 */
@Composable
fun AboutAppDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current

    StandardDialog(onDismissRequest = onDismiss) {
        Text(
            "关于 MobileBox",
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
                // 1. 版本号
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "版本",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.width(68.dp)
                    )
                    Text(
                        text = "v1.0.0",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }

                // 2. 开发者
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "开发者",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.width(68.dp)
                    )
                    Text(
                        text = "Damon",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 3. 邮箱 (可点击调用系统邮箱应用)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            try {
                                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:353154869@qq.com")
                                }
                                context.startActivity(emailIntent)
                            } catch (e: Exception) {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "message/rfc822"
                                    putExtra(Intent.EXTRA_EMAIL, arrayOf("353154869@qq.com"))
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "选择邮件客户端"))
                            }
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "联系邮箱",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.width(68.dp)
                    )
                    Text(
                        text = "353154869@qq.com",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = "发送邮件",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // 4. GitHub 项目地址 (可点击调用浏览器跳转)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            try {
                                val browserIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/353154/MobileBox")
                                )
                                context.startActivity(browserIntent)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "项目地址",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.width(68.dp)
                    )
                    Text(
                        text = "GitHub / MobileBox",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = "访问 GitHub",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        // TMDB 条款硬性要求：使用了 API 就必须展示这句声明，且不得暗示官方背书。
        Text(
            text = "This product uses the TMDB API but is not endorsed or certified by TMDB.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
        Row(modifier = Modifier.align(Alignment.End)) {
            TextButton(onClick = onDismiss) {
                Text("确定", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * TMDB API 密钥配置弹窗：
 * 优先使用用户填入的 Key（同时兼容 v3 32位 API Key 与 v4 `eyJ...` 读访问令牌），
 * 未填写时自动回退到编译期配置的默认 Key。
 */
@Composable
fun TmdbApiKeyConfigDialog(
    initialKey: String,
    hasBuiltInDefault: Boolean,
    onDismiss: () -> Unit,
    onOpenGuide: () -> Unit,
    onSave: (String) -> Unit
) {
    var inputKey by remember(initialKey) { mutableStateOf(initialKey) }

    StandardDialog(onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "配置 TMDB API Key",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            TextButton(
                onClick = onOpenGuide,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "为什么配置 & 如何获取",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Text(
            text = if (hasBuiltInDefault) {
                "优先使用您在下方填入的专属密钥；留空保存则自动回退使用应用内置的默认 Key。"
            } else {
                "请填入您的 TMDB API 密钥（支持 32 位 v3 API Key 或 eyJ 开头的 v4 读访问令牌）。"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )

        OutlinedTextField(
            value = inputKey,
            onValueChange = { inputKey = it },
            label = { Text("TMDB API Key 或 v4 Read Access Token") },
            placeholder = {
                Text(
                    text = if (hasBuiltInDefault) "留空则使用内置默认 Key" else "粘贴 32 位 API Key 或 eyJ... 令牌",
                    fontSize = 13.sp
                )
            },
            singleLine = false,
            maxLines = 4,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                if (inputKey.isNotEmpty()) {
                    IconButton(onClick = { inputKey = "" }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "清空",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (initialKey.isNotBlank() || inputKey.isNotBlank()) {
                TextButton(
                    onClick = {
                        inputKey = ""
                        onSave("")
                    }
                ) {
                    Text(
                        text = if (hasBuiltInDefault) "恢复默认 Key" else "清空密钥",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Button(
                    onClick = { onSave(inputKey.trim()) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("保存", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * 「为什么要配置 TMDB Key & 怎么去获取 Key」说明弹窗，并提供一键跳转 TMDB 官网 API 申请页。
 */
@Composable
fun TmdbKeyGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tmdbApiUrl = "https://www.themoviedb.org/settings/api"

    StandardDialog(onDismissRequest = onDismiss) {
        Text(
            text = "关于 TMDB API Key",
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "1. 为什么要配置自己的 TMDB Key？",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "• 独享高速额度：TMDB 官方对单个 Key 限制约 40～50 次/秒。多人共用内置 Key 容易触发限流（HTTP 429）或被官方风控封禁，配置个人 Key 可彻底避免海报刮削与搜索卡顿。\n" +
                            "• 合规与安全：按照 TMDB 开发者条款，每位用户使用自己名下免费申请的 Key 最安全稳定。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "2. 怎么免费获取 TMDB Key？（仅需 1 分钟）",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "① 点击下方「前往 TMDB 官网获取 Key」按钮，注册并登录 TMDB 免费账号（需验证邮箱）。\n" +
                            "② 在 API 设置页面点击申请，类型选择「Developer（开发者）」，同意条款。\n" +
                            "③ 表单中应用名称可填「MobileBox」，应用 URL 可填「https://github.com」，简介随便填一句“个人观影使用”即可秒批。\n" +
                            "④ 申请成功后，复制页面上的「API 密钥 (v3 auth)」或「API 读访问令牌 (v4 Read Access Token)」，粘贴回本应用保存即可。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) {
                Text("我知道了", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(tmdbApiUrl))
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("前往 TMDB 官网获取 Key", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// -------------------------------------------------------------------------------------
// 6. 底部导航栏（悬浮玻璃板：圆角矩形浮在页面之上，不再铺满屏宽到底）
// -------------------------------------------------------------------------------------
/** 玻璃板高度（不含底部安全区）。 */
private val NavBarHeight = 62.dp

/**
 * 直播页底部的渐隐高度。与首页、分类页取同一个 110dp —— 三个页面的列表
 * 在导航栏图标上方「化开」的深浅必须一致，否则切 Tab 会看到三种不同的收尾。
 */
private val LIVE_FADE_HEIGHT = 110.dp

/**
 * 分类页用哪个实现。
 *
 * `0` = 采集源版（默认）：左上角是可切换的当前数据源，行 = 源里真实的一级分类，
 *       行内横滑海报，版式与首页第二屏以下同一套（`SourceCategoryScreen`）
 * `1` = TMDB 版：行 = 电影 / 剧集类型（`TmdbCategoryScreen`）
 * `2` = 旧版：站点 + 一级分类双列网格（`CategoryScreen`，代码整份保留）
 */
private const val CategoryVariant = 0

/**
 * 是否绘制玻璃面板（填充 + 折射 + 外缘高光）。
 *
 * **当前为 false：导航栏只有图标和文字，没有托底圆角矩形。**（用户 23:36 确认这样最好看）
 *
 * 为什么做成开关而不是删掉：这块圆的实现是对的（先 clip 再画、折射用竖直渐变），
 * 只是半透明面板在浅色页面上会近白、在深色海报上又近底色，两页观感对不上 ——
 * 面板本身成了「多余的色块」。留着开关，以后想要托底直接翻 true。
 */
private const val NavBarGlassPanel = false
/** 玻璃板与屏幕左右边的留白：留白 + 圆角才读得出「悬浮」。 */
internal val NavBarSideMargin = 16.dp
/** 玻璃板与底部安全区之间的留白。 */
internal val NavBarBottomGap = 10.dp
private val NavBarCorner = 28.dp
private val NavBarShape = RoundedCornerShape(NavBarCorner)

@Composable
fun AnimatedBottomNavigationBar(
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    /** 首页滚动状态；非首页传 null，导航栏按主题底色渲染。 */
    homeScrollState: ScrollState? = null,
    /** 首页海报高度（px），用来换算「滚过多少就该从透明变成实底」。 */
    heroHeightPx: Float = 0f
) {
    val tabs = remember {
        listOf(
            "主页" to NavGlyph.Home,
            "搜索" to NavGlyph.Search,
            "直播" to NavGlyph.Live,
            "我的" to NavGlyph.Profile
        )
    }

    // 刚进首页时海报铺到屏幕底部，此时玻璃板要用深色（白字），滚过遮罩半程后再换成
    // 浅色玻璃（深字）。二值判断 + 颜色动画，不做逐帧插值：每滚一帧读 scrollState
    // 会让整个导航栏每帧重组。
    val immersive by remember(homeScrollState, selectedIndex, heroHeightPx) {
        derivedStateOf {
            homeScrollState != null &&
                selectedIndex == 0 &&
                heroHeightPx > 0f &&
                homeScrollState.value < heroHeightPx * VEIL_FRACTION * 0.5f
        }
    }

    val scheme = MaterialTheme.colorScheme
    val lightSurface = scheme.surface.luminance() > 0.5f

    // 玻璃基色。**压得很低**：液态玻璃要能看见背后，0.7 以上就退化成一块实底塑料。
    // 压在暗海报上还可以更低（0.22）：背后内容是「已渐隐到底色」的平面，不需要面板挡。
    val panelTint by animateColorAsState(
        targetValue = if (immersive) HomeBaseColor.copy(alpha = 0.22f)
        else scheme.surface.copy(alpha = 0.38f),
        animationSpec = tween(320),
        label = "navGlassPanel"
    )
    // 折射/高光的强度：暗态压在海报上时收一点，浅底上给足，否则边界糊在背景里。
    val rimAlpha by animateFloatAsState(
        targetValue = if (immersive) 0.34f else if (lightSurface) 0.62f else 0.30f,
        animationSpec = tween(320),
        label = "navGlassRim"
    )

    val primary = scheme.primary
    val idleTint = scheme.onSurfaceVariant.copy(alpha = 0.92f)
    // 实心图标的挖空色（电视机的播放三角）= 面板实际可见色。
    val knockout by animateColorAsState(
        targetValue = if (immersive) HomeBaseColor else scheme.surface,
        animationSpec = tween(320),
        label = "navKnockout"
    )

    // 悬浮定位：左右留边 + 底部让出系统手势条再留一点空隙，面板才「浮」起来。
    // 这段内边距会算进 Scaffold 的 bottomBar 高度，因此各页 contentPadding 自动跟着变。
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = NavBarSideMargin,
                end = NavBarSideMargin,
                bottom = navBottomInset + NavBarBottomGap
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(NavBarHeight)
                // **先裁成圆角矩形，再画所有像素**。顺序是关键：
                // 上一版是 shadow → drawWithCache → clip，绘制发生在裁切之前，
                // 整行宽度的绘制区域（含 18dp 阴影图层）会盖在页面之上 ——
                // 分类页截图里「铺满屏宽的白色层」就是这块。裁切前置后，任何一笔
                // 都不可能超出这块圆角矩形，问题在结构上被消掉，不靠调参。
                .clip(NavBarShape)
                .drawBehind {
                    if (!NavBarGlassPanel) return@drawBehind
                    val cornerPx = NavBarCorner.toPx()
                    val hairPx = 1.dp.toPx()
                    val refrPx = 9.dp.toPx()
                    val w = size.width
                    val h = size.height

                    // 上淡下实：玻璃有厚度，光穿下来会衰减。三档之间的幅度压得很小，
                    // 否则半透明面板会在中间那道停靠点上透出一条横向色阶。
                    val fill = Brush.verticalGradient(
                        0f to panelTint.copy(alpha = panelTint.alpha * 0.62f),
                        0.46f to panelTint.copy(alpha = panelTint.alpha * 0.92f),
                        1f to panelTint.copy(
                            alpha = (panelTint.alpha * 1.12f).coerceAtMost(1f)
                        )
                    )
                    // 边缘光：左上最亮、右下最弱 —— 光源固定在上方，与 iOS 液态玻璃一致。
                    val rim = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = rimAlpha),
                            Color.White.copy(alpha = rimAlpha * 0.22f),
                            Color.White.copy(alpha = rimAlpha * 0.04f),
                            Color.White.copy(alpha = rimAlpha * 0.42f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                    // 折射带：贴着上沿的一条白光，向下快速消失，模拟「光从玻璃上边缘折进来」。
                    // 纯白等宽描边是一圈发光的塑料边，竖直渐变才像折射。
                    val refraction = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = rimAlpha * 0.30f),
                        0.22f to Color.White.copy(alpha = rimAlpha * 0.10f),
                        0.55f to Color.White.copy(alpha = 0f),
                        1f to Color.White.copy(alpha = 0f)
                    )

                    drawRect(fill)
                    // 内折射带：内缩 2dp 起画，宽度 9dp，只在上半部有亮度。
                    val inset = refrPx * 0.22f
                    drawRoundRect(
                        brush = refraction,
                        topLeft = Offset(inset, inset),
                        size = Size(w - inset * 2f, h - inset * 2f),
                        cornerRadius = CornerRadius(cornerPx - inset, cornerPx - inset),
                        style = Stroke(width = refrPx)
                    )
                    // 外缘 1dp 高光：把玻璃从背景里切出来。液态玻璃靠这条边立住，
                    // 不靠投影 —— 投影在浅色页面上只会糊成一团灰。
                    drawRoundRect(
                        brush = rim,
                        topLeft = Offset(hairPx / 2f, hairPx / 2f),
                        size = Size(w - hairPx, h - hairPx),
                        cornerRadius = CornerRadius(cornerPx - hairPx / 2f, cornerPx - hairPx / 2f),
                        style = Stroke(width = hairPx)
                    )
                }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = selectedIndex == index

                // 图标与文字颜色：沉浸态整体走白（压在海报上），否则用主题色，
                // 都在 240ms 内平滑过渡。
                val targetTint = when {
                    immersive && isSelected -> Color.White
                    immersive -> Color.White.copy(alpha = 0.72f)
                    isSelected -> primary
                    else -> idleTint
                }
                val glyphTint by animateColorAsState(
                    targetValue = targetTint,
                    animationSpec = tween(240),
                    label = "navGlyphTint"
                )
                var iconBounceTrigger by remember { mutableStateOf(false) }
                LaunchedEffect(isSelected) {
                    if (isSelected) {
                        iconBounceTrigger = true
                        kotlinx.coroutines.delay(160)
                        iconBounceTrigger = false
                    }
                }
                val iconBounceScale by animateFloatAsState(
                    targetValue = if (iconBounceTrigger) 1.22f else 1f,
                    animationSpec = spring(
                        dampingRatio = 0.42f,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "tabIconBounce"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .bouncyClickable(scaleDown = 0.90f) { onTabSelected(index) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 固定 56 x 30 占位保证五个 Tab 图标光学等大；不绘制任何背景框
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = iconBounceScale
                                scaleY = iconBounceScale
                            }
                            .width(56.dp)
                            .height(30.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // 线框态 → 实心态交叉淡入，强化“当前所在页”的视觉锚点
                        Crossfade(
                            targetState = isSelected,
                            animationSpec = tween(180),
                            label = "navGlyphState"
                        ) { filled ->
                            NavGlyphIcon(
                                type = tab.second,
                                filled = filled,
                                tint = glyphTint,
                                knockout = knockout,
                                strokeWidth = if (filled) 1.8.dp else 2.1.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = tab.first,
                        color = glyphTint,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    )
                }
            }
        }
    }
}

/**
 * 直播模糊预览层（独立顶层 Composable）。
 * 放在这里而不是 LiveScreenContent 内，是为了避开外层 ColumnScope 的隐式接收者 ——
 * 在 BoxScope + ColumnScope 叠加的作用域里，AnimatedVisibility 会被解析成
 * ColumnScope 的扩展版本而编译失败。
 *
 * 三层结构：底层 Bing 静态壁纸（本地缓存，0 延迟防黑屏）→ 中层静音模糊直播流
 * （首帧解码后才淡入，之前 alpha 为 0，不遮挡壁纸）→ 上层文字/按钮。
 */
@Composable
private fun LiveBlurPreview(
    visible: Boolean,
    streamUrl: String?,
    modifier: Modifier = Modifier
) {
    // 换台时重置，重新等待新流首帧
    var frameReady by remember(streamUrl) { mutableStateOf(false) }
    val videoAlpha by animateFloatAsState(
        targetValue = if (frameReady) 1f else 0f,
        animationSpec = tween(320),
        label = "livePreviewFade"
    )

    Box(modifier = modifier) {
        BingWallpaperBackdrop(
            active = !frameReady,
            modifier = Modifier
                .fillMaxSize()
                .alpha(1f - videoAlpha)
        )

        AnimatedVisibility(
            visible = visible && !streamUrl.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(tween(250)),
            modifier = Modifier.fillMaxSize()
        ) {
            streamUrl?.let { url ->
                LiveStreamPreview(
                    streamUrl = url,
                    onFirstFrame = { frameReady = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(videoAlpha)
                )
            }
        }
    }
}
