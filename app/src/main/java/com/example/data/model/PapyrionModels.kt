package com.example.data.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

enum class FontScaleOption(val label: String, val monoSizeSp: Float, val bodySizeSp: Float) {
    COMPACT("Compact", 12f, 14f),
    DEFAULT("Default", 13.5f, 15f),
    LARGE("Large", 15.5f, 17f)
}

enum class ImageQualityOption(val label: String, val description: String, val maxDimensionPx: Int) {
    BALANCED("Balanced", "1600px • Faster upload & conversion", 1600),
    HIGH_DETAIL("High Detail", "2200px • Sharper tiny subscripts & circuit labels", 2200)
}

enum class ExportNamingOption(val label: String, val example: String) {
    TITLE_SLUG("Title only", "rc_transient_analysis.md"),
    DATE_PREFIX("Date + Title", "2026-12-16_rc_transient_analysis.md")
}

enum class DefaultPreviewMode(val label: String) {
    RENDERED("Rendered"),
    RAW("Raw .md")
}

enum class AiTierRank(val label: String, val sortOrder: Int) {
    FAST("Tier 1 • Fastest", 0),
    BALANCED("Tier 2 • Balanced", 1),
    ADVANCED("Tier 3 • Most Advanced", 2)
}

enum class AiThinkingMode {
    MINIMAL,
    LOW
}

data class PapyrionAiTier(
    val id: String,
    val displayName: String,
    val capabilityLabel: String,
    val description: String,
    val rank: AiTierRank,
    val isRecommended: Boolean = false,
    val isNewlyDiscovered: Boolean = false,
    val isPersonalTier: Boolean = false,
    val candidateCount: Int = 1,
    val internalModelId: String,
    val thinkingMode: AiThinkingMode = AiThinkingMode.LOW
)

data class PersonalApiKeyEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val apiKey: String
) {
    val maskedKey: String
        get() {
            val trimmed = apiKey.trim()
            return if (trimmed.length <= 10) {
                "••••"
            } else {
                "${trimmed.take(6)}••••${trimmed.takeLast(4)}"
            }
        }
}

data class PersonalModelCandidate(
    val modelId: String,
    val rank: AiTierRank,
    val outputTokenLimit: Int = 24576
)

enum class ChipModifier(
    val label: String,
    val shortDescription: String,
    val promptInstruction: String
) {
    CLEAN_NOTES(
        label = "Clean Notes",
        shortDescription = "Emphasize polished notes, final code & takeaways",
        promptInstruction = "[CHIP: Clean Notes] -> Emphasize polished notes, final code, and key takeaways; omit <details> rough work unless [CHIP: Keep Rough Work] is also selected."
    ),
    KEEP_ROUGH_WORK(
        label = "Keep Rough Work",
        shortDescription = "Preserve scratch traces & crossed-out revisions",
        promptInstruction = "[CHIP: Keep Rough Work] -> Preserve all scratch calculations, trace comparisons, and crossed-out revisions inside <details><summary>Rough Work & Revisions</summary>...</details>."
    ),
    MATH_LATEX(
        label = "Math & LaTeX",
        shortDescription = "Strict LaTeX for formulas, index math & derivations",
        promptInstruction = "[CHIP: Math & LaTeX] -> Enforce strict LaTeX (\$...\$ and \$\$...\$\$) for all formulas, inequalities, index math, and step-by-step derivations."
    ),
    CIRCUIT_PHYSICS_SPEC(
        label = "Circuit & Physics Spec",
        shortDescription = "Exhaustive Visual Spec: wiring, axes & boundaries",
        promptInstruction = "[CHIP: Circuit & Physics Spec] -> Expand ### Visual Spec with exhaustive node connections, sign conventions, coordinate axes, and boundary conditions."
    ),
    TOKEN_LEAN(
        label = "Token-Lean",
        shortDescription = "Max compression: compact tables & crisp bullets",
        promptInstruction = "[CHIP: Token-Lean] -> Maximum token compression: compact tables, ultra-concise bullet specs, no redundant phrasing."
    ),
    FRONTMATTER_TAGS(
        label = "Frontmatter + Tags",
        shortDescription = "Prepend YAML title, subject, topic & tags",
        promptInstruction = "[CHIP: Frontmatter + Tags] -> Prepend concise YAML frontmatter (title, subject, topic, tags) at the top of the .md output."
    )
}

enum class InputSourceKind {
    PHOTO,
    CAMERA,
    PDF_PAGE
}

data class NoteInputPage(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val sourceKind: InputSourceKind,
    val bitmap: Bitmap
)

@Keep
@IgnoreExtraProperties
data class ConvertedNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val noteType: String = "lecture",
    val markdownContent: String = "",
    val sourceSummary: String = "",
    val pageCount: Long = 1L,
    val tokenEstimate: Long = 0L,
    val tags: List<String> = emptyList(),
    val activeChips: List<String> = emptyList(),
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isLocalOnly: Boolean
        get() = userId == "local"
}

data class CombinedBatchPart(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val pageCount: Int,
    val markdownContent: String,
    val activeChips: List<String> = emptyList()
)

data class ParsedNoteMetadata(
    val title: String,
    val subject: String,
    val noteType: String,
    val tags: List<String>,
    val tokenEstimate: Long
)

object NoteMetadataParser {
    private val frontmatterRegex = Regex("""^---\s*\n([\s\S]*?)\n---\s*\n?""")
    private val headingRegex = Regex("""^#{1,3}\s+(.+)$""", RegexOption.MULTILINE)

    fun mergeMarkdownParts(parts: List<String>): String {
        val nonBlank = parts.map { it.trim() }.filter { it.isNotEmpty() }
        if (nonBlank.isEmpty()) return ""
        if (nonBlank.size == 1) return nonBlank.first()

        var preservedFrontmatter: String? = null
        val bodySections = mutableListOf<String>()

        nonBlank.forEach { raw ->
            val fmMatch = frontmatterRegex.find(raw)
            val body = if (fmMatch != null) {
                if (preservedFrontmatter == null) {
                    preservedFrontmatter = fmMatch.value.trim()
                }
                raw.removePrefix(fmMatch.value).trim()
            } else {
                raw
            }
            if (body.isNotEmpty()) {
                bodySections.add(body)
            }
        }

        val joinedBodies = bodySections.joinToString("\n\n---\n\n")
        return if (preservedFrontmatter != null) {
            "$preservedFrontmatter\n\n$joinedBodies"
        } else {
            joinedBodies
        }
    }

    fun parse(markdown: String): ParsedNoteMetadata {
        val trimmed = markdown.trim()
        var title = ""
        var subject = ""
        var noteType = "lecture"
        val tags = mutableListOf<String>()

        val fmMatch = frontmatterRegex.find(trimmed)
        if (fmMatch != null) {
            val fmBody = fmMatch.groupValues[1]
            fmBody.lines().forEach { rawLine ->
                val line = rawLine.trim()
                val colonIndex = line.indexOf(':')
                if (colonIndex > 0) {
                    val key = line.substring(0, colonIndex).trim().lowercase()
                    val value = line.substring(colonIndex + 1).trim().removeSurrounding("\"").removeSurrounding("'")
                    when (key) {
                        "title" -> if (value.isNotBlank()) title = value.take(160)
                        "subject" -> if (value.isNotBlank()) subject = value.take(80)
                        "topic", "type" -> if (value.isNotBlank()) noteType = value.take(40)
                        "tags" -> {
                            val clean = value.removePrefix("[").removeSuffix("]")
                            clean.split(",").mapNotNull {
                                val t = it.trim().removeSurrounding("\"").removeSurrounding("'")
                                t.takeIf { s -> s.isNotBlank() }
                            }.take(10).forEach { tags.add(it) }
                        }
                    }
                } else if (line.startsWith("- ") && tags.size < 10) {
                    val item = line.removePrefix("- ").trim().removeSurrounding("\"")
                    if (item.isNotBlank()) tags.add(item)
                }
            }
        }

        if (title.isBlank()) {
            val bodyAfterFm = if (fmMatch != null) trimmed.removePrefix(fmMatch.value) else trimmed
            val heading = headingRegex.find(bodyAfterFm)?.groupValues?.getOrNull(1)?.trim()
            title = (heading ?: bodyAfterFm.lineSequence().firstOrNull { it.isNotBlank() } ?: "Untitled Note")
                .take(160)
        }

        val tokenEstimate = ((trimmed.length + 3) / 4).coerceAtLeast(1).toLong()

        return ParsedNoteMetadata(
            title = title,
            subject = subject,
            noteType = noteType,
            tags = tags.distinct().take(10),
            tokenEstimate = tokenEstimate
        )
    }
}
