package dev.aums.blink.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.aums.blink.R

/*
 * AmriGO brand surface — the design language from the Stitch sign-in screens.
 *
 * Dark: near-black ink ground, pale-teal primary, warm bone text.
 * Light: warm paper ground, deep petrol primary, ink text.
 * Both themes share the same Ink / Paper / Spark tokens from Color.kt.
 * Display type is Space Grotesk; everything else is Manrope. Both families
 * are bundled (OFL) so the screens render identically offline.
 */
@Immutable
data class AmriGoColors(
    val isDark: Boolean,
    val surface: Color,
    val surfaceContainer: Color,
    val surfaceRaised: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val muted: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val outline: Color,
    val outlineSubtle: Color,
    val error: Color,
    val warning: Color,
    val danger: Color,
    val pending: Color,
    val emblemTint: Color,
)

internal val AmriGoDarkColors = AmriGoColors(
    isDark = true,
    surface = Color(0xFF0C1215),
    surfaceContainer = Color(0xFF121A1E),
    surfaceRaised = Color(0xFF162126),
    onSurface = Color(0xFFE8E3D7),
    onSurfaceVariant = Color(0xFF899496),
    muted = Color(0xFF717C7F),
    primary = Color(0xFFA6CAD3),
    onPrimary = Color(0xFF0C171C),
    primaryContainer = NightPetrolDeep,
    onPrimaryContainer = NightPetrolMist,
    secondary = Color(0xFF95ACB2),
    outline = Color(0xFF2F3A3F),
    outlineSubtle = Color(0xFF253338),
    error = Color(0xFFE4A487),
    warning = Color(0xFFE8C476),
    danger = Color(0xFFF28B82),
    // Spark accent from the brand palette, shared with badges and selection.
    pending = NightSpark,
    emblemTint = Color.White,
)

internal val AmriGoLightColors = AmriGoColors(
    isDark = false,
    surface = Paper50,
    surfaceContainer = Color(0xFFF4EFE4),
    surfaceRaised = Paper200,
    onSurface = Ink900,
    onSurfaceVariant = Ink600,
    muted = Ink400,
    primary = Ink800,
    onPrimary = Paper50,
    primaryContainer = InkMist,
    onPrimaryContainer = Ink900,
    secondary = Color(0xFF6B5B49),
    outline = PaperOutlineVariant,
    outlineSubtle = Paper400,
    error = ErrorLight,
    warning = Color(0xFF8A5A00),
    danger = ErrorLight,
    pending = Spark600,
    emblemTint = Ink800,
)

internal val LocalAmriGoColors = staticCompositionLocalOf { AmriGoDarkColors }

object AmriGo {
    // Ground
    val Surface: Color
        @Composable get() = LocalAmriGoColors.current.surface
    val SurfaceContainer: Color
        @Composable get() = LocalAmriGoColors.current.surfaceContainer

    // Text
    val OnSurface: Color
        @Composable get() = LocalAmriGoColors.current.onSurface
    val OnSurfaceVariant: Color
        @Composable get() = LocalAmriGoColors.current.onSurfaceVariant
    val Muted: Color
        @Composable get() = LocalAmriGoColors.current.muted

    // Accent
    val Primary: Color
        @Composable get() = LocalAmriGoColors.current.primary
    val OnPrimary: Color
        @Composable get() = LocalAmriGoColors.current.onPrimary
    val PrimaryContainer: Color
        @Composable get() = LocalAmriGoColors.current.primaryContainer
    val OnPrimaryContainer: Color
        @Composable get() = LocalAmriGoColors.current.onPrimaryContainer
    val Secondary: Color
        @Composable get() = LocalAmriGoColors.current.secondary

    // Lines
    val Outline: Color
        @Composable get() = LocalAmriGoColors.current.outline
    val OutlineSubtle: Color
        @Composable get() = LocalAmriGoColors.current.outlineSubtle

    // Failure
    val Error: Color
        @Composable get() = LocalAmriGoColors.current.error

    // Severity accents
    val Warning: Color
        @Composable get() = LocalAmriGoColors.current.warning
    val Danger: Color
        @Composable get() = LocalAmriGoColors.current.danger

    /** Spark accent dot on course cards that have an incomplete assignment. */
    val Pending: Color
        @Composable get() = LocalAmriGoColors.current.pending

    /** Tint applied to the white source emblem so it stays visible in both themes. */
    val EmblemTint: Color
        @Composable get() = LocalAmriGoColors.current.emblemTint

    /** Muted card ground used for the floating name-pill bar and sheets. */
    val SurfaceRaised: Color
        @Composable get() = LocalAmriGoColors.current.surfaceRaised

    /** True while the active palette is the dark one. */
    val isDark: Boolean
        @Composable get() = LocalAmriGoColors.current.isDark
}

private val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

private val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

/** Type scale lifted one-for-one from the Stitch design tokens. */
object AmriGoType {
    /** Hero headline — `display-lg-mobile`. */
    val Display = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    )

    /** Wordmark — `title-lg`. */
    val Wordmark = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    )

    /** Field labels and the button — `label-md` / `label-lg`. */
    val Label = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    )

    val Button = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    )

    /** Field text — `body-md`. */
    val Body = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )

    /** Supporting copy — `body-sm`. */
    val BodySmall = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )

    /** Toggle description — `label-sm`. */
    val Caption = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    /** Card headings — `title-md`. */
    val Title = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    )

    /** Uppercase section eyebrows — `label-sm`. */
    val Eyebrow = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 1.sp,
    )

    /** Small bold chip text — `label-sm` bold. */
    val Chip = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    /** Tabular identifiers (roll number, counts). */
    val Mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    )

    /**
     * Grade-letter chip. Manrope bold keeps a round "O" clearly distinct from
     * a zero, unlike Space Grotesk where the two glyphs are nearly identical.
     */
    val Grade = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.6.sp,
    )

    /** Large SGPA letter in the Grades summary tile. */
    val SgpaLetter = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    )
}
