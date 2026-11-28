package com.damon.mobilebox.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 不属于 Material 色板、但要按语义引用的固定色。
 *
 * 只收「同一语义、同一数值、跨文件重复」的取值；页面各自的遮罩、玻璃叠层和品牌色
 * 数值虽然接近，用途不同，不并入这里，也不按数值去重。
 */

/**
 * 海报图未加载或加载失败时压在下面的深色底板。
 *
 * 首页轮播的占位/失败画刷与首页各海报行的底背景都是这一块；调深调浅要一次改完，
 * 否则同一屏里会看到两种「空海报」。
 */
val PosterFallbackColor = Color(0xFF1B2028)

/**
 * 次要客观信息与未选中控件的中性灰：统计条、元信息行、提示文案、未选中的胶囊文字。
 *
 * 它只用于浅底页面；压在海报上的字色走 [PosterInk]，两者的灰阶与对比度要求不同。
 */
val MutedInkColor = Color(0xFF8E8E93)

/**
 * 浅色主题下「分组列表页」的整页灰底：设置页、观影列表这类一行一卡的白底内容铺在灰底上。
 *
 * 为什么不直接用 `MaterialTheme.colorScheme.background`：动态取色（Android 12+）会把
 * `background` 换成带色调的派生色，分组卡片的白色层次就散了。这两页要的是固定的系统灰，
 * 深色主题才跟随主题背景（见各自的 `if (isLight)` 分支）。
 *
 * 搜索框、输入框那种「控件填充」即使数值相同也不并入 —— 它们压在内容上，不是页面底色。
 */
val LightGroupedPageBackground = Color(0xFFF2F2F7)
