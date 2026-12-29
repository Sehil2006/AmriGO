package dev.aums.blink.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType

/** Format bucket used to pick a document icon/badge for a file. */
enum class FileKind(val label: String) {
    IMAGE("IMG"),
    PDF("PDF"),
    WORD("DOC"),
    SLIDES("PPT"),
    SHEET("XLS"),
    ARCHIVE("ZIP"),
    TEXT("TXT"),
    GENERIC("FILE"),
}

object FileKinds {

    private val byExtension = mapOf(
        "png" to FileKind.IMAGE,
        "jpg" to FileKind.IMAGE,
        "jpeg" to FileKind.IMAGE,
        "webp" to FileKind.IMAGE,
        "gif" to FileKind.IMAGE,
        "bmp" to FileKind.IMAGE,
        "heic" to FileKind.IMAGE,
        "heif" to FileKind.IMAGE,
        "svg" to FileKind.IMAGE,
        "tif" to FileKind.IMAGE,
        "tiff" to FileKind.IMAGE,
        "ico" to FileKind.IMAGE,
        "raw" to FileKind.IMAGE,
        "pdf" to FileKind.PDF,
        "doc" to FileKind.WORD,
        "docx" to FileKind.WORD,
        "odt" to FileKind.WORD,
        "rtf" to FileKind.WORD,
        "pages" to FileKind.WORD,
        "ppt" to FileKind.SLIDES,
        "pptx" to FileKind.SLIDES,
        "odp" to FileKind.SLIDES,
        "key" to FileKind.SLIDES,
        "xls" to FileKind.SHEET,
        "xlsx" to FileKind.SHEET,
        "csv" to FileKind.SHEET,
        "tsv" to FileKind.SHEET,
        "ods" to FileKind.SHEET,
        "numbers" to FileKind.SHEET,
        "zip" to FileKind.ARCHIVE,
        "rar" to FileKind.ARCHIVE,
        "7z" to FileKind.ARCHIVE,
        "tar" to FileKind.ARCHIVE,
        "gz" to FileKind.ARCHIVE,
        "tgz" to FileKind.ARCHIVE,
        "bz2" to FileKind.ARCHIVE,
        "xz" to FileKind.ARCHIVE,
        "txt" to FileKind.TEXT,
        "md" to FileKind.TEXT,
        "markdown" to FileKind.TEXT,
        "html" to FileKind.TEXT,
        "htm" to FileKind.TEXT,
        "css" to FileKind.TEXT,
        "js" to FileKind.TEXT,
        "ts" to FileKind.TEXT,
        "json" to FileKind.TEXT,
        "xml" to FileKind.TEXT,
        "kt" to FileKind.TEXT,
        "java" to FileKind.TEXT,
        "py" to FileKind.TEXT,
        "c" to FileKind.TEXT,
        "cpp" to FileKind.TEXT,
        "h" to FileKind.TEXT,
        "yaml" to FileKind.TEXT,
        "yml" to FileKind.TEXT,
        "log" to FileKind.TEXT,
        "sh" to FileKind.TEXT,
        "sql" to FileKind.TEXT,
    )

    /** Maps a file name (extension first) and optional MIME type to a [FileKind]. */
    fun from(name: String, mimeType: String? = null): FileKind {
        val extension = name.substringAfterLast('.', "")
            .substringBefore('?')
            .trim()
            .lowercase()
        if (extension.isNotEmpty()) {
            byExtension[extension]?.let { return it }
        }
        val mime = mimeType?.trim()?.lowercase().orEmpty()
        return when {
            mime.startsWith("image/") -> FileKind.IMAGE
            mime == "application/pdf" -> FileKind.PDF
            mime.startsWith("text/") -> FileKind.TEXT
            mime.contains("wordprocessingml") ||
                mime.contains("msword") ||
                mime.contains("opendocument.text") ||
                mime.contains("rtf") -> FileKind.WORD

            mime.contains("presentationml") ||
                mime.contains("ms-powerpoint") ||
                mime.contains("opendocument.presentation") -> FileKind.SLIDES

            mime.contains("spreadsheetml") ||
                mime.contains("ms-excel") ||
                mime.contains("opendocument.spreadsheet") ||
                mime.contains("csv") -> FileKind.SHEET

            mime.contains("zip") ||
                mime.contains("rar") ||
                mime.contains("7z-compressed") ||
                mime.contains("x-tar") ||
                mime.contains("gzip") -> FileKind.ARCHIVE

            else -> FileKind.GENERIC
        }
    }
}

@Composable
private fun FileKind.accent(): Color {
    val dark = AmriGo.isDark
    return when (this) {
        FileKind.IMAGE -> if (dark) Color(0xFFB9A7E8) else Color(0xFF6D4FC4)
        FileKind.PDF -> AmriGo.Danger
        FileKind.WORD -> if (dark) Color(0xFF8FB8FF) else Color(0xFF1F5FBF)
        FileKind.SLIDES -> AmriGo.Warning
        FileKind.SHEET -> if (dark) Color(0xFFA3D9A5) else Color(0xFF2E7D32)
        FileKind.ARCHIVE -> if (dark) Color(0xFFD9B391) else Color(0xFF8A5A2B)
        FileKind.TEXT -> AmriGo.Primary
        FileKind.GENERIC -> AmriGo.OnSurfaceVariant
    }
}

/** Compact format badge (IMG, PDF, DOC, PPT, XLS, ZIP, TXT, FILE) in AmriGO tones. */
@Composable
fun FileTypeIcon(
    name: String,
    modifier: Modifier = Modifier,
    mimeType: String? = null,
    size: Dp = 28.dp,
) {
    val kind = FileKinds.from(name, mimeType)
    val accent = kind.accent()
    val labelSize = when (kind) {
        FileKind.GENERIC -> size.value * 0.24f
        else -> size.value * 0.31f
    }
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.26f),
        color = accent.copy(alpha = 0.14f),
        contentColor = accent,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = kind.label,
                style = AmriGoType.Chip.copy(
                    fontSize = labelSize.sp,
                    lineHeight = (labelSize + 1f).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp,
                    textAlign = TextAlign.Center,
                ),
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
