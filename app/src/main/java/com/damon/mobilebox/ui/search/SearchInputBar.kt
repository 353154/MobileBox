// 顶部搜索输入栏：返回键、无边框输入框、清除与「搜索」按钮。
// 与 SearchScreen.kt 分开，是因为它的入参只有关键词、模式与几个回调；
// 关键词、加载态、清空后要复位哪些结果仍由页面持有，这里不碰任何仓库或全局状态。
package com.damon.mobilebox.ui.search

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.damon.mobilebox.ui.components.HapticHelper
import com.damon.mobilebox.ui.theme.MutedInkColor

@Composable
internal fun SearchInputBar(
    keyword: String,
    serviceMode: SearchServiceMode,
    loading: Boolean,
    showBackButton: Boolean,
    focusRequester: FocusRequester,
    onBack: () -> Unit,
    onKeywordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isLight = scheme.surface.luminance() > 0.5f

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
        val hintSecondary = MutedInkColor

        TextField(
            value = keyword,
            onValueChange = onKeywordChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter)
                    ) {
                        onSubmit()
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
                            onClear()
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
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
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
            onClick = { onSubmit() },
            enabled = keyword.isNotBlank() && !loading
        ) {
            Text("搜索", fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
