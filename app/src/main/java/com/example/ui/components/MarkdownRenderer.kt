package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.UncertaintyAmberContainer
import com.example.ui.theme.papyrionCalmSpring
import com.example.ui.theme.papyrionExpressiveSpring
import com.example.ui.theme.rememberReducedMotion

private sealed interface MdBlock {
    data class Frontmatter(val entries: List<Pair<String, String>>) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class VisualSpec(val title: String, val lines: List<String>) : MdBlock
    data class NoteCallout(val lines: List<String>) : MdBlock
    data class TipCallout(val title: String, val lines: List<String>) : MdBlock
    data class RoughWorkDetails(val summary: String, val bodyMarkdown: String) : MdBlock
    data class MathDisplay(val latex: String) : MdBlock
    data class CodeFence(val language: String, val code: String) : MdBlock
    data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data class BulletItem(val indent: Int, val marker: String, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data object Divider : MdBlock
}

@Composable
fun PapyrionMarkdownView(
    markdown: String,
    modifier: Modifier = Modifier,
    fontScale: com.example.data.model.FontScaleOption = com.example.data.model.FontScaleOption.DEFAULT
) {
    SelectionContainer(modifier = modifier) {
        PapyrionMarkdownContent(
            markdown = markdown,
            fontScale = fontScale,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PapyrionMarkdownContent(
    markdown: String,
    fontScale: com.example.data.model.FontScaleOption,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Frontmatter -> FrontmatterCard(block.entries)
                is MdBlock.Heading -> HeadingBlock(block.level, block.text)
                is MdBlock.VisualSpec -> VisualSpecCard(block.title, block.lines, fontScale)
                is MdBlock.NoteCallout -> NoteCalloutCard(block.lines, fontScale)
                is MdBlock.TipCallout -> TipCalloutCard(block.title, block.lines, fontScale)
                is MdBlock.RoughWorkDetails -> RoughWorkAccordion(block.summary, block.bodyMarkdown, fontScale)
                is MdBlock.MathDisplay -> MathDisplayCard(block.latex, fontScale)
                is MdBlock.CodeFence -> CodeFenceCard(block.language, block.code, fontScale)
                is MdBlock.TableBlock -> MarkdownTableCard(block.headers, block.rows)
                is MdBlock.BulletItem -> BulletRow(block.indent, block.marker, block.text, fontScale)
                is MdBlock.Paragraph -> Text(
                    text = formatInlineMarkdown(block.text),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontScale.bodySizeSp.sp,
                        lineHeight = (fontScale.bodySizeSp * 1.48f).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                MdBlock.Divider -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FrontmatterCard(entries: List<Pair<String, String>>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            entries.forEach { (key, value) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${key.uppercase()}: ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadingBlock(level: Int, text: String) {
    val style = when (level) {
        1 -> MaterialTheme.typography.headlineMedium
        2 -> MaterialTheme.typography.titleLarge
        else -> MaterialTheme.typography.titleMedium
    }
    Column(modifier = Modifier.padding(top = if (level == 1) 4.dp else 6.dp)) {
        Text(
            text = formatInlineMarkdown(text),
            style = style,
            color = if (level == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        if (level == 1) {
            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                thickness = 1.5.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            )
        }
    }
}

@Composable
private fun VisualSpecCard(
    title: String,
    lines: List<String>,
    fontScale: com.example.data.model.FontScaleOption
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiary,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Architecture,
                        contentDescription = "Visual Specification",
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = "VISUAL SPEC",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = title.ifBlank { "Diagram Reconstruction" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f))
            lines.forEach { rawLine ->
                val cleaned = rawLine.trim().removePrefix("- ").removePrefix("* ")
                Text(
                    text = formatInlineMarkdown(cleaned),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (fontScale.bodySizeSp - 1f).sp,
                        lineHeight = ((fontScale.bodySizeSp - 1f) * 1.45f).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun NoteCalloutCard(
    lines: List<String>,
    fontScale: com.example.data.model.FontScaleOption
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.secondary)
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Margin Note",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "MARGIN NOTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                lines.forEach { line ->
                    Text(
                        text = formatInlineMarkdown(line),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = (fontScale.bodySizeSp - 1f).sp,
                            lineHeight = ((fontScale.bodySizeSp - 1f) * 1.45f).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun TipCalloutCard(
    title: String,
    lines: List<String>,
    fontScale: com.example.data.model.FontScaleOption
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Build,
                        contentDescription = "Code Notes and Fixes",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title.ifBlank { "CODE NOTES & FIXES" }.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                lines.forEach { line ->
                    Text(
                        text = formatInlineMarkdown(line),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = (fontScale.bodySizeSp - 1f).sp,
                            lineHeight = ((fontScale.bodySizeSp - 1f) * 1.45f).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun RoughWorkAccordion(
    summary: String,
    bodyMarkdown: String,
    fontScale: com.example.data.model.FontScaleOption
) {
    var expanded by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = papyrionExpressiveSpring(reducedMotion),
        label = "rough_work_chevron"
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = summary.ifBlank { "Rough Work & Revisions" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse rough work" else "Expand rough work",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(animationSpec = papyrionCalmSpring(reducedMotion)) + fadeOut()
            ) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                    HorizontalDivider(
                        modifier = Modifier.padding(bottom = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PapyrionMarkdownContent(markdown = bodyMarkdown, fontScale = fontScale)
                }
            }
        }
    }
}

@Composable
private fun MathDisplayCard(
    latex: String,
    fontScale: com.example.data.model.FontScaleOption
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = latex.trim(),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = (fontScale.monoSizeSp + 0.5f).sp,
                lineHeight = (fontScale.monoSizeSp * 1.6f).sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CodeFenceCard(
    language: String,
    code: String,
    fontScale: com.example.data.model.FontScaleOption
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (language.isNotBlank()) {
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Text(
                    text = code,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = fontScale.monoSizeSp.sp,
                    lineHeight = (fontScale.monoSizeSp * 1.48f).sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MarkdownTableCard(headers: List<String>, rows: List<List<String>>) {
    val scrollState = rememberScrollState()
    Surface(
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(vertical = 8.dp, horizontal = 10.dp)
            ) {
                headers.forEach { header ->
                    Text(
                        text = formatInlineMarkdown(header),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .width(130.dp)
                            .padding(horizontal = 6.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            rows.forEachIndexed { idx, row ->
                Row(modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)) {
                    headers.indices.forEach { colIdx ->
                        Text(
                            text = formatInlineMarkdown(row.getOrElse(colIdx) { "" }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .width(130.dp)
                                .padding(horizontal = 6.dp)
                        )
                    }
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun BulletRow(
    indent: Int,
    marker: String,
    text: String,
    fontScale: com.example.data.model.FontScaleOption
) {
    val startPad = (indent * 14).coerceAtMost(42).dp
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = fontScale.bodySizeSp.sp,
        lineHeight = (fontScale.bodySizeSp * 1.48f).sp
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPad),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = marker,
            style = bodyStyle,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = formatInlineMarkdown(text),
            style = bodyStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun formatInlineMarkdown(input: String): AnnotatedString {
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val uncertainBg = if (isDarkSurface) Color(0xFF3E2907) else UncertaintyAmberContainer
    val uncertainFg = if (isDarkSurface) Color(0xFFFFCF7A) else Color(0xFF7A4500)

    return buildAnnotatedString {
        var i = 0
        while (i < input.length) {
            when {
                input.startsWith("[?", i) -> {
                    val end = input.indexOf(']', i)
                    if (end > i) {
                        withStyle(
                            SpanStyle(
                                background = uncertainBg,
                                color = uncertainFg,
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append(input.substring(i, end + 1))
                        }
                        i = end + 1
                    } else {
                        append(input[i])
                        i++
                    }
                }
                input[i] == '$' && (i + 1 < input.length && input[i + 1] != '$') -> {
                    val end = input.indexOf('$', i + 1)
                    if (end > i + 1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = primaryColor,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append(input.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(input[i])
                        i++
                    }
                }
                input[i] == '`' -> {
                    val end = input.indexOf('`', i + 1)
                    if (end > i + 1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = codeBg
                            )
                        ) {
                            append(" ${input.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append(input[i])
                        i++
                    }
                }
                input.startsWith("**", i) -> {
                    val end = input.indexOf("**", i + 2)
                    if (end > i + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(input.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append(input[i])
                        i++
                    }
                }
                input[i] == '*' -> {
                    val end = input.indexOf('*', i + 1)
                    if (end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(input.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(input[i])
                        i++
                    }
                }
                else -> {
                    append(input[i])
                    i++
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").lines()
    val blocks = mutableListOf<MdBlock>()
    var idx = 0

    if (lines.firstOrNull()?.trim() == "---") {
        val fmEnd = lines.drop(1).indexOfFirst { it.trim() == "---" }
        if (fmEnd >= 0) {
            val entries = mutableListOf<Pair<String, String>>()
            for (k in 1..fmEnd) {
                val line = lines[k].trim()
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim()
                    val value = line.substring(colon + 1).trim()
                    if (value.isNotBlank()) entries.add(key to value)
                }
            }
            if (entries.isNotEmpty()) {
                blocks.add(MdBlock.Frontmatter(entries))
            }
            idx = fmEnd + 2
        }
    }

    while (idx < lines.size) {
        val line = lines[idx]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            idx++
            continue
        }

        if (trimmed.startsWith("<details>", ignoreCase = true)) {
            val bodyLines = mutableListOf<String>()
            var summary = "Rough Work & Revisions"
            idx++
            while (idx < lines.size && !lines[idx].trim().startsWith("</details>", ignoreCase = true)) {
                val cur = lines[idx].trim()
                if (cur.startsWith("<summary>", ignoreCase = true)) {
                    summary = cur.replace(Regex("</?summary>", RegexOption.IGNORE_CASE), "").trim()
                } else {
                    bodyLines.add(lines[idx])
                }
                idx++
            }
            idx++
            blocks.add(MdBlock.RoughWorkDetails(summary, bodyLines.joinToString("\n")))
            continue
        }

        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            idx++
            while (idx < lines.size && !lines[idx].trim().startsWith("```")) {
                codeLines.add(lines[idx])
                idx++
            }
            idx++
            blocks.add(MdBlock.CodeFence(lang, codeLines.joinToString("\n")))
            continue
        }

        if (trimmed.startsWith("$$")) {
            if (trimmed.length > 4 && trimmed.endsWith("$$")) {
                blocks.add(MdBlock.MathDisplay(trimmed.removeSurrounding("$$")))
                idx++
            } else {
                val mathLines = mutableListOf<String>()
                val first = trimmed.removePrefix("$$").trim()
                if (first.isNotEmpty()) mathLines.add(first)
                idx++
                while (idx < lines.size && !lines[idx].trim().endsWith("$$")) {
                    mathLines.add(lines[idx])
                    idx++
                }
                if (idx < lines.size) {
                    val last = lines[idx].trim().removeSuffix("$$").trim()
                    if (last.isNotEmpty()) mathLines.add(last)
                    idx++
                }
                blocks.add(MdBlock.MathDisplay(mathLines.joinToString("\n")))
            }
            continue
        }

        if (trimmed.startsWith("### Visual Spec", ignoreCase = true)) {
            val specTitle = trimmed.substringAfter(":", "").trim()
            val specLines = mutableListOf<String>()
            idx++
            while (idx < lines.size) {
                val nextTrimmed = lines[idx].trim()
                if (nextTrimmed.isEmpty() || nextTrimmed.startsWith("#") || nextTrimmed.startsWith(">") || nextTrimmed.startsWith("<details")) {
                    break
                }
                specLines.add(lines[idx])
                idx++
            }
            blocks.add(MdBlock.VisualSpec(specTitle, specLines))
            continue
        }

        if (trimmed.startsWith("#")) {
            val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 3)
            val headingText = trimmed.dropWhile { it == '#' }.trim()
            blocks.add(MdBlock.Heading(level, headingText))
            idx++
            continue
        }

        if (trimmed == "---" || trimmed == "***") {
            blocks.add(MdBlock.Divider)
            idx++
            continue
        }

        if (trimmed.startsWith(">")) {
            val rawCallout = mutableListOf<String>()
            while (idx < lines.size && lines[idx].trim().startsWith(">")) {
                rawCallout.add(lines[idx].trim().removePrefix(">").trim())
                idx++
            }
            val firstLine = rawCallout.firstOrNull().orEmpty()
            if (firstLine.startsWith("[!TIP]", ignoreCase = true)) {
                val remainder = firstLine.replace(Regex("""^\[!TIP]\s*""", RegexOption.IGNORE_CASE), "").trim()
                val trailingLines = rawCallout.drop(1).filter { it.isNotBlank() }
                val colonIdx = remainder.indexOf(':')
                val (tipTitle, body) = when {
                    trailingLines.isNotEmpty() -> remainder to trailingLines
                    colonIdx in 1..40 -> {
                        val header = remainder.substring(0, colonIdx).trim()
                        val inlineBody = remainder.substring(colonIdx + 1).trim()
                        if (inlineBody.isNotEmpty()) header to listOf(inlineBody) else header to emptyList()
                    }
                    remainder.isNotBlank() && !remainder.equals("Code Notes & Fixes", ignoreCase = true) ->
                        "Code Notes & Fixes" to listOf(remainder)
                    else -> remainder to emptyList()
                }
                blocks.add(MdBlock.TipCallout(tipTitle, body))
            } else {
                val cleaned = rawCallout.mapNotNull { l ->
                    if (l.equals("[!NOTE]", ignoreCase = true)) null
                    else l.replace(Regex("""^\[!NOTE]\s*""", RegexOption.IGNORE_CASE), "").takeIf { it.isNotBlank() }
                }
                if (cleaned.isNotEmpty()) {
                    blocks.add(MdBlock.NoteCallout(cleaned))
                }
            }
            continue
        }

        if (trimmed.startsWith("|") && idx + 1 < lines.size && lines[idx + 1].trim().contains("---")) {
            val headers = trimmed.trim('|').split('|').map { it.trim() }
            idx += 2
            val rows = mutableListOf<List<String>>()
            while (idx < lines.size && lines[idx].trim().startsWith("|")) {
                rows.add(lines[idx].trim().trim('|').split('|').map { it.trim() })
                idx++
            }
            blocks.add(MdBlock.TableBlock(headers, rows))
            continue
        }

        val indent = line.takeWhile { it == ' ' }.length / 2
        val numberedMatch = Regex("""^(\d+\.)\s+(.+)$""").find(trimmed)
        when {
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                blocks.add(MdBlock.BulletItem(indent, "•", trimmed.drop(2).trim()))
                idx++
                continue
            }
            numberedMatch != null -> {
                blocks.add(
                    MdBlock.BulletItem(
                        indent,
                        numberedMatch.groupValues[1],
                        numberedMatch.groupValues[2]
                    )
                )
                idx++
                continue
            }
        }

        val paraLines = mutableListOf<String>()
        while (idx < lines.size) {
            val t = lines[idx].trim()
            if (t.isEmpty() || t.startsWith("#") || t.startsWith(">") || t.startsWith("```") ||
                t.startsWith("$$") || t.startsWith("<details") || t.startsWith("- ") ||
                t.startsWith("* ") || t.startsWith("|")
            ) {
                break
            }
            paraLines.add(t)
            idx++
        }
        if (paraLines.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paraLines.joinToString(" ")))
        } else {
            idx++
        }
    }

    return blocks
}
