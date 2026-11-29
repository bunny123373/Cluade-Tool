package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FileShareHelper
import com.example.domain.ParsedOutputSection
import com.example.ui.theme.CodeBlockBackground
import com.example.ui.theme.CodeBlockBorder
import com.example.ui.theme.CodeBlockHeader
import com.example.ui.theme.CodeBlockMuted
import com.example.ui.theme.CodeBlockText
import com.example.ui.theme.MonoFontFamily

private sealed class MarkdownBlock {
    data class TextBlock(val lines: List<String>) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
}

@Composable
fun MarkdownContent(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val context = LocalContext.current
    val blocks = remember(text) { parseMarkdownBlocks(text) }

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.CodeBlock -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CodeBlockBackground,
                            border = BorderStroke(1.dp, CodeBlockBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CodeBlockHeader)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = block.language.ifBlank { "code" }.lowercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = CodeBlockMuted
                                    )
                                    IconButton(
                                        onClick = {
                                            FileShareHelper.copyToClipboard(context, "Code", block.code)
                                            Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy code",
                                            tint = CodeBlockMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = block.code,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = CodeBlockText,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }

                    is MarkdownBlock.TextBlock -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            block.lines.forEach { rawLine ->
                                val line = rawLine.trimEnd()
                                when {
                                    line.isBlank() -> Spacer(modifier = Modifier.height(2.dp))
                                    line.startsWith("### ") -> Text(
                                        text = formatInlineMarkdown(line.removePrefix("### ").trim()),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = textColor
                                    )
                                    line.startsWith("## ") -> Text(
                                        text = formatInlineMarkdown(line.removePrefix("## ").trim()),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = textColor
                                    )
                                    line.startsWith("# ") -> Text(
                                        text = formatInlineMarkdown(line.removePrefix("# ").trim()),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = textColor
                                    )
                                    line.startsWith("- ") || line.startsWith("* ") -> {
                                        Row(modifier = Modifier.padding(start = 4.dp)) {
                                            Text(
                                                text = "▸  ",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = formatInlineMarkdown(line.substring(2).trim()),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = textColor
                                            )
                                        }
                                    }
                                    else -> Text(
                                        text = formatInlineMarkdown(line),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = textColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(input: String): List<MarkdownBlock> {
    val lines = input.lines()
    val result = mutableListOf<MarkdownBlock>()
    val textBuffer = mutableListOf<String>()
    val codeBuffer = mutableListOf<String>()
    var inCode = false
    var codeLang = ""

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                if (textBuffer.isNotEmpty()) {
                    result.add(MarkdownBlock.TextBlock(textBuffer.toList()))
                    textBuffer.clear()
                }
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
                codeBuffer.clear()
            } else {
                result.add(MarkdownBlock.CodeBlock(codeLang, codeBuffer.joinToString("\n")))
                codeBuffer.clear()
                codeLang = ""
                inCode = false
            }
        } else if (inCode) {
            codeBuffer.add(line)
        } else {
            textBuffer.add(line)
        }
    }
    if (inCode && codeBuffer.isNotEmpty()) {
        result.add(MarkdownBlock.CodeBlock(codeLang, codeBuffer.joinToString("\n")))
    } else if (textBuffer.isNotEmpty()) {
        result.add(MarkdownBlock.TextBlock(textBuffer.toList()))
    }
    return result
}

private fun formatInlineMarkdown(line: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < line.length) {
        when {
            line.startsWith("**", i) -> {
                val end = line.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(line.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(line[i])
                    i++
                }
            }
            line.startsWith("`", i) -> {
                val end = line.indexOf("`", i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = MonoFontFamily,
                            background = Color(0x2264748B),
                            fontSize = 13.sp
                        )
                    ) {
                        append(" ${line.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(line[i])
                    i++
                }
            }
            line.startsWith("*", i) && !line.startsWith("**", i) -> {
                val end = line.indexOf("*", i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(line.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(line[i])
                    i++
                }
            }
            else -> {
                append(line[i])
                i++
            }
        }
    }
}

/**
 * Splits structured markdown containing "## Section Heading" markers into individual
 * copyable sections for creator tools (YouTube SEO, Thumbnail Prompts, Video Prompts, Lyrics).
 */
fun parseStructuredSections(markdown: String): List<ParsedOutputSection> {
    val sections = mutableListOf<ParsedOutputSection>()
    var currentHeading: String? = null
    val bodyBuilder = StringBuilder()

    for (line in markdown.lines()) {
        val trimmed = line.trim()
        if (trimmed.startsWith("## ") || trimmed.startsWith("### ")) {
            val existing = bodyBuilder.toString().trim()
            if (currentHeading != null && existing.isNotEmpty()) {
                sections.add(ParsedOutputSection(currentHeading, existing))
            }
            currentHeading = trimmed.removePrefix("### ").removePrefix("## ").trim().trim('*')
            bodyBuilder.clear()
        } else {
            bodyBuilder.appendLine(line)
        }
    }

    val remaining = bodyBuilder.toString().trim()
    if (currentHeading != null && remaining.isNotEmpty()) {
        sections.add(ParsedOutputSection(currentHeading, remaining))
    }

    if (sections.isEmpty() && markdown.isNotBlank()) {
        sections.add(ParsedOutputSection("Generated Result", markdown.trim()))
    }
    return sections
}
