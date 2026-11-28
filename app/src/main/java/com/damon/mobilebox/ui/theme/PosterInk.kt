package com.damon.mobilebox.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * 压在海报、剧照和固定浅灰容器上的文字与图标颜色，不跟随 MaterialTheme 的灰阶或主题蓝。
 *
 * 详情页头图与首页轮播原本各写一遍同名同值常量（`BTextPrimary` / `InkPrimary` 等），
 * 改一处颜色要记得同步另一处。这里只收「同一语义、同一数值」的四档；页面各自的
 * 遮罩与底色（如 `HeroScrim`、`HomeBaseColor`）数值和用途都不同，不并入。
 *
 * 四档必须成对维护：深色主题下整屏遮罩会把海报压暗，字色终点必须反过来变浅，
 * 否则滚上去就是黑底黑字。删掉任意一档都会退化成单主题可读。
 */
object PosterInk {
    /** 浅底主文字：也用于播放按钮、收藏按钮、头像底这类固定浅灰容器。 */
    val Primary = Color(0xFF111418)

    /** 浅底次级文字。 */
    val Secondary = Color(0xFF5A616B)

    /** 深底主文字：深色主题下压暗遮罩后的字色终点。 */
    val PrimaryDark = Color(0xFFEDF1F7)

    /** 深底次级文字。 */
    val SecondaryDark = Color(0xFFA9B2C0)
}

/**
 * 一组随滚动遮罩变化的字色：详情页走 CompositionLocal，首页轮播直接传参，
 * 两处描述的是同一件事，所以共用这一个类型。
 */
@Immutable
data class PosterTextColors(val primary: Color, val secondary: Color)
