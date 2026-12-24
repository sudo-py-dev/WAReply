// Colors placeholders and formatting marks inside a reply text.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.wareply.app.rules.RuleSearch

/** [text] with every match of the search [query] marked. Without a query it is the plain text. */
@Composable
fun highlighted(text: String, query: String): AnnotatedString {
    val ranges = RuleSearch.highlights(text, query)
    if (ranges.isEmpty()) return AnnotatedString(text)
    val style = SpanStyle(
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
    return buildAnnotatedString {
        append(text)
        ranges.forEach { addStyle(style, it.first, it.last + 1) }
    }
}

/** [text] with its formatting marks shown as styles, and search matches on top. */
@Composable
fun formattedHighlighted(text: String, query: String): AnnotatedString {
    val marked = ReplyMarkup.parse(text)
    val ranges = RuleSearch.highlights(marked.text, query)
    if (marked.spans.isEmpty() && ranges.isEmpty()) return AnnotatedString(marked.text)
    val match = SpanStyle(
        background = MaterialTheme.colorScheme.tertiaryContainer,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
    return buildAnnotatedString {
        append(marked.text)
        marked.spans.forEach { addStyle(markStyle(it.format), it.start, it.end) }
        ranges.forEach { addStyle(match, it.first, it.last + 1) }
    }
}

private fun markStyle(format: Format) = when (format) {
    Format.BOLD -> SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
    Format.ITALIC -> SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
    Format.STRIKE -> SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
    Format.MONO -> SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
}
