package com.damon.mobilebox.ui.components

import androidx.compose.runtime.mutableStateOf

/**
 * 当前详情页对应的共享元素 key（由 AppNavigation 的 detail composable 显式维护）。
 *
 * 为什么不用 SharedTransitionScope.isTransitionActive：那是整个布局级别的全局状态，
 * 任何卡片读它都会让全屏卡片一起跳；而且它在 snapshotFlow 里实测不可追踪。
 * 这里改用导航生命周期直接驱动，只有 key 匹配的那张卡片会收敛 3D，其余卡片完全不受影响。
 *
 * 由 `DisposableEffect(movieId)` 在 detail 路由写入、dispose 时清空。NavHost 要等 280ms
 * 返回动画跑完才 dispose，所以整个转场期间 key 都为真，Overlay 消失之后才清空——时序天然对齐。
 *
 * 曾经与它放在同一文件里的 `StandardPosterCard`（带完整 3D 视差的海报卡）全仓零调用，
 * 各页面实际使用的是自己的私有实现，已删除（B43）。
 */
object SharedPosterTransition {
    val activeKey = mutableStateOf<String?>(null)
}