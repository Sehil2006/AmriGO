package dev.aums.blink.ui.marks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aums.blink.data.grades.WeightedSgpa
import dev.aums.blink.ui.AppIcons
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType

internal data class SgpaMeta(
    val courses: Int,
    val credits: Int,
)

internal fun courseCountLabel(count: Int): String = if (count == 1) "Course" else "Courses"

internal fun creditCountLabel(count: Int): String = if (count == 1) "Credit" else "Credits"

internal fun semesterCreditsLine(meta: SgpaMeta): String {
    val courses = if (meta.courses == 1) "1 course" else "${meta.courses} courses"
    val credits = if (meta.credits == 1) "1 credit" else "${meta.credits} credits"
    return "$courses · $credits"
}

@Composable
internal fun GradeTagPill(
    tag: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val official = tag.equals("official", ignoreCase = true)
    val color = if (official) AmriGo.Primary else AmriGo.OnSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        contentColor = color,
        border = BorderStroke(1.dp, color.copy(alpha = 0.24f)),
    ) {
        Text(
            text = tag.lowercase(),
            style = AmriGoType.Caption.copy(
                fontSize = if (compact) 9.sp else 10.sp,
                lineHeight = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            ),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 7.dp,
                vertical = if (compact) 2.dp else 1.dp,
            ),
        )
    }
}

/**
 * Summary tile shared by the Grades row and the Course credits preview.
 *
 * Full-width mode keeps one row with label + state pill and a right-aligned
 * value (+ chevron when the tile opens the credits editor), then a metadata
 * line (Courses and Credits for SGPA, or the publication caption for CGPA).
 *
 * Compact mode keeps CGPA and SGPA side by side even on phones: label and
 * state pill share the first line, with the large value and metadata stacked
 * below so nothing is squeezed into a single half-width row.
 */
@Composable
internal fun GradeSummaryCard(
    label: String,
    tag: String?,
    value: String,
    modifier: Modifier = Modifier,
    meta: SgpaMeta? = null,
    caption: String? = null,
    prompt: String? = null,
    showChevron: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        if (compact) {
            // Paired CGPA / SGPA tiles are narrow, so stack label, value and
            // details instead of squeezing them onto one line.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 86.dp)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Label and state pill share the first line; the label
                    // ellipsizes before the pill can be pushed past the tile
                    // edge on a narrow half-width tile or at a larger font
                    // scale.
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = label,
                            style = AmriGoType.Display.copy(
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                            ),
                            color = AmriGo.OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (tag != null) {
                            GradeTagPill(tag = tag, compact = true)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = value,
                        style = AmriGoType.Display.copy(
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                        ),
                        color = AmriGo.OnSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (showChevron) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = AmriGo.OnSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                when {
                    meta != null -> CompactSgpaMetaColumn(meta = meta)
                    caption != null -> Text(
                        text = caption,
                        style = AmriGoType.Caption.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                        ),
                        color = AmriGo.OnSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!prompt.isNullOrBlank()) {
                    Text(
                        text = prompt,
                        style = AmriGoType.Caption.copy(
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        ),
                        color = AmriGo.Warning,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = label,
                            style = AmriGoType.Display.copy(
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                            ),
                            color = AmriGo.OnSurface,
                            maxLines = 1,
                        )
                        if (tag != null) {
                            GradeTagPill(tag = tag, compact = false)
                        }
                    }
                    Text(
                        text = value,
                        style = AmriGoType.Display.copy(
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                        ),
                        color = AmriGo.OnSurface,
                        maxLines = 1,
                    )
                    if (showChevron) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = AmriGo.OnSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                when {
                    meta != null -> SgpaMetaRow(meta = meta, compact = false)
                    caption != null -> Text(
                        text = caption,
                        style = AmriGoType.Caption.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = AmriGo.OnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!prompt.isNullOrBlank()) {
                    Text(
                        text = prompt,
                        style = AmriGoType.Caption.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = AmriGo.Warning,
                    )
                }
            }
        }
    }
    val shape = RoundedCornerShape(24.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            content()
        }
    }
}

@Composable
private fun CompactSgpaMetaColumn(
    meta: SgpaMeta,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SgpaMetaItem(
            icon = AppIcons.OpenBook,
            count = meta.courses,
            label = courseCountLabel(meta.courses),
            compact = true,
        )
        SgpaMetaItem(
            icon = AppIcons.Layers,
            count = meta.credits,
            label = creditCountLabel(meta.credits),
            compact = true,
        )
    }
}

@Composable
internal fun SgpaMetaRow(
    meta: SgpaMeta,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 18.dp),
    ) {
        SgpaMetaItem(
            icon = AppIcons.OpenBook,
            count = meta.courses,
            label = courseCountLabel(meta.courses),
            compact = compact,
        )
        SgpaMetaItem(
            icon = AppIcons.Layers,
            count = meta.credits,
            label = creditCountLabel(meta.credits),
            compact = compact,
        )
    }
}

@Composable
private fun SgpaMetaItem(
    icon: ImageVector,
    count: Int,
    label: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmriGo.OnSurfaceVariant,
            modifier = Modifier.size(if (compact) 14.dp else 18.dp),
        )
        Text(
            text = count.toString(),
            style = AmriGoType.Title.copy(
                fontSize = if (compact) 13.sp else 17.sp,
                lineHeight = if (compact) 17.sp else 21.sp,
            ),
            color = AmriGo.OnSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = AmriGoType.BodySmall.copy(
                fontSize = if (compact) 12.sp else 13.sp,
                lineHeight = if (compact) 16.sp else 18.sp,
            ),
            color = AmriGo.OnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun sgpaWarningLines(sgpa: WeightedSgpa): List<String> = buildList {
    if (sgpa.withheldCodes.isNotEmpty()) {
        add("Withheld (W) on ${sgpa.withheldCodes.joinToString(", ")} · check official result")
    }
    if (sgpa.unsupportedCodes.isNotEmpty()) {
        add("Grade not in scale for ${sgpa.unsupportedCodes.joinToString(", ")} · excluded")
    }
    if (sgpa.incompleteCodes.isNotEmpty()) {
        add("Incomplete (I) on ${sgpa.incompleteCodes.joinToString(", ")} · 0.0 grade points")
    }
    if (sgpa.hasAssumedCredits) {
        add(assumedCreditPrompt(sgpa.assumedCodes))
    }
}

internal fun assumedCreditPrompt(codes: List<String>): String {
    val first = codes.firstOrNull().orEmpty()
    val extra = if (codes.size > 1) " +${codes.size - 1} more" else ""
    return "Assuming 3 credits for $first$extra · Tap to change"
}
