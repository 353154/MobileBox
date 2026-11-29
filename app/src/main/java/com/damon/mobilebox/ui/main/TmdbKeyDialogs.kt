package com.damon.mobilebox.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.damon.mobilebox.data.settings.PlaybackSettings
import com.damon.mobilebox.data.tmdb.TmdbConfig

/**
 * TMDB Key 的两个弹窗：自定义 Key 配置弹窗 + 「为什么要配 / 怎么获取」说明弹窗。
 *
 * 这对弹窗在主页、搜索页、设置页各装配了一遍（B58），每处都是四件事一起写：读
 * `PlaybackSettings.prefsFlow` 拿当前 Key、判断有没有内置 Key、保存后写回并关窗、把
 * 「打开说明」接到自己的状态上。其中一处还用 `TmdbRepository.hasBuiltInKey()`（它只是
 * `TmdbConfig.hasDefaultToken` 的转发）而不是直接读配置——两个入口今天等价，
 * 但它们各自演化时，**同一个弹窗会在不同页面说不同的话**。
 *
 * 装配收到这里后，三个页面只需要各传四个状态和两个回调。
 *
 * [onSaved] 是唯一的行为差异：搜索页保存后会弹一条 toast 说明「已保存 / 已清除」，
 * 主页与设置页不弹。这个差异被保留成参数而不是统一掉——它是既有的用户可见行为，
 * 改它属于产品决定，不属于重构。
 */
@Composable
fun TmdbKeyDialogs(
    configVisible: Boolean,
    onDismissConfig: () -> Unit,
    guideVisible: Boolean,
    onDismissGuide: () -> Unit,
    onOpenGuide: () -> Unit,
    onSaved: (String) -> Unit = {}
) {
    if (configVisible) {
        val prefs by PlaybackSettings.prefsFlow.collectAsState()
        TmdbApiKeyConfigDialog(
            initialKey = prefs.customTmdbKey,
            hasBuiltInDefault = TmdbConfig.hasDefaultToken,
            onDismiss = onDismissConfig,
            onOpenGuide = onOpenGuide,
            onSave = { newKey ->
                PlaybackSettings.setCustomTmdbKey(newKey)
                onDismissConfig()
                onSaved(newKey)
            }
        )
    }
    if (guideVisible) {
        TmdbKeyGuideDialog(onDismiss = onDismissGuide)
    }
}
