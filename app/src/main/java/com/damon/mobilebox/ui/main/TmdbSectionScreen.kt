package com.damon.mobilebox.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbPerson
import com.damon.mobilebox.data.settings.TmdbRegionFilter
import com.damon.mobilebox.data.tmdb.TmdbRepository
import com.damon.mobilebox.data.tmdb.TmdbSortOption
import com.damon.mobilebox.data.settings.PlaybackSettings
import com.damon.mobilebox.ui.components.PosterImage
import com.damon.mobilebox.ui.components.posterParallax3D
import com.damon.mobilebox.ui.theme.MotionTokens

private enum class PersonRoleFilter(val label: String, val roleKeyword: String?) {
    ALL("全部身份", null),
    ACTOR("演员", "演员"),
    DIRECTOR("导演", "导演"),
    WRITER("编剧", "编剧"),
    PRODUCER("制片", "制片")
}

/**
 * 首页榜单、专题、热门人物、分类浏览展开页。
 *
 * 严格遵循：
 * 1. 全局无返回按钮（通过系统返回手势返回）；
 * 2. 所有展开页右上角筛选图标按照 Android Material Design 3 规范开发（`FilledTonalIconButton` + `Icons.Default.FilterList`），
 *    并严格遵从 Material 3 动态取色/主题取色原则（`primary` / `primaryContainer` / `onPrimaryContainer` / `surface`）。
 */
@Composable
fun TmdbSectionScreen(
    sectionKey: String,
    sectionTitle: String,
    onEntryClick: (TmdbMeta) -> Unit,
    onPersonClick: (personId: Int, personName: String) -> Unit = { _, _ -> }
) {
    val scheme = MaterialTheme.colorScheme
    val playPrefs by PlaybackSettings.prefsFlow.collectAsState()
    val globalLang = playPrefs.tmdbLanguage

    val isPeopleSection = sectionKey == "popular_people"
    val genreId = remember(sectionKey) {
        if (sectionKey.startsWith("genre_")) {
            sectionKey.removePrefix("genre_").toIntOrNull()
        } else null
    }
    val isGenreSection = genreId != null

    var selectedRegion by rememberSaveable(sectionKey) { mutableStateOf(TmdbRegionFilter.FOLLOW) }
    var selectedSort by rememberSaveable(sectionKey) { mutableStateOf(TmdbSortOption.VOTE_COUNT_DESC) }
    var selectedRole by rememberSaveable(sectionKey) { mutableStateOf(PersonRoleFilter.ALL) }
    var showFilterMenu by remember { mutableStateOf(false) }

    // 判断当前是否处于非默认筛选或菜单展开态，用于驱动 Material 3 主题色高亮
    val isFilterModified = when {
        isPeopleSection -> selectedRole != PersonRoleFilter.ALL
        isGenreSection -> selectedSort != TmdbSortOption.VOTE_COUNT_DESC
        else -> selectedRegion != TmdbRegionFilter.FOLLOW
    }
    val filterActive = showFilterMenu || isFilterModified

    var items by remember(sectionKey, selectedRegion, selectedSort, globalLang) {
        mutableStateOf<List<TmdbMeta>>(emptyList())
    }
    var peopleItems by remember(sectionKey, globalLang) {
        mutableStateOf<List<TmdbPerson>>(emptyList())
    }
    var loading by remember(sectionKey, selectedRegion, selectedSort, globalLang) {
        mutableStateOf(true)
    }
    var loadingMore by remember(sectionKey, selectedRegion, selectedSort, globalLang) {
        mutableStateOf(false)
    }
    var currentPage by remember(sectionKey, selectedRegion, selectedSort, globalLang) {
        mutableIntStateOf(1)
    }
    var hasMore by remember(sectionKey, selectedRegion, selectedSort, globalLang) {
        mutableStateOf(true)
    }
    val gridState = remember(sectionKey, selectedRegion, selectedSort, globalLang) {
        LazyGridState()
    }

    // 首屏加载第 1 页（如果第 1 页不足一整屏且还有更多，自动顺带预拉第 2 页）
    // 注意：不能在 LazyVerticalGrid 尚未组合时调用 gridState.scrollToItem(0)，否则会无限挂起等待布局！
    LaunchedEffect(sectionKey, selectedRegion, selectedSort, globalLang) {
        loading = true
        loadingMore = false
        currentPage = 1
        hasMore = true
        when {
            isPeopleSection -> {
                val page1 = runCatching {
                    TmdbRepository.fetchPeoplePage(page = 1)
                }.getOrNull()
                val page2 = if (page1 != null && page1.hasMore && page1.items.size < 18) {
                    runCatching { TmdbRepository.fetchPeoplePage(page = 2) }.getOrNull()
                } else null
                peopleItems = (page1?.items.orEmpty() + page2?.items.orEmpty())
                    .distinctBy { it.personId }
                currentPage = if (page2 != null) 2 else 1
                hasMore = (page2 ?: page1)?.hasMore ?: false
            }
            genreId != null -> {
                val page1 = runCatching {
                    TmdbRepository.fetchGenrePage(genreId, selectedSort, page = 1)
                }.getOrNull()
                val page2 = if (page1 != null && page1.hasMore && page1.items.size < 15) {
                    runCatching { TmdbRepository.fetchGenrePage(genreId, selectedSort, page = 2) }.getOrNull()
                } else null
                items = (page1?.items.orEmpty() + page2?.items.orEmpty())
                    .distinctBy { "${it.mediaType}:${it.tmdbId}" }
                currentPage = if (page2 != null) 2 else 1
                hasMore = (page2 ?: page1)?.hasMore ?: false
            }
            else -> {
                val page1 = runCatching {
                    TmdbRepository.fetchSectionPage(sectionKey, selectedRegion, page = 1)
                }.getOrNull()
                val page2 = if (page1 != null && page1.hasMore && page1.items.size < 15) {
                    runCatching { TmdbRepository.fetchSectionPage(sectionKey, selectedRegion, page = 2) }.getOrNull()
                } else null
                items = (page1?.items.orEmpty() + page2?.items.orEmpty())
                    .distinctBy { "${it.mediaType}:${it.tmdbId}" }
                currentPage = if (page2 != null) 2 else 1
                hasMore = (page2 ?: page1)?.hasMore ?: false
            }
        }
        loading = false
    }

    val filteredPeople = remember(peopleItems, selectedRole) {
        val keyword = selectedRole.roleKeyword
        if (keyword == null) peopleItems
        else peopleItems.filter { it.role.contains(keyword) }
    }

    // 监听滚动接近底部时自动加载下一页，直到没有更多数据为止
    LaunchedEffect(gridState, sectionKey, selectedRegion, selectedSort, globalLang, selectedRole) {
        snapshotFlow {
            val layout = gridState.layoutInfo
            val total = layout.totalItemsCount
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            Triple(total, lastVisible, hasMore && !loading && !loadingMore)
        }.collect { (total, lastVisible, canLoad) ->
            if (canLoad && total > 0 && lastVisible >= total - 6) {
                loadingMore = true
                val nextPage = currentPage + 1
                when {
                    isPeopleSection -> {
                        val res = runCatching {
                            TmdbRepository.fetchPeoplePage(page = nextPage)
                        }.getOrNull()
                        if (res == null || res.items.isEmpty()) {
                            hasMore = false
                        } else {
                            peopleItems = (peopleItems + res.items).distinctBy { it.personId }
                            currentPage = nextPage
                            hasMore = res.hasMore
                        }
                    }
                    genreId != null -> {
                        val res = runCatching {
                            TmdbRepository.fetchGenrePage(genreId, selectedSort, page = nextPage)
                        }.getOrNull()
                        if (res == null || res.items.isEmpty()) {
                            hasMore = false
                        } else {
                            items = (items + res.items).distinctBy { "${it.mediaType}:${it.tmdbId}" }
                            currentPage = nextPage
                            hasMore = res.hasMore
                        }
                    }
                    else -> {
                        val res = runCatching {
                            TmdbRepository.fetchSectionPage(sectionKey, selectedRegion, page = nextPage)
                        }.getOrNull()
                        if (res == null || res.items.isEmpty()) {
                            hasMore = false
                        } else {
                            items = (items + res.items).distinctBy { "${it.mediaType}:${it.tmdbId}" }
                            currentPage = nextPage
                            hasMore = res.hasMore
                        }
                    }
                }
                loadingMore = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ---- 顶部导航栏：无左上角返回按钮，居中标题 + 右侧 Android M3 规范筛选图标按钮（遵从主题取色原则） ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = sectionTitle,
                    color = scheme.onBackground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp)
                )

                FilledTonalIconButton(
                    onClick = { showFilterMenu = !showFilterMenu },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (filterActive) {
                            scheme.primaryContainer
                        } else {
                            scheme.primary.copy(alpha = 0.10f)
                        },
                        contentColor = if (filterActive) {
                            scheme.onPrimaryContainer
                        } else {
                            scheme.primary
                        }
                    ),
                    modifier = Modifier
                        .size(40.dp)
                        .align(Alignment.CenterEnd)
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "筛选",
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // ---- 主体三列网格 ----
            when {
                loading && items.isEmpty() && peopleItems.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = scheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                isPeopleSection -> {
                    if (filteredPeople.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "当前筛选下暂无人物数据",
                                color = scheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 48.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            items(
                                count = filteredPeople.size,
                                key = { index -> "person:${filteredPeople[index].personId}:$index" }
                            ) { index ->
                                val person = filteredPeople[index]
                                PersonGridTile(
                                    person = person,
                                    onClick = { onPersonClick(person.personId, person.name) }
                                )
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                PaginationFooter(loadingMore = loadingMore, hasMore = hasMore)
                            }
                        }
                    }
                }

                items.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "暂无相关影视条目",
                            color = scheme.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 48.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(
                            count = items.size,
                            key = { index -> "${items[index].mediaType}:${items[index].tmdbId}:$index" }
                        ) { index ->
                            SectionGridTile(
                                entry = items[index],
                                onClick = { onEntryClick(items[index]) }
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PaginationFooter(loadingMore = loadingMore, hasMore = hasMore)
                        }
                    }
                }
            }
        }

        // ---- 右上角弹出的 Material 3 筛选菜单卡片（严格遵从动态主题取色原则） ----
        AnimatedVisibility(
            visible = showFilterMenu,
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
                    ) { showFilterMenu = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 56.dp, end = 16.dp)
                        .width(220.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* 拦截内部点击不关闭 */ }
                ) {
                    when {
                        isGenreSection -> {
                            // 分类浏览：5 项排序方式
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 10.dp)
                            ) {
                                Text(
                                    text = "排序方式",
                                    color = scheme.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
                                )
                                TmdbSortOption.entries.forEach { option ->
                                    FilterMenuItemRow(
                                        label = option.label,
                                        selected = option == selectedSort,
                                        onClick = {
                                            selectedSort = option
                                            showFilterMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        isPeopleSection -> {
                            // 热门人物：按身份筛选
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 10.dp)
                            ) {
                                Text(
                                    text = "职业身份",
                                    color = scheme.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
                                )
                                PersonRoleFilter.entries.forEach { option ->
                                    FilterMenuItemRow(
                                        label = option.label,
                                        selected = option == selectedRole,
                                        onClick = {
                                            selectedRole = option
                                            showFilterMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        else -> {
                            // 专题与趋势榜单：9 项地区/语言筛选
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 10.dp)
                            ) {
                                Text(
                                    text = "地区",
                                    color = scheme.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
                                )
                                TmdbRegionFilter.entries.forEach { option ->
                                    FilterMenuItemRow(
                                        label = option.label,
                                        selected = option == selectedRegion,
                                        onClick = {
                                            selectedRegion = option
                                            showFilterMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterMenuItemRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) scheme.primary.copy(alpha = 0.12f)
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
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
            text = label,
            color = if (selected) scheme.primary else scheme.onSurface,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun SectionGridTile(
    entry: TmdbMeta,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) MotionTokens.PressScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sectionTileScale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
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
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.title,
            color = scheme.onBackground,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        val dateLabel = entry.releaseDate.ifBlank { entry.year }
        if (dateLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = dateLabel,
                color = scheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PersonGridTile(
    person: TmdbPerson,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(scheme.onSurface.copy(alpha = 0.06f))
        ) {
            PosterImage(
                url = person.profileUrl,
                title = person.name,
                seed = "person:${person.personId}",
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = person.name,
            color = scheme.onBackground,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = person.role.ifBlank { "演员" },
            color = scheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PaginationFooter(
    loadingMore: Boolean,
    hasMore: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            loadingMore -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = scheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "正在加载更多…",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
            !hasMore -> {
                Text(
                    text = "没有更多了",
                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                    fontSize = 12.sp
                )
            }
        }
    }
}
