package com.DLS.Host.ir.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Lightweight regex-based syntax highlighter for the built-in code editor.
 * Zero extra dependencies; maps offsets 1:1 so cursor & selection never drift.
 */
class CodeSyntaxVisualTransformation(
    private val extension: String,
    private val isDark: Boolean
) : VisualTransformation {

    private val keywordColor = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)
    private val stringColor = if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
    private val commentColor = if (isDark) Color(0xFF6B7D76) else Color(0xFF6B7280)
    private val numberColor = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    private val tagColor = if (isDark) Color(0xFFF9A8D4) else Color(0xFFBE185D)
    private val varColor = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)

    private val phpKeywords = Regex(
        "\\b(<?php|echo|print|if|else|elseif|endif|foreach|for|while|switch|case|break|continue|return|function|class|public|private|protected|new|true|false|null|array|include|require|include_once|require_once|try|catch|throw|as|isset|empty|count|json_encode|json_decode|header|http_response_code)\\b"
    )
    private val pyKeywords = Regex(
        "\\b(def|class|return|if|elif|else|for|in|while|break|continue|pass|import|from|as|try|except|finally|with|lambda|True|False|None|and|or|not|print|len|range|str|int|float|dict|list|open)\\b"
    )
    private val jsKeywords = Regex(
        "\\b(const|let|var|function|return|if|else|for|while|switch|case|break|continue|class|new|async|await|try|catch|throw|import|export|from|require|module|exports|true|false|null|undefined|console|Promise|fetch|JSON)\\b"
    )
    private val sqlKeywords = Regex(
        "\\b(SELECT|FROM|WHERE|INSERT|INTO|VALUES|UPDATE|SET|DELETE|CREATE|TABLE|DROP|ALTER|INDEX|PRIMARY|KEY|INTEGER|TEXT|REAL|NOT|NULL|ORDER|BY|GROUP|LIMIT|JOIN|LEFT|INNER|ON|AND|OR|AS|DESC|ASC|IF|EXISTS)\\b",
        RegexOption.IGNORE_CASE
    )
    private val cssKeywords = Regex("([a-zA-Z-]+)(?=\\s*:)")
    private val htmlTagRegex = Regex("</?[a-zA-Z0-9_-]+|/?>")
    private val numberRegex = Regex("\\b\\d+(\\.\\d+)?\\b")
    private val stringRegex = Regex("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`")
    private val phpVarRegex = Regex("\\$[a-zA-Z_][a-zA-Z0-9_]*")
    private val slashCommentRegex = Regex("//.*|/\\*[\\s\\S]*?\\*/")
    private val hashCommentRegex = Regex("#.*")
    private val htmlCommentRegex = Regex("<!--[\\s\\S]*?-->")
    private val sqlCommentRegex = Regex("--.*")

    override fun filter(text: AnnotatedString): TransformedText {
        val src = text.text
        val highlighted = buildAnnotatedString {
            append(src)
            // Avoid heavy regex work on huge files (> 30 KB)
            if (src.length > 30_000) return@buildAnnotatedString

            val ext = extension.lowercase()
            when (ext) {
                "html", "htm", "xml", "svg" -> {
                    applyColor(src, htmlTagRegex, SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold))
                    applyColor(src, stringRegex, SpanStyle(color = stringColor))
                    applyColor(src, htmlCommentRegex, SpanStyle(color = commentColor))
                }
                "php" -> {
                    applyColor(src, htmlTagRegex, SpanStyle(color = tagColor))
                    applyColor(src, phpKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                    applyColor(src, phpVarRegex, SpanStyle(color = varColor))
                    applyColor(src, numberRegex, SpanStyle(color = numberColor))
                    applyColor(src, stringRegex, SpanStyle(color = stringColor))
                    applyColor(src, slashCommentRegex, SpanStyle(color = commentColor))
                    applyColor(src, htmlCommentRegex, SpanStyle(color = commentColor))
                }
                "py" -> {
                    applyColor(src, pyKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                    applyColor(src, numberRegex, SpanStyle(color = numberColor))
                    applyColor(src, stringRegex, SpanStyle(color = stringColor))
                    applyColor(src, hashCommentRegex, SpanStyle(color = commentColor))
                }
                "js", "mjs", "ts", "jsx", "tsx" -> {
                    applyColor(src, jsKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                    applyColor(src, numberRegex, SpanStyle(color = numberColor))
                    applyColor(src, stringRegex, SpanStyle(color = stringColor))
                    applyColor(src, slashCommentRegex, SpanStyle(color = commentColor))
                }
                "css", "scss" -> {
                    applyColor(src, cssKeywords, SpanStyle(color = keywordColor))
                    applyColor(src, numberRegex, SpanStyle(color = numberColor))
                    applyColor(src, stringRegex, SpanStyle(color = stringColor))
                    applyColor(src, slashCommentRegex, SpanStyle(color = commentColor))
                }
                "json" -> {
                    applyColor(src, Regex("\"(?:\\\\.|[^\"\\\\])*\"(?=\\s*:)"), SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                    applyColor(src, Regex(":\\s*\"(?:\\\\.|[^\"\\\\])*\""), SpanStyle(color = stringColor))
                    applyColor(src, numberRegex, SpanStyle(color = numberColor))
                    applyColor(src, Regex("\\b(true|false|null)\\b"), SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold))
                }
                "sql" -> {
                    applyColor(src, sqlKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                    applyColor(src, numberRegex, SpanStyle(color = numberColor))
                    applyColor(src, stringRegex, SpanStyle(color = stringColor))
                    applyColor(src, sqlCommentRegex, SpanStyle(color = commentColor))
                }
                else -> {
                    applyColor(src, numberRegex, SpanStyle(color = numberColor))
                    applyColor(src, stringRegex, SpanStyle(color = stringColor))
                }
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }

    private fun AnnotatedString.Builder.applyColor(src: String, regex: Regex, style: SpanStyle) {
        regex.findAll(src).forEach { match ->
            addStyle(style, match.range.first, match.range.last + 1)
        }
    }
}
