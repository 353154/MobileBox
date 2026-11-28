// TMDB 搜索/发现结果的分行展示：人物横向头像行 + 电影/剧集横滑海报行。
// 与 SourceSearchResults.kt 分开，是 TASKS.md A-2 已定案的结论：TMDB 条目与采集源条目
// 是两种卡片（前者没有站点、可点进人物页，后者带共享转场键），语义不同，不合并。
package com.damon.mobilebox.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.damon.mobilebox.data.tmdb.TmdbMeta
import com.damon.mobilebox.data.tmdb.TmdbPerson
import com.damon.mobilebox.ui.components.PosterImage
import com.damon.mobilebox.ui.components.bouncyClickable
import com.damon.mobilebox.ui.components.posterParallax3D
import com.damon.mobilebox.ui.theme.MotionTokens

/**
 * TMDB 搜索/发现结果按「人物 / 电影 / 剧集」分行横向展示（海报图与排版复用现有风格）。
 */
@Composable
internal fun TmdbSearchResultRows(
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
