package dev.aums.blink.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import dev.aums.blink.R
import dev.aums.blink.data.auth.AuthError
import dev.aums.blink.data.auth.AuthState
import dev.aums.blink.data.auth.PortalEndpoints
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import kotlinx.coroutines.launch

/*
 * AmriGO sign-in surface, built natively from the Stitch sign-in designs.
 *
 * Layout mirrors the 390×884 reference: brand row, display headline, two
 * outlined icon fields, inline feedback, the remember-me card, the primary
 * action and the security footer — all on the brand surface, following the
 * system ink (dark) or paper (light) theme.
 *
 * Every state in the reference set is represented here:
 *  - default / username focused (pale-teal ring)
 *  - password visible (eye toggles to "hide")
 *  - signing in (three bouncing dots, fields locked)
 *  - incorrect credentials (both fields in the error tone, inline alert)
 *  - portal unreachable (inline alert + "Try again" action)
 *
 * Security shape is unchanged from the previous build:
 *  - the password lives in `remember`, never `rememberSaveable`;
 *  - nothing here logs, prints, or copies credentials anywhere;
 *  - the footer names the real host from the data layer.
 */

/** The only host credentials are sent to, taken from the portal endpoint definition. */
private val PortalHost: String = PortalEndpoints.BASE_URL
    .removePrefix("https://")
    .removeSuffix("/")

/** Brand shape tokens from the design system. */
private val FieldShape = RoundedCornerShape(12.dp)
private val CardShape = RoundedCornerShape(12.dp)
private val EmblemShape = RoundedCornerShape(6.dp)
private val PillShape = RoundedCornerShape(percent = 50)

/** 120ms ease-out, the state-change transition in the design tokens. */
private val StateEase = CubicBezierEasing(0.0f, 0.0f, 0.58f, 1.0f)
private const val StateChangeMs = 120

/** Focused input boxes grow 50dp -> 56dp over 200ms for a smooth size lift. */
private const val FocusGrowMs = 200
private val FieldRestingHeight = 50.dp
private val FieldFocusedHeight = 56.dp
private val FieldBorderWidth = 1.dp

/** Inline errors wipe in top-to-bottom, and unreveal bottom-to-top when cleared. */
private const val ErrorRevealMs = 240
private const val ErrorUnrevealMs = 180
private val ErrorGap = 12.dp

/**
 * Expressive password mask: a typed character pops in as a geometric shape,
 * holds briefly, then morphs back into the normal password dot.
 */
private const val ShapeMorphMs = 620
private const val ShapeAppearFraction = 0.2f
private const val ShapeMorphStart = 0.45f
private const val ShapeExitMs = 140
private val ShapeStepMax = 17.6.dp
private val DotRadiusMax = 4.5.dp
private val DotRadiusMin = 1.5.dp
private val ShapeRadiusScale = 1.9f
private val CaretWidth = 1.5.dp
private val CaretHeight = 20.dp

/** 180ms cubic-bezier(0.2, 0, 0, 1), the toggle-slide transition. */
private val ToggleEase = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
private const val ToggleSlideMs = 180

/**
 * Full-screen sign-in form.
 *
 * Scrolls when the keyboard or a short screen squeezes the content, and stays
 * top-aligned like the reference so the brand block never drifts.
 */
@Composable
fun LoginScreen(
    state: AuthState.SignedOut,
    onLogin: (username: String, password: String, rememberMe: Boolean) -> Unit,
) {
    // The username is safe to keep across rotation and process death; it is also
    // re-seeded whenever the auth layer reports a new one (for example after a
    // failed attempt that returns the trimmed value, or a saved account).
    var username by rememberSaveable(state.username) { mutableStateOf(state.username) }

    // Deliberately NOT saveable: a password must not survive in saved instance state.
    var password by remember { mutableStateOf("") }

    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var rememberMe by rememberSaveable { mutableStateOf(true) }

    var usernameFocused by remember { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }

    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val trimmedUsername = username.trim()
    val error = state.error
    val isSubmitting = state.isSubmitting
    val canSubmit = trimmedUsername.isNotEmpty() && password.isNotEmpty() && !isSubmitting

    // Editing after a failure dismisses the inline feedback until the next attempt,
    // matching the reference behaviour.
    var errorDismissed by remember(state.isSubmitting, error) { mutableStateOf(false) }
    val shownError = error?.takeIf { !errorDismissed }

    // Keep the last error around so the exit wipe still has copy to render.
    var lastError by remember { mutableStateOf<AuthError?>(null) }
    LaunchedEffect(shownError) {
        if (shownError != null) lastError = shownError
    }

    val errorGap by animateDpAsState(
        targetValue = if (shownError != null) ErrorGap else 0.dp,
        animationSpec = tween(
            durationMillis = if (shownError != null) ErrorRevealMs else ErrorUnrevealMs,
            easing = StateEase,
        ),
        label = "errorGap",
    )

    // Rejected credentials get one horizontal shake, replayed on every failed attempt.
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shownError) {
        if (shownError == AuthError.INVALID_CREDENTIALS) {
            shake.snapTo(0f)
            shake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 400
                    -8f at 40
                    8f at 90
                    -6f at 140
                    6f at 190
                    -4f at 240
                    4f at 290
                    -2f at 340
                    0f at 400
                },
            )
        } else {
            shake.snapTo(0f)
        }
    }

    fun dismissError() {
        if (shownError != null) errorDismissed = true
    }

    fun submit() {
        if (!canSubmit) return
        keyboard?.hide()
        onLogin(trimmedUsername, password, rememberMe)
    }

    val credentialsRejected = shownError == AuthError.INVALID_CREDENTIALS

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmriGo.Surface)
            .systemBarsPadding()
            .imePadding(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val viewportHeight = maxHeight

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewportHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 448.dp)
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    BrandRow()

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Sign in to AUMS",
                            style = AmriGoType.Display,
                            color = AmriGo.OnSurface,
                        )
                        Text(
                            text = "Your attendance, marks and assignments in one place",
                            style = AmriGoType.BodySmall,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        BrandField(
                            label = "Username",
                            value = username,
                            onValueChange = {
                                username = it
                                dismissError()
                            },
                            placeholder = "Enter your AUMS username",
                            leadingIcon = R.drawable.ic_person,
                            focused = usernameFocused,
                            invalid = credentialsRejected,
                            readOnly = isSubmitting,
                            focusRequester = usernameFocus,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { passwordFocus.requestFocus() },
                            ),
                            modifier = Modifier.onFocusChanged { usernameFocused = it.isFocused },
                            horizontalShake = { shake.value },
                        )

                        Column {
                            BrandField(
                                label = "Password",
                                value = password,
                                onValueChange = {
                                    password = it
                                    dismissError()
                                },
                                placeholder = "Enter your password",
                                leadingIcon = R.drawable.ic_lock,
                                focused = passwordFocused,
                                invalid = credentialsRejected,
                                readOnly = isSubmitting,
                                focusRequester = passwordFocus,
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                maskContent = if (!passwordVisible && password.isNotEmpty()) {
                                    {
                                        ExpressivePasswordMask(
                                            count = password.length,
                                            focused = passwordFocused,
                                            invalid = credentialsRejected,
                                            enabled = !isSubmitting,
                                        )
                                    }
                                } else {
                                    null
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { submit() }),
                                modifier = Modifier.onFocusChanged { passwordFocused = it.isFocused },
                                horizontalShake = { shake.value },
                                trailing = {
                                    PasswordVisibilityToggle(
                                        visible = passwordVisible,
                                        enabled = !isSubmitting,
                                        onToggle = { passwordVisible = !passwordVisible },
                                    )
                                },
                            )

                            Spacer(Modifier.height(errorGap))

                            AnimatedVisibility(
                                visible = shownError != null,
                                enter = expandVertically(
                                    animationSpec = tween(ErrorRevealMs, easing = StateEase),
                                    expandFrom = Alignment.Top,
                                ),
                                exit = shrinkVertically(
                                    animationSpec = tween(ErrorUnrevealMs, easing = StateEase),
                                    shrinkTowards = Alignment.Top,
                                ),
                            ) {
                                val feedback = shownError ?: lastError
                                if (feedback != null) {
                                    InlineFeedback(feedback)
                                }
                            }
                        }

                        RememberCard(
                            checked = rememberMe,
                            enabled = !isSubmitting,
                            onCheckedChange = { rememberMe = it },
                        )

                        PrimaryButton(
                            label = if (shownError == AuthError.NETWORK) "Try again" else "Sign in",
                            enabled = canSubmit,
                            busy = isSubmitting,
                            onClick = { submit() },
                        )

                        SecurityFooter()
                    }
                }
            }
        }
    }
}

/**
 * Emblem plus the AmriGO wordmark.
 */
@Composable
private fun BrandRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.amrigo_emblem),
            contentDescription = null,
            colorFilter = ColorFilter.tint(AmriGo.EmblemTint),
            modifier = Modifier
                .size(40.dp)
                .clip(EmblemShape),
        )
        Text(
            text = "AmriGO",
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
        )
    }
}

/**
 * Outlined icon field from the design system: 14sp bold label above a 50dp
 * surface-container box, pale-teal border while focused, error tone on failure.
 */
@Composable
private fun BrandField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: Int,
    focused: Boolean,
    invalid: Boolean,
    readOnly: Boolean,
    focusRequester: FocusRequester,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    horizontalShake: () -> Float = { 0f },
    visualTransformation: VisualTransformation = VisualTransformation.None,
    maskContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> AmriGo.Primary
            invalid -> AmriGo.Error
            else -> AmriGo.Outline
        },
        animationSpec = tween(durationMillis = StateChangeMs, easing = StateEase),
        label = "fieldBorder",
    )
    val boxHeight by animateDpAsState(
        targetValue = if (focused) FieldFocusedHeight else FieldRestingHeight,
        animationSpec = tween(durationMillis = FocusGrowMs, easing = StateEase),
        label = "fieldBoxHeight",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = AmriGoType.Label,
            color = AmriGo.OnSurface,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(boxHeight)
                .offset { IntOffset(x = horizontalShake().dp.roundToPx(), y = 0) }
                .clip(FieldShape)
                .background(AmriGo.SurfaceContainer)
                .border(FieldBorderWidth, borderColor, FieldShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(leadingIcon),
                contentDescription = null,
                tint = AmriGo.OnSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    enabled = !readOnly,
                    readOnly = readOnly,
                    singleLine = true,
                    textStyle = AmriGoType.Body.copy(
                        color = if (maskContent == null) AmriGo.OnSurface else Color.Transparent,
                    ),
                    cursorBrush = if (maskContent == null) {
                        SolidColor(AmriGo.Primary)
                    } else {
                        SolidColor(Color.Transparent)
                    },
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = AmriGoType.Body,
                                    color = AmriGo.OnSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                if (maskContent != null) {
                    Box(modifier = Modifier.matchParentSize()) {
                        maskContent()
                    }
                }
            }
            trailing?.invoke()
        }
    }
}

/**
 * Material 3 Expressive password mask: one geometric shape per typed character.
 *
 * Shapes are chosen by position, never by the character itself, so repeated
 * letters or digits never produce repeated shapes and the mask leaks nothing
 * beyond the password length (which dots already revealed). Only the newest
 * shape morphs in; backspace scales the last shape out.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressivePasswordMask(
    count: Int,
    focused: Boolean,
    invalid: Boolean,
    enabled: Boolean,
) {
    val shapes = remember {
        listOf(
            MaterialShapes.Circle,
            MaterialShapes.Square,
            MaterialShapes.Triangle,
            MaterialShapes.Diamond,
            MaterialShapes.Pentagon,
            MaterialShapes.Cookie6Sided,
        )
    }
    // Every geometric shape morphs back into a plain dot (Circle).
    val morphs = remember(shapes) {
        shapes.map { Morph(it, MaterialShapes.Circle) }
    }

    val color = if (invalid) AmriGo.Error else AmriGo.Primary
    val scope = rememberCoroutineScope()
    val animations = remember {
        mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>().apply {
            repeat(count) { put(it, Animatable(1f)) }
        }
    }
    val ghost = remember { Animatable(0f) }
    var ghostIndex by remember { mutableIntStateOf(-1) }
    var ghostProgress by remember { mutableStateOf(1f) }
    var previousCount by remember { mutableIntStateOf(count) }

    LaunchedEffect(count) {
        val previous = previousCount
        previousCount = count
        when {
            count > previous -> {
                ghostIndex = -1
                for (index in previous until count) {
                    val animation = Animatable(0f)
                    animations[index] = animation
                    scope.launch {
                        animation.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = ShapeMorphMs,
                                easing = LinearEasing,
                            ),
                        )
                    }
                }
            }
            count < previous -> {
                ghostIndex = count
                ghostProgress = animations[count]?.value ?: 1f
                ghost.snapTo(1f)
                ghost.animateTo(0f, tween(ShapeExitMs, easing = StateEase))
                ghostIndex = -1
                animations.keys.filter { it >= count }.forEach { animations.remove(it) }
            }
        }
    }

    val caretAlpha by rememberInfiniteTransition(label = "passwordCaret").animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 530, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "passwordCaretAlpha",
    )

    val path = remember { Path() }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .clearAndSetSemantics { },
    ) {
        val step = (size.width / maxOf(count, 1)).coerceAtMost(ShapeStepMax.toPx())
        val dotRadius = (step * 0.256f).coerceIn(DotRadiusMin.toPx(), DotRadiusMax.toPx())
        val shapeRadius = dotRadius * ShapeRadiusScale
        val centerY = size.height / 2f

        for (index in 0 until count) {
            val progress = animations[index]?.value ?: 1f
            val appear = (progress / ShapeAppearFraction).coerceIn(0f, 1f)
            val morph = ((progress - ShapeMorphStart) / (1f - ShapeMorphStart))
                .coerceIn(0f, 1f)
            val easedMorph = StateEase.transform(morph)
            val currentRadius = shapeRadius + (dotRadius - shapeRadius) * easedMorph
            val scale = 0.72f + 0.28f * appear
            drawMaskShape(
                path = path,
                morph = morphs[index % morphs.size],
                progress = easedMorph,
                centerX = dotRadius + index * step,
                centerY = centerY,
                radius = currentRadius * scale,
                color = color,
                alpha = 0.4f + 0.6f * appear,
            )
        }

        if (ghostIndex >= 0) {
            val ghostMorph = ((ghostProgress - ShapeMorphStart) / (1f - ShapeMorphStart))
                .coerceIn(0f, 1f)
            val easedGhostMorph = StateEase.transform(ghostMorph)
            val ghostRadius = shapeRadius + (dotRadius - shapeRadius) * easedGhostMorph
            drawMaskShape(
                path = path,
                morph = morphs[ghostIndex % morphs.size],
                progress = easedGhostMorph,
                centerX = dotRadius + ghostIndex * step,
                centerY = centerY,
                radius = ghostRadius * ghost.value,
                color = color,
                alpha = ghost.value,
            )
        }

        if (focused && enabled) {
            val caretWidth = CaretWidth.toPx()
            val caretX = if (count == 0) {
                0f
            } else {
                (dotRadius * 2f + (count - 1) * step + 2.dp.toPx())
                    .coerceAtMost((size.width - caretWidth).coerceAtLeast(0f))
            }
            drawPasswordCaret(x = caretX, alpha = caretAlpha, color = color)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun DrawScope.drawMaskShape(
    path: Path,
    morph: Morph,
    progress: Float,
    centerX: Float,
    centerY: Float,
    radius: Float,
    color: Color,
    alpha: Float,
) {
    morph.toPath(progress, path)
    // MaterialShapes paths live in a unit box (0..1) with a top-left origin,
    // so centre them on the draw point and scale the full unit span to 2 × radius.
    withTransform({
        translate(centerX - radius, centerY - radius)
        scale(radius * 2f, radius * 2f, pivot = Offset.Zero)
    }) {
        drawPath(path, color = color.copy(alpha = alpha))
    }
}

private fun DrawScope.drawPasswordCaret(
    x: Float,
    alpha: Float,
    color: Color,
) {
    val caretWidth = CaretWidth.toPx()
    val caretHeight = CaretHeight.toPx()
    drawRoundRect(
        color = color.copy(alpha = alpha),
        topLeft = Offset(x, (size.height - caretHeight) / 2f),
        size = Size(caretWidth, caretHeight),
        cornerRadius = CornerRadius(caretWidth / 2f),
    )
}

@Composable
private fun PasswordVisibilityToggle(
    visible: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val description = if (visible) "Hide password" else "Show password"
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onToggle,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(
                if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
            ),
            contentDescription = null,
            tint = AmriGo.OnSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Inline failure copy in the design's error tone: a bold title and an optional
 * muted subtitle. Announced politely so a screen reader picks it up.
 */
@Composable
private fun InlineFeedback(error: AuthError) {
    val copy = error.copy()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = copy.title,
            style = AmriGoType.Label,
            color = AmriGo.Error,
        )
        if (copy.subtitle != null) {
            Text(
                text = copy.subtitle,
                style = AmriGoType.BodySmall,
                color = AmriGo.OnSurfaceVariant,
            )
        }
    }
}

private data class FeedbackCopy(val title: String, val subtitle: String?)

/**
 * Plain-language copy per failure. Kept next to the UI so the data layer only
 * reports what happened and never writes user-facing sentences. The first two
 * match the Stitch reference word for word.
 */
private fun AuthError.copy(): FeedbackCopy = when (this) {
    AuthError.INVALID_CREDENTIALS -> FeedbackCopy(
        title = "Username or password is incorrect.",
        subtitle = null,
    )

    AuthError.NETWORK -> FeedbackCopy(
        title = "Couldn't reach the AUMS portal.",
        subtitle = "Check your connection and try again.",
    )

    AuthError.SESSION_CONFLICT -> FeedbackCopy(
        title = "Your AUMS account is active on another device.",
        subtitle = "Sign out there, then try again.",
    )

    AuthError.PORTAL_CHANGED -> FeedbackCopy(
        title = "AUMS returned an unexpected page.",
        subtitle = "The portal may have changed — try again in a bit.",
    )

    AuthError.UNKNOWN -> FeedbackCopy(
        title = "Something went wrong while signing in.",
        subtitle = "Please try again.",
    )
}

/**
 * Remember-me card: label, one line of explanation, and a switch as one tappable
 * target. The helper line states what the current choice actually does.
 */
@Composable
private fun RememberCard(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AmriGo.SurfaceContainer)
            .border(1.dp, AmriGo.Outline, CardShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Remember me",
                style = AmriGoType.Label,
                color = AmriGo.OnSurface,
            )
            Text(
                text = if (checked) {
                    "Auto sign-in with encrypted local storage."
                } else {
                    "Nothing is saved. You'll sign in again next time."
                },
                style = AmriGoType.Caption,
                color = AmriGo.OnSurfaceVariant,
            )
        }
        BrandSwitch(checked = checked)
    }
}

/**
 * 48×28 track with a 20dp thumb, sliding 20dp on the design's 180ms curve.
 */
@Composable
private fun BrandSwitch(checked: Boolean) {
    val slide by animateFloatAsState(
        targetValue = if (checked) 20f else 0f,
        animationSpec = tween(durationMillis = ToggleSlideMs, easing = ToggleEase),
        label = "switchThumb",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) AmriGo.Primary else AmriGo.OutlineSubtle,
        animationSpec = tween(durationMillis = ToggleSlideMs, easing = ToggleEase),
        label = "switchTrack",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) AmriGo.Primary else AmriGo.Outline,
        animationSpec = tween(durationMillis = ToggleSlideMs, easing = ToggleEase),
        label = "switchBorder",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) AmriGo.OnPrimary else AmriGo.OnSurfaceVariant,
        animationSpec = tween(durationMillis = ToggleSlideMs, easing = ToggleEase),
        label = "switchThumbColor",
    )

    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(PillShape)
            .background(trackColor)
            .border(1.dp, borderColor, PillShape)
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(x = slide.dp.roundToPx(), y = 0) }
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

/**
 * Primary action: pale-teal fill, dark label, 70% opacity when it cannot fire,
 * and the three-dot signing-in indicator while the portal is being contacted.
 */
@Composable
private fun PrimaryButton(
    label: String,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    val container = if (enabled || busy) AmriGo.Primary else AmriGo.Primary.copy(alpha = 0.7f)
    val content = if (enabled || busy) AmriGo.OnPrimary else AmriGo.OnPrimary.copy(alpha = 0.7f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(FieldShape)
            .background(container)
            .clickable(
                enabled = enabled && !busy,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .semantics {
                if (busy) contentDescription = "Signing in"
            },
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            SigningInDots(color = content)
        } else {
            Text(
                text = label,
                style = AmriGoType.Button,
                color = content,
            )
        }
    }
}

/**
 * Three dots that lift and brighten in sequence (1s loop, 150ms stagger) —
 * the signing-in state from the reference.
 */
@Composable
private fun SigningInDots(color: androidx.compose.ui.graphics.Color) {
    val transition = rememberInfiniteTransition(label = "signingIn")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { index ->
            val lift by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1000
                        0f at 0
                        -4f at 400
                        0f at 800
                        0f at 1000
                    },
                    initialStartOffset = StartOffset(index * 150),
                ),
                label = "dotLift$index",
            )
            val alpha by transition.animateFloat(
                initialValue = 0.45f,
                targetValue = 0.45f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1000
                        0.45f at 0
                        1f at 400
                        0.45f at 800
                        0.45f at 1000
                    },
                    initialStartOffset = StartOffset(index * 150),
                ),
                label = "dotAlpha$index",
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(x = 0, y = lift.dp.roundToPx()) }
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = alpha)),
            )
        }
    }
}

/**
 * Security notice under a hairline rule; the destination host is highlighted in
 * the secondary tone, as in the reference.
 */
@Composable
private fun SecurityFooter() {
    val secondary = AmriGo.Secondary
    val notice = remember(secondary) {
        buildAnnotatedString {
            append("Signs in directly with ")
            withStyle(SpanStyle(color = secondary)) { append(PortalHost) }
            append(" over a secure connection. Your password is never logged")
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(AmriGo.OutlineSubtle),
        )
        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_lock),
                contentDescription = null,
                tint = AmriGo.OnSurfaceVariant,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(
                text = notice,
                style = AmriGoType.BodySmall,
                color = AmriGo.OnSurfaceVariant,
            )
        }
    }
}

/**
 * Startup state: the app is checking the saved session with AUMS.
 *
 * Same brand ground and emblem as sign-in, one spinner, one honest sentence.
 */
@Composable
fun AuthCheckingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmriGo.Surface)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.amrigo_emblem),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(AmriGo.EmblemTint),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(EmblemShape),
                )
                Text(
                    text = "AmriGO",
                    style = AmriGoType.Wordmark,
                    color = AmriGo.OnSurface,
                )
            }
            Spacer(Modifier.height(32.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = AmriGo.Primary,
                trackColor = AmriGo.Outline,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Checking your session…",
                style = AmriGoType.Body,
                color = AmriGo.OnSurfaceVariant,
            )
        }
    }
}

