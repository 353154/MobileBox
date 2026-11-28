// TMDB 发现/搜索上方的「类型 · 分类 · 年份」筛选栏与它的下拉胶囊。
// 与 SearchFilterRules.kt 分开：选项表与过滤判定是纯数据，这里只负责把它们摆成可点的控件。
package com.damon.mobilebox.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.damon.mobilebox.ui.components.bouncyClickable
import com.damon.mobilebox.ui.theme.MotionTokens

@Composable
internal fun RexSearchFilterBar(
    selectedType: String,
    selectedGenreId: Int?,
    selectedYear: String?,
    onSelectType: (String) -> Unit,
    onSelectGenreId: (Int?) -> Unit,
    onSelectYear: (String?) -> Unit
) {
    val typeLabel = when (selectedType) {
        "movie" -> "电影"
        "tv" -> "剧集"
        else -> "不限"
    }
    val genreLabel = RexGenreOptions.firstOrNull { it.first == selectedGenreId }?.second ?: "不限"
    val yearLabel = RexYearOptions.firstOrNull { it.first == selectedYear }?.second ?: "不限"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RexFilterDropdownChip(
            prefix = "类型",
            valueLabel = typeLabel,
            active = selectedType != "all",
            options = listOf("all" to "不限", "movie" to "电影", "tv" to "剧集"),
            onSelect = onSelectType
        )
        RexFilterDropdownChip(
            prefix = "分类",
            valueLabel = genreLabel,
            active = selectedGenreId != null,
            options = RexGenreOptions,
            onSelect = onSelectGenreId
        )
        RexFilterDropdownChip(
            prefix = "年份",
            valueLabel = yearLabel,
            active = selectedYear != null,
            options = RexYearOptions,
            onSelect = onSelectYear
        )
    }
}

@Composable
private fun <T> RexFilterDropdownChip(
    prefix: String,
    valueLabel: String,
    active: Boolean,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .bouncyClickable(scaleDown = MotionTokens.PressScale) { expanded = true },
            shape = RoundedCornerShape(50),
            color = if (active) scheme.primary.copy(alpha = 0.12f) else scheme.onSurface.copy(alpha = 0.06f),
            border = BorderStroke(
                width = 0.6.dp,
                color = if (active) scheme.primary.copy(alpha = 0.5f) else scheme.outlineVariant.copy(alpha = 0.35f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$prefix: $valueLabel",
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) scheme.primary else scheme.onSurface
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (active) scheme.primary else scheme.onSurfaceVariant
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 14.sp) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}
