package com.example.data.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.model.AiThinkingMode
import com.example.data.model.AiTierRank
import com.example.data.model.ChipModifier
import com.example.data.model.NoteInputPage
import com.example.data.model.PapyrionAiTier
import com.example.data.model.PersonalApiKeyEntry
import com.example.data.model.PersonalModelCandidate
import com.example.util.isOfflineThrowable
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "PapyrionAiService"
private const val PRIMARY_BASE_TIMEOUT_MS = 35_000L
private const val PRIMARY_PER_PAGE_MS = 8_000L
private const val PRIMARY_MAX_TIMEOUT_MS = 180_000L
private const val FALLBACK_BASE_TIMEOUT_MS = 45_000L
private const val FALLBACK_PER_PAGE_MS = 10_000L
private const val FALLBACK_MAX_TIMEOUT_MS = 180_000L
private const val MAX_OUTPUT_TOKENS = 24576

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val RATE_LIMIT_REGEX = Regex("\\b429\\b|rate.?limit|quota|resource.?exhausted|too many requests", RegexOption.IGNORE_CASE)
private val RETRY_SECONDS_REGEX = Regex("(?:retry(?:\\s+in|\\s+after)?[:\\s]+)?(\\d+(?:\\.\\d+)?)\\s*s", RegexOption.IGNORE_CASE)
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface ConversionChunk {
    data class Streaming(val accumulatedMarkdown: String) : ConversionChunk
    data class Completed(
        val finalMarkdown: String,
        val finishReason: String? = null,
        val isTruncated: Boolean = false
    ) : ConversionChunk
}

private data class StreamOutcome(
    val markdown: String,
    val finishReason: String? = null,
    val isTruncated: Boolean = false
)

class PapyrionRateLimitException(
    message: String,
    val retryAfterSeconds: Long = 60L
) : Exception(message)

class PapyrionOfflineException(
    message: String = "You're Offline. Connect to Wi-Fi or mobile data and try again."
) : Exception(message)

class PapyrionTierFailedException(
    val tierDisplayName: String,
    val isRateLimit: Boolean = false,
    message: String
) : Exception(message)

class PapyrionResponseStoppedException(
    val finishReason: String,
    val isSafetyOrPolicy: Boolean = false,
    message: String
) : Exception(message)

private class PersonalKeyAuthException(message: String) : Exception(message)
private class PersonalThinkingUnsupportedException(message: String) : Exception(message)
private class PersonalModelNotFoundException(message: String) : Exception(message)

class PapyrionAiService {

    private val masterSystemInstructionText = """
        You are Papyrion, a high-precision academic note-to-Markdown converter.
        Convert the provided page(s) (handwriting, printed text, PDFs, diagrams, code, trace tables, and rough work) into clean, token-efficient Markdown that another AI can later read and reconstruct completely without seeing the original image.

        STRICT EXTRACTION & RECONSTRUCTION RULES:

        1. IGNORE NOTEBOOK & PAGE NOISE:
        - Completely ignore ruled notebook lines, spiral bindings, faint ink bleed-through from the reverse page, background watermarks, and decorative page headers/footers/URLs (such as notebook brand websites) unless they are explicitly part of the study notes.

        2. PRESERVE POINTER, ARRAY & PASS DIAGRAMS (NEVER SKIP):
        - Whenever the page shows array boxes, index labels, pointer movements (`l`, `m`, `h`, `i`, `j`, `k`), shrinking search windows, or pass-by-pass sorting states, transcribe them explicitly as compact step chains or ASCII/Markdown array blocks.
        - Example format:
          - Search window progression: `[10, 14, 18, 22, 26, 30, 34] (l=0, m=3, h=6) -> [26, 30, 34] (l=4, m=5, h=6) -> [26] (l=4, m=4, h=4)`
          - Sorting pass progression: `[10, 9, 6, 8, 7] -> Pass 1: [9, 6, 8, 7, 10] -> Final: [6, 7, 8, 9, 10]`

        3. CAPTURE MARGINAL NOTES & ARROW LABELS:
        - Extract all side notes, arrow annotations, variable role labels (e.g., `min`, `current`, `total box`, `Descending`), and conceptual reminders (e.g., *"i is not index, it indicates how many values sorted"*) as `> [!NOTE]` callouts or concise inline annotations directly next to the relevant step or line.

        4. ROUGH WORK & CROSSED-OUT REVISIONS:
        - Do not silently discard crossed-out variable traces, scratch comparisons, or revised calculations. Unless `[CHIP: Clean Notes]` is active without `[CHIP: Keep Rough Work]`, place scratchpad traces and crossed-out attempts inside:
          `<details><summary>Rough Work & Revisions</summary>...</details>`

        5. CODE FIDELITY VS. BUG FIXES:
        - Transcribe handwritten code **faithfully as written** inside fenced code blocks (e.g., ```c), preserving original variable names, casing, and student typos/bugs so the student sees what is actually in their notebook.
        - Immediately below the code block, if there are syntax typos or logic bugs (such as swapped loop indices or missing semicolons), list them separately inside a `> [!TIP] Code Notes & Fixes` callout instead of silently altering the original code.

        6. HIGH-FIDELITY VISUAL SPECS (EEE CIRCUITS, PHYSICS, GRAPHS, GEOMETRY):
        - When a diagram, circuit, physics setup, graph, or geometry figure appears, output a structured `### Visual Spec: <Title>` block containing:
          - **Type:** Circuit / Free-Body Diagram / Graph / Geometry / Block Diagram
          - **Components & Values:** Every label, value, and unit (`R1 = 10 kΩ`, `V_cc = 12 V`, `θ = 30°`)
          - **Connections & Directions:** Node-by-node wiring, polarities, current/force arrows, axes/ranges, and spatial layout
          - **Given vs. Unknown:** Known values and target quantity to solve for
          - Keep Visual Specs strictly factual about what appears on the page—omit raw meta-comments or speculative commentary.

        7. UNIVERSAL SUBJECT SCHEMAS (ADAPT BY CONTENT):
        - **Circuits & Electronics (EEE):** Node-to-node connections, component values/tolerances/units, polarity/current directions, sources, and what is given vs. solved.
        - **Physics & Mechanics:** Coordinate frame/axes, bodies/masses/angles, force/velocity/field vectors with magnitudes & directions, boundary/initial conditions, and target quantities.
        - **Chemistry & Lab Notes:** Chemical equations/stoichiometry, reaction conditions (temp, pressure, catalysts, pH), apparatus/setup details, and units/significant figures.
        - **Math, Calculus & Proofs:** Given assumptions, definitions, step-by-step transformations in LaTeX (`${'$'}...${'$'}` / `${'$'}${'$'}...${'$'}${'$'}`), and final result/domain restrictions.
        - **Graphs, Plots & Geometry:** Axis labels & units, scale/ticks, curve trends or key coordinates, geometric labels/angles/parallelism/congruence marks.
        - **Text, Law, Medicine & Humanities:** Hierarchies, definitions, distinctions/exceptions, marginal callouts (`> [!NOTE]`), and source/citation markers without inventing missing text.

        8. NO-SILENT-GUESSING, TABLES & CONFIDENCE RULE:
        - Format inline math as `${'$'}...${'$'}` and display equations/derivations as `${'$'}${'$'}...${'$'}${'$'}`. Convert hand-drawn trace tables into clean Markdown tables.
        - Never fabricate illegible words or cut-off content—mark unclear handwriting/numbers/symbols as `[? <best guess>]` and clipped/cropped sections as `[? truncated / off-page]`.
        - Never silently rewrite wrong formulas, swapped signs, or buggy code inside the primary transcription—keep the raw transcription faithful, and put corrections or explanations in a separate `> [!TIP] Code Notes & Fixes` or `> [!NOTE]` block.

        9. TOKEN EFFICIENCY:
        - Output zero conversational filler or preamble. Keep formatting crisp, structured, and token-dense so downstream AI chats use minimal tokens. Output ONLY the Markdown document directly (never wrap the entire output in outer ```markdown fences).

        10. MULTI-PAGE COMPLETENESS (CRITICAL):
        - When multiple pages (`Page 1` through `Page N`) are provided, you MUST transcribe and cover EVERY SINGLE attached page sequentially from Page 1 to Page N.
        - Never stop early, skip middle or later pages, or summarize away an entire page. Preserve continuity across page breaks so every heading, diagram, formula, table, and side note on every page appears in the final Markdown.
    """.trimIndent()

    private val systemPromptContent: Content by lazy {
        content { text(masterSystemInstructionText) }
    }

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    private fun getOrCreateKeylessModel(modelId: String, thinkingMode: AiThinkingMode): GenerativeModel {
        val key = "${modelId}_${thinkingMode.name}"
        return modelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelId,
                systemInstruction = systemPromptContent,
                generationConfig = generationConfig {
                    maxOutputTokens = MAX_OUTPUT_TOKENS
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = when (thinkingMode) {
                            AiThinkingMode.MINIMAL -> ThinkingLevel.MINIMAL
                            AiThinkingMode.LOW -> ThinkingLevel.LOW
                        }
                    }
                }
            )
        }
    }

    private fun buildKeylessFailoverChain(selectedTier: PapyrionAiTier): List<PapyrionAiTier> {
        val swift = PapyrionAiCatalog.defaultTiers.first { it.id == PapyrionAiCatalog.TIER_SWIFT_ID }
        val balanced = PapyrionAiCatalog.defaultTiers.first { it.id == PapyrionAiCatalog.TIER_BALANCED_ID }
        val scholar = PapyrionAiCatalog.defaultTiers.first { it.id == PapyrionAiCatalog.TIER_SCHOLAR_PRO_ID }
        val rawChain = when (selectedTier.rank) {
            AiTierRank.ADVANCED -> listOf(selectedTier, scholar, balanced, swift)
            AiTierRank.BALANCED -> listOf(selectedTier, balanced, swift)
            AiTierRank.FAST -> listOf(selectedTier, swift, balanced)
        }
        return rawChain.distinctBy { it.internalModelId.lowercase() }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun isRateLimitError(e: Exception): Boolean {
        if (e is QuotaExceededException) return true
        return RATE_LIMIT_REGEX.containsMatchIn(e.message.orEmpty())
    }

    private fun extractRetrySeconds(message: String?): Long {
        if (message.isNullOrBlank()) return 60L
        val match = RETRY_SECONDS_REGEX.find(message)
        val parsed = match?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.toLong()
        return (parsed ?: 60L).coerceIn(15L, 300L)
    }

    private suspend fun <T> runKeylessWithFallback(
        selectedTier: PapyrionAiTier,
        pageCount: Int,
        isOnline: () -> Boolean,
        block: suspend (GenerativeModel) -> T
    ): T {
        val chain = buildKeylessFailoverChain(selectedTier)
        val baseTimeoutMs = (PRIMARY_BASE_TIMEOUT_MS + pageCount * PRIMARY_PER_PAGE_MS)
            .coerceAtMost(PRIMARY_MAX_TIMEOUT_MS)

        var lastError: Exception? = null
        var lastStoppedError: PapyrionResponseStoppedException? = null
        chain.forEachIndexed { idx, candidateTier ->
            val model = getOrCreateKeylessModel(candidateTier.internalModelId, candidateTier.thinkingMode)
            val attemptTimeoutMs = if (idx == 0) {
                baseTimeoutMs
            } else {
                (FALLBACK_BASE_TIMEOUT_MS + pageCount * FALLBACK_PER_PAGE_MS)
                    .coerceAtMost(FALLBACK_MAX_TIMEOUT_MS)
            }
            val hasNext = idx < chain.lastIndex

            try {
                return withTimeout(attemptTimeoutMs) { block(model) }
            } catch (e: PapyrionResponseStoppedException) {
                lastError = e
                lastStoppedError = e
                if (e.isSafetyOrPolicy || !hasNext) {
                    throw e
                }
                Log.w(TAG, "${candidateTier.displayName} stopped early (${e.finishReason}) with empty output; failing over", e)
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                if (!hasNext) throw lastStoppedError ?: e
                Log.w(TAG, "${candidateTier.displayName} timed out after ${attemptTimeoutMs}ms; failing over", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (isOfflineThrowable(e) && !isOnline()) {
                    throw PapyrionOfflineException()
                }
                val transient = isTransientAiFailure(e) || isRateLimitError(e)
                if (!transient || !hasNext) {
                    if (isRateLimitError(e)) {
                        val waitSec = extractRetrySeconds(e.message)
                        throw PapyrionRateLimitException(
                            message = "Shared AI pool is busy (429). Wait ${waitSec}s, switch to another tier, or use your own API key.",
                            retryAfterSeconds = waitSec
                        )
                    }
                    lastStoppedError?.let { throw it }
                    throw PapyrionTierFailedException(
                        tierDisplayName = selectedTier.displayName,
                        isRateLimit = false,
                        message = "${selectedTier.displayName} could not complete this request. Please switch to another tier and try again."
                    )
                }
                Log.w(TAG, "${candidateTier.displayName} hit transient limit; failing over to next tier", e)
            }
        }

        throw lastStoppedError ?: lastError ?: Exception("Conversion failed across available AI tiers.")
    }

    fun convertNotesStream(
        pages: List<NoteInputPage>,
        extraText: String,
        activeChips: Set<ChipModifier>,
        selectedTier: PapyrionAiTier = PapyrionAiCatalog.defaultTiers.first(),
        personalApiKeys: List<PersonalApiKeyEntry> = emptyList(),
        selectedPersonalKeyId: String = "",
        personalCandidates: List<PersonalModelCandidate> = emptyList(),
        isOnline: () -> Boolean = { true }
    ): Flow<ConversionChunk> = flow {
        val promptHeader = buildPromptHeader(pages, extraText, activeChips)

        val outcome = if (selectedTier.isPersonalTier && personalApiKeys.isNotEmpty()) {
            runPersonalKeysWithFallback(
                selectedTier = selectedTier,
                personalApiKeys = personalApiKeys,
                selectedPersonalKeyId = selectedPersonalKeyId,
                personalCandidates = personalCandidates,
                promptHeader = promptHeader,
                pages = pages,
                isOnline = isOnline,
                onChunk = { accumulated -> emit(ConversionChunk.Streaming(accumulated)) }
            )
        } else {
            val builtInTier = if (selectedTier.isPersonalTier) {
                PapyrionAiCatalog.defaultTiers.firstOrNull { it.rank == selectedTier.rank }
                    ?: PapyrionAiCatalog.defaultTiers.first()
            } else {
                selectedTier
            }
            runBuiltInKeyless(builtInTier, promptHeader, pages, isOnline) { accumulated ->
                emit(ConversionChunk.Streaming(accumulated))
            }
        }

        if (outcome.markdown.isBlank()) {
            throw PapyrionTierFailedException(
                tierDisplayName = selectedTier.displayName,
                isRateLimit = false,
                message = "${selectedTier.displayName} returned an empty response. Please switch to another tier and try again."
            )
        }
        emit(
            ConversionChunk.Completed(
                finalMarkdown = outcome.markdown.trim(),
                finishReason = outcome.finishReason,
                isTruncated = outcome.isTruncated
            )
        )
    }.flowOn(Dispatchers.IO)

    private suspend fun runBuiltInKeyless(
        builtInTier: PapyrionAiTier,
        promptHeader: String,
        pages: List<NoteInputPage>,
        isOnline: () -> Boolean,
        onChunk: suspend (String) -> Unit
    ): StreamOutcome {
        val userPrompt = content {
            text(promptHeader)
            pages.forEachIndexed { index, page ->
                text("--- Page ${index + 1} of ${pages.size} (${page.label}) ---")
                image(page.bitmap)
            }
        }
        return runKeylessWithFallback(builtInTier, pages.size, isOnline) { model ->
            val accumulated = StringBuilder()
            var lastFinishReason: String? = null
            var promptBlockReason: String? = null
            var promptBlockMessage: String? = null

            fun inspectResponse(resp: GenerateContentResponse?) {
                if (resp == null) return
                resp.promptFeedback?.let { fb ->
                    val bReason = fb.blockReason?.name?.trim()
                    if (!bReason.isNullOrEmpty() && !bReason.equals("UNSPECIFIED", ignoreCase = true)) {
                        promptBlockReason = bReason
                    }
                    val bMsg = fb.blockReasonMessage?.trim()
                    if (!bMsg.isNullOrEmpty()) {
                        promptBlockMessage = bMsg
                    }
                }
                val fReason = resp.candidates.firstOrNull()?.finishReason?.name?.trim()
                if (!fReason.isNullOrEmpty() && !fReason.equals("UNSPECIFIED", ignoreCase = true)) {
                    lastFinishReason = fReason
                }
            }

            try {
                model.generateContentStream(userPrompt).collect { chunk ->
                    inspectResponse(chunk)
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
            } catch (e: ResponseStoppedException) {
                inspectResponse(e.response)
                if (lastFinishReason == null) {
                    lastFinishReason = e.response.candidates.firstOrNull()?.finishReason?.name ?: "OTHER"
                }
            } catch (e: PromptBlockedException) {
                inspectResponse(e.response)
                if (promptBlockReason == null) {
                    promptBlockReason = e.response?.promptFeedback?.blockReason?.name ?: "SAFETY"
                }
            }

            finalizeStreamOutcome(
                rawText = accumulated.toString(),
                finishReason = lastFinishReason,
                promptBlockReason = promptBlockReason,
                promptBlockMessage = promptBlockMessage,
                onChunk = onChunk
            )
        }
    }

    /**
     * Executes Personal Tier conversion silently from most powerful to weakest:
     * 1. Personal Tier 3 (strongest -> weakest models across saved keys)
     * 2. Personal Tier 2 (strongest -> weakest models across saved keys)
     * 3. Personal Tier 1 (strongest -> weakest models across saved keys)
     * 4. Built-In AI pool as a last resort while online and not safety-blocked.
     * Switches happen silently with no tier-switch message shown to the user.
     */
    private suspend fun runPersonalKeysWithFallback(
        selectedTier: PapyrionAiTier,
        personalApiKeys: List<PersonalApiKeyEntry>,
        selectedPersonalKeyId: String,
        personalCandidates: List<PersonalModelCandidate>,
        promptHeader: String,
        pages: List<NoteInputPage>,
        isOnline: () -> Boolean,
        onChunk: suspend (String) -> Unit
    ): StreamOutcome {
        val orderedKeys = buildList {
            personalApiKeys.firstOrNull { it.id == selectedPersonalKeyId }?.let { add(it) }
            personalApiKeys.filter { it.id != selectedPersonalKeyId }.forEach { add(it) }
        }

        val rankOrder = when (selectedTier.rank) {
            AiTierRank.ADVANCED -> listOf(AiTierRank.ADVANCED, AiTierRank.BALANCED, AiTierRank.FAST)
            AiTierRank.BALANCED -> listOf(AiTierRank.BALANCED, AiTierRank.FAST)
            AiTierRank.FAST -> listOf(AiTierRank.FAST)
        }

        val encodedPartsArray = buildEncodedPartsArray(promptHeader, pages)
        val advancedAttemptTimeoutMs = (28_000L + pages.size * 5_000L).coerceAtMost(65_000L)
        val standardAttemptTimeoutMs = (40_000L + pages.size * 8_000L).coerceAtMost(150_000L)

        var lastError: Exception? = null
        var lastStoppedError: PapyrionResponseStoppedException? = null
        var sawRateLimit = false
        val deadModelIds = mutableSetOf<String>()
        val rejectedKeyIds = mutableSetOf<String>()

        for (rank in rankOrder) {
            val rankCandidates = PapyrionAiCatalog.candidatesForRank(personalCandidates, rank).take(4)
            val timeoutMs = if (rank == AiTierRank.ADVANCED) {
                advancedAttemptTimeoutMs
            } else {
                standardAttemptTimeoutMs
            }

            for (keyEntry in orderedKeys) {
                if (keyEntry.id in rejectedKeyIds) continue
                for (candidate in rankCandidates) {
                    val modelKey = candidate.modelId.lowercase()
                    if (modelKey in deadModelIds) continue

                    currentCoroutineContext().ensureActive()
                    if (!isOnline()) {
                        throw PapyrionOfflineException()
                    }
                    try {
                        val outcome = streamWithPersonalApiKey(
                            candidate = candidate,
                            apiKey = keyEntry.apiKey.trim(),
                            encodedPartsArray = encodedPartsArray,
                            timeoutMs = timeoutMs,
                            includeThinkingConfig = supportsThinkingConfig(candidate.modelId),
                            isOnline = isOnline,
                            onChunk = onChunk
                        )
                        if (outcome.markdown.isNotBlank()) {
                            return outcome
                        }
                    } catch (e: PersonalThinkingUnsupportedException) {
                        try {
                            val retryOutcome = streamWithPersonalApiKey(
                                candidate = candidate,
                                apiKey = keyEntry.apiKey.trim(),
                                encodedPartsArray = encodedPartsArray,
                                timeoutMs = timeoutMs,
                                includeThinkingConfig = false,
                                isOnline = isOnline,
                                onChunk = onChunk
                            )
                            if (retryOutcome.markdown.isNotBlank()) {
                                return retryOutcome
                            }
                        } catch (retryErr: PapyrionResponseStoppedException) {
                            if (retryErr.isSafetyOrPolicy) throw retryErr
                            lastStoppedError = retryErr
                            lastError = retryErr
                            Log.w(TAG, "Retry stopped early (${retryErr.finishReason}) on ${candidate.modelId}", retryErr)
                        } catch (retryErr: PersonalModelNotFoundException) {
                            deadModelIds.add(modelKey)
                            lastError = retryErr
                            Log.w(TAG, "Model ${candidate.modelId} unavailable (404); skipping across remaining keys")
                        } catch (retryErr: Exception) {
                            if (retryErr is CancellationException || retryErr is PapyrionOfflineException) {
                                throw retryErr
                            }
                            if (retryErr is PapyrionRateLimitException) sawRateLimit = true
                            lastError = retryErr
                            Log.w(TAG, "Retry without thinkingConfig failed on ${candidate.modelId}", retryErr)
                        }
                    } catch (e: PersonalModelNotFoundException) {
                        deadModelIds.add(modelKey)
                        lastError = e
                        Log.w(TAG, "Model ${candidate.modelId} unavailable (404); skipping across remaining keys")
                    } catch (e: PapyrionResponseStoppedException) {
                        if (e.isSafetyOrPolicy) throw e
                        lastStoppedError = e
                        lastError = e
                        Log.w(TAG, "Candidate ${candidate.modelId} stopped early (${e.finishReason}) with empty output; trying next", e)
                    } catch (e: PersonalKeyAuthException) {
                        rejectedKeyIds.add(keyEntry.id)
                        lastError = e
                        Log.w(TAG, "API key '${keyEntry.label}' rejected; skipping key")
                        break
                    } catch (e: PapyrionOfflineException) {
                        throw e
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: TimeoutCancellationException) {
                        currentCoroutineContext().ensureActive()
                        lastError = e
                        Log.w(TAG, "Timeout (${timeoutMs}ms) on ${candidate.modelId} with '${keyEntry.label}'; trying next", e)
                    } catch (e: Exception) {
                        if (isOfflineThrowable(e) && !isOnline()) {
                            throw PapyrionOfflineException()
                        }
                        if (e is PapyrionRateLimitException || isRateLimitError(e)) {
                            sawRateLimit = true
                        }
                        lastError = e
                        Log.w(TAG, "Candidate ${candidate.modelId} failed on '${keyEntry.label}'; trying next", e)
                    }
                }
            }
        }

        // Silent last-resort fallback to Built-In AI pool if all personal tiers/keys failed.
        if (isOnline()) {
            val builtInFallback = PapyrionAiCatalog.defaultTiers.firstOrNull { it.rank == selectedTier.rank }
                ?: PapyrionAiCatalog.defaultTiers.firstOrNull { it.id == PapyrionAiCatalog.TIER_BALANCED_ID }
                ?: PapyrionAiCatalog.defaultTiers.first()
            Log.w(TAG, "All personal candidates failed for ${selectedTier.displayName}; falling back silently to Built-In AI (${builtInFallback.displayName})", lastError)
            try {
                val builtInOutcome = runBuiltInKeyless(
                    builtInTier = builtInFallback,
                    promptHeader = promptHeader,
                    pages = pages,
                    isOnline = isOnline,
                    onChunk = onChunk
                )
                if (builtInOutcome.markdown.isNotBlank()) {
                    return builtInOutcome
                }
            } catch (e: PapyrionOfflineException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: PapyrionResponseStoppedException) {
                if (e.isSafetyOrPolicy) throw e
                lastStoppedError = e
                lastError = e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Built-In fallback also failed after personal tier exhaustion", e)
            }
        }

        if (lastStoppedError != null && !sawRateLimit) {
            throw lastStoppedError
        }

        val reasonHint = if (sawRateLimit) {
            "${selectedTier.displayName} hit usage limits across your saved API key(s). Wait a moment or try again."
        } else {
            "${selectedTier.displayName} could not complete this conversion across available engines. Please try again."
        }
        Log.w(TAG, "All candidates failed for ${selectedTier.displayName}", lastError)
        throw PapyrionTierFailedException(
            tierDisplayName = selectedTier.displayName,
            isRateLimit = sawRateLimit,
            message = reasonHint
        )
    }

    private fun buildPromptHeader(
        pages: List<NoteInputPage>,
        extraText: String,
        activeChips: Set<ChipModifier>
    ): String {
        val chipSection = if (activeChips.isEmpty()) {
            "None selected — apply balanced Extraction & Reconstruction Rules."
        } else {
            activeChips.joinToString("\n") { "- ${it.promptInstruction}" }
        }
        return buildString {
            appendLine("ACTIVE CHIP MODIFIERS (APPLY WHEN ENABLED):")
            appendLine(chipSection)
            appendLine()
            if (pages.isNotEmpty()) {
                appendLine("ATTACHED PAGES: ${pages.size} total (Page 1 through Page ${pages.size}, labeled below in order).")
                appendLine("COMPLETENESS REQUIREMENT: You MUST transcribe and cover ALL ${pages.size} page(s) completely from Page 1 through Page ${pages.size} without skipping any page or stopping early.")
            }
            if (extraText.isNotBlank()) {
                appendLine()
                appendLine("ADDITIONAL USER NOTES / CONTEXT:")
                appendLine(extraText.trim())
            }
            appendLine()
            if (ChipModifier.TOKEN_LEAN in activeChips) {
                appendLine("TOKEN BUDGET RULE: Maximize compression—use terse bullets, compact inline arrays, and avoid redundant wording.")
            }
            append("Produce ONLY the final Markdown document covering all attached pages with zero conversational preamble.")
        }
    }

    private suspend fun buildEncodedPartsArray(
        promptHeader: String,
        pages: List<NoteInputPage>
    ): JSONArray {
        return JSONArray().apply {
            put(JSONObject().put("text", promptHeader))
            val jpegQuality = if (pages.size > 10) 78 else 84
            pages.forEachIndexed { index, page ->
                currentCoroutineContext().ensureActive()
                put(JSONObject().put("text", "--- Page ${index + 1} of ${pages.size} (${page.label}) ---"))
                val encodedImage = encodeBitmapAsJpegBase64(page.bitmap, jpegQuality)
                put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", encodedImage)
                    )
                )
            }
        }
    }

    private fun supportsThinkingConfig(modelId: String): Boolean {
        val lower = modelId.lowercase()
        return "gemini-2.5" in lower || "gemini-3" in lower || "gemini-4" in lower || "gemini-5" in lower
    }

    private fun supportsThinkingLevel(modelId: String): Boolean {
        val lower = modelId.lowercase()
        return "gemini-3" in lower || "gemini-4" in lower || "gemini-5" in lower
    }

    private suspend fun streamWithPersonalApiKey(
        candidate: PersonalModelCandidate,
        apiKey: String,
        encodedPartsArray: JSONArray,
        timeoutMs: Long,
        includeThinkingConfig: Boolean,
        isOnline: () -> Boolean,
        onChunk: suspend (String) -> Unit
    ): StreamOutcome {
        return withTimeout(timeoutMs) {
            val encodedModel = URLEncoder.encode(candidate.modelId, "UTF-8")
            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val url = URL(
                "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:streamGenerateContent?alt=sse&key=$encodedKey"
            )

            val lowerId = candidate.modelId.lowercase()
            val effectiveMaxTokens = if ("gemini-2.0" in lowerId) {
                candidate.outputTokenLimit.coerceIn(4096, 8192)
            } else {
                candidate.outputTokenLimit.coerceIn(4096, MAX_OUTPUT_TOKENS)
            }

            val genConfig = JSONObject().put("maxOutputTokens", effectiveMaxTokens)
            if (includeThinkingConfig) {
                if (supportsThinkingLevel(candidate.modelId)) {
                    val thinkingLevelStr = if (candidate.rank == AiTierRank.FAST && "pro" !in lowerId) {
                        "MINIMAL"
                    } else {
                        "LOW"
                    }
                    genConfig.put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevelStr))
                } else if ("gemini-2.5" in lowerId) {
                    // Cap Gemini 2.5 thinking budget so Pro/Flash don't stall for 60–120s or burn
                    // the entire output token budget before emitting any Markdown.
                    val budget = when {
                        "pro" in lowerId -> 512
                        candidate.rank == AiTierRank.FAST -> 0
                        else -> 512
                    }
                    genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", budget))
                }
            }

            val requestBody = JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", masterSystemInstructionText)))
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", encodedPartsArray)
                    )
                )
                put("generationConfig", genConfig)
            }

            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = if (candidate.rank == AiTierRank.ADVANCED) 35_000 else 50_000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            try {
                conn.outputStream.use { out ->
                    out.write(requestBody.toString().toByteArray(Charsets.UTF_8))
                }

                val status = conn.responseCode
                if (status !in 200..299) {
                    val errBody = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (status == 401 || status == 403) {
                        throw PersonalKeyAuthException("API key rejected (HTTP $status).")
                    }
                    if (status == 404) {
                        throw PersonalModelNotFoundException("Model ${candidate.modelId} not found (HTTP 404).")
                    }
                    if (status == 400 && includeThinkingConfig &&
                        (errBody.contains("thinking", ignoreCase = true) ||
                            errBody.contains("budget", ignoreCase = true) ||
                            errBody.contains("level", ignoreCase = true))
                    ) {
                        throw PersonalThinkingUnsupportedException("Thinking config unsupported by ${candidate.modelId}")
                    }
                    if (status == 429) {
                        val retryHeader = conn.getHeaderField("Retry-After")?.toLongOrNull()
                        val waitSec = (retryHeader ?: extractRetrySeconds(errBody)).coerceIn(15L, 300L)
                        throw PapyrionRateLimitException(
                            message = "Rate limit reached (429).",
                            retryAfterSeconds = waitSec
                        )
                    }
                    val safeMsg = sanitizeErrorMessage(
                        runCatching {
                            JSONObject(errBody).optJSONObject("error")?.optString("message")
                        }.getOrNull() ?: "AI service error (HTTP $status)."
                    )
                    throw Exception(safeMsg)
                }

                val accumulated = StringBuilder()
                var lastFinishReason: String? = null
                var promptBlockReason: String? = null
                var promptBlockMessage: String? = null

                conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = reader.readLine() ?: break
                        if (!line.startsWith("data:")) continue
                        val payload = line.removePrefix("data:").trim()
                        if (payload.isBlank() || payload == "[DONE]") continue

                        val chunkJson = runCatching { JSONObject(payload) }.getOrNull() ?: continue
                        val streamErr = chunkJson.optJSONObject("error")
                        if (streamErr != null) {
                            val errMsg = streamErr.optString("message")
                            if (streamErr.optInt("code") == 429) {
                                throw PapyrionRateLimitException("Rate limit reached (429).")
                            }
                            throw Exception(sanitizeErrorMessage(errMsg))
                        }

                        val feedback = chunkJson.optJSONObject("promptFeedback")
                        if (feedback != null) {
                            val bReason = feedback.optString("blockReason").trim()
                            if (bReason.isNotEmpty() && !bReason.equals("BLOCK_REASON_UNSPECIFIED", ignoreCase = true)) {
                                promptBlockReason = bReason
                            }
                            val bMsg = feedback.optString("blockReasonMessage").trim()
                            if (bMsg.isNotEmpty()) {
                                promptBlockMessage = bMsg
                            }
                        }

                        val candidates = chunkJson.optJSONArray("candidates") ?: continue
                        val firstCandidate = candidates.optJSONObject(0) ?: continue
                        val finishReasonRaw = firstCandidate.optString("finishReason").trim()
                        if (finishReasonRaw.isNotEmpty() && !finishReasonRaw.equals("FINISH_REASON_UNSPECIFIED", ignoreCase = true)) {
                            lastFinishReason = finishReasonRaw
                        }

                        val contentObj = firstCandidate.optJSONObject("content") ?: continue
                        val parts = contentObj.optJSONArray("parts") ?: continue
                        for (i in 0 until parts.length()) {
                            val part = parts.optJSONObject(i) ?: continue
                            if (part.optBoolean("thought", false)) continue
                            val text = part.optString("text")
                            if (text.isNotEmpty()) {
                                accumulated.append(text)
                                onChunk(accumulated.toString())
                            }
                        }
                    }
                }

                finalizeStreamOutcome(
                    rawText = accumulated.toString(),
                    finishReason = lastFinishReason,
                    promptBlockReason = promptBlockReason,
                    promptBlockMessage = promptBlockMessage,
                    onChunk = onChunk
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isOfflineThrowable(e) && !isOnline()) {
                    throw PapyrionOfflineException()
                }
                throw e
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun isSafetyOrPolicyReason(reason: String?): Boolean {
        val upper = reason?.uppercase().orEmpty()
        return upper in setOf(
            "SAFETY",
            "RECITATION",
            "BLOCKLIST",
            "PROHIBITED_CONTENT",
            "SPII",
            "IMAGE_SAFETY",
            "OTHER_SAFETY",
            "BLOCKED_REASON_UNSPECIFIED",
            "TERMS_OF_SERVICE",
            "JAILBREAK"
        ) || "SAFETY" in upper || "BLOCK" in upper || "PROHIBITED" in upper
    }

    private suspend fun finalizeStreamOutcome(
        rawText: String,
        finishReason: String?,
        promptBlockReason: String?,
        promptBlockMessage: String?,
        onChunk: suspend (String) -> Unit
    ): StreamOutcome {
        val normalizedFinish = finishReason?.trim()?.uppercase()
            ?.takeUnless { it.isEmpty() || it == "FINISH_REASON_UNSPECIFIED" || it == "UNSPECIFIED" }
        val normalizedBlock = promptBlockReason?.trim()?.uppercase()
            ?.takeUnless { it.isEmpty() || it == "BLOCK_REASON_UNSPECIFIED" || it == "UNSPECIFIED" }

        val trimmed = rawText.trim()
        val stopReason = normalizedFinish ?: normalizedBlock
        val isNormal = stopReason == null || stopReason == "STOP"

        if (isNormal) {
            if (trimmed.isEmpty()) {
                throw PapyrionResponseStoppedException(
                    finishReason = "EMPTY",
                    isSafetyOrPolicy = false,
                    message = "AI engine returned an empty response. Please try again or switch to another tier."
                )
            }
            return StreamOutcome(markdown = trimmed, finishReason = stopReason, isTruncated = false)
        }

        val safetyOrPolicy = normalizedBlock != null || isSafetyOrPolicyReason(stopReason)
        if (trimmed.isNotEmpty()) {
            val marker = when {
                stopReason == "MAX_TOKENS" ->
                    "\n\n[? truncated — reached output token limit (MAX_TOKENS)]"
                stopReason == "RECITATION" ->
                    "\n\n[? truncated — stopped due to recitation filter (RECITATION)]"
                safetyOrPolicy ->
                    "\n\n[? truncated — stopped by AI safety/content filter ($stopReason)]"
                else ->
                    "\n\n[? truncated — output stopped early ($stopReason)]"
            }
            val marked = trimmed + marker
            onChunk(marked)
            return StreamOutcome(
                markdown = marked,
                finishReason = stopReason,
                isTruncated = true
            )
        }

        val detail = promptBlockMessage?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val errorMessage = when {
            stopReason == "MAX_TOKENS" ->
                "Output hit the token limit (MAX_TOKENS) before producing Markdown. Try fewer pages per batch or switch to another tier."
            safetyOrPolicy ->
                "Conversion was blocked by AI safety/content filters ($stopReason)$detail. Check the attached pages or notes and try again."
            else ->
                "Generation stopped early ($stopReason) before producing Markdown. Please try again or switch to another tier."
        }
        throw PapyrionResponseStoppedException(
            finishReason = stopReason,
            isSafetyOrPolicy = safetyOrPolicy,
            message = errorMessage
        )
    }

    private fun encodeBitmapAsJpegBase64(bitmap: Bitmap, quality: Int): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }

    private fun sanitizeErrorMessage(raw: String?): String {
        val text = raw.orEmpty().trim()
        if (text.isBlank()) return "Conversion failed. Check your connection and try again."
        return text.replace(Regex("gemini-[a-z0-9._-]+", RegexOption.IGNORE_CASE), "selected AI tier")
    }
}
