package com.damon.mobilebox.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 设置类页面的一组内容（一个分组）的容器：16dp 圆角、卡片底色、0.5dp 浅描边、无阴影。
 *
 * 这套外观原先在设置页里手写了 6 遍、观影列表里 1 遍，参数逐字相同。改一次圆角或描边要改 7 处，
 * 漏一处就是「这块卡片看着比旁边硬一点」——用户说不清哪里不对，只能感觉不齐（B57）。
 *
 * **只接管外观，不接管内部布局**：各处内边距与是否用 `Column` 都不同（设置页是
 * `Column(padding 16.dp)`，观影胶囊是 `Row(padding 16/12)`），硬塞一个 `contentPadding` 参数
 * 只会让其中一处别扭。内容原样留给调用方。
 *
 * 两个重载的分工就是「这块卡片点不点」：不点的用第一个，能点的传 [onClick] 与自己的
 * `interactionSource`（这样按压动画能作用在卡片上，见 [rememberPressScale]）。
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    SectionCardImpl(onClick = null, interactionSource = null, modifier = modifier, content = content)
}

@Composable
fun SectionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    SectionCardImpl(onClick = onClick, interactionSource = interactionSource, modifier = modifier, content = content)
}

/** 外观只在这里定义一份；两个公开重载只是决定用哪个 `Card` 重载。 */
@Composable
private fun SectionCardImpl(
    onClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource?,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    val elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    if (onClick == null) {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = elevation,
            content = content
        )
    } else {
        Card(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = elevation,
            content = content
        )
    }
}
