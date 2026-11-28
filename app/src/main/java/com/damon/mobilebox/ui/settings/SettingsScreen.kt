package com.damon.mobilebox.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.damon.mobilebox.ui.main.TmdbApiKeyConfigDialog
import com.damon.mobilebox.ui.main.TmdbKeyGuideDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.damon.mobilebox.data.settings.PlaybackSettings
import com.damon.mobilebox.data.settings.TmdbRegionFilter
import com.damon.mobilebox.data.tvbox.TvBoxRepository
import com.damon.mobilebox.data.tvbox.TvBoxSite
import com.damon.mobilebox.data.watch.WebDavConfig
import com.damon.mobilebox.ui.components.ColorPickerDialog
import com.damon.mobilebox.ui.components.CupertinoSwitch
import com.damon.mobilebox.ui.components.HapticHelper
import com.damon.mobilebox.ui.components.HapticStrength
import com.damon.mobilebox.ui.components.StandardDialog
import com.damon.mobilebox.ui.components.WebDavSyncDialog
import com.damon.mobilebox.ui.theme.MotionTokens
import com.damon.mobilebox.ui.theme.ThemeColorMode
import com.damon.mobilebox.ui.theme.ThemeManager
import com.damon.mobilebox.ui.theme.ThemePreference
import kotlinx.coroutines.launch
import com.damon.mobilebox.ui.theme.LightGroupedPageBackground

/*
 * 设置页本体（A-3 / B33）：从 `AnimatedMainScreen` 里搬出来。
 *
 * 它原本和底部导航、四个 Tab 的宿主住在一个文件里，导致「主机壳」和「一个完整页面」共用同一份
 * 两千多行文件：改设置项要穿过宿主的状态，读宿主也要穿过七百行设置行。搬出来之后，
 * 设置页只依赖它真正需要的四件事：主题、站点、订阅入口与底部内边距。
 *
 * 仍然留在 `ui/main` 的是两个 TMDB 密钥弹窗 —— 首页、搜索页和这里都在用，不属于设置页独有。
 */

@Composable
fun ModernSettingsScreen(
    themeManager: ThemeManager,
    selectedSite: TvBoxSite?,
    onOpenSourceDialog: () -> Unit,
    bottomInset: Dp = 0.dp,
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
    val pageBackgroundColor =
        if (isLight) LightGroupedPageBackground else MaterialTheme.colorScheme.background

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = statusBarTop + 62.dp, bottom = bottomInset + 24.dp),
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
                    val resolvedRegion = remember(tmdbLang) { tmdbLang.resolve().settingsTitle }
                    SettingRowItem(
                        icon = Icons.Default.Language,
                        title = "TMDB 数据来源地区",
                        // 显示的是地区（D-12）：默认跟随系统，副标题把当前生效的地区说清楚
                        subtitle = if (tmdbLang == TmdbRegionFilter.FOLLOW) {
                            "跟随系统 (当前: $resolvedRegion)"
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
                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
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
                text = "TMDB 数据来源地区",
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
                                "${langOpt.settingsTitle} (当前: ${langOpt.resolve().settingsTitle})"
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
        targetValue = if (isPressed) MotionTokens.PressScale else 1f,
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
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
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

