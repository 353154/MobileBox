package com.damon.mobilebox.data.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 播放行为偏好：画中画 / 后台播放两个开关。
 *
 * 与 WatchStore 一样用独立 DataStore（`playback_prefs`），不复用主题的 `settings`，
 * 避免主题数据被清理时连坐。状态只在 [_prefs] 存一份：
 * - 设置页用 [prefsFlow] 经 collectAsState()，切 Tab 不回退到默认值（ThemeManager 的教训）；
 * - MainActivity.onUserLeaveHint 与播放器生命周期回调不在 Compose 作用域里，
 *   用 [prefs] 同步读取，不必等 DataStore 落盘后再推流。
 */
private val Context.playbackDataStore by preferencesDataStore(name = "playback_prefs")

data class PlaybackPrefs(
    /** 按 Home 是否自动进 PiP 小窗。默认开，保持原有行为。 */
    val pipEnabled: Boolean = true,
    /** 切后台/锁屏是否继续播放。默认关，退到后台自动暂停。 */
    val backgroundPlayEnabled: Boolean = false,
    /** TMDB 首页数据来源语言（默认跟随系统语言）。 */
    val tmdbLanguage: TmdbRegionFilter = TmdbRegionFilter.FOLLOW,
    /** 用户在设置中填入的自定义 TMDB API Key 或 v4 Read Access Token（为空时回退到编译期默认 Key）。 */
    val customTmdbKey: String = ""
)

object PlaybackSettings {
    private val PIP_KEY = booleanPreferencesKey("pip_enabled")
    private val BACKGROUND_PLAY_KEY = booleanPreferencesKey("background_play_enabled")
    private val TMDB_LANG_KEY = stringPreferencesKey("tmdb_source_language")
    private val CUSTOM_TMDB_KEY = stringPreferencesKey("custom_tmdb_key")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initialized = false
    private var store: DataStore<Preferences>? = null
    private var onTmdbKeyApplied: () -> Unit = {}

    private val _prefs = MutableStateFlow(PlaybackPrefs())

    /**
     * 是否已有本地写入先于磁盘初值回填发生。
     *
     * setter 先改 [_prefs] 再异步落盘，而 init 里的收集协程可能正把一份**写入前**的快照回填进来，
     * 把刚翻好的开关又翻回去（设置页表现为「点了又弹回来」；全量跑
     * `PlaybackSettingsTest` 时 `assertEquals(true, prefs.backgroundPlayEnabled)` 读到 false）。
     * 原先的序号防护在 collect 体内取号，若收集被推迟到两次写入之后才执行，取到的已是最新号，
     * 判定失效——竞态仍在。本对象是 `playback_prefs` 的唯一写入方，运行期不会有第二方改动磁盘，
     * 因此初值只读一次即可，这一整类竞态随之消失。
     */
    @Volatile
    private var wroteBeforeRestore = false

    /** Compose 与其它观察方共用这一份状态。 */
    val prefsFlow: StateFlow<PlaybackPrefs> = _prefs.asStateFlow()

    /** 非 Compose 环境的同步快照，与 [prefsFlow] 同源，不再单独维护。 */
    val prefs: PlaybackPrefs
        get() = _prefs.value

    /** Compose 可观察：应用是否退到后台。由 MainActivity 的 onStart/onStop 维护。 */
    var appInBackground by mutableStateOf(false)
        private set

    /** 由 Application.onCreate 调用一次。通知在新密钥可读取后同步触发。 */
    internal fun init(context: Context, onTmdbKeyApplied: () -> Unit) {
        init(context.applicationContext.playbackDataStore, onTmdbKeyApplied)
    }

    internal fun init(ds: DataStore<Preferences>, onTmdbKeyApplied: () -> Unit) {
        if (initialized) return
        initialized = true
        this.onTmdbKeyApplied = onTmdbKeyApplied
        store = ds
        scope.launch {
            // 只读一次初值。本对象是 `playback_prefs` 的唯一写入方，磁盘在运行期不会被
            // 第二方改动；持续 collect 反而会在「setter 已更新内存、edit 尚未落盘」的窗口里
            // 把旧快照回填回来。
            val stored = ds.data.first()
            // 读取期间已有本地写入：磁盘初值已过期，保留内存里的新值。
            if (wroteBeforeRestore) return@launch
            val langName = stored[TMDB_LANG_KEY]
            val value = PlaybackPrefs(
                pipEnabled = stored[PIP_KEY] ?: true,
                backgroundPlayEnabled = stored[BACKGROUND_PLAY_KEY] ?: false,
                tmdbLanguage = TmdbRegionFilter.entries.find { it.name == langName }
                    ?: TmdbRegionFilter.FOLLOW,
                customTmdbKey = (stored[CUSTOM_TMDB_KEY] ?: "").trim()
            )
            val keyChanged = _prefs.value.customTmdbKey != value.customTmdbKey
            _prefs.value = value
            if (keyChanged) {
                onTmdbKeyApplied()
            }
        }
    }

    fun setPipEnabled(enabled: Boolean) {
        wroteBeforeRestore = true
        _prefs.update { it.copy(pipEnabled = enabled) }
        val ds = store ?: return
        scope.launch { ds.edit { it[PIP_KEY] = enabled } }
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        wroteBeforeRestore = true
        _prefs.update { it.copy(backgroundPlayEnabled = enabled) }
        val ds = store ?: return
        scope.launch { ds.edit { it[BACKGROUND_PLAY_KEY] = enabled } }
    }

    fun setTmdbLanguage(language: TmdbRegionFilter) {
        wroteBeforeRestore = true
        _prefs.update { it.copy(tmdbLanguage = language) }
        val ds = store ?: return
        scope.launch { ds.edit { it[TMDB_LANG_KEY] = language.name } }
    }

    fun setCustomTmdbKey(key: String) {
        val cleaned = key.trim()
        wroteBeforeRestore = true
        _prefs.update { it.copy(customTmdbKey = cleaned) }
        onTmdbKeyApplied()
        val ds = store ?: return
        scope.launch { ds.edit { it[CUSTOM_TMDB_KEY] = cleaned } }
    }

    fun onAppForeground() {
        appInBackground = false
    }

    fun onAppBackground() {
        appInBackground = true
    }
}
