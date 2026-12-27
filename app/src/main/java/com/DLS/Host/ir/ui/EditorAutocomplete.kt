package com.DLS.Host.ir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.iosGlass
import androidx.compose.ui.graphics.Color

/**
 * موتور پیشنهاد کد: بر اساس کلمه‌ی آخر متن، کلمات کلیدی زبان فایل را پیشنهاد می‌دهد.
 * برای PHP، Python، CSS، JS/Node، HTML و SQL.
 */
object EditorAutocomplete {

    private val php = listOf(
        "echo", "function", "class", "public", "private", "protected", "static", "return",
        "foreach", "as", "while", "for", "if", "elseif", "else", "switch", "case", "break",
        "try", "catch", "throw", "new", "namespace", "use", "require_once", "include_once",
        "require", "include", "isset", "empty", "array", "null", "true", "false",
        "\$_GET", "\$_POST", "\$_SESSION", "\$_SERVER", "\$_FILES", "\$this",
        "json_encode", "json_decode", "htmlspecialchars", "header", "mysqli_connect",
        "mysqli_query", "PDO", "date", "strlen", "count", "in_array", "array_map",
        "preg_match", "file_get_contents"
    )

    private val python = listOf(
        "def", "class", "return", "import", "from", "as", "print", "lambda", "yield",
        "async", "await", "with", "try", "except", "finally", "raise", "if", "elif", "else",
        "for", "while", "in", "not", "and", "or", "is", "None", "True", "False", "self",
        "__init__", "__name__", "__main__", "range", "len", "enumerate", "zip", "dict",
        "list", "set", "str", "int", "float", "isinstance", "open", "json.loads",
        "json.dumps", "os.path", "sys.argv", "pass", "break", "continue", "global", "nonlocal"
    )

    private val css = listOf(
        "display", "flex", "grid", "grid-template-columns", "gap", "justify-content",
        "align-items", "margin", "padding", "border", "border-radius", "background",
        "background-color", "color", "font-size", "font-weight", "font-family", "line-height",
        "position", "absolute", "relative", "fixed", "sticky", "top", "left", "right", "bottom",
        "z-index", "width", "height", "max-width", "min-height", "overflow", "transform",
        "transition", "animation", "@keyframes", "@media", "box-shadow", "backdrop-filter",
        "opacity", "cursor", ":hover", ":focus", ":root", "var(", "linear-gradient(",
        "radial-gradient(", "rgba(", "!important"
    )

    private val js = listOf(
        "const", "let", "var", "function", "return", "async", "await", "fetch(",
        "console.log(", "document.querySelector(", "document.getElementById(",
        "addEventListener(", "JSON.parse(", "JSON.stringify(", "Promise", "setTimeout(",
        "setInterval(", "class", "extends", "constructor", "new", "this", "import", "export",
        "default", "try", "catch", "throw", "map(", "filter(", "reduce(", "forEach(", "find(",
        "require(", "module.exports", "process.env", "typeof", "instanceof", "undefined",
        "null", "true", "false"
    )

    private val html = listOf(
        "<div>", "<span>", "<section>", "<header>", "<footer>", "<nav>", "<main>",
        "<button>", "<input>", "<form>", "<a>", "<img>", "<script>", "<style>", "<link>",
        "<meta>", "<!DOCTYPE html>", "<ul>", "<li>", "<table>", "<h1>", "<h2>", "<p>"
    )

    private val sql = listOf(
        "SELECT", "FROM", "WHERE", "INSERT INTO", "VALUES", "UPDATE", "SET", "DELETE FROM",
        "CREATE TABLE", "JOIN", "LEFT JOIN", "ORDER BY", "GROUP BY", "LIMIT", "AND", "OR",
        "NULL", "PRIMARY KEY", "AUTO_INCREMENT", "DROP TABLE", "ALTER TABLE"
    )

    private fun keywordsFor(ext: String): List<String> = when (ext.lowercase()) {
        "php" -> php
        "py" -> python
        "css", "scss", "less" -> css
        "js", "mjs", "cjs", "jsx", "ts", "tsx" -> js
        "html", "htm" -> html
        "sql" -> sql
        else -> emptyList()
    }

    /** کلمه‌ی در حال تایپ: حروف، ارقام و نشانه‌های رایج کد که در انتهای متن هستند. */
    fun currentWord(text: String): String =
        text.takeLastWhile { it.isLetterOrDigit() || it in "_\$-@#.<!" }

    fun suggest(ext: String, word: String): List<String> {
        if (word.isEmpty()) return emptyList()
        return keywordsFor(ext)
            .filter { it.length > word.length && it.startsWith(word, ignoreCase = true) }
            .take(14)
    }

    /** کلمه‌ی ناقص انتهای متن را با پیشنهاد انتخاب‌شده جایگزین می‌کند. */
    fun apply(text: String, word: String, picked: String): String =
        text.dropLast(word.length) + picked
}

@Composable
fun EditorSuggestionBar(
    suggestions: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        LazyRow(
            modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(suggestions) { suggestion ->
                val chipShape = RoundedCornerShape(12.dp)
                Surface(
                    onClick = { onPick(suggestion) },
                    shape = chipShape,
                    color = Color.Transparent,
                    modifier = Modifier.iosGlass(chipShape, radius = 14.dp)
                ) {
                    Text(
                        text = suggestion,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = MintPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
