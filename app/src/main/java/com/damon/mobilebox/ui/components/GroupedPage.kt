package com.damon.mobilebox.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import com.damon.mobilebox.ui.theme.LightGroupedPageBackground

/**
 * 分组列表页（设置、观影列表）共用的底色与状态栏留白。
 *
 * 这段判断原先在这两页各写一遍：浅色用分组灰（`LightGroupedPageBackground`，0xFFF2F2F7），
 * 深色跟随主题背景。`LightGroupedPageBackground` 早就是令牌，但「什么时候用它」这个判断
 * 一直是两份——改规则要记得改两处，漏一处就是「一个页面浅灰、另一个纯白」。
 *
 * 判据是 `surface` 的亮度而不是 `isSystemInDarkTheme()`：用户可以把应用主题强制成浅色或深色，
 * 系统深浅与当前配色并不一致，按系统判断会在强制浅色的深色系统上给错底色。
 */
@Composable
fun groupedPageBackground(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        LightGroupedPageBackground
    } else {
        MaterialTheme.colorScheme.background
    }

/** 状态栏高度。沉浸式页面要把内容推到它下沿，别钻进挖孔与时间旁边。 */
@Composable
fun statusBarTopPadding(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

/**
 * 沉浸式顶栏：半透明页面底色压在列表上，列表在下方滑动透穿，状态栏区域留白。
 *
 * 设置页与观影列表原先各写一遍这个结构——`Surface(pageBackgroundColor.copy(alpha = 0.94f))`
 * → `Column(padding(top = statusBarTop))` → `Row(start 4 / end 16 / top 6 / bottom 10)` →
 * 返回钮 + 标题 + 0.5dp 分隔线。**逐字相同**，只有两处不同，都提成参数：
 *
 * - 右侧内容：设置页没有，观影列表有「共 N 条」与「清空」→ [actions] 槽（`RowScope`）
 * - 返回钮：设置页可无（作为主壳 tab 内容时不显示），观影列表必有 → `onBack` 可空，
 *   为空时留 16dp 左缩进，把标题推到与有返回钮时相同的位置
 *
 * 位置由调用方的 [modifier] 决定（`align(TopCenter)` 只能在 `BoxScope` 里取），
 * 与 `ToastHost`、`SectionCard` 是同一条边界：接管样式，不接管所在布局。
 */
@Composable
fun GlassTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        color = groupedPageBackground().copy(alpha = 0.94f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusBarTopPadding())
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
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                actions()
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
