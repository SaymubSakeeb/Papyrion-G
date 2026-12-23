package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.ai.PapyrionAiCatalog
import com.example.data.model.ChipModifier
import com.example.data.model.DefaultPreviewMode
import com.example.data.model.ExportNamingOption
import com.example.data.model.FontScaleOption
import com.example.data.model.ImageQualityOption
import com.example.data.model.PersonalApiKeyEntry
import com.example.data.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.papyrionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "papyrion_local_prefs"
)

data class PapyrionUserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val fontScale: FontScaleOption = FontScaleOption.DEFAULT,
    val defaultPreviewMode: DefaultPreviewMode = DefaultPreviewMode.RENDERED,
    val autoSaveNotes: Boolean = false,
    val showTokenStats: Boolean = true,
    val imageQuality: ImageQualityOption = ImageQualityOption.BALANCED,
    val exportNaming: ExportNamingOption = ExportNamingOption.TITLE_SLUG,
    val activeChips: Set<ChipModifier> = setOf(
        ChipModifier.CLEAN_NOTES,
        ChipModifier.MATH_LATEX,
        ChipModifier.CIRCUIT_PHYSICS_SPEC,
        ChipModifier.TOKEN_LEAN,
        ChipModifier.FRONTMATTER_TAGS
    ),
    val selectedTierId: String = PapyrionAiCatalog.DEFAULT_TIER_ID,
    val personalApiKeys: List<PersonalApiKeyEntry> = emptyList(),
    val selectedPersonalKeyId: String = "",
    val cachedPersonalCandidatesJson: String = "",
    val cachedDiscoveredTiersJson: String = "",
    val cooldownUntilEpochMs: Long = 0L
) {
    val activePersonalApiKey: PersonalApiKeyEntry?
        get() = personalApiKeys.firstOrNull { it.id == selectedPersonalKeyId }
            ?: personalApiKeys.firstOrNull()

    val hasPersonalApiKeys: Boolean
        get() = personalApiKeys.isNotEmpty()
}

class PapyrionPreferences(private val context: Context) {
    private val startupPrefs by lazy {
        context.applicationContext.getSharedPreferences(
            STARTUP_THEME_PREFS_NAME,
            Context.MODE_PRIVATE
        )
    }

    private companion object {
        const val STARTUP_THEME_PREFS_NAME = "papyrion_startup_theme_prefs"
        const val STARTUP_KEY_THEME_MODE = "startup_theme_mode"
        const val STARTUP_KEY_DYNAMIC_COLOR = "startup_dynamic_color"
        const val STARTUP_KEY_HAS_SNAPSHOT = "startup_has_snapshot"
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val DEFAULT_PREVIEW_MODE = stringPreferencesKey("default_preview_mode")
        val AUTO_SAVE_NOTES = booleanPreferencesKey("auto_save_notes")
        val SHOW_TOKEN_STATS = booleanPreferencesKey("show_token_stats")
        val IMAGE_QUALITY = stringPreferencesKey("image_quality")
        val EXPORT_NAMING = stringPreferencesKey("export_naming")
        val ACTIVE_CHIPS = stringSetPreferencesKey("active_chip_modifiers")

        val SELECTED_TIER_ID = stringPreferencesKey("selected_ai_tier_id")
        val LEGACY_PERSONAL_API_KEY = stringPreferencesKey("personal_gemini_api_key_local")
        val PERSONAL_API_KEYS_JSON = stringPreferencesKey("personal_api_keys_json")
        val SELECTED_PERSONAL_KEY_ID = stringPreferencesKey("selected_personal_api_key_id")
        val CACHED_PERSONAL_CANDIDATES_JSON = stringPreferencesKey("cached_personal_candidates_json")
        val CACHED_DISCOVERED_TIERS_JSON = stringPreferencesKey("cached_discovered_ai_tiers_json")
        val COOLDOWN_UNTIL_EPOCH_MS = longPreferencesKey("cooldown_until_epoch_ms")
    }

    fun readStartupThemeSettings(): PapyrionUserSettings {
        if (startupPrefs.getBoolean(STARTUP_KEY_HAS_SNAPSHOT, false)) {
            val modeName = startupPrefs.getString(STARTUP_KEY_THEME_MODE, null)
            val themeMode = ThemeMode.entries.firstOrNull { it.name == modeName }
                ?: ThemeMode.SYSTEM
            val dynamicColor = startupPrefs.getBoolean(STARTUP_KEY_DYNAMIC_COLOR, false)
            return PapyrionUserSettings(
                themeMode = themeMode,
                dynamicColor = dynamicColor
            )
        }
        val initial = runCatching {
            runBlocking(Dispatchers.IO) { settingsFlow.first() }
        }.getOrElse { PapyrionUserSettings() }
        syncStartupThemeSnapshot(initial.themeMode, initial.dynamicColor)
        return initial
    }

    private fun syncStartupThemeSnapshot(themeMode: ThemeMode, dynamicColor: Boolean) {
        if (!startupPrefs.getBoolean(STARTUP_KEY_HAS_SNAPSHOT, false) ||
            startupPrefs.getString(STARTUP_KEY_THEME_MODE, null) != themeMode.name ||
            startupPrefs.getBoolean(STARTUP_KEY_DYNAMIC_COLOR, false) != dynamicColor
        ) {
            startupPrefs.edit()
                .putString(STARTUP_KEY_THEME_MODE, themeMode.name)
                .putBoolean(STARTUP_KEY_DYNAMIC_COLOR, dynamicColor)
                .putBoolean(STARTUP_KEY_HAS_SNAPSHOT, true)
                .apply()
        }
    }

    val settingsFlow: Flow<PapyrionUserSettings> = context.papyrionDataStore.data.map { prefs ->
        val themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
            ?: ThemeMode.SYSTEM
        val dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false
        val fontScale = FontScaleOption.entries.firstOrNull { it.name == prefs[Keys.FONT_SCALE] }
            ?: FontScaleOption.DEFAULT
        val defaultPreview = DefaultPreviewMode.entries.firstOrNull { it.name == prefs[Keys.DEFAULT_PREVIEW_MODE] }
            ?: DefaultPreviewMode.RENDERED
        val autoSave = prefs[Keys.AUTO_SAVE_NOTES] ?: false
        val showTokens = prefs[Keys.SHOW_TOKEN_STATS] ?: true
        val imageQuality = ImageQualityOption.entries.firstOrNull { it.name == prefs[Keys.IMAGE_QUALITY] }
            ?: ImageQualityOption.BALANCED
        val exportNaming = ExportNamingOption.entries.firstOrNull { it.name == prefs[Keys.EXPORT_NAMING] }
            ?: ExportNamingOption.TITLE_SLUG
        val rawChips = prefs[Keys.ACTIVE_CHIPS]
        val chips = if (rawChips == null) {
            PapyrionUserSettings().activeChips
        } else {
            rawChips.mapNotNull { name ->
                ChipModifier.entries.firstOrNull { it.name == name }
            }.toSet()
        }

        val keysJson = prefs[Keys.PERSONAL_API_KEYS_JSON].orEmpty()
        val parsedKeys = deserializeApiKeys(keysJson).ifEmpty {
            val legacyKey = prefs[Keys.LEGACY_PERSONAL_API_KEY].orEmpty().trim()
            if (legacyKey.isNotBlank()) {
                listOf(PersonalApiKeyEntry(id = "legacy_key_1", label = "API Key 1", apiKey = legacyKey))
            } else {
                emptyList()
            }
        }
        val storedSelectedKeyId = prefs[Keys.SELECTED_PERSONAL_KEY_ID].orEmpty()
        val resolvedSelectedKeyId = parsedKeys.firstOrNull { it.id == storedSelectedKeyId }?.id
            ?: parsedKeys.firstOrNull()?.id.orEmpty()

        syncStartupThemeSnapshot(themeMode, dynamicColor)

        PapyrionUserSettings(
            themeMode = themeMode,
            dynamicColor = dynamicColor,
            fontScale = fontScale,
            defaultPreviewMode = defaultPreview,
            autoSaveNotes = autoSave,
            showTokenStats = showTokens,
            imageQuality = imageQuality,
            exportNaming = exportNaming,
            activeChips = chips,
            selectedTierId = prefs[Keys.SELECTED_TIER_ID] ?: PapyrionAiCatalog.DEFAULT_TIER_ID,
            personalApiKeys = parsedKeys,
            selectedPersonalKeyId = resolvedSelectedKeyId,
            cachedPersonalCandidatesJson = prefs[Keys.CACHED_PERSONAL_CANDIDATES_JSON].orEmpty(),
            cachedDiscoveredTiersJson = prefs[Keys.CACHED_DISCOVERED_TIERS_JSON].orEmpty(),
            cooldownUntilEpochMs = prefs[Keys.COOLDOWN_UNTIL_EPOCH_MS] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        startupPrefs.edit()
            .putString(STARTUP_KEY_THEME_MODE, mode.name)
            .putBoolean(STARTUP_KEY_HAS_SNAPSHOT, true)
            .apply()
        context.papyrionDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        startupPrefs.edit()
            .putBoolean(STARTUP_KEY_DYNAMIC_COLOR, enabled)
            .putBoolean(STARTUP_KEY_HAS_SNAPSHOT, true)
            .apply()
        context.papyrionDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setFontScale(scale: FontScaleOption) {
        context.papyrionDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun setDefaultPreviewMode(mode: DefaultPreviewMode) {
        context.papyrionDataStore.edit { it[Keys.DEFAULT_PREVIEW_MODE] = mode.name }
    }

    suspend fun setAutoSaveNotes(enabled: Boolean) {
        context.papyrionDataStore.edit { it[Keys.AUTO_SAVE_NOTES] = enabled }
    }

    suspend fun setShowTokenStats(enabled: Boolean) {
        context.papyrionDataStore.edit { it[Keys.SHOW_TOKEN_STATS] = enabled }
    }

    suspend fun setImageQuality(quality: ImageQualityOption) {
        context.papyrionDataStore.edit { it[Keys.IMAGE_QUALITY] = quality.name }
    }

    suspend fun setExportNaming(naming: ExportNamingOption) {
        context.papyrionDataStore.edit { it[Keys.EXPORT_NAMING] = naming.name }
    }

    suspend fun setActiveChips(chips: Set<ChipModifier>) {
        context.papyrionDataStore.edit { it[Keys.ACTIVE_CHIPS] = chips.map { c -> c.name }.toSet() }
    }

    suspend fun setSelectedTierId(tierId: String) {
        context.papyrionDataStore.edit { it[Keys.SELECTED_TIER_ID] = tierId }
    }

    suspend fun addPersonalApiKey(label: String, apiKey: String): PersonalApiKeyEntry {
        val trimmedKey = apiKey.trim()
        var resultEntry = PersonalApiKeyEntry(label = "API Key 1", apiKey = trimmedKey)
        context.papyrionDataStore.edit { prefs ->
            val current = readCurrentKeys(prefs).toMutableList()
            val existingIdx = current.indexOfFirst { it.apiKey == trimmedKey }
            val cleanLabel = label.trim()

            if (existingIdx >= 0) {
                val existing = current[existingIdx]
                resultEntry = existing.copy(label = cleanLabel.ifBlank { existing.label })
                current[existingIdx] = resultEntry
            } else {
                val autoLabel = cleanLabel.ifBlank { "API Key ${current.size + 1}" }
                resultEntry = PersonalApiKeyEntry(
                    id = UUID.randomUUID().toString(),
                    label = autoLabel,
                    apiKey = trimmedKey
                )
                current.add(resultEntry)
            }

            prefs[Keys.PERSONAL_API_KEYS_JSON] = serializeApiKeys(current)
            prefs[Keys.SELECTED_PERSONAL_KEY_ID] = resultEntry.id
            prefs.remove(Keys.LEGACY_PERSONAL_API_KEY)
            prefs[Keys.COOLDOWN_UNTIL_EPOCH_MS] = 0L
        }
        return resultEntry
    }

    suspend fun selectPersonalApiKey(keyId: String) {
        context.papyrionDataStore.edit { prefs ->
            val current = readCurrentKeys(prefs)
            if (current.any { it.id == keyId }) {
                prefs[Keys.PERSONAL_API_KEYS_JSON] = serializeApiKeys(current)
                prefs[Keys.SELECTED_PERSONAL_KEY_ID] = keyId
                prefs.remove(Keys.LEGACY_PERSONAL_API_KEY)
                prefs[Keys.COOLDOWN_UNTIL_EPOCH_MS] = 0L
            }
        }
    }

    suspend fun removePersonalApiKey(keyId: String) {
        context.papyrionDataStore.edit { prefs ->
            val updated = readCurrentKeys(prefs).filterNot { it.id == keyId }
            prefs[Keys.PERSONAL_API_KEYS_JSON] = serializeApiKeys(updated)
            prefs.remove(Keys.LEGACY_PERSONAL_API_KEY)
            if (updated.isEmpty()) {
                prefs.remove(Keys.SELECTED_PERSONAL_KEY_ID)
                prefs.remove(Keys.CACHED_PERSONAL_CANDIDATES_JSON)
                val curTier = prefs[Keys.SELECTED_TIER_ID].orEmpty()
                if (PapyrionAiCatalog.isPersonalTierId(curTier)) {
                    prefs[Keys.SELECTED_TIER_ID] = PapyrionAiCatalog.matchingBuiltInTierId(curTier)
                }
            } else {
                val curSelected = prefs[Keys.SELECTED_PERSONAL_KEY_ID].orEmpty()
                if (updated.none { it.id == curSelected }) {
                    prefs[Keys.SELECTED_PERSONAL_KEY_ID] = updated.first().id
                }
            }
            prefs[Keys.COOLDOWN_UNTIL_EPOCH_MS] = 0L
        }
    }

    suspend fun clearAllPersonalApiKeys() {
        context.papyrionDataStore.edit { prefs ->
            prefs.remove(Keys.PERSONAL_API_KEYS_JSON)
            prefs.remove(Keys.SELECTED_PERSONAL_KEY_ID)
            prefs.remove(Keys.LEGACY_PERSONAL_API_KEY)
            prefs.remove(Keys.CACHED_PERSONAL_CANDIDATES_JSON)
            val curTier = prefs[Keys.SELECTED_TIER_ID].orEmpty()
            if (PapyrionAiCatalog.isPersonalTierId(curTier)) {
                prefs[Keys.SELECTED_TIER_ID] = PapyrionAiCatalog.matchingBuiltInTierId(curTier)
            }
            prefs[Keys.COOLDOWN_UNTIL_EPOCH_MS] = 0L
        }
    }

    suspend fun setCachedPersonalCandidatesJson(json: String) {
        context.papyrionDataStore.edit { prefs ->
            prefs[Keys.CACHED_PERSONAL_CANDIDATES_JSON] = json
        }
    }

    suspend fun setCachedDiscoveredTiersJson(json: String) {
        context.papyrionDataStore.edit { prefs ->
            prefs[Keys.CACHED_DISCOVERED_TIERS_JSON] = json
        }
    }

    suspend fun setCooldownUntil(epochMs: Long) {
        context.papyrionDataStore.edit { it[Keys.COOLDOWN_UNTIL_EPOCH_MS] = epochMs }
    }

    suspend fun clearCooldown() {
        context.papyrionDataStore.edit { it[Keys.COOLDOWN_UNTIL_EPOCH_MS] = 0L }
    }

    private fun readCurrentKeys(prefs: Preferences): List<PersonalApiKeyEntry> {
        val parsed = deserializeApiKeys(prefs[Keys.PERSONAL_API_KEYS_JSON].orEmpty())
        if (parsed.isNotEmpty()) return parsed
        val legacy = prefs[Keys.LEGACY_PERSONAL_API_KEY].orEmpty().trim()
        return if (legacy.isNotBlank()) {
            listOf(PersonalApiKeyEntry(id = "legacy_key_1", label = "API Key 1", apiKey = legacy))
        } else {
            emptyList()
        }
    }

    private fun serializeApiKeys(keys: List<PersonalApiKeyEntry>): String {
        val array = JSONArray()
        keys.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("label", entry.label)
                    put("apiKey", entry.apiKey)
                }
            )
        }
        return array.toString()
    }

    private fun deserializeApiKeys(rawJson: String): List<PersonalApiKeyEntry> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val apiKey = obj.optString("apiKey").trim()
                    if (apiKey.isBlank()) continue
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val label = obj.optString("label").ifBlank { "API Key ${size + 1}" }
                    add(PersonalApiKeyEntry(id = id, label = label, apiKey = apiKey))
                }
            }
        }.getOrElse { emptyList() }
    }
}
