package com.damon.mobilebox.ui.detail

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.damon.mobilebox.ui.components.PosterTone
import com.damon.mobilebox.ui.components.detailHeroBandBottomFraction
import com.damon.mobilebox.ui.components.rememberPosterTone
import com.damon.mobilebox.ui.theme.PosterInk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 详情页首屏的「表现编排」：滚动派生进度、下拉阻尼、海报明暗采样、交错入场、屏外预组合、
 * 状态栏图标。A-3 / B30 把这些从 1400 行的 `MovieDetailScreen` 里整块搬出来。
 *
 * 为什么归到一处：它们全是**绘制阶段的编排**，共享同一批输入（滚动位置、首屏高度、海报地址、
 * 是否进入播放态），而且互相牵制——遮罩进度决定状态栏图标，海报明暗决定起手字色，入场时钟
 * 要能被滚动打断。散在页面里时，改一个阈值要翻五个地方核对。
 *
 * 不在这里的：播放编排（线路/剧集选择、起播、失败接力），那有真正的副作用与网络。
 *
 * 两条绘制纪律原样保留：
 * 1. 连续浮点（遮罩/缩放/入场时钟）只在 `graphicsLayer`、`drawBehind` 的绘制阶段读，
 *    不在组合阶段读，否则滚动期间整页重组；
 * 2. 派生出的布尔阈值用 `derivedStateOf` 包一层，只在跨阈值时翻转一次。
 */
@Stable
class DetailHeroChoreography internal constructor(
    /** 0..1：海报遮罩推进度，滚到首屏高度 65% 时满。 */
    val veilProgress: State<Float>,
    /** 0..1：海报缩放推进度，滚到首屏高度时满。 */
    val heroScaleProgress: State<Float>,
    /** 顶部下拉阻尼拉伸量（px）。 */
    val pullOverScroll: Animatable<Float, AnimationVector1D>,
    /** 挂到滚动容器上的阻尼连接。 */
    val rubberBand: NestedScrollConnection,
    /** 遮罩是否已过 22% 阈值，供静态区块切换终态字色。 */
    val veilDominant: State<Boolean>,
    /** 海报明暗采样结果，决定起手字色与系统栏图标。 */
    val posterTone: PosterTone,
    /** 当前主题底色是否偏亮（浅色主题）。 */
    val lightVeil: Boolean,
    /** 遮罩用的主题底色（= colorScheme.surface）。 */
    val surface: Color,
    /** 遮罩后的主字色 / 次字色（到达态）。 */
    val veilPrimary: Color,
    val veilSecondary: Color,
    /** 首屏起手字色（未滚动时的片名与元信息）。 */
    val heroTextStart: Color,
    val heroSubTextStart: Color,
    /** 绘制阶段的入场时钟（毫秒）。滚动后直接返回终值，避免入场与滚动打架。 */
    val entranceClock: () -> Float,
    /** 屏外 4 个区块是否可以开始组合。 */
    val offscreenReady: State<Boolean>,
)

/**
 * 记住详情页首屏的表现编排。
 *
 * @param playing 是否已进入原地播放态：播放时不做下拉拉伸（手势归播放器），
 *   状态栏图标也固定浅色（播放器自己压暗背景）。
 */
@Composable
fun rememberDetailHeroChoreography(
    scrollState: ScrollState,
    heroHeightPx: Float,
    screenHeightDp: Int,
    loadablePosterUrl: String,
    playing: Boolean
): DetailHeroChoreography {
    val scope = rememberCoroutineScope()

    // 法则 2：滚动派生量全部包进 derivedStateOf，组合阶段不读连续值。
    val veilProgress = remember(heroHeightPx) {
        derivedStateOf {
            (scrollState.value / (heroHeightPx * 0.65f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
    }
    val heroScaleProgress = remember(heroHeightPx) {
        derivedStateOf {
            (scrollState.value / heroHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
    }

    // 顶部海报下拉阻尼拉伸与弹性回弹（Rubber-Band Elastic Stretch）
    val pullOverScroll = remember { Animatable(0f) }
    val rubberBand = remember(playing) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // 处于下拉拉伸状态且手势往上回推时，优先消耗上推距离收缩海报
                if (!playing && pullOverScroll.value > 0f && available.y < 0f && source == NestedScrollSource.UserInput) {
                    val current = pullOverScroll.value
                    val next = (current + available.y).coerceAtLeast(0f)
                    val consumedY = next - current
                    scope.launch { pullOverScroll.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // 列表已到顶且手势继续下拉时，应用 Apple/Emil 物理阻尼拉伸
                if (!playing && scrollState.value == 0 && available.y > 0f && source == NestedScrollSource.UserInput) {
                    val current = pullOverScroll.value
                    val damping = 1f / (1f + current / 260f)
                    val next = (current + available.y * damping * 0.52f).coerceIn(0f, 240f)
                    scope.launch { pullOverScroll.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOverScroll.value > 0f) {
                    pullOverScroll.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                return Velocity.Zero
            }
        }
    }

    // 派生布尔阈值：仅在跨越 22% 高度时翻转一次。
    val veilDominant = remember(heroHeightPx) {
        derivedStateOf { scrollState.value > (heroHeightPx * 0.22f).roundToInt() }
    }

    // ---- 海报明暗采样：首屏文字直接压在海报上，浅色海报必须换深色字 ----
    // 海报以 ContentScale.Crop 铺满整屏且只裁左右，所以图片纵向比例 == 屏幕纵向比例，
    // 片名所在的屏幕位置可以直接当作图片位置来采样。条带下沿与列表卡片的预热采样同源，
    // 否则缓存键对不上，预热就白做了（见 PosterTone.detailHeroBandBottomFraction）。
    val heroFraction = remember(screenHeightDp) {
        detailHeroBandBottomFraction(screenHeightDp.toFloat())
    }
    val posterTone = rememberPosterTone(loadablePosterUrl, bandBottomFraction = heroFraction)

    // 遮罩色就是 colorScheme.surface：浅色主题下「变白」、深色主题下「压暗」。
    // 字色终点必须跟着遮罩走，否则深色模式下会滚成黑底黑字。
    val screenSurface = MaterialTheme.colorScheme.surface
    val lightVeil = screenSurface.luminance() > 0.5f
    val veilPrimary = if (lightVeil) PosterInk.Primary else PosterInk.PrimaryDark
    val veilSecondary = if (lightVeil) PosterInk.Secondary else PosterInk.SecondaryDark

    // 条带偏亮时起手就用深色字；否则维持白字，随白遮罩一起过渡到近黑
    val heroTextStart = if (posterTone.prefersDarkText) PosterInk.Primary else Color.White
    val heroSubTextStart =
        if (posterTone.prefersDarkText) PosterInk.Secondary else Color.White.copy(alpha = 0.92f)

    // ---- 交错式入场编排（Staggered Entrance）----
    // 海报由 sharedBounds 在 280ms 内从列表位置飞入放大；文字不能等海报定格才出现，
    // 也不能同速起步（整页会「贴」上来）。让文字在海报位移完成约 70% 时接力：
    // 淡入 + 自下而上 34dp + easeOutCubic，按视觉顺序逐组铺开。进度只在绘制阶段读。
    val entrance = remember { Animatable(0f) }
    val entranceClock: () -> Float = remember(scrollState, entrance) {
        { if (scrollState.value > 0) EntranceTotalMs else entrance.value }
    }
    LaunchedEffect(Unit) {
        // 毫秒级编排时钟：线性推进，缓动在各组切片内单独做，避免双重缓动糊掉层次
        entrance.animateTo(
            targetValue = EntranceTotalMs,
            animationSpec = tween(
                durationMillis = EntranceTotalMs.toInt(),
                delayMillis = EntranceStartDelayMs.toInt(),
                easing = LinearEasing
            )
        )
    }
    // 滚动打断必须独立成 effect
    LaunchedEffect(Unit) {
        snapshotFlow { scrollState.value }.first { it > 0 }
        entrance.snapTo(EntranceTotalMs)
    }

    // ---- 屏外内容预组合（消除首次下滑第一帧同步组合尖峰）----
    // 共享元素转场 280ms，落定后立刻把屏外 4 个区块组合出来，
    // 免得用户开始滑动的那一帧才触发 4 个 LazyRow 同步组合测量。
    val offscreenReady = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        offscreenReady.value = true
    }

    // 状态栏图标：深色海报上用浅色图标，背景转白后切成深色图标。
    val view = LocalView.current
    val insetsController = (view.context as? Activity)?.window
        ?.let { WindowCompat.getInsetsController(it, view) }
    val darkStatusIcons by remember(posterTone, lightVeil, playing, veilProgress) {
        derivedStateOf {
            if (playing) {
                false
            } else if (lightVeil) {
                posterTone.prefersDarkSystemBar || veilProgress.value > 0.5f
            } else {
                posterTone.prefersDarkSystemBar && veilProgress.value < 0.5f
            }
        }
    }
    DisposableEffect(Unit) {
        val original = insetsController?.isAppearanceLightStatusBars ?: true
        insetsController?.isAppearanceLightStatusBars = false
        onDispose { insetsController?.isAppearanceLightStatusBars = original }
    }
    LaunchedEffect(darkStatusIcons) {
        insetsController?.isAppearanceLightStatusBars = darkStatusIcons
    }

    return remember(
        veilProgress,
        heroScaleProgress,
        pullOverScroll,
        rubberBand,
        veilDominant,
        posterTone,
        lightVeil,
        veilPrimary,
        veilSecondary,
        heroTextStart,
        heroSubTextStart,
        entranceClock,
        offscreenReady
    ) {
        DetailHeroChoreography(
            veilProgress = veilProgress,
            heroScaleProgress = heroScaleProgress,
            pullOverScroll = pullOverScroll,
            rubberBand = rubberBand,
            veilDominant = veilDominant,
            posterTone = posterTone,
            lightVeil = lightVeil,
            surface = screenSurface,
            veilPrimary = veilPrimary,
            veilSecondary = veilSecondary,
            heroTextStart = heroTextStart,
            heroSubTextStart = heroSubTextStart,
            entranceClock = entranceClock,
            offscreenReady = offscreenReady
        )
    }
}

// ---------- 交错式入场（Staggered Entrance） ----------
// 组数即 B 层视觉顺序：片名区、简介、播放资源、演职人员、分类、预告片、剧照、操作行。
// 操作行（离线缓存 / DLNA投屏 / 分享）已按用户要求整行删除，order = 7 保留为空槽：
// 不重排、不改常量，整条入场时间轴仍是 600ms（高频雷区，别顺手改）。
internal const val EntranceGroupCount = 8
/** 共享元素海报转场 280ms，在它跑到约 72% 时文字接力，形成视觉接续而不是各做各的 */
internal const val EntranceStartDelayMs = 200f
/** 单组淡入 + 上浮的时长 */
internal const val EntranceRiseDurationMs = 320f
/** 相邻两组的启动间隔：首屏可见的四组之间层次最明显 */
internal const val EntranceStaggerMs = 40f
/** 整段编排总时长（不含起始延迟）= 320 + 40*7 = 600ms */
internal val EntranceTotalMs = EntranceRiseDurationMs + EntranceStaggerMs * (EntranceGroupCount - 1)

/**
 * 某组在编排时钟 [elapsedMs]（毫秒，从入场开始计）下的进度 0→1。
 * 组内用 easeOutCubic 收尾：起步跟手、末段减速落定，比线性更有物理惯性。
 */
internal fun groupProgress(elapsedMs: Float, order: Int): Float {
    val start = order * EntranceStaggerMs
    val linear = ((elapsedMs - start) / EntranceRiseDurationMs).coerceIn(0f, 1f)
    val inv = 1f - linear
    return 1f - inv * inv * inv
}

/**
 * 入场动势：透明度 0→1，同时自下而上位移 [rise]，与海报的放大飞入形成空间接续。
 * 时钟用 lambda 而非值传入，在 graphicsLayer 的绘制阶段读取 —— 动画每帧只重绘，不触发重组。
 */
internal fun Modifier.entranceMotion(elapsed: () -> Float, order: Int, rise: Dp = 34.dp): Modifier =
    this.graphicsLayer {
        val p = groupProgress(elapsed(), order)
        alpha = p
        translationY = (1f - p) * rise.toPx()
    }
