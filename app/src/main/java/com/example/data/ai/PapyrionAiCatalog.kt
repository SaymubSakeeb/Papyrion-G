package com.example.data.ai

import com.example.data.model.AiThinkingMode
import com.example.data.model.AiTierRank
import com.example.data.model.PapyrionAiTier
import com.example.data.model.PersonalModelCandidate
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.absoluteValue

object PapyrionAiCatalog {

    const val TIER_SWIFT_ID = "tier_swift"
    const val TIER_BALANCED_ID = "tier_balanced"
    const val TIER_SCHOLAR_PRO_ID = "tier_scholar_pro"
    const val DEFAULT_TIER_ID = TIER_SWIFT_ID

    const val PERSONAL_TIER_1_ID = "personal_tier_1"
    const val PERSONAL_TIER_2_ID = "personal_tier_2"
    const val PERSONAL_TIER_3_ID = "personal_tier_3"

    private val EXCLUDED_KEYWORDS = listOf(
        "embedding",
        "imagen",
        "veo",
        "tts",
        "audio",
        "live",
        "aqa",
        "robotics",
        "computer-use",
        "nano-banana",
        "bison",
        "gecko",
        "learnlm",
        "gemini-1.",
        "pro-vision",
        "image-generation",
        "-image",
        "lyria",
        "deep-research",
        "customtools",
        "thinking-exp",
        "-exp"
    )

    private val CODENAME_POOL = listOf(
        "Papyrion Aurora",
        "Papyrion Meridian",
        "Papyrion Zenith",
        "Papyrion Lumen",
        "Papyrion Solis",
        "Papyrion Atlas",
        "Papyrion Prism",
        "Papyrion Beacon",
        "Papyrion Horizon",
        "Papyrion Verve"
    )

    private val VERSION_REGEX = Regex("gemini-(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)

    val defaultTiers: List<PapyrionAiTier> = listOf(
        PapyrionAiTier(
            id = TIER_SWIFT_ID,
            displayName = "Papyrion Swift",
            capabilityLabel = "Fastest • Lowest token usage",
            description = "Rapid transcription using minimal reasoning tokens—ideal for everyday notes and large batches.",
            rank = AiTierRank.FAST,
            isRecommended = false,
            isNewlyDiscovered = false,
            isPersonalTier = false,
            internalModelId = "gemini-3.5-flash-lite",
            thinkingMode = AiThinkingMode.MINIMAL
        ),
        PapyrionAiTier(
            id = TIER_BALANCED_ID,
            displayName = "Papyrion Balanced",
            capabilityLabel = "Balanced • Strong handwriting & code",
            description = "Great mix of speed and accuracy for multi-page lectures, tables, and trace steps.",
            rank = AiTierRank.BALANCED,
            isRecommended = false,
            isNewlyDiscovered = false,
            isPersonalTier = false,
            internalModelId = "gemini-3.8-flash",
            thinkingMode = AiThinkingMode.LOW
        ),
        PapyrionAiTier(
            id = TIER_SCHOLAR_PRO_ID,
            displayName = "Papyrion Scholar Pro",
            capabilityLabel = "Most Advanced • Deep STEM & schematics",
            description = "Highest precision for dense circuits, derivations, marginal arrows, and complex rough work.",
            rank = AiTierRank.ADVANCED,
            isRecommended = false,
            isNewlyDiscovered = false,
            isPersonalTier = false,
            internalModelId = "gemini-4-hydrogen",
            thinkingMode = AiThinkingMode.LOW
        )
    )

    // Curated fallback chains ordered strongest -> weakest within each tier.
    private val fallbackPersonalCandidates: List<PersonalModelCandidate> = listOf(
        // Tier 1 (FAST)
        PersonalModelCandidate("gemini-flash-lite-latest", AiTierRank.FAST, 24576),
        PersonalModelCandidate("gemini-3.5-flash-lite", AiTierRank.FAST, 24576),
        PersonalModelCandidate("gemini-2.5-flash-lite", AiTierRank.FAST, 24576),
        PersonalModelCandidate("gemini-2.0-flash-lite", AiTierRank.FAST, 8192),
        // Tier 2 (BALANCED)
        PersonalModelCandidate("gemini-flash-latest", AiTierRank.BALANCED, 24576),
        PersonalModelCandidate("gemini-3.8-flash", AiTierRank.BALANCED, 24576),
        PersonalModelCandidate("gemini-3-flash-preview", AiTierRank.BALANCED, 24576),
        PersonalModelCandidate("gemini-2.5-flash", AiTierRank.BALANCED, 24576),
        PersonalModelCandidate("gemini-2.0-flash", AiTierRank.BALANCED, 8192),
        // Tier 3 (ADVANCED) — only proven public REST API model IDs as fallbacks;
        // newly released models discovered from /v1beta/models are included automatically.
        PersonalModelCandidate("gemini-pro-latest", AiTierRank.ADVANCED, 24576),
        PersonalModelCandidate("gemini-3-pro-preview", AiTierRank.ADVANCED, 24576),
        PersonalModelCandidate("gemini-2.5-pro", AiTierRank.ADVANCED, 24576)
    )

    fun isPersonalTierId(tierId: String): Boolean =
        tierId == PERSONAL_TIER_1_ID || tierId == PERSONAL_TIER_2_ID || tierId == PERSONAL_TIER_3_ID

    fun personalTierIdForRank(rank: AiTierRank): String = when (rank) {
        AiTierRank.FAST -> PERSONAL_TIER_1_ID
        AiTierRank.BALANCED -> PERSONAL_TIER_2_ID
        AiTierRank.ADVANCED -> PERSONAL_TIER_3_ID
    }

    fun builtInTierIdForRank(rank: AiTierRank): String = when (rank) {
        AiTierRank.FAST -> TIER_SWIFT_ID
        AiTierRank.BALANCED -> TIER_BALANCED_ID
        AiTierRank.ADVANCED -> TIER_SCHOLAR_PRO_ID
    }

    fun matchingPersonalTierId(currentTierId: String): String = when (currentTierId) {
        TIER_BALANCED_ID, PERSONAL_TIER_2_ID -> PERSONAL_TIER_2_ID
        TIER_SCHOLAR_PRO_ID, PERSONAL_TIER_3_ID -> PERSONAL_TIER_3_ID
        else -> PERSONAL_TIER_1_ID
    }

    fun matchingBuiltInTierId(currentTierId: String): String = when (currentTierId) {
        PERSONAL_TIER_2_ID, TIER_BALANCED_ID -> TIER_BALANCED_ID
        PERSONAL_TIER_3_ID, TIER_SCHOLAR_PRO_ID -> TIER_SCHOLAR_PRO_ID
        else -> TIER_SWIFT_ID
    }

    /**
     * Builds exactly 3 Personal Tiers (Tier 1, Tier 2, Tier 3) so users see a clean
     * 3-choice hierarchy instead of ~25 raw models.
     */
    fun buildPersonalTiers(discoveredCandidates: List<PersonalModelCandidate>): List<PapyrionAiTier> {
        val t1Pool = candidatesForRank(discoveredCandidates, AiTierRank.FAST)
        val t2Pool = candidatesForRank(discoveredCandidates, AiTierRank.BALANCED)
        val t3Pool = candidatesForRank(discoveredCandidates, AiTierRank.ADVANCED)

        return listOf(
            PapyrionAiTier(
                id = PERSONAL_TIER_1_ID,
                displayName = "Personal Tier 1",
                capabilityLabel = "Fastest • Dedicated personal key",
                description = "High-speed note conversion using minimal tokens. Best for clean handwriting, printed pages, and quick batches.",
                rank = AiTierRank.FAST,
                isRecommended = false,
                isNewlyDiscovered = true,
                isPersonalTier = true,
                candidateCount = t1Pool.size,
                internalModelId = t1Pool.first().modelId,
                thinkingMode = AiThinkingMode.MINIMAL
            ),
            PapyrionAiTier(
                id = PERSONAL_TIER_2_ID,
                displayName = "Personal Tier 2",
                capabilityLabel = "Balanced • Dedicated personal key",
                description = "Well-rounded accuracy and speed for lectures, structured tables, code snippets, and multi-page study notes.",
                rank = AiTierRank.BALANCED,
                isRecommended = false,
                isNewlyDiscovered = true,
                isPersonalTier = true,
                candidateCount = t2Pool.size,
                internalModelId = t2Pool.first().modelId,
                thinkingMode = AiThinkingMode.LOW
            ),
            PapyrionAiTier(
                id = PERSONAL_TIER_3_ID,
                displayName = "Personal Tier 3",
                capabilityLabel = "Most Advanced • Dedicated personal key",
                description = "Maximum analytical depth for dense STEM derivations, circuit schematics, proofs, and complex annotations.",
                rank = AiTierRank.ADVANCED,
                isRecommended = false,
                isNewlyDiscovered = true,
                isPersonalTier = true,
                candidateCount = t3Pool.size,
                internalModelId = t3Pool.first().modelId,
                thinkingMode = AiThinkingMode.LOW
            )
        )
    }

    /**
     * Returns all candidate models for [rank] sorted strictly from most powerful to weakest
     * (with stable models prioritized ahead of experimental/preview builds at equal strength).
     */
    fun candidatesForRank(
        discoveredCandidates: List<PersonalModelCandidate>,
        rank: AiTierRank
    ): List<PersonalModelCandidate> {
        val mergedById = LinkedHashMap<String, PersonalModelCandidate>()

        discoveredCandidates
            .filter { it.rank == rank && isSupportedNoteModelId(it.modelId, allowLegacy2x = true) }
            .forEach { mergedById[it.modelId.lowercase()] = it }

        if (mergedById.isEmpty()) {
            fallbackPersonalCandidates
                .filter { it.rank == rank }
                .forEach { mergedById[it.modelId.lowercase()] = it }
        } else {
            // Ensure at least one proven reliable baseline exists if discovery returned only preview/exp models
            val hasStableCandidate = mergedById.values.any { !isPreviewOrExp(it.modelId) }
            if (!hasStableCandidate) {
                fallbackPersonalCandidates
                    .filter { it.rank == rank && !isPreviewOrExp(it.modelId) }
                    .forEach { candidate ->
                        mergedById.putIfAbsent(candidate.modelId.lowercase(), candidate)
                    }
            }
        }

        return mergedById.values.sortedWith(
            compareByDescending<PersonalModelCandidate> { modelStrengthScore(it.modelId) }
                .thenBy { stabilitySortOrder(it.modelId) }
                .thenBy { it.modelId.lowercase() }
        )
    }

    fun mergeWithDefaults(discovered: List<PapyrionAiTier>): List<PapyrionAiTier> {
        val byModelId = LinkedHashMap<String, PapyrionAiTier>()
        defaultTiers.forEach { byModelId[it.internalModelId.lowercase()] = it }

        val usedDisplayNames = byModelId.values.map { it.displayName }.toMutableSet()

        discovered.forEach { candidate ->
            val key = candidate.internalModelId.trim().lowercase()
            if (key.isBlank()) return@forEach
            val existing = byModelId[key]
            if (existing != null) return@forEach

            val safeName = ensureBrandedName(candidate.displayName, key, usedDisplayNames)
            usedDisplayNames.add(safeName)
            byModelId[key] = candidate.copy(
                displayName = safeName,
                isNewlyDiscovered = true
            )
        }

        return byModelId.values.sortedWith(
            compareBy<PapyrionAiTier> { it.rank.sortOrder }
                .thenBy { it.displayName }
        )
    }

    fun resolveTier(
        personalTiers: List<PapyrionAiTier>,
        builtInTiers: List<PapyrionAiTier>,
        selectedTierId: String,
        hasPersonalKeys: Boolean
    ): PapyrionAiTier {
        if (hasPersonalKeys && isPersonalTierId(selectedTierId)) {
            personalTiers.firstOrNull { it.id == selectedTierId }?.let { return it }
        }
        val effectiveId = if (!hasPersonalKeys && isPersonalTierId(selectedTierId)) {
            matchingBuiltInTierId(selectedTierId)
        } else {
            selectedTierId
        }
        return builtInTiers.firstOrNull { it.id == effectiveId }
            ?: builtInTiers.firstOrNull { it.id == DEFAULT_TIER_ID }
            ?: defaultTiers.first()
    }

    suspend fun fetchRemoteBuiltInCatalog(databaseId: String): List<PapyrionAiTier> {
        return runCatching {
            val doc = FirebaseFirestore.getInstance(databaseId)
                .collection("catalog")
                .document("ai_engines")
                .get()
                .await()
            if (!doc.exists()) return emptyList()

            val rawList = doc.get("tiers") as? List<*> ?: return emptyList()
            val parsed = mutableListOf<PapyrionAiTier>()
            rawList.forEach { item ->
                val map = item as? Map<*, *> ?: return@forEach
                val modelId = (map["modelId"] as? String)?.trim().orEmpty()
                if (!isSupportedNoteModelId(modelId, allowLegacy2x = false)) return@forEach
                val rankStr = (map["rank"] as? String)?.uppercase().orEmpty()
                val rank = AiTierRank.entries.firstOrNull { it.name == rankStr }
                    ?: inferRankFromModelId(modelId)
                val thinkingStr = (map["thinkingMode"] as? String)?.uppercase().orEmpty()
                val thinkingMode = AiThinkingMode.entries.firstOrNull { it.name == thinkingStr }
                    ?: inferThinkingModeFromModelId(modelId)

                val candidateName = (map["displayName"] as? String)?.trim().orEmpty()
                val safeName = if (candidateName.isNotBlank() && !containsRawProviderToken(candidateName)) {
                    candidateName
                } else {
                    assignDeterministicCodename(modelId)
                }

                parsed.add(
                    PapyrionAiTier(
                        id = (map["id"] as? String)?.trim()?.takeIf { it.isNotBlank() }
                            ?: "tier_${modelId.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                        displayName = safeName,
                        capabilityLabel = (map["capabilityLabel"] as? String)?.takeIf {
                            it.isNotBlank() && !containsRawProviderToken(it)
                        } ?: capabilityLabelForRank(rank),
                        description = (map["description"] as? String)?.takeIf {
                            it.isNotBlank() && !containsRawProviderToken(it)
                        } ?: descriptionForRank(rank),
                        rank = rank,
                        isRecommended = false,
                        isNewlyDiscovered = true,
                        isPersonalTier = false,
                        internalModelId = modelId,
                        thinkingMode = thinkingMode
                    )
                )
            }
            parsed
        }.getOrElse { emptyList() }
    }

    suspend fun discoverPersonalCandidates(apiKey: String): Result<List<PersonalModelCandidate>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmedKey = apiKey.trim()
                if (trimmedKey.isBlank()) error("Enter an API key first.")

                val encodedKey = URLEncoder.encode(trimmedKey, "UTF-8")
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$encodedKey&pageSize=100")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12_000
                    readTimeout = 15_000
                }
                try {
                    val code = conn.responseCode
                    val bodyStream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val bodyText = bodyStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) {
                        val parsedErr = runCatching {
                            JSONObject(bodyText).optJSONObject("error")?.optString("message")
                        }.getOrNull()
                        val safeMessage = when (code) {
                            400, 401, 403 -> "API key was rejected (HTTP $code). Check the key and try again."
                            429 -> "API key hit a temporary rate limit (429)."
                            else -> parsedErr?.takeIf { it.isNotBlank() && !containsRawProviderToken(it) }
                                ?: "Could not verify available AI engines (HTTP $code)."
                        }
                        error(safeMessage)
                    }

                    val json = JSONObject(bodyText)
                    val modelsArray = json.optJSONArray("models") ?: JSONArray()
                    val discovered = mutableListOf<PersonalModelCandidate>()

                    for (i in 0 until modelsArray.length()) {
                        val obj = modelsArray.optJSONObject(i) ?: continue
                        val rawName = obj.optString("name").removePrefix("models/").trim()
                        if (!isSupportedNoteModelId(rawName, allowLegacy2x = true)) continue

                        val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                        var supportsGenerate = false
                        for (m in 0 until methods.length()) {
                            if (methods.optString(m) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                        if (!supportsGenerate) continue

                        val limit = obj.optInt("outputTokenLimit", 24576).coerceIn(4096, 24576)
                        discovered.add(
                            PersonalModelCandidate(
                                modelId = rawName,
                                rank = inferRankFromModelId(rawName),
                                outputTokenLimit = limit
                            )
                        )
                    }
                    discovered
                } finally {
                    conn.disconnect()
                }
            }
        }

    fun serializePersonalCandidates(candidates: List<PersonalModelCandidate>): String {
        val array = JSONArray()
        candidates.forEach { c ->
            array.put(
                JSONObject().apply {
                    put("modelId", c.modelId)
                    put("rank", c.rank.name)
                    put("outputTokenLimit", c.outputTokenLimit)
                }
            )
        }
        return array.toString()
    }

    fun deserializePersonalCandidates(rawJson: String): List<PersonalModelCandidate> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val modelId = obj.optString("modelId").trim()
                    if (!isSupportedNoteModelId(modelId, allowLegacy2x = true)) continue
                    val rank = AiTierRank.entries.firstOrNull { it.name == obj.optString("rank") }
                        ?: inferRankFromModelId(modelId)
                    val limit = obj.optInt("outputTokenLimit", 24576).coerceIn(4096, 24576)
                    add(PersonalModelCandidate(modelId = modelId, rank = rank, outputTokenLimit = limit))
                }
            }
        }.getOrElse { emptyList() }
    }

    fun serializeTiers(tiers: List<PapyrionAiTier>): String {
        val extras = tiers.filter { extra ->
            !extra.isPersonalTier &&
                defaultTiers.none { it.internalModelId.equals(extra.internalModelId, ignoreCase = true) }
        }
        val array = JSONArray()
        extras.forEach { tier ->
            array.put(
                JSONObject().apply {
                    put("id", tier.id)
                    put("displayName", tier.displayName)
                    put("capabilityLabel", tier.capabilityLabel)
                    put("description", tier.description)
                    put("rank", tier.rank.name)
                    put("internalModelId", tier.internalModelId)
                    put("thinkingMode", tier.thinkingMode.name)
                }
            )
        }
        return array.toString()
    }

    fun deserializeTiers(rawJson: String): List<PapyrionAiTier> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val modelId = obj.optString("internalModelId").trim()
                    if (!isSupportedNoteModelId(modelId, allowLegacy2x = false)) continue
                    val rank = AiTierRank.entries.firstOrNull { it.name == obj.optString("rank") }
                        ?: inferRankFromModelId(modelId)
                    val thinking = AiThinkingMode.entries.firstOrNull { it.name == obj.optString("thinkingMode") }
                        ?: inferThinkingModeFromModelId(modelId)
                    val name = obj.optString("displayName").takeIf {
                        it.isNotBlank() && !containsRawProviderToken(it)
                    } ?: assignDeterministicCodename(modelId)

                    add(
                        PapyrionAiTier(
                            id = obj.optString("id").ifBlank {
                                "tier_${modelId.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                            },
                            displayName = name,
                            capabilityLabel = obj.optString("capabilityLabel").takeIf {
                                it.isNotBlank() && !containsRawProviderToken(it)
                            } ?: capabilityLabelForRank(rank),
                            description = obj.optString("description").takeIf {
                                it.isNotBlank() && !containsRawProviderToken(it)
                            } ?: descriptionForRank(rank),
                            rank = rank,
                            isRecommended = false,
                            isNewlyDiscovered = true,
                            isPersonalTier = false,
                            internalModelId = modelId,
                            thinkingMode = thinking
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun isSupportedNoteModelId(modelId: String, allowLegacy2x: Boolean): Boolean {
        val lower = modelId.trim().lowercase()
        if (lower.isBlank() || "gemini" !in lower) return false
        if (!allowLegacy2x && ("gemini-2.0" in lower || "gemini-2.5" in lower)) return false
        return EXCLUDED_KEYWORDS.none { it in lower }
    }

    private fun inferRankFromModelId(modelId: String): AiTierRank {
        val lower = modelId.lowercase()
        return when {
            "lite" in lower -> AiTierRank.FAST
            "pro" in lower || "ultra" in lower || "hydrogen" in lower || "gemini-4" in lower || "gemini-5" in lower ->
                AiTierRank.ADVANCED
            else -> AiTierRank.BALANCED
        }
    }

    private fun inferThinkingModeFromModelId(modelId: String): AiThinkingMode {
        val lower = modelId.lowercase()
        return if ("flash-lite" in lower) AiThinkingMode.MINIMAL else AiThinkingMode.LOW
    }

    /**
     * Numeric strength score used to sort models from weakest -> strongest within each tier.
     */
    private fun modelStrengthScore(modelId: String): Int {
        val lower = modelId.lowercase()
        val version = VERSION_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val baseScore = when {
            version != null -> (version * 100.0).toInt()
            "latest" in lower -> 390
            else -> 340
        }
        val variantBias = when {
            "lite" in lower -> 0
            "flash" in lower -> 10
            "pro" in lower -> 20
            "ultra" in lower || "hydrogen" in lower -> 30
            else -> 15
        }
        return baseScore + variantBias
    }

    private fun isPreviewOrExp(modelId: String): Boolean {
        val lower = modelId.lowercase()
        return "exp" in lower || "preview" in lower || "thinking" in lower
    }

    private fun stabilitySortOrder(modelId: String): Int {
        val lower = modelId.lowercase()
        return when {
            "exp" in lower || "thinking" in lower -> 2
            "preview" in lower -> 1
            else -> 0
        }
    }

    private fun capabilityLabelForRank(rank: AiTierRank): String = when (rank) {
        AiTierRank.FAST -> "Fastest • Auto-unlocked rapid engine"
        AiTierRank.BALANCED -> "Balanced • Auto-unlocked versatile engine"
        AiTierRank.ADVANCED -> "Most Advanced • Auto-unlocked deep STEM engine"
    }

    private fun descriptionForRank(rank: AiTierRank): String = when (rank) {
        AiTierRank.FAST -> "Automatically discovered lightweight tier optimized for fast page throughput."
        AiTierRank.BALANCED -> "Automatically discovered general-purpose tier for clean handwriting and structured notes."
        AiTierRank.ADVANCED -> "Automatically discovered high-reasoning tier for complex circuits, proofs, and multi-page batches."
    }

    private fun containsRawProviderToken(text: String): Boolean {
        return text.contains("gemini", ignoreCase = true)
    }

    private fun assignDeterministicCodename(modelId: String): String {
        val hash = modelId.lowercase().hashCode().absoluteValue
        return CODENAME_POOL[hash % CODENAME_POOL.size]
    }

    private fun ensureBrandedName(
        candidate: String,
        modelId: String,
        usedNames: Set<String>
    ): String {
        val base = if (candidate.isNotBlank() && !containsRawProviderToken(candidate)) {
            candidate
        } else {
            assignDeterministicCodename(modelId)
        }
        if (base !in usedNames) return base
        for (poolName in CODENAME_POOL) {
            if (poolName !in usedNames) return poolName
        }
        var suffix = 2
        while ("$base $suffix" in usedNames) suffix++
        return "$base $suffix"
    }
}
