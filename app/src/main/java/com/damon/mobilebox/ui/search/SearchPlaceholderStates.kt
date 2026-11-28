// 搜索页的「没结果可展示」时画什么：服务不可用、空结果、尚未配置、警告条。
// 与 SearchScreen.kt 分开，是因为这些分支只决定画面与一两个按钮回调；
// 页面那边只负责判断该进哪个分支，进来之后的数据都在这几个函数里。
package com.damon.mobilebox.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ServiceUnavailableState(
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

@Composable
internal fun EmptyHint(title: String, subtitle: String) {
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

/**
 * 配置数据源未配置（或没有可检索站点）时的引导页：说明 + 去配置按钮，可选切到 TMDB。
 */
@Composable
internal fun SourceNotConfiguredHint(
    tmdbConfigured: Boolean,
    onConfigureSource: () -> Unit,
    onSwitchToTmdb: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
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
                TextButton(onClick = { onSwitchToTmdb() }) {
                    Text("切换至「TMDB」搜索", fontSize = 13.sp)
                }
            }
        }
    }
}

/**
 * TMDB 未配置 API Key 时的引导页：说明 + 配置 Key 按钮，可选切到配置数据源。
 */
@Composable
internal fun TmdbKeyMissingHint(
    searchableSiteCount: Int,
    onConfigureTmdbKey: () -> Unit,
    onSwitchToSource: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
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
                onClick = { onConfigureTmdbKey() },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("配置 TMDB Key", fontWeight = FontWeight.SemiBold)
            }
            if (searchableSiteCount > 0) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onSwitchToSource() }) {
                    Text("切换至「配置数据源」搜索", fontSize = 13.sp)
                }
            }
        }
    }
}

