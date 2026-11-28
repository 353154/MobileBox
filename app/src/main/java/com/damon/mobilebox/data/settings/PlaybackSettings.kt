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
import kotlinx.coroutines.flow.collect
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
     * 本地写入序号。收发两端都用它判断「这次 DataStore 快照是不是已经过期」。
     *
     * B31 的教训：setter 先改 [_prefs] 再异步落盘，而 init 里的收集协程可能正把一份**写入前**的
     * 快照回填进来，把刚翻好的开关又翻回去（设置页表现为「点了又弹回来」）。全量跑单测时
     * `PlaybackSettingsTest` 偶发失败就是这个竞态：`assertEquals(true, prefs.backgroundPlayEnabled)`
     * 读到 false。落盘后必然还有一次带新值的快照，所以丢掉过期的那次不会丢状态。
     */
    private val writeSeq = java.util.concurrent.atomic.AtomicLong(0)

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
            ds.data.collect { stored ->
                // 采集期间发生过本地写入：这份快照已经过期，等带新值的那次
                val seqAtEmit = writeSeq.get()
                val langName = stored[TMDB_LANG_KEY]
                val resolvedLang = TmdbRegionFilter.entries.find { it.name == langName }
                    ?: TmdbRegionFilter.FOLLOW
                val customKey = (stored[CUSTOM_TMDB_KEY] ?: "").trim()
                val value = PlaybackPrefs(
                    pipEnabled = stored[PIP_KEY] ?: true,
                    backgroundPlayEnabled = stored[BACKGROUND_PLAY_KEY] ?: false,
                    tmdbLanguage = resolvedLang,
                    customTmdbKey = customKey
                )
                if (writeSeq.get() != seqAtEmit) return@collect
                val keyChanged = _prefs.value.customTmdbKey != value.customTmdbKey
                _prefs.value = value
                if (keyChanged) {
                    onTmdbKeyApplied()
                }
            }
        }
    }

    fun setPipEnabled(enabled: Boolean) {
        writeSeq.incrementAndGet()
        _prefs.update { it.copy(pipEnabled = enabled) }
        val ds = store ?: return
        scope.launch { ds.edit { it[PIP_KEY] = enabled } }
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        writeSeq.incrementAndGet()
        _prefs.update { it.copy(backgroundPlayEnabled = enabled) }
        val ds = store ?: return
        scope.launch { ds.edit { it[BACKGROUND_PLAY_KEY] = enabled } }
    }

    fun setTmdbLanguage(language: TmdbRegionFilter) {
        writeSeq.incrementAndGet()
        _prefs.update { it.copy(tmdbLanguage = language) }
        val ds = store ?: return
        scope.launch { ds.edit { it[TMDB_LANG_KEY] = language.name } }
    }

    fun setCustomTmdbKey(key: String) {
        val cleaned = key.trim()
        writeSeq.incrementAndGet()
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
