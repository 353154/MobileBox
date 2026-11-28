package com.damon.mobilebox.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import com.damon.mobilebox.ui.components.HapticHelper
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.damon.mobilebox.data.search.SearchHistoryStore
import com.damon.mobilebox.data.tmdb.TmdbConfig
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbPerson
import com.damon.mobilebox.data.tmdb.TmdbRepository
import com.damon.mobilebox.data.tvbox.SearchHit
import com.damon.mobilebox.data.tvbox.TvBoxRepository
import com.damon.mobilebox.data.settings.PlaybackSettings
import com.damon.mobilebox.ui.category.SourceCategoryScreen
import com.damon.mobilebox.ui.components.PosterImage
import com.damon.mobilebox.ui.components.StandardDialog
import com.damon.mobilebox.ui.components.bouncyClickable
import com.damon.mobilebox.ui.components.posterParallax3D
import com.damon.mobilebox.ui.main.TmdbApiKeyConfigDialog
import com.damon.mobilebox.ui.main.TmdbKeyGuideDialog
import com.damon.mobilebox.ui.theme.MotionTokens
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 搜索服务模式：TMDB 影视库搜索 vs 配置数据源站点搜索
 */
enum class SearchServiceMode {
    TMDB,
    SOURCE
}

/**
 * 全站双源搜索（TMDB / 配置数据源）+ TVBox 数据源分类卡片页。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit = {},
    onMovieClick: (SearchHit) -> Unit,
    onTmdbClick: (TmdbMeta) -> Unit = {},
    onPersonClick: (Int, String) -> Unit = { _, _ -> },
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    showBackButton: Boolean = true,
    autoFocusTrigger: Int = 0,
    onConfigureSource: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val scheme = MaterialTheme.colorScheme
    val isLight = scheme.surface.luminance() > 0.5f

    var serviceMode by rememberSaveable { mutableStateOf(SearchMemory.serviceMode) }
    var keyword by rememberSaveable { mutableStateOf(SearchMemory.keyword) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(SearchMemory.searched) }

    // 配置数据源搜索结果与不可用状态
    var sourceResults by remember { mutableStateOf(SearchMemory.sourceResults) }
    var sourceUnavailableReason by remember { mutableStateOf(SearchMemory.sourceUnavailableReason) }
    var sourceNotConfigured by remember { mutableStateOf(SearchMemory.sourceNotConfigured) }

    // TMDB 搜索结果与不可用状态
    var tmdbMovies by remember { mutableStateOf(SearchMemory.tmdbMovies) }
    var tmdbTvShows by remember { mutableStateOf(SearchMemory.tmdbTvShows) }
    var tmdbPeople by remember { mutableStateOf(SearchMemory.tmdbPeople) }
    var tmdbUnavailableReason by remember { mutableStateOf(SearchMemory.tmdbUnavailableReason) }

    // Rex 风格筛选条件（仅作用于 TMDB 发现浏览与搜索结果过滤）
    var filterType by rememberSaveable { mutableStateOf("all") }       // all / movie / tv
    var filterGenreId by rememberSaveable { mutableStateOf<Int?>(null) }
    var filterYear by rememberSaveable { mutableStateOf<String?>(null) }

    // TMDB 未输入关键词时的默认发现态数据（人物 + 电影 + 电视剧）
    var browsePeople by remember { mutableStateOf(SearchMemory.browsePeople) }
    var browseMovies by remember { mutableStateOf(SearchMemory.browseMovies) }
    var browseTvShows by remember { mutableStateOf(SearchMemory.browseTvShows) }
    var browseLoading by remember { mutableStateOf(false) }

    val recent by SearchHistoryStore.history.collectAsState()
    val currentSites by TvBoxRepository.currentSites.collectAsState()
    val selectedSite by TvBoxRepository.selectedSite.collectAsState()
    val searchableSiteCount = remember(currentSites) {
        currentSites.count { it.searchable != 0 && it.api.startsWith("http", ignoreCase = true) }
    }
    val playPrefs by PlaybackSettings.prefsFlow.collectAsState()
    val tmdbConfigured = remember(playPrefs.customTmdbKey) {
        TmdbRepository.isServiceAvailable()
    }

    // 当用户清空数据源时，立即清空配置数据源的搜索结果
    LaunchedEffect(currentSites.isEmpty()) {
        if (currentSites.isEmpty()) {
            sourceResults = emptyList()
            SearchMemory.sourceResults = emptyList()
        }
    }

    var showTmdbKeyConfigDialog by remember { mutableStateOf(false) }
    var showTmdbKeyGuideDialog by remember { mutableStateOf(false) }

    LaunchedEffect(autoFocusTrigger) {
        if (autoFocusTrigger > 0) {
            delay(100)
            runCatching {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }
    }

    fun executeSearch(
        word: String = keyword,
        targetMode: SearchServiceMode = serviceMode,
        hideKeyboard: Boolean = true,
        recordHistory: Boolean = true
    ) {
        val w = word.trim()
        if (w.isEmpty()) return
        if (recordHistory) SearchHistoryStore.add(w)
        if (hideKeyboard) keyboard?.hide()
        scope.launch {
            loading = true
            searched = true
            SearchMemory.keyword = w
            SearchMemory.searched = true
            SearchMemory.serviceMode = targetMode

            when (targetMode) {
                SearchServiceMode.TMDB -> {
                    tmdbUnavailableReason = null
                    val (outcome, people) = coroutineScope {
                        val catDeferred = async { TmdbRepository.searchCatalog(w) }
                        val pplDeferred = async { TmdbRepository.searchPeople(w, limit = 12) }
                        catDeferred.await() to pplDeferred.await()
                    }
                    when (outcome) {
                        is TmdbRepository.TmdbSearchCatalogResult.Success -> {
                            tmdbMovies = outcome.movies
                            tmdbTvShows = outcome.tvShows
                            tmdbPeople = people
                            tmdbUnavailableReason = null
                        }
                        is TmdbRepository.TmdbSearchCatalogResult.Unavailable -> {
                            tmdbMovies = emptyList()
                            tmdbTvShows = emptyList()
                            tmdbPeople = emptyList()
                            tmdbUnavailableReason = outcome.reason
                        }
                    }
                    SearchMemory.tmdbMovies = tmdbMovies
                    SearchMemory.tmdbTvShows = tmdbTvShows
                    SearchMemory.tmdbPeople = tmdbPeople
                    SearchMemory.tmdbUnavailableReason = tmdbUnavailableReason
                }

                SearchServiceMode.SOURCE -> {
                    sourceUnavailableReason = null
                    sourceNotConfigured = false
                    when (val outcome = TvBoxRepository.searchAllWithStatus(w)) {
                        is TvBoxRepository.TvBoxSearchOutcome.Success -> {
                            sourceResults = outcome.hits
                            sourceUnavailableReason = null
                            sourceNotConfigured = false
                        }
                        is TvBoxRepository.TvBoxSearchOutcome.Unavailable -> {
                            sourceResults = emptyList()
                            sourceUnavailableReason = outcome.reason
                            sourceNotConfigured = outcome.noSourceConfigured
                        }
                    }
                    SearchMemory.sourceResults = sourceResults
                    SearchMemory.sourceUnavailableReason = sourceUnavailableReason
                    SearchMemory.sourceNotConfigured = sourceNotConfigured
                }
            }
            loading = false
        }
    }

    // TMDB 模式下，支持 Rex 式边输入边防抖实时搜索；清空关键词自动退回发现态
    LaunchedEffect(keyword, serviceMode) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) {
            if (searched) {
                searched = false
                SearchMemory.searched = false
                SearchMemory.keyword = ""
                tmdbMovies = emptyList()
                tmdbTvShows = emptyList()
                tmdbPeople = emptyList()
                tmdbUnavailableReason = null
                sourceResults = emptyList()
                sourceUnavailableReason = null
                SearchMemory.clearResults()
            }
            return@LaunchedEffect
        }
        if (serviceMode == SearchServiceMode.TMDB && tmdbConfigured && trimmed != SearchMemory.keyword) {
            delay(420)
            if (keyword.trim() == trimmed) {
                executeSearch(trimmed, SearchServiceMode.TMDB, hideKeyboard = false, recordHistory = false)
            }
        }
    }

    // TMDB 发现浏览态：未输入关键词时，按类型/分类/年份拉取人物 + 电影 + 电视剧
    LaunchedEffect(serviceMode, tmdbConfigured, filterType, filterGenreId, filterYear) {
        if (serviceMode != SearchServiceMode.TMDB || !tmdbConfigured) return@LaunchedEffect
        browseLoading = browseMovies.isEmpty() && browseTvShows.isEmpty()
        coroutineScope {
            val pplDeferred = async {
                if (filterType == "all" && filterGenreId == null && filterYear == null) {
                    runCatching { TmdbRepository.popularPeople(pages = 1) }.getOrDefault(emptyList())
                } else emptyList()
            }
            val movieDeferred = async {
                if (filterType == "all" || filterType == "movie") {
                    runCatching {
                        TmdbRepository.discoverFiltered("movie", filterGenreId, filterYear, limit = 14)
                    }.getOrDefault(emptyList())
                } else emptyList()
            }
            val tvDeferred = async {
                if (filterType == "all" || filterType == "tv") {
                    runCatching {
                        TmdbRepository.discoverFiltered("tv", filterGenreId, filterYear, limit = 14)
                    }.getOrDefault(emptyList())
                } else emptyList()
            }

            val ppl = pplDeferred.await()
            if (ppl.isNotEmpty()) {
                browsePeople = ppl
                SearchMemory.browsePeople = ppl
            }
            browseMovies = movieDeferred.await()
            browseTvShows = tvDeferred.await()
            SearchMemory.browseMovies = browseMovies
            SearchMemory.browseTvShows = browseTvShows
        }
        browseLoading = false
    }

    fun switchMode(newMode: SearchServiceMode) {
        if (serviceMode == newMode) return
        serviceMode = newMode
        SearchMemory.serviceMode = newMode
        if (keyword.isNotBlank() && searched) {
            executeSearch(keyword, newMode)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            // 顶部搜索输入栏：无边框面状浅灰填充设计
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (showBackButton) 4.dp else 20.dp,
                        end = 12.dp,
                        top = 6.dp,
                        bottom = 4.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = scheme.onSurface
                        )
                    }
                }

                val searchBarBg = if (isLight) Color(0xFFF2F2F7) else scheme.surfaceVariant.copy(alpha = 0.65f)
                val hintSecondary = Color(0xFF8E8E93)

                TextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                (event.key == Key.Enter || event.key == Key.NumPadEnter)
                            ) {
                                executeSearch()
                                true
                            } else {
                                false
                            }
                        },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = if (serviceMode == SearchServiceMode.TMDB) {
                                "使用 TMDB 搜索电影、剧集"
                            } else {
                                "在配置数据源中搜索影片、剧集"
                            },
                            fontSize = 14.sp,
                            color = hintSecondary
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = hintSecondary
                        )
                    },
                    trailingIcon = {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = keyword.isNotEmpty(),
                            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)) +
                                androidx.compose.animation.scaleIn(
                                    initialScale = 0.72f,
                                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)
                                ),
                            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) +
                                androidx.compose.animation.scaleOut(targetScale = 0.72f)
                        ) {
                            IconButton(
                                onClick = {
                                    HapticHelper.tap()
                                    keyword = ""
                                    searched = false
                                    sourceResults = emptyList()
                                    sourceUnavailableReason = null
                                    tmdbMovies = emptyList()
                                    tmdbTvShows = emptyList()
                                    tmdbPeople = emptyList()
                                    tmdbUnavailableReason = null
                                    SearchMemory.clearResults()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "清空",
                                    modifier = Modifier.size(18.dp),
                                    tint = hintSecondary
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { executeSearch() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = searchBarBg,
                        unfocusedContainerColor = searchBarBg,
                        disabledContainerColor = searchBarBg,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    )
                )
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(
                    onClick = { executeSearch() },
                    enabled = keyword.isNotBlank() && !loading
                ) {
                    Text("搜索", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            // 搜索来源切换栏：高对比度胶囊（无绿点、无细边框）
            SearchSourceSelectorBar(
                selectedMode = serviceMode,
                searchableSiteCount = searchableSiteCount,
                onSelectMode = { switchMode(it) }
            )

            if (serviceMode == SearchServiceMode.TMDB && tmdbConfigured) {
                RexSearchFilterBar(
                    selectedType = filterType,
                    selectedGenreId = filterGenreId,
                    selectedYear = filterYear,
                    onSelectType = { filterType = it },
                    onSelectGenreId = { filterGenreId = it },
                    onSelectYear = { filterYear = it }
                )
            }

            when {
                loading -> SearchSkeletonGrid(serviceMode = serviceMode, keyword = keyword)

                searched && serviceMode == SearchServiceMode.TMDB -> {
                    val errorReason = tmdbUnavailableReason
                    when {
                        errorReason != null -> ServiceUnavailableState(
                            title = if (sourceUnavailableReason != null || searchableSiteCount == 0) {
                                "TMDB 与配置数据源均不可用"
                            } else {
                                "TMDB 搜索服务不可用"
                            },
                            subtitle = errorReason,
                            primaryActionText = "配置 TMDB Key",
                            onPrimaryAction = { showTmdbKeyConfigDialog = true },
                            secondaryActionText = if (searchableSiteCount > 0) {
                                "切换至「配置数据源」搜索"
                            } else {
                                "去配置订阅源"
                            },
                            onSecondaryAction = {
                                if (searchableSiteCount > 0) {
                                    switchMode(SearchServiceMode.SOURCE)
                                } else {
                                    onConfigureSource()
                                }
                            }
                        )

                        else -> {
                            val filteredPeople = if (filterType == "all" && filterGenreId == null && filterYear == null) {
                                tmdbPeople
                            } else emptyList()
                            val filteredMovies = if (filterType == "all" || filterType == "movie") {
                                filterTmdbResults(tmdbMovies, filterGenreId, filterYear)
                            } else emptyList()
                            val filteredTv = if (filterType == "all" || filterType == "tv") {
                                filterTmdbResults(tmdbTvShows, filterGenreId, filterYear)
                            } else emptyList()

                            if (filteredPeople.isNotEmpty() || filteredMovies.isNotEmpty() || filteredTv.isNotEmpty()) {
                                TmdbSearchResultRows(
                                    people = filteredPeople,
                                    movies = filteredMovies,
                                    tvShows = filteredTv,
                                    onPersonClick = onPersonClick,
                                    onTmdbClick = onTmdbClick
                                )
                            } else {
                                EmptyHint(
                                    title = "TMDB 中没有找到「$keyword」",
                                    subtitle = "换个片名试试，或调整上方筛选条件"
                                )
                            }
                        }
                    }
                }

                searched && serviceMode == SearchServiceMode.SOURCE -> {
                    val errorReason = sourceUnavailableReason
                    when {
                        errorReason != null -> ServiceUnavailableState(
                            title = if (sourceNotConfigured) "未配置影视订阅源" else "配置数据源无响应",
                            subtitle = errorReason,
                            primaryActionText = if (sourceNotConfigured) "去配置订阅源" else "重试数据源搜索",
                            onPrimaryAction = {
                                if (sourceNotConfigured) {
                                    onConfigureSource()
                                } else {
                                    executeSearch(keyword, SearchServiceMode.SOURCE)
                                }
                            },
                            secondaryActionText = "切换至「TMDB」搜索",
                            onSecondaryAction = { switchMode(SearchServiceMode.TMDB) }
                        )

                        sourceResults.isNotEmpty() -> SearchResultRows(
                            results = sourceResults,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            onMovieClick = onMovieClick
                        )

                        else -> EmptyHint(
                            title = "配置数据源中没有找到「$keyword」",
                            subtitle = "换个片名试试，或切换至「TMDB」搜索"
                        )
                    }
                }

                !searched && serviceMode == SearchServiceMode.SOURCE && (currentSites.isEmpty() || searchableSiteCount == 0 || selectedSite == null) -> {
                    // 配置数据源未配置空状态：展示提示 + 配置数据源按钮
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                color = scheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Box(Modifier.padding(20.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        tint = scheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "尚未配置影视数据源",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "当前未配置任何影视订阅源，无法浏览与搜索采集源内容。请先添加订阅地址。",
                                fontSize = 13.sp,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                            Spacer(Modifier.height(20.dp))
                            Button(
                                onClick = onConfigureSource,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("配置数据源", fontWeight = FontWeight.SemiBold)
                            }
                            if (tmdbConfigured) {
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = { switchMode(SearchServiceMode.TMDB) }) {
                                    Text("切换至「TMDB」搜索", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                !searched && serviceMode == SearchServiceMode.TMDB && !tmdbConfigured -> {
                    // TMDB 模式未配置 Key 空状态：展示提示 + 配置 TMDB Key 按钮
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                color = scheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Box(Modifier.padding(20.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.VpnKey,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        tint = scheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "尚未配置 TMDB API Key",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "TMDB 搜索服务依赖专属 API 访问密钥，请先配置您的密钥后开始使用。",
                                fontSize = 13.sp,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                            Spacer(Modifier.height(20.dp))
                            Button(
                                onClick = { showTmdbKeyConfigDialog = true },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("配置 TMDB Key", fontWeight = FontWeight.SemiBold)
                            }
                            if (searchableSiteCount > 0) {
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = { switchMode(SearchServiceMode.SOURCE) }) {
                                    Text("切换至「配置数据源」搜索", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                else -> Column(modifier = Modifier.fillMaxSize()) {
                    if (recent.isNotEmpty()) {
                        RecentSearches(
                            words = recent,
                            onPick = { word ->
                                keyword = word
                                executeSearch(word, serviceMode)
                            },
                            onRemove = { SearchHistoryStore.remove(it) },
                            onClear = { SearchHistoryStore.clear() }
                        )
                    }
                    if (serviceMode == SearchServiceMode.SOURCE) {
                        SourceCategoryScreen(
                            onMovieClick = { detail ->
                                val site = TvBoxRepository.selectedSite.value
                                onMovieClick(
                                    SearchHit(
                                        siteKey = site?.key.orEmpty(),
                                        siteName = site?.name.orEmpty(),
                                        detail = detail
                                    )
                                )
                            },
                            onConfigureSource = onConfigureSource,
                            onShowToast = onShowToast,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    } else {
                        // TMDB 浏览态（Rex 展示逻辑）：直接展示 人物 + 电影 + 电视剧（复用当前海报图与排版）
                        if (browseLoading && browseMovies.isEmpty() && browseTvShows.isEmpty()) {
                            SearchSkeletonGrid(serviceMode = SearchServiceMode.TMDB, keyword = "")
                        } else if (browsePeople.isNotEmpty() || browseMovies.isNotEmpty() || browseTvShows.isNotEmpty()) {
                            TmdbSearchResultRows(
                                people = if (filterType == "all" && filterGenreId == null && filterYear == null) browsePeople else emptyList(),
                                movies = if (filterType == "all" || filterType == "movie") browseMovies else emptyList(),
                                tvShows = if (filterType == "all" || filterType == "tv") browseTvShows else emptyList(),
                                onPersonClick = onPersonClick,
                                onTmdbClick = onTmdbClick,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        } else {
                            EmptyHint(
                                title = "暂无符合筛选条件的影视",
                                subtitle = "尝试切换类型、分类或年份筛选条件"
                            )
                        }
                    }
                }
            }
        }

        if (!showBackButton) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val h = size.height.coerceAtLeast(1f)
                        val from = ((h - 110.dp.toPx()) / h).coerceIn(0f, 1f)
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                from to Color.Transparent,
                                1f to scheme.background
                            )
                        )
                    }
            )
        }

        if (showTmdbKeyConfigDialog) {
            val playPrefs by PlaybackSettings.prefsFlow.collectAsState()
            TmdbApiKeyConfigDialog(
                initialKey = playPrefs.customTmdbKey,
                hasBuiltInDefault = TmdbConfig.hasDefaultToken,
                onDismiss = { showTmdbKeyConfigDialog = false },
                onOpenGuide = { showTmdbKeyGuideDialog = true },
                onSave = { newKey: String ->
                    PlaybackSettings.setCustomTmdbKey(newKey)
                    showTmdbKeyConfigDialog = false
                    onShowToast(if (newKey.isBlank()) "已清除自定义 Key" else "已保存 TMDB Key")
                }
            )
        }

        if (showTmdbKeyGuideDialog) {
            TmdbKeyGuideDialog(
                onDismiss = { showTmdbKeyGuideDialog = false }
            )
        }
    }
}

/**
 * 搜索服务来源切换栏：高对比度胶囊（无绿点、无细边框）
 */
@Composable
private fun SearchSourceSelectorBar(
    selectedMode: SearchServiceMode,
    searchableSiteCount: Int,
    onSelectMode: (SearchServiceMode) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "搜索来源",
            fontSize = 12.sp,
            color = Color(0xFF8E8E93),
            fontWeight = FontWeight.Medium
        )
        SearchModePill(
            label = "TMDB",
            selected = selectedMode == SearchServiceMode.TMDB,
            onClick = { onSelectMode(SearchServiceMode.TMDB) }
        )
        SearchModePill(
            label = if (searchableSiteCount > 0) "配置数据源 ($searchableSiteCount)" else "配置数据源",
            selected = selectedMode == SearchServiceMode.SOURCE,
            onClick = { onSelectMode(SearchServiceMode.SOURCE) }
        )
    }
}

@Composable
private fun SearchModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val targetContainerColor = if (selected) {
        if (isLight) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    } else {
        if (isLight) Color(0xFFF2F2F7) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val targetContentColor = if (selected) {
        if (isLight) Color.White else Color.Black
    } else {
        Color(0xFF8E8E93)
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
    )
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) MotionTokens.PressScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ServiceWarningBanner(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.errorContainer.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                fontSize = 12.sp,
                color = scheme.onErrorContainer,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = actionLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.error,
                    modifier = Modifier.clickable(onClick = onAction)
                )
            }
        }
    }
}

@Composable
private fun ServiceUnavailableState(
    title: String,
    subtitle: String,
    primaryActionText: String,
    onPrimaryAction: () -> Unit,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
            shape = RoundedCornerShape(20.dp)
        ) {
            Box(Modifier.padding(18.dp)) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onPrimaryAction,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(primaryActionText, fontWeight = FontWeight.SemiBold)
        }
        if (secondaryActionText != null && onSecondaryAction != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onSecondaryAction) {
                Text(
                    text = secondaryActionText,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private val RexGenreOptions: List<Pair<Int?, String>> = listOf(
    null to "不限",
    28 to "动作",
    35 to "喜剧",
    10749 to "爱情",
    878 to "科幻",
    9648 to "悬疑",
    16 to "动画",
    18 to "剧情",
    99 to "纪录",
    80 to "犯罪",
    14 to "奇幻",
    53 to "惊悚"
)

private val RexYearOptions: List<Pair<String?, String>> = listOf(
    null to "不限",
    "2026" to "2026",
    "2025" to "2025",
    "2024" to "2024",
    "2023" to "2023",
    "2020s" to "2020年代",
    "2010s" to "2010年代",
    "earlier" to "更早"
)

private fun filterTmdbResults(
    items: List<TmdbMeta>,
    genreId: Int?,
    year: String?
): List<TmdbMeta> {
    if (genreId == null && year == null) return items
    val targetGenreName = genreId?.let { id -> RexGenreOptions.firstOrNull { it.first == id }?.second }
    return items.filter { item ->
        val genreMatch = targetGenreName == null || item.genres.any { it.contains(targetGenreName) }
        val y = item.year.toIntOrNull()
        val yearMatch = when (year) {
            null -> true
            "2020s" -> y != null && y in 2020..2029
            "2010s" -> y != null && y in 2010..2019
            "earlier" -> y != null && y < 2010
            else -> item.year == year
        }
        genreMatch && yearMatch
    }
}

@Composable
private fun RexSearchFilterBar(
    selectedType: String,
    selectedGenreId: Int?,
    selectedYear: String?,
    onSelectType: (String) -> Unit,
    onSelectGenreId: (Int?) -> Unit,
    onSelectYear: (String?) -> Unit
) {
    val typeLabel = when (selectedType) {
        "movie" -> "电影"
        "tv" -> "剧集"
        else -> "不限"
    }
    val genreLabel = RexGenreOptions.firstOrNull { it.first == selectedGenreId }?.second ?: "不限"
    val yearLabel = RexYearOptions.firstOrNull { it.first == selectedYear }?.second ?: "不限"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RexFilterDropdownChip(
            prefix = "类型",
            valueLabel = typeLabel,
            active = selectedType != "all",
            options = listOf("all" to "不限", "movie" to "电影", "tv" to "剧集"),
            onSelect = onSelectType
        )
        RexFilterDropdownChip(
            prefix = "分类",
            valueLabel = genreLabel,
            active = selectedGenreId != null,
            options = RexGenreOptions,
            onSelect = onSelectGenreId
        )
        RexFilterDropdownChip(
            prefix = "年份",
            valueLabel = yearLabel,
            active = selectedYear != null,
            options = RexYearOptions,
            onSelect = onSelectYear
        )
    }
}

@Composable
private fun <T> RexFilterDropdownChip(
    prefix: String,
    valueLabel: String,
    active: Boolean,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .bouncyClickable(scaleDown = MotionTokens.PressScale) { expanded = true },
            shape = RoundedCornerShape(50),
            color = if (active) scheme.primary.copy(alpha = 0.12f) else scheme.onSurface.copy(alpha = 0.06f),
            border = BorderStroke(
                width = 0.6.dp,
                color = if (active) scheme.primary.copy(alpha = 0.5f) else scheme.outlineVariant.copy(alpha = 0.35f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$prefix: $valueLabel",
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) scheme.primary else scheme.onSurface
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (active) scheme.primary else scheme.onSurfaceVariant
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 14.sp) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

/**
 * TMDB 搜索/发现结果按「人物 / 电影 / 剧集」分行横向展示（海报图与排版复用现有风格）。
 */
@Composable
private fun TmdbSearchResultRows(
    people: List<TmdbPerson> = emptyList(),
    movies: List<TmdbMeta>,
    tvShows: List<TmdbMeta>,
    onPersonClick: (Int, String) -> Unit = { _, _ -> },
    onTmdbClick: (TmdbMeta) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val sections = remember(movies, tvShows) {
        buildList {
            if (movies.isNotEmpty()) add("电影 (${movies.size})" to movies)
            if (tvShows.isNotEmpty()) add("电视剧 (${tvShows.size})" to tvShows)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
    ) {
        if (people.isNotEmpty()) {
            item(key = "tmdb_people_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                ) {
                    Text(
                        text = "人物",
                        color = scheme.onBackground,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            count = people.size,
                            key = { idx -> "person:${people[idx].personId}:${people[idx].name}" }
                        ) { idx ->
                            val person = people[idx]
                            Column(
                                modifier = Modifier
                                    .width(72.dp)
                                    .bouncyClickable(scaleDown = MotionTokens.PressScale) {
                                        if (person.personId > 0) {
                                            onPersonClick(person.personId, person.name)
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(scheme.onSurface.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (person.profileUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = person.profileUrl,
                                            contentDescription = person.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = person.name.take(1),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = person.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = person.role.ifBlank { "演员" },
                                    fontSize = 10.5.sp,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        items(
            count = sections.size,
            key = { sections[it].first },
            contentType = { "tmdb_search_section" }
        ) { sectionIdx ->
            val (sectionTitle, list) = sections[sectionIdx]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
            ) {
                Text(
                    text = sectionTitle,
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
                        count = list.size,
                        key = { idx -> "${list[idx].mediaType}:${list[idx].tmdbId}" },
                        contentType = { "tmdb_search_tile" }
                    ) { idx ->
                        TmdbSearchPosterTile(
                            entry = list[idx],
                            onClick = { onTmdbClick(list[idx]) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TmdbSearchPosterTile(
    entry: TmdbMeta,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .width(112.dp)
            .bouncyClickable(
                scaleDown = MotionTokens.PressScale,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .posterParallax3D(12.dp)
                .background(scheme.onSurface.copy(alpha = 0.06f))
        ) {
            PosterImage(
                url = entry.posterUrl,
                title = entry.title,
                seed = "${entry.mediaType}:${entry.tmdbId}",
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = entry.title,
            color = scheme.onBackground,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val sub = buildList {
            if (entry.voteAverage > 0.0) add("★ %.1f".format(entry.voteAverage))
            if (entry.year.isNotBlank()) add(entry.year)
        }.joinToString(" · ")
        if (sub.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * 配置数据源搜索结果按站点分行：行标题 = 站点名，行内横滑竖版海报。
 * 标题加粗加重，间距 12dp，片名单行打点省略。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SearchResultRows(
    results: List<SearchHit>,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onMovieClick: (SearchHit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val grouped = remember(results) {
        val bySite = LinkedHashMap<String, MutableList<SearchHit>>()
        results.forEach { hit ->
            bySite.getOrPut(hit.siteName) { mutableListOf() }.add(hit)
        }
        bySite.entries.sortedByDescending { it.value.size }
            .map { it.key to it.value.toList() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
    ) {
        items(
            count = grouped.size,
            key = { grouped[it].first },
            contentType = { "source_search_section" }
        ) { rowIndex ->
            val (siteName, hits) = grouped[rowIndex]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
            ) {
                Text(
                    text = siteName,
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
                        count = hits.size,
                        key = { hits[it].key },
                        contentType = { "source_search_tile" }
                    ) { i ->
                        SearchPosterTile(
                            hit = hits[i],
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            onClick = { resolvedHit -> onMovieClick(resolvedHit) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 配置源搜索结果卡：单行标题溢出打点省略，副文本弱化。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SearchPosterTile(
    hit: SearchHit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onClick: (SearchHit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val detail = hit.detail
    var resolvedPosterUrl by remember(detail.id, detail.posterUrl) { mutableStateOf(detail.posterUrl) }

    Column(
        modifier = Modifier
            .width(112.dp)
            .bouncyClickable(
                scaleDown = MotionTokens.PressScale,
                onClick = {
                    onClick(
                        if (resolvedPosterUrl != detail.posterUrl && resolvedPosterUrl.isNotBlank()) {
                            hit.copy(detail = detail.copy(posterUrl = resolvedPosterUrl))
                        } else {
                            hit
                        }
                    )
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .let { m ->
                    if (sharedTransitionScope != null && animatedVisibilityScope != null &&
                        detail.id.isNotBlank()
                    ) {
                        with(sharedTransitionScope) {
                            m.sharedBounds(
                                sharedContentState = rememberSharedContentState(
                                    key = "poster_${detail.id.trim()}"
                                ),
                                animatedVisibilityScope = animatedVisibilityScope,
                                boundsTransform = { _, _ -> tween(280, easing = FastOutSlowInEasing) },
                                resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
                                clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(12.dp))
                            )
                        }
                    } else m
                }
                .posterParallax3D(12.dp)
                .background(scheme.onSurface.copy(alpha = 0.06f))
        ) {
            PosterImage(
                url = detail.posterUrl,
                title = detail.title,
                seed = detail.id,
                fallbackToTmdb = true,
                yearHint = detail.year,
                typeHint = detail.category,
                subtitleHint = detail.subtitle,
                onFallbackResolved = { resolvedPosterUrl = it },
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = detail.title,
            color = scheme.onBackground,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val sub = buildList {
            if (detail.rating.isNotBlank() && detail.rating != "0.0") add(detail.rating)
            if (detail.subtitle.isNotBlank()) add(detail.subtitle)
        }.joinToString(" · ")
        if (sub.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun EmptyHint(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(20.dp)
        ) {
            Box(Modifier.padding(20.dp)) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSearches(
    words: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "最近搜索",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(
                onClick = {
                    HapticHelper.impact()
                    onClear()
                }
            ) {
                Text("清空", fontSize = 12.sp)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            words.forEach { word ->
                val chipInteraction = remember { MutableInteractionSource() }
                val chipPressed by chipInteraction.collectIsPressedAsState()
                val chipScale by animateFloatAsState(
                    targetValue = if (chipPressed) MotionTokens.PressScale else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                )
                InputChip(
                    selected = false,
                    onClick = {
                        HapticHelper.selection()
                        onPick(word)
                    },
                    interactionSource = chipInteraction,
                    modifier = Modifier.graphicsLayer {
                        scaleX = chipScale
                        scaleY = chipScale
                    },
                    label = {
                        Text(
                            text = word,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        val closeInteraction = remember { MutableInteractionSource() }
                        val closePressed by closeInteraction.collectIsPressedAsState()
                        val closeScale by animateFloatAsState(
                            targetValue = if (closePressed) MotionTokens.PressScale else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "删除「$word」",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = closeScale
                                    scaleY = closeScale
                                }
                                .size(16.dp)
                                .clickable(
                                    interactionSource = closeInteraction,
                                    indication = null,
                                    onClick = {
                                        HapticHelper.tap()
                                        onRemove(word)
                                    }
                                )
                        )
                    }
                )
            }
        }
    }
}

internal object SearchMemory {
    var serviceMode: SearchServiceMode = SearchServiceMode.TMDB
    var keyword: String = ""
    var searched: Boolean = false

    var sourceResults: List<SearchHit> = emptyList()
    var sourceUnavailableReason: String? = null
    var sourceNotConfigured: Boolean = false

    var tmdbMovies: List<TmdbMeta> = emptyList()
    var tmdbTvShows: List<TmdbMeta> = emptyList()
    var tmdbPeople: List<TmdbPerson> = emptyList()
    var tmdbUnavailableReason: String? = null

    var browsePeople: List<TmdbPerson> = emptyList()
    var browseMovies: List<TmdbMeta> = emptyList()
    var browseTvShows: List<TmdbMeta> = emptyList()

    fun clearResults() {
        sourceResults = emptyList()
        sourceUnavailableReason = null
        sourceNotConfigured = false
        tmdbMovies = emptyList()
        tmdbTvShows = emptyList()
        tmdbPeople = emptyList()
        tmdbUnavailableReason = null
    }
}

/**
 * 现代流媒体搜索骨架屏 (Shimmer Skeleton Grid)
 * 提前勾勒出搜索区域的分区标题与海报卡片轮廓，配合 20° 倾斜微扫光动效，消除等待焦虑感
 */
@Composable
private fun SearchSkeletonGrid(serviceMode: SearchServiceMode, keyword: String) {
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "search_shimmer")
    // 进度保留为 State<Float>，只在 draw 阶段读：扫光期间不重组整棵骨架树。
    val translateAnim = transition.animateFloat(
        initialValue = -300f,
        targetValue = 1600f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_anim"
    )

    val baseAlpha = if (scheme.surface.luminance() > 0.5f) 0.08f else 0.12f
    val highlightAlpha = if (scheme.surface.luminance() > 0.5f) 0.22f else 0.26f

    val skeletonColor = scheme.onSurface
    val shimmerModifier = Modifier.drawBehind {
        val t = translateAnim.value
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    skeletonColor.copy(alpha = baseAlpha),
                    skeletonColor.copy(alpha = highlightAlpha),
                    skeletonColor.copy(alpha = baseAlpha)
                ),
                start = Offset(t, t),
                end = Offset(t + 360f, t + 360f)
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        // 顶部微状态指示行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(scheme.primary)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (serviceMode == SearchServiceMode.TMDB) {
                    "正在从 TMDB 检索「$keyword」…"
                } else {
                    "正在聚合搜索全部配置数据源…"
                },
                fontSize = 13.sp,
                color = scheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            userScrollEnabled = false
        ) {
            items(2) { sectionIdx ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    // 分区标题骨架条
                    Box(
                        modifier = Modifier
                            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
                            .width(if (sectionIdx == 0) 130.dp else 150.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .then(shimmerModifier)
                    )

                    // 横向卡片骨架
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false
                    ) {
                        items(4) {
                            Column(modifier = Modifier.width(112.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(shimmerModifier)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .then(shimmerModifier)
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.5f)
                                        .height(11.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .then(shimmerModifier)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
