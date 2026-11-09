package com.damon.mobilebox.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 播放器右侧浮层当前展示的面板。
 * 主流 TVBox 播放器的全屏菜单都是「点按钮 → 右侧抽屉 → 选完自动收起」，
 * 这里保持同一套交互；None 表示全部收起。
 */
enum class PlayerMenu { None, Episodes, Routes, Speed, Aspect }

/** 画面比例 6 档。前 3 档走 PlayerView.resizeMode，后 3 档用外层约束框实现。 */
object PlayerAspectModes {
    val labels = listOf("默认适应", "拉伸铺满", "裁剪铺满", "4:3", "16:9", "1:1")
    const val DEFAULT = 0
    const val FILL = 1
    const val ZOOM = 2
    const val RATIO_4_3 = 3
    const val RATIO_16_9 = 4
    const val RATIO_1_1 = 5
}

/** 倍速档位。1.0x 作为「正常」单独标注。 */
object PlayerSpeeds {
    val values = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)
    fun label(value: Float): String = if (value == 1f) "1.0x 正常" else "${value}x"
}

/**
 * 全屏 / 半屏共用的右侧控制面板。
 *
 * 全部内容都靠回调驱动，面板自己不持有播放器状态 —— 换集、换线路之后状态由
 * [currentEpisodeId] / [currentRouteIndex] 重新带进来，不会出现「面板高亮还是上一集」。
 * 背景层显式吞掉点击，避免点空白区冒泡到外层 pointerInput 把控制栏一起关掉。
 */
@Composable
fun PlayerMenuPanel(
    menu: PlayerMenu,
    episodes: List<VideoEpisode>,
    routes: List<VideoRoute>,
    currentEpisodeId: Int,
    currentRouteIndex: Int,
    speed: Float,
    aspectMode: Int,
    autoPlayNext: Boolean,
    isLandscape: Boolean,
    showSeriesTools: Boolean,
    hasNextEpisode: Boolean,
    onDismiss: () -> Unit,
    onMenuChange: (PlayerMenu) -> Unit,
    onSelectEpisode: (VideoEpisode) -> Unit,
    onSelectRoute: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAspectChange: (Int) -> Unit,
    onAutoPlayNextChange: (Boolean) -> Unit,
    onNextEpisode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val panelWidth = if (isLandscape) 340.dp else 300.dp
    Surface(
        color = Color(0xFF12141A),
        shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp),
        modifier = modifier
            .fillMaxHeight()
            .width(panelWidth)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* 吞掉点击，不冒泡到播放器手势层 */ }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (menu) {
                        PlayerMenu.Episodes -> "选集 · 共 ${episodes.size} 集"
                        PlayerMenu.Routes -> "播放源 · 共 ${routes.size} 条"
                        PlayerMenu.Speed -> "播放倍速"
                        PlayerMenu.Aspect -> "画面比例"
                        PlayerMenu.None -> ""
                    },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "关闭面板",
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.12f))
            )

            // 四个入口互通：半屏底栏只放得下一两个按钮，从这个 Tab 行仍能切到其它设置。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = buildList {
                    if (episodes.isNotEmpty()) add(PlayerMenu.Episodes to "选集")
                    if (routes.isNotEmpty()) add(PlayerMenu.Routes to "线路")
                    add(PlayerMenu.Speed to "倍速")
                    add(PlayerMenu.Aspect to "比例")
                }
                tabs.forEach { (tab, label) ->
                    Surface(
                        color = if (menu == tab) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.clickable { onMenuChange(tab) }
                    ) {
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (menu == tab) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )

            when (menu) {
                PlayerMenu.Episodes -> EpisodeGrid(
                    episodes = episodes,
                    currentEpisodeId = currentEpisodeId,
                    onSelect = onSelectEpisode,
                    modifier = Modifier.weight(1f)
                )
                PlayerMenu.Routes -> OptionList(
                    labels = routes.map { it.displayName() },
                    selectedIndex = currentRouteIndex,
                    onSelect = onSelectRoute,
                    modifier = Modifier.weight(1f)
                )
                PlayerMenu.Speed -> OptionList(
                    labels = PlayerSpeeds.values.map { PlayerSpeeds.label(it) },
                    selectedIndex = PlayerSpeeds.values.indexOf(speed).coerceAtLeast(0),
                    onSelect = { index -> onSpeedChange(PlayerSpeeds.values[index]) },
                    modifier = Modifier.weight(1f)
                )
                PlayerMenu.Aspect -> OptionList(
                    labels = PlayerAspectModes.labels,
                    selectedIndex = aspectMode,
                    onSelect = onAspectChange,
                    modifier = Modifier.weight(1f)
                )
                PlayerMenu.None -> Unit
            }

            if (showSeriesTools) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("自动连播下一集", color = Color.White, fontSize = 13.sp)
                        Text(
                            "本集播完自动切换",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 11.sp
                        )
                    }
                    Switch(checked = autoPlayNext, onCheckedChange = onAutoPlayNextChange)
                }
                if (hasNextEpisode) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 12.dp)
                            .clickable { onNextEpisode() }
                    ) {
                        Text(
                            text = "播放下一集",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

/** 选集网格：列数自适应，窄屏 4~5 列、横屏 6~7 列，数字即集号。 */
@Composable
private fun EpisodeGrid(
    episodes: List<VideoEpisode>,
    currentEpisodeId: Int,
    onSelect: (VideoEpisode) -> Unit,
    modifier: Modifier = Modifier
) {
    if (episodes.isEmpty()) {
        EmptyHint("当前线路暂无剧集", modifier)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 52.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items(count = episodes.size) { index ->
            val ep = episodes[index]
            val selected = ep.episodeId == currentEpisodeId
            Surface(
                color = if (selected) MaterialTheme.colorScheme.primary
                else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(44.dp)
                    .clickable { onSelect(ep) }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = ep.episodeId.toString(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** 线路 / 倍速 / 比例共用的一列选项，选中项主色高亮。 */
@Composable
private fun OptionList(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (labels.isEmpty()) {
        EmptyHint("暂无可选项", modifier)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items(count = labels.size) { index ->
            val selected = index == selectedIndex
            Surface(
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(index) }
            ) {
                Text(
                    text = labels[index],
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text = text, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
    }
}
