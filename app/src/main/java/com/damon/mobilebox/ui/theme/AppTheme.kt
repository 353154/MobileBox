package com.damon.mobilebox.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

import com.damon.mobilebox.ui.components.LocalParallaxAngles
import com.damon.mobilebox.ui.components.LocalParallaxEnabled
import com.damon.mobilebox.ui.components.rememberParallaxAngles

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemePreference(val value: Int, val title: String) {
    SYSTEM(0, "跟随系统"), LIGHT(1, "浅色模式"), DARK(2, "深色模式")
}

// 主题色模式枚举（已移除默认极客蓝，默认跟随系统配色）
enum class ThemeColorMode(val value: Int, val title: String) {
    DYNAMIC(1, "跟随系统配色"),
    CUSTOM(2, "自定义颜色")
}

data class AppThemeState(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val colorMode: ThemeColorMode = ThemeColorMode.DYNAMIC,
    val customColorInt: Int = 0xFF2F81F7.toInt(), // 默认自定义起始颜色 (高饱和度亮蓝)
    val parallaxEnabled: Boolean = false // 陀螺仪 3D 视差海报开关（默认关闭，需用户主动打开）
)

class ThemeManager(private val context: Context) {
    companion object {
        private val THEME_KEY = intPreferencesKey("theme_preference")
        private val COLOR_MODE_KEY = intPreferencesKey("color_mode")
        private val CUSTOM_COLOR_KEY = intPreferencesKey("custom_color")
        private val PARALLAX_KEY = booleanPreferencesKey("parallax_enabled_v2")
    }

    // DataStore 是冷流：每个订阅点都会各自重新读一次，并先以 initial 默认值渲染一帧。
    // 症状：从别的 Tab 切到设置页时，3D 开关会自己从「开」动画到「关」（用户没碰它）。
    // 改成 Eagerly 的 StateFlow：全应用共享同一个最新值，切页 / 返回首页都不回退到默认值。
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val appThemeStateFlow: StateFlow<AppThemeState> = context.dataStore.data.map { pref ->
        AppThemeState(
            themePreference = ThemePreference.entries.find { it.value == (pref[THEME_KEY] ?: 0) } ?: ThemePreference.SYSTEM,
            colorMode = ThemeColorMode.entries.find { it.value == (pref[COLOR_MODE_KEY] ?: 1) } ?: ThemeColorMode.DYNAMIC,
            customColorInt = pref[CUSTOM_COLOR_KEY] ?: 0xFF2F81F7.toInt(),
            parallaxEnabled = pref[PARALLAX_KEY] ?: false
        )
    }.stateIn(scope, SharingStarted.Eagerly, AppThemeState())

    // 保留兼容属性供其他组件直接监听
    val themePreferenceFlow: Flow<ThemePreference> = appThemeStateFlow.map { it.themePreference }

    suspend fun saveThemePreference(theme: ThemePreference) {
        context.dataStore.edit { it[THEME_KEY] = theme.value }
    }

    suspend fun saveColorMode(mode: ThemeColorMode, customColor: Int? = null) {
        context.dataStore.edit { pref ->
            pref[COLOR_MODE_KEY] = mode.value
            customColor?.let { pref[CUSTOM_COLOR_KEY] = it }
        }
    }

    suspend fun saveParallaxEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PARALLAX_KEY] = enabled }
    }
}

private val DarkColors = darkColorScheme(
    background = Color(0xFF0D1117),
    surface = Color(0xFF161B22),
    primary = Color(0xFF2F81F7),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF8B949E),
    surfaceVariant = Color(0xFF21262D)
)

private val LightColors = lightColorScheme(
    background = Color(0xFFF2F2F7),
    surface = Color(0xFFFFFFFF),
    primary = Color(0xFF0969DA),
    onSurface = Color(0xFF1F2328),
    onSurfaceVariant = Color(0xFF656D76),
    surfaceVariant = Color(0xFFE5E5EA),
    outlineVariant = Color(0xFFD0D7DE)
)

@Composable
fun TvBoxTheme(
    themeManager: ThemeManager,
    content: @Composable () -> Unit
) {
    val themeState by themeManager.appThemeStateFlow.collectAsState()
    val isSystemDark = isSystemInDarkTheme()
    
    val useDarkTheme = when (themeState.themePreference) {
        ThemePreference.SYSTEM -> isSystemDark
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val context = LocalContext.current
    
    // 核心引擎改造：根据用户配置动态决定色板
    val colorScheme = when (themeState.colorMode) {
        ThemeColorMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (useDarkTheme) DarkColors else LightColors
            }
        }
        ThemeColorMode.CUSTOM -> {
            val userPrimaryColor = Color(themeState.customColorInt)
            // 覆盖 primary，实现全局主题色一键替换
            if (useDarkTheme) DarkColors.copy(primary = userPrimaryColor) 
            else LightColors.copy(primary = userPrimaryColor)
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDarkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useDarkTheme
        }
    }

    val parallaxAngles = rememberParallaxAngles(enabled = themeState.parallaxEnabled)

    CompositionLocalProvider(
        LocalParallaxAngles provides parallaxAngles,
        LocalParallaxEnabled provides themeState.parallaxEnabled
    ) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
