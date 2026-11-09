package com.damon.mobilebox.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 触觉震动反馈强度档位
 */
enum class HapticStrength(val title: String, val subtitle: String) {
    SYSTEM("跟随系统", "使用系统原生触觉反馈力度"),
    LIGHT("轻微", "轻柔清脆的微齿轮触感，适合频繁点击"),
    MEDIUM("中等", "标准清晰的实体微按压感"),
    STRONG("较强", "力度明确的触觉确认")
}

data class HapticPrefs(
    /** 触觉微反馈总开关：默认关闭 */
    val enabled: Boolean = false,
    /** 触觉强度档位：默认跟随系统 */
    val strength: HapticStrength = HapticStrength.SYSTEM
)

private val Context.hapticDataStore: DataStore<Preferences> by preferencesDataStore(name = "haptic_prefs")

/**
 * 统一触觉微反馈管理器
 * 遵循 Emil Kowalski UI & Motion 准则：提供细腻、克制、物理仿生的触觉咬合感。
 * 默认关闭，用户在设置中可自由开启并调节强弱。
 */
object HapticHelper {
    private val ENABLED_KEY = booleanPreferencesKey("haptic_feedback_enabled")
    private val STRENGTH_KEY = stringPreferencesKey("haptic_feedback_strength")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initialized = false
    private var store: DataStore<Preferences>? = null
    private var vibrator: Vibrator? = null

    private val _prefs = MutableStateFlow(HapticPrefs())
    val prefsFlow: StateFlow<HapticPrefs> = _prefs.asStateFlow()

    @Volatile
    var enabled: Boolean = false
        private set

    @Volatile
    var strength: HapticStrength = HapticStrength.SYSTEM
        private set

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        val ds = appContext.hapticDataStore
        store = ds
        scope.launch {
            ds.data.collect { p ->
                val isEnabled = p[ENABLED_KEY] ?: false
                val strengthName = p[STRENGTH_KEY]
                val resolvedStrength = HapticStrength.entries.find { it.name == strengthName }
                    ?: HapticStrength.SYSTEM
                enabled = isEnabled
                strength = resolvedStrength
                _prefs.value = HapticPrefs(enabled = isEnabled, strength = resolvedStrength)
            }
        }
    }

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
        _prefs.value = _prefs.value.copy(enabled = isEnabled)
        val ds = store ?: return
        scope.launch { ds.edit { it[ENABLED_KEY] = isEnabled } }
        // 开启时给予一次微震提示
        if (isEnabled) {
            performVibration(strength)
        }
    }

    fun setStrength(newStrength: HapticStrength) {
        strength = newStrength
        _prefs.value = _prefs.value.copy(strength = newStrength)
        val ds = store ?: return
        scope.launch { ds.edit { it[STRENGTH_KEY] = newStrength.name } }
        // 切换档位时试震一次，给用户即时触觉反馈
        performVibration(newStrength)
    }

    /** 试震当前或指定档位 */
    fun testVibrate(targetStrength: HapticStrength = strength) {
        performVibration(targetStrength)
    }

    /** Tab 切换、选项点击：清脆细微齿轮感 */
    fun selection() {
        if (!enabled) return
        performVibration(strength, durationMs = 8L, baseAmplitude = 40)
    }

    /** 普通按钮、开关点击：轻微按压确认 */
    fun tap() {
        if (!enabled) return
        performVibration(strength, durationMs = 12L, baseAmplitude = 70)
    }

    /** 追剧/收藏等重要状态切换：清脆的双击或确认咬合 */
    fun toggle() {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && strength == HapticStrength.SYSTEM) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
            } else {
                performVibration(strength, durationMs = 16L, baseAmplitude = 120)
            }
        } catch (_: Exception) {
            performVibration(strength, durationMs = 16L, baseAmplitude = 120)
        }
    }

    /** 下拉刷新触发点：吸附微震 */
    fun refresh() {
        if (!enabled) return
        performVibration(strength, durationMs = 18L, baseAmplitude = 140)
    }

    /** 警告、高危删除确认：明确的顿挫感 */
    fun impact() {
        if (!enabled) return
        performVibration(strength, durationMs = 24L, baseAmplitude = 200)
    }

    private fun performVibration(
        st: HapticStrength,
        durationMs: Long = 12L,
        baseAmplitude: Int = 80
    ) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val hasAmplitude = v.hasAmplitudeControl()
                when (st) {
                    HapticStrength.SYSTEM -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                        } else {
                            v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                        }
                    }
                    HapticStrength.LIGHT -> {
                        val amp = if (hasAmplitude) (baseAmplitude * 0.55f).toInt().coerceIn(1, 255)
                        else VibrationEffect.DEFAULT_AMPLITUDE
                        v.vibrate(VibrationEffect.createOneShot((durationMs * 0.75f).toLong().coerceAtLeast(6L), amp))
                    }
                    HapticStrength.MEDIUM -> {
                        val amp = if (hasAmplitude) baseAmplitude.coerceIn(1, 255)
                        else VibrationEffect.DEFAULT_AMPLITUDE
                        v.vibrate(VibrationEffect.createOneShot(durationMs, amp))
                    }
                    HapticStrength.STRONG -> {
                        val amp = if (hasAmplitude) (baseAmplitude * 1.55f).toInt().coerceIn(1, 255)
                        else VibrationEffect.DEFAULT_AMPLITUDE
                        v.vibrate(VibrationEffect.createOneShot((durationMs * 1.4f).toLong().coerceAtLeast(18L), amp))
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val dur = when (st) {
                    HapticStrength.LIGHT -> 8L
                    HapticStrength.MEDIUM -> 15L
                    HapticStrength.STRONG -> 28L
                    HapticStrength.SYSTEM -> durationMs
                }
                @Suppress("DEPRECATION")
                v.vibrate(dur)
            }
        } catch (_: Exception) {
            // 忽略设备不支持或权限异常，保持平稳运行
        }
    }
}
