package com.damon.mobilebox.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.damon.mobilebox.core.format.TimeFormat
import com.damon.mobilebox.core.model.VideoEpisode
import com.damon.mobilebox.core.model.VideoRoute
import com.damon.mobilebox.ui.components.CupertinoSwitch
import com.damon.mobilebox.ui.components.bouncyClickable
import com.damon.mobilebox.ui.components.HapticHelper
import com.damon.mobilebox.ui.theme.MotionTokens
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
enum class PlayerMenu { None, Episodes, Routes, Speed, Aspect, Tracks, Settings }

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

/** P1 进阶设置的可选档位，0 秒代表「不启用」——不启用就不在画面上放跳过按钮。 */
object PlayerAdvancedOptions {
    val skipSeconds = listOf(0, 30, 60, 90, 120, 180)
    val longPressSpeeds = listOf(2f, 2.5f, 3f)
    val doubleTapSeconds = listOf(5, 10, 15, 30)

    fun skipLabel(sec: Int): String = if (sec == 0) "不启用" else "${sec}s"
    fun speedLabel(value: Float): String = "${value}x"
    fun seekLabel(sec: Int): String = "${sec}s"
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
    // ---- P1：音轨 / 字幕 ----
    audioTrackLabels: List<String> = emptyList(),
    textTrackLabels: List<String> = listOf("关闭字幕"),
    selectedAudioTrack: Int = 0,
    selectedTextTrack: Int = 0,
    onSelectAudioTrack: (Int) -> Unit = {},
    onSelectTextTrack: (Int) -> Unit = {},
    // ---- P1：进阶设置 ----
    introSkipSec: Int = 0,
    outroSkipSec: Int = 0,
    longPressSpeed: Float = 2f,
    doubleTapSeekSec: Int = 10,
    // 「当前时间」自定义跳过点需要的实时播放进度（只在设置面板打开时由播放器传入）
    currentPositionMs: Long = 0L,
    durationMs: Long = 0L,
    // ---- P2：截图 ----
    onCaptureFrame: () -> Unit = {},
    onIntroSkipChange: (Int) -> Unit = {},
    onOutroSkipChange: (Int) -> Unit = {},
    onLongPressSpeedChange: (Float) -> Unit = {},
    onDoubleTapSeekChange: (Int) -> Unit = {},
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
                        PlayerMenu.Tracks -> "音轨与字幕"
                        PlayerMenu.Settings -> "播放设置"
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

            // 六个入口互通：半屏底栏只放得下一两个按钮，从这个 Tab 行仍能切到其它设置。
            // 横屏也用横向滚动，避免在 340dp 宽度里把六个标签挤成两行小字。
            LazyRow(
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
                    add(PlayerMenu.Tracks to "轨道")
                    add(PlayerMenu.Settings to "设置")
                }
                items(count = tabs.size) { index ->
                    val (tab, label) = tabs[index]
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
                PlayerMenu.Tracks -> TrackPanel(
                    audioLabels = audioTrackLabels,
                    textLabels = textTrackLabels,
                    selectedAudio = selectedAudioTrack,
                    selectedText = selectedTextTrack,
                    onSelectAudio = onSelectAudioTrack,
                    onSelectText = onSelectTextTrack,
                    modifier = Modifier.weight(1f)
                )
                PlayerMenu.Settings -> AdvancedSettingsPanel(
                    introSkipSec = introSkipSec,
                    outroSkipSec = outroSkipSec,
                    longPressSpeed = longPressSpeed,
                    doubleTapSeekSec = doubleTapSeekSec,
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    onCaptureFrame = onCaptureFrame,
                    onIntroSkipChange = onIntroSkipChange,
                    onOutroSkipChange = onOutroSkipChange,
                    onLongPressSpeedChange = onLongPressSpeedChange,
                    onDoubleTapSeekChange = onDoubleTapSeekChange,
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
                    CupertinoSwitch(checked = autoPlayNext, onCheckedChange = onAutoPlayNextChange)
                }
                if (hasNextEpisode) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 12.dp)
                            .bouncyClickable(scaleDown = MotionTokens.PressScale) {
                                HapticHelper.tap()
                                onNextEpisode()
                            }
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

/** 音轨 / 字幕：没有内嵌轨道时明确写「片源未提供」，不摆一排点了没反应的假选项。 */
@Composable
private fun TrackPanel(
    audioLabels: List<String>,
    textLabels: List<String>,
    selectedAudio: Int,
    selectedText: Int,
    onSelectAudio: (Int) -> Unit,
    onSelectText: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        item { SmallSectionLabel("音轨") }
        if (audioLabels.isEmpty()) {
            item {
                SmallHint("当前片源未提供可选音轨，使用默认音轨")
            }
        } else {
            items(count = audioLabels.size) { index ->
                TrackOptionRow(audioLabels[index], index == selectedAudio) { onSelectAudio(index) }
            }
        }
        item { Spacer(modifier = Modifier.height(6.dp)) }
        item { SmallSectionLabel("字幕") }
        items(count = textLabels.size) { index ->
            TrackOptionRow(textLabels[index], index == selectedText) { onSelectText(index) }
        }
        item {
            SmallHint("列表为空说明片源未内嵌该轨道，客户端不生成假选项")
        }
    }
}

@Composable
private fun TrackOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
        else Color.White.copy(alpha = 0.10f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClickable(scaleDown = MotionTokens.PressScale) {
                HapticHelper.selection()
                onClick()
            }
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun SmallSectionLabel(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun SmallHint(text: String) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.45f),
        fontSize = 11.sp,
        lineHeight = 15.sp,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

/** 播放设置：四组真实生效的数值，点一下立刻写入 player_advanced_prefs。 */
@Composable
private fun AdvancedSettingsPanel(
    introSkipSec: Int,
    outroSkipSec: Int,
    longPressSpeed: Float,
    doubleTapSeekSec: Int,
    currentPositionMs: Long,
    durationMs: Long,
    onCaptureFrame: () -> Unit,
    onIntroSkipChange: (Int) -> Unit,
    onOutroSkipChange: (Int) -> Unit,
    onLongPressSpeedChange: (Float) -> Unit,
    onDoubleTapSeekChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 固定档位之外的整数都算「用户自定义」，此时所有预设 chip 都不高亮，
    // 由末尾那枚「当前时间」chip 显示已设值。
    val introCustom = introSkipSec !in PlayerAdvancedOptions.skipSeconds
    val outroCustom = outroSkipSec !in PlayerAdvancedOptions.skipSeconds
    val remainMs = (durationMs - currentPositionMs).coerceAtLeast(0L)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        SettingsChipRow(
            label = "跳过片头",
            hint = "片头区间内右下角出现「跳过片头」；拖到片头结束处点「当前 xx:xx」，直接把此刻进度设为跳过点",
            options = PlayerAdvancedOptions.skipSeconds.map { PlayerAdvancedOptions.skipLabel(it) },
            selectedIndex = if (introCustom) -1 else PlayerAdvancedOptions.skipSeconds.indexOf(introSkipSec),
            currentChipLabel = if (introCustom) "自定义 ${introSkipSec}s" else "当前 ${TimeFormat.playerClock(currentPositionMs)}",
            customSelected = introCustom,
            onPickCurrent = { onIntroSkipChange((currentPositionMs / 1000L).toInt().coerceAtLeast(1)) }
        ) { index -> onIntroSkipChange(PlayerAdvancedOptions.skipSeconds[index]) }

        SettingsChipRow(
            label = "跳过片尾",
            hint = "距片尾不足设定秒数时出现「跳过片尾」；拖到片尾开始处点「距尾 xx:xx」，记为距片尾秒数",
            options = PlayerAdvancedOptions.skipSeconds.map { PlayerAdvancedOptions.skipLabel(it) },
            selectedIndex = if (outroCustom) -1 else PlayerAdvancedOptions.skipSeconds.indexOf(outroSkipSec),
            currentChipLabel = if (outroCustom) "自定义 ${outroSkipSec}s" else "距尾 ${TimeFormat.playerClock(remainMs)}",
            customSelected = outroCustom,
            onPickCurrent = { onOutroSkipChange((remainMs / 1000L).toInt().coerceAtLeast(1)) }
        ) { index -> onOutroSkipChange(PlayerAdvancedOptions.skipSeconds[index]) }

        SettingsChipRow(
            label = "长按倍速",
            hint = "横屏长按画面临时加速，松手恢复当前倍速",
            options = PlayerAdvancedOptions.longPressSpeeds.map { PlayerAdvancedOptions.speedLabel(it) },
            selectedIndex = PlayerAdvancedOptions.longPressSpeeds.indexOf(longPressSpeed).coerceAtLeast(0)
        ) { index -> onLongPressSpeedChange(PlayerAdvancedOptions.longPressSpeeds[index]) }

        SettingsChipRow(
            label = "双击快进退",
            hint = "横屏双击画面左 / 右两侧快退 / 快进，中间双击仍是暂停",
            options = PlayerAdvancedOptions.doubleTapSeconds.map { PlayerAdvancedOptions.seekLabel(it) },
            selectedIndex = PlayerAdvancedOptions.doubleTapSeconds.indexOf(doubleTapSeekSec).coerceAtLeast(0)
        ) { index -> onDoubleTapSeekChange(PlayerAdvancedOptions.doubleTapSeconds[index]) }

        // ---- P2-1 截图：只抓视频 Surface，不叠加控制条 / HUD ----
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.12f))
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text("播放工具", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            "把当前视频画面存进相册 Pictures/MobileBox，不含控制条与手势提示",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
        Spacer(modifier = Modifier.height(7.dp))
        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.clickable { onCaptureFrame() }
        ) {
            Text(
                text = "保存当前画面",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun SettingsChipRow(
    label: String,
    hint: String,
    options: List<String>,
    selectedIndex: Int,
    // onSelect 必须留在最后：四个调用点都用 trailing lambda，挪到前面会被绑到 onPickCurrent 上。
    currentChipLabel: String? = null,
    customSelected: Boolean = false,
    onPickCurrent: (() -> Unit)? = null,
    onSelect: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(hint, color = Color.White.copy(alpha = 0.45f), fontSize = 11.sp, lineHeight = 15.sp)
        Spacer(modifier = Modifier.height(7.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(count = options.size) { index ->
                val selected = index == selectedIndex
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onSelect(index) }
                ) {
                    Text(
                        text = options[index],
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
            }
        }
        // 「当前时间」单独占一行：6 个固定档位已经把面板宽度占满，塞进 LazyRow
        // 末尾会被挤出首屏，用户根本发现不了（真机实测）。
        if (onPickCurrent != null) {
            Spacer(modifier = Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = if (customSelected) MaterialTheme.colorScheme.primary
                    else Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onPickCurrent() }
                ) {
                    Text(
                        text = currentChipLabel.orEmpty(),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = if (customSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "点击设为跳过点",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 11.sp
                )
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
                    .bouncyClickable(scaleDown = MotionTokens.PressScale) {
                        HapticHelper.selection()
                        onSelect(ep)
                    }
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
                    .bouncyClickable(scaleDown = MotionTokens.PressScale) {
                        HapticHelper.selection()
                        onSelect(index)
                    }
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
