package com.damon.mobilebox.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 全站排版基准值。
 *
 * 「17sp + Bold」此前手写在 11 处：首页三行的行标题、分类浏览、分类页类型名、
 * 各展开页标题、搜索结果两组标题与被搜站点名、切换数据源弹窗标题，以及 TMDB 的网络错误空态标题。
 * 改一次字号要改十一遍，漏一处就是「这个标题比旁边小一点」——用户说不出哪里不对，只觉得不齐。
 *
 * 为什么给的是函数而不是 `TextStyle` 常量：`Text(style = 常量)` 会**替换** `LocalTextStyle`，
 * 连带丢掉 Material3 默认的 `letterSpacing` 与 `lineHeight`，字距会变紧、行高会变小。
 * `LocalTextStyle.current.copy(...)` 只改这两项，与原先逐参数写法完全等价。
 *
 * 合并的只是**字号与字重**，概念本身没有合并：区块标题与整页空态标题仍是两种东西，
 * 它们共享的恰好是同一个数值。**不进这个 token 的**：颜色（`scheme.onBackground` /
 * `HomeTextColors` / 主题色 / 空态的白字各不相同）、水平内边距（`end = 20.dp` 与 `16.dp`）、
 * 下方间距（`12.dp` 与 `4.dp`）、右侧「更多」箭头是否出现、`maxLines`。它们各处本来就不同，
 * 做成一个 composable 就得开四个参数才装得下——那就不是一个抽象了。
 */
object AppTypography {

    /** 17sp + Bold 的标题：区块标题与整页空态标题共用，字距与行高继承当前 `LocalTextStyle`。 */
    @Composable
    fun title(): TextStyle = LocalTextStyle.current.copy(
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold
    )
}
