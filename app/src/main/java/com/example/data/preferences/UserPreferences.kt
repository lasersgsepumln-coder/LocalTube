package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "localtube_prefs")

enum class HomeSection(val key: String, val label: String) {
    CONTINUE_WATCHING("continue", "Continuar viendo"),
    RECENT("recent", "Añadidos recientemente"),
    FAVORITES("favorites", "Favoritos"),
    RECOMMENDATIONS("recommendations", "Recomendaciones locales"),
    SMART_COLLECTIONS("smart_collections", "Colecciones inteligentes"),
    PLAYLISTS("playlists", "Tus playlists");

    companion object {
        val defaultOrder: List<HomeSection> = entries.toList()
        fun fromKey(key: String): HomeSection? = entries.firstOrNull { it.key == key }
    }
}

enum class AppTab(val key: String, val label: String) {
    HOME("home", "Inicio"),
    EXPLORE("explore", "Explorar"),
    PLAYLISTS("playlists", "Playlists"),
    AI("ai", "AI"),
    PROFILE("profile", "Perfil");

    companion object {
        val defaultOrder: List<AppTab> = entries.toList()
        fun fromKey(key: String): AppTab? = entries.firstOrNull { it.key == key }
    }
}

data class LocalTubePreferences(
    // Appearance
    val themeMode: String = "dark", // dark, light, auto
    val accentKey: String = "violet",
    val glassEnabled: Boolean = true,
    val blurIntensity: Float = 0.65f,
    val cornerRadiusDp: Int = 18,
    val backgroundKey: String = "obsidian", // obsidian, nebula, midnight, minimal
    val animationsEnabled: Boolean = true,
    val logoVariant: String = "ring_play", // ring_play, pulse_disc, prism_play

    // Interface
    val homeSectionOrder: List<HomeSection> = HomeSection.defaultOrder,
    val hiddenHomeSections: Set<String> = emptySet(),
    val tabOrder: List<AppTab> = AppTab.defaultOrder,
    val thumbnailSize: String = "normal", // compact, normal, large
    val isGridView: Boolean = true,
    val gridColumns: Int = 2,

    // Player
    val defaultSpeed: Float = 1.0f,
    val autoPlayNext: Boolean = true,
    val subtitlesEnabled: Boolean = true,
    val sleepTimerDefaultMin: Int = 0,
    val miniPlayerEnabled: Boolean = true,
    val backgroundPlayEnabled: Boolean = true,

    // AI
    val geminiModelName: String = "gemini-4-hydrogen",
    val lastAiMode: String = "GEMINI" // GEMINI or OFFLINE
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_KEY = stringPreferencesKey("accent_key")
        val GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        val BLUR_INTENSITY = floatPreferencesKey("blur_intensity")
        val CORNER_RADIUS = intPreferencesKey("corner_radius_dp")
        val BACKGROUND_KEY = stringPreferencesKey("background_key")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val LOGO_VARIANT = stringPreferencesKey("logo_variant")

        val HOME_ORDER = stringPreferencesKey("home_section_order")
        val HIDDEN_HOME = stringPreferencesKey("hidden_home_sections")
        val TAB_ORDER = stringPreferencesKey("tab_order")
        val THUMB_SIZE = stringPreferencesKey("thumbnail_size")
        val IS_GRID = booleanPreferencesKey("is_grid_view")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")

        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val AUTO_PLAY = booleanPreferencesKey("auto_play_next")
        val SUBTITLES = booleanPreferencesKey("subtitles_enabled")
        val SLEEP_DEFAULT = intPreferencesKey("sleep_timer_default_min")
        val MINI_PLAYER = booleanPreferencesKey("mini_player_enabled")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play_enabled")

        val GEMINI_MODEL = stringPreferencesKey("gemini_model_name")
        val AI_MODE = stringPreferencesKey("last_ai_mode")
    }

    val preferencesFlow: Flow<LocalTubePreferences> = context.dataStore.data.map { p ->
        val parsedHomeOrder = p[Keys.HOME_ORDER]
            ?.split(",")
            ?.mapNotNull { HomeSection.fromKey(it.trim()) }
            ?.distinct()
            ?.let { existing -> existing + HomeSection.defaultOrder.filter { it !in existing } }
            ?: HomeSection.defaultOrder

        val parsedTabOrder = p[Keys.TAB_ORDER]
            ?.split(",")
            ?.mapNotNull { AppTab.fromKey(it.trim()) }
            ?.distinct()
            ?.let { existing -> existing + AppTab.defaultOrder.filter { it !in existing } }
            ?: AppTab.defaultOrder

        val hidden = p[Keys.HIDDEN_HOME]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

        LocalTubePreferences(
            themeMode = p[Keys.THEME_MODE] ?: "dark",
            accentKey = p[Keys.ACCENT_KEY] ?: "violet",
            glassEnabled = p[Keys.GLASS_ENABLED] ?: true,
            blurIntensity = p[Keys.BLUR_INTENSITY] ?: 0.65f,
            cornerRadiusDp = (p[Keys.CORNER_RADIUS] ?: 18).coerceIn(8, 28),
            backgroundKey = p[Keys.BACKGROUND_KEY] ?: "obsidian",
            animationsEnabled = p[Keys.ANIMATIONS_ENABLED] ?: true,
            logoVariant = p[Keys.LOGO_VARIANT] ?: "ring_play",
            homeSectionOrder = parsedHomeOrder,
            hiddenHomeSections = hidden,
            tabOrder = parsedTabOrder,
            thumbnailSize = p[Keys.THUMB_SIZE] ?: "normal",
            isGridView = p[Keys.IS_GRID] ?: true,
            gridColumns = (p[Keys.GRID_COLUMNS] ?: 2).coerceIn(1, 3),
            defaultSpeed = p[Keys.DEFAULT_SPEED] ?: 1.0f,
            autoPlayNext = p[Keys.AUTO_PLAY] ?: true,
            subtitlesEnabled = p[Keys.SUBTITLES] ?: true,
            sleepTimerDefaultMin = p[Keys.SLEEP_DEFAULT] ?: 0,
            miniPlayerEnabled = p[Keys.MINI_PLAYER] ?: true,
            backgroundPlayEnabled = p[Keys.BACKGROUND_PLAY] ?: true,
            geminiModelName = p[Keys.GEMINI_MODEL] ?: "gemini-4-hydrogen",
            lastAiMode = p[Keys.AI_MODE] ?: "GEMINI"
        )
    }

    suspend fun getSnapshot(): LocalTubePreferences = preferencesFlow.first()

    suspend fun update(transform: (LocalTubePreferences) -> LocalTubePreferences) {
        context.dataStore.edit { p ->
            val current = LocalTubePreferences(
                themeMode = p[Keys.THEME_MODE] ?: "dark",
                accentKey = p[Keys.ACCENT_KEY] ?: "violet",
                glassEnabled = p[Keys.GLASS_ENABLED] ?: true,
                blurIntensity = p[Keys.BLUR_INTENSITY] ?: 0.65f,
                cornerRadiusDp = (p[Keys.CORNER_RADIUS] ?: 18).coerceIn(8, 28),
                backgroundKey = p[Keys.BACKGROUND_KEY] ?: "obsidian",
                animationsEnabled = p[Keys.ANIMATIONS_ENABLED] ?: true,
                logoVariant = p[Keys.LOGO_VARIANT] ?: "ring_play",
                homeSectionOrder = p[Keys.HOME_ORDER]
                    ?.split(",")?.mapNotNull { HomeSection.fromKey(it.trim()) }?.distinct()
                    ?.let { existing -> existing + HomeSection.defaultOrder.filter { it !in existing } }
                    ?: HomeSection.defaultOrder,
                hiddenHomeSections = p[Keys.HIDDEN_HOME]
                    ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet()
                    ?: emptySet(),
                tabOrder = p[Keys.TAB_ORDER]
                    ?.split(",")?.mapNotNull { AppTab.fromKey(it.trim()) }?.distinct()
                    ?.let { existing -> existing + AppTab.defaultOrder.filter { it !in existing } }
                    ?: AppTab.defaultOrder,
                thumbnailSize = p[Keys.THUMB_SIZE] ?: "normal",
                isGridView = p[Keys.IS_GRID] ?: true,
                gridColumns = (p[Keys.GRID_COLUMNS] ?: 2).coerceIn(1, 3),
                defaultSpeed = p[Keys.DEFAULT_SPEED] ?: 1.0f,
                autoPlayNext = p[Keys.AUTO_PLAY] ?: true,
                subtitlesEnabled = p[Keys.SUBTITLES] ?: true,
                sleepTimerDefaultMin = p[Keys.SLEEP_DEFAULT] ?: 0,
                miniPlayerEnabled = p[Keys.MINI_PLAYER] ?: true,
                backgroundPlayEnabled = p[Keys.BACKGROUND_PLAY] ?: true,
                geminiModelName = p[Keys.GEMINI_MODEL] ?: "gemini-4-hydrogen",
                lastAiMode = p[Keys.AI_MODE] ?: "GEMINI"
            )
            val next = transform(current)
            p[Keys.THEME_MODE] = next.themeMode
            p[Keys.ACCENT_KEY] = next.accentKey
            p[Keys.GLASS_ENABLED] = next.glassEnabled
            p[Keys.BLUR_INTENSITY] = next.blurIntensity
            p[Keys.CORNER_RADIUS] = next.cornerRadiusDp.coerceIn(8, 28)
            p[Keys.BACKGROUND_KEY] = next.backgroundKey
            p[Keys.ANIMATIONS_ENABLED] = next.animationsEnabled
            p[Keys.LOGO_VARIANT] = next.logoVariant
            p[Keys.HOME_ORDER] = next.homeSectionOrder.joinToString(",") { it.key }
            p[Keys.HIDDEN_HOME] = next.hiddenHomeSections.joinToString(",")
            p[Keys.TAB_ORDER] = next.tabOrder.joinToString(",") { it.key }
            p[Keys.THUMB_SIZE] = next.thumbnailSize
            p[Keys.IS_GRID] = next.isGridView
            p[Keys.GRID_COLUMNS] = next.gridColumns.coerceIn(1, 3)
            p[Keys.DEFAULT_SPEED] = next.defaultSpeed
            p[Keys.AUTO_PLAY] = next.autoPlayNext
            p[Keys.SUBTITLES] = next.subtitlesEnabled
            p[Keys.SLEEP_DEFAULT] = next.sleepTimerDefaultMin
            p[Keys.MINI_PLAYER] = next.miniPlayerEnabled
            p[Keys.BACKGROUND_PLAY] = next.backgroundPlayEnabled
            p[Keys.GEMINI_MODEL] = next.geminiModelName
            p[Keys.AI_MODE] = next.lastAiMode
        }
    }
}
