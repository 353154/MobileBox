package com.damon.mobilebox.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.damon.mobilebox.data.search.SearchHistoryStore
import com.damon.mobilebox.data.settings.PlaybackSettings
import com.damon.mobilebox.data.tmdb.TmdbConfig
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbRepository
import com.damon.mobilebox.data.tvbox.SearchHit
import com.damon.mobilebox.data.tvbox.TvBoxRepository
import com.damon.mobilebox.ui.category.SourceCategoryScreen
import com.damon.mobilebox.ui.main.TmdbApiKeyConfigDialog
import com.damon.mobilebox.ui.main.TmdbKeyGuideDialog
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
        currentSites.count { it.canSearch }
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
            SearchInputBar(
                keyword = keyword,
                serviceMode = serviceMode,
                loading = loading,
                showBackButton = showBackButton,
                focusRequester = focusRequester,
                onBack = onBack,
                onKeywordChange = { keyword = it },
                onSubmit = { executeSearch() },
                onClear = {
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
            )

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
                    SourceNotConfiguredHint(
                        tmdbConfigured = tmdbConfigured,
                        onConfigureSource = onConfigureSource,
                        onSwitchToTmdb = { switchMode(SearchServiceMode.TMDB) }
                    )
                }

                !searched && serviceMode == SearchServiceMode.TMDB && !tmdbConfigured -> {
                    TmdbKeyMissingHint(
                        searchableSiteCount = searchableSiteCount,
                        onConfigureTmdbKey = { showTmdbKeyConfigDialog = true },
                        onSwitchToSource = { switchMode(SearchServiceMode.SOURCE) }
                    )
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
