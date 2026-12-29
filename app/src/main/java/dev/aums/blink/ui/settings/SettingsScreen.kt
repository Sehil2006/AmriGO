package dev.aums.blink.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.aums.blink.BuildConfig
import dev.aums.blink.R
import dev.aums.blink.data.profile.ProgramBranchFormatter
import dev.aums.blink.data.update.UpdateUiState
import dev.aums.blink.data.update.formatApkSize
import dev.aums.blink.data.settings.SettingsUiState
import dev.aums.blink.ui.components.AmriGoLoadingIndicator
import dev.aums.blink.ui.components.FolderIcon
import dev.aums.blink.ui.components.StudentAvatar
import dev.aums.blink.ui.components.UpdateDownloadIcon
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType

private val CardShape = RoundedCornerShape(24.dp)
private val ControlShape = RoundedCornerShape(16.dp)

/*
 * Settings: account identity from the portal, auto-login control, local cache,
 * site downloads, and app/about in the AmriGO visual language. The stored
 * password is never shown or prefilled; turning auto-login on asks for the
 * password once to verify it, then discards it from the dialog.
 */
@Composable
fun SettingsScreen(
    username: String,
    state: SettingsUiState,
    semesterLabel: String? = null,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onLogout: () -> Unit,
    onDisableAutoLogin: () -> Unit,
    onEnableAutoLogin: (String) -> Unit,
    onClearAutoLoginError: () -> Unit,
    onClearCache: () -> Unit,
    onPhotoNeeded: () -> Unit,
    onSelectDownloadFolder: (Uri) -> Unit,
    onUseDefaultDownloadFolder: () -> Unit,
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    var showEnableDialog by rememberSaveable { mutableStateOf(false) }
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) onSelectDownloadFolder(uri)
    }

    LaunchedEffect(Unit) { onPhotoNeeded() }

    LaunchedEffect(state.autoLoginEnabled) {
        if (state.autoLoginEnabled == true) showEnableDialog = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmriGo.Surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(20.dp))

        val displayName = state.profile?.name?.takeIf { it.isNotBlank() } ?: username
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.amrigo_emblem),
                contentDescription = null,
                colorFilter = ColorFilter.tint(AmriGo.EmblemTint),
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = "AmriGO",
                style = AmriGoType.Wordmark,
                color = AmriGo.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(20.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = AmriGo.SurfaceContainer,
                contentColor = AmriGo.OnSurfaceVariant,
                border = BorderStroke(1.dp, AmriGo.Outline),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "SETTINGS",
                    style = AmriGoType.Eyebrow,
                    color = AmriGo.Primary,
                )
                Text(
                    text = "Account and app",
                    style = AmriGoType.Display,
                    color = AmriGo.OnSurface,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "Manage your account, auto-login, and local storage.",
            style = AmriGoType.Body,
            color = AmriGo.OnSurfaceVariant,
        )

        Spacer(Modifier.height(24.dp))
        AccountCard(
            username = username,
            state = state,
            semesterLabel = semesterLabel,
            onLogout = onLogout,
        )

        Spacer(Modifier.height(20.dp))
        AutoLoginCard(
            state = state,
            onDisableAutoLogin = onDisableAutoLogin,
            onRequestEnable = {
                onClearAutoLoginError()
                showEnableDialog = true
            },
        )

        Spacer(Modifier.height(20.dp))
        CacheCard(
            state = state,
            onClearCache = onClearCache,
        )

        Spacer(Modifier.height(20.dp))
        DownloadLocationCard(
            state = state,
            onChooseFolder = { folderPicker.launch(null) },
            onUseDefault = onUseDefaultDownloadFolder,
        )

        Spacer(Modifier.height(20.dp))
        UpdateCard(
            state = updateState,
            onCheckUpdate = onCheckUpdate,
            onDownloadUpdate = onDownloadUpdate,
            onInstallUpdate = onInstallUpdate,
        )

        Spacer(Modifier.height(20.dp))
        AboutCard()
        Spacer(Modifier.height(28.dp))
    }

    if (showEnableDialog) {
        EnableAutoLoginDialog(
            state = state,
            onDismiss = {
                if (!state.isUpdatingAutoLogin) {
                    showEnableDialog = false
                    onClearAutoLoginError()
                }
            },
            onEnable = onEnableAutoLogin,
        )
    }
}

@Composable
private fun AccountCard(
    username: String,
    state: SettingsUiState,
    semesterLabel: String?,
    onLogout: () -> Unit,
) {
    val profile = state.profile
    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: username

    SettingsPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StudentAvatar(photo = state.photo, name = displayName, size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Signed in as",
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = displayName,
                        style = AmriGoType.Title,
                        color = AmriGo.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!semesterLabel.isNullOrBlank()) {
                        SemesterTagPill(label = semesterLabel)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        when {
            profile != null -> {
                ProfileRow(label = "Roll number", value = profile.rollNumber)
                if (profile.programBranch.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    ProfileRow(
                        label = "Program & branch",
                        value = ProgramBranchFormatter.format(profile.programBranch),
                    )
                }
            }

            else -> {
                Text(
                    text = "Student details are loaded from AUMS on the first attendance sync.",
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Clears your session, saved credentials, and offline data.",
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Surface(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            shape = ControlShape,
            color = AmriGo.Danger.copy(alpha = 0.10f),
            contentColor = AmriGo.Danger,
            border = BorderStroke(1.dp, AmriGo.Danger.copy(alpha = 0.30f)),
        ) {
            Box(
                modifier = Modifier.padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Log out",
                    style = AmriGoType.Label,
                    color = AmriGo.Danger,
                )
            }
        }
    }
}

@Composable
private fun SemesterTagPill(label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = AmriGo.Primary.copy(alpha = 0.14f),
        contentColor = AmriGo.Primary,
        border = BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.24f)),
    ) {
        Text(
            text = label,
            style = AmriGoType.Caption.copy(fontWeight = FontWeight.Bold),
            color = AmriGo.Primary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ProfileRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = AmriGoType.Body,
            color = AmriGo.OnSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.2f),
        )
    }
}

@Composable
private fun AutoLoginCard(
    state: SettingsUiState,
    onDisableAutoLogin: () -> Unit,
    onRequestEnable: () -> Unit,
) {
    val enabled = state.autoLoginEnabled
    val busy = state.isUpdatingAutoLogin

    SettingsPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-login",
                    style = AmriGoType.Title,
                    color = AmriGo.OnSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Keeps your password encrypted locally to sign you in automatically.",
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            if (enabled == null || busy) {
                AmriGoLoadingIndicator(modifier = Modifier.size(22.dp))
            } else {
                Switch(
                    checked = enabled,
                    onCheckedChange = { checked ->
                        if (checked) onRequestEnable() else onDisableAutoLogin()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AmriGo.OnPrimary,
                        checkedTrackColor = AmriGo.Primary,
                        checkedBorderColor = AmriGo.Primary,
                        uncheckedThumbColor = AmriGo.OnSurfaceVariant,
                        uncheckedTrackColor = AmriGo.Surface,
                        uncheckedBorderColor = AmriGo.Outline,
                    ),
                )
            }
        }
        if (state.autoLoginError != null && !state.isUpdatingAutoLogin) {
            Spacer(Modifier.height(10.dp))
            ErrorNote(text = state.autoLoginError)
        }
    }
}

@Composable
private fun CacheCard(
    state: SettingsUiState,
    onClearCache: () -> Unit,
) {
    SettingsPanel {
        Text(
            text = "Local cache",
            style = AmriGoType.Title,
            color = AmriGo.OnSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Clears offline attendance, marks, grades, and course site data without signing you out.",
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Surface(
            onClick = onClearCache,
            enabled = !state.isClearingCache,
            modifier = Modifier.fillMaxWidth(),
            shape = ControlShape,
            color = AmriGo.Surface,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Row(
                modifier = Modifier.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (state.isClearingCache) {
                    AmriGoLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = AmriGo.OnSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Clearing…",
                        style = AmriGoType.Label,
                        color = AmriGo.OnSurface,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = AmriGo.OnSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Clear cache",
                        style = AmriGoType.Label,
                        color = AmriGo.OnSurface,
                    )
                }
            }
        }
        if (state.cacheCleared) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = AmriGo.Primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Cache cleared. Data refreshes in the background.",
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DownloadLocationCard(
    state: SettingsUiState,
    onChooseFolder: () -> Unit,
    onUseDefault: () -> Unit,
) {
    val location = state.downloadLocation
    SettingsPanel {
        Text(
            text = "Site downloads",
            style = AmriGoType.Title,
            color = AmriGo.OnSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Saved by course code for instant offline access—no re-downloads.",
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Surface(
            onClick = onChooseFolder,
            modifier = Modifier.fillMaxWidth(),
            shape = ControlShape,
            color = AmriGo.Surface,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(AmriGo.Primary.copy(alpha = 0.15f), ControlShape)
                        .border(
                            1.dp,
                            AmriGo.Primary.copy(alpha = 0.30f),
                            ControlShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = FolderIcon,
                        contentDescription = null,
                        tint = AmriGo.Primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "SAVE TO",
                        style = AmriGoType.Eyebrow,
                        color = AmriGo.Primary,
                    )
                    Text(
                        text = location?.label ?: "Internal storage/Download/AUMS",
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AmriGo.OnSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (location != null && !location.available) {
            Spacer(Modifier.height(10.dp))
            ErrorNote(
                text = "This folder is no longer available. Choose it again or use the default.",
            )
        }
        if (state.downloadLocationError != null) {
            Spacer(Modifier.height(10.dp))
            ErrorNote(text = state.downloadLocationError)
        }
        if (location?.isCustom == true) {
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onUseDefault,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Use default folder",
                    style = AmriGoType.Label,
                    color = AmriGo.Primary,
                )
            }
        }
    }
}

@Composable
private fun UpdateCard(
    state: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val release = state.available
    val size = formatApkSize(release?.apkSizeBytes)
    SettingsPanel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "App updates",
                style = AmriGoType.Title,
                color = AmriGo.OnSurface,
            )
            if (state.isChecking) {
                AmriGoLoadingIndicator(
                    modifier = Modifier.size(16.dp),
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "New signed builds are delivered from GitHub Releases—no store needed.",
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        ProfileRow(label = "Installed", value = "v${state.currentVersion}")
        if (release != null) {
            Spacer(Modifier.height(8.dp))
            ProfileRow(
                label = "Available",
                value = "v${release.versionName}" + if (size != null) " · $size" else "",
            )
            if (release.notes.isNotBlank() && !state.isDownloaded) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = release.notes,
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { if (state.isDownloaded) onInstallUpdate() else onDownloadUpdate() },
                enabled = !state.isDownloading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmriGo.Primary,
                    contentColor = AmriGo.OnPrimary,
                    disabledContainerColor = AmriGo.Primary.copy(alpha = 0.3f),
                    disabledContentColor = AmriGo.OnPrimary.copy(alpha = 0.6f),
                ),
            ) {
                if (state.isDownloading) {
                    AmriGoLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = AmriGo.OnPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(
                        imageVector = UpdateDownloadIcon,
                        contentDescription = null,
                        tint = AmriGo.OnPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = when {
                        state.isDownloading -> "Downloading ${
                            ((state.downloadProgress ?: 0f) * 100).toInt().coerceIn(0, 100)
                        }%"
                        state.isDownloaded -> "Install v${release.versionName}"
                        state.downloadError != null -> "Retry download"
                        else -> "Download update"
                    },
                    style = AmriGoType.Button,
                )
            }
            if (state.isDownloading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { state.downloadProgress ?: 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = AmriGo.Primary,
                    trackColor = AmriGo.OutlineSubtle,
                )
            }
            state.downloadError?.let { error ->
                Spacer(Modifier.height(10.dp))
                ErrorNote(text = error)
            }
        } else {
            Spacer(Modifier.height(14.dp))
            Surface(
                onClick = onCheckUpdate,
                enabled = !state.isChecking,
                modifier = Modifier.fillMaxWidth(),
                shape = ControlShape,
                color = AmriGo.Surface,
                contentColor = AmriGo.OnSurface,
                border = BorderStroke(1.dp, AmriGo.Outline),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (state.isChecking) {
                        AmriGoLoadingIndicator(
                            modifier = Modifier.size(16.dp),
                            color = AmriGo.OnSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Checking…",
                            style = AmriGoType.Label,
                            color = AmriGo.OnSurface,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = AmriGo.OnSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Check for updates",
                            style = AmriGoType.Label,
                            color = AmriGo.OnSurface,
                        )
                    }
                }
            }
            state.checkError?.let { error ->
                Spacer(Modifier.height(10.dp))
                ErrorNote(text = error)
            }
            if (state.checkedAt != null && state.checkError == null && !state.isChecking) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = AmriGo.Primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "You're on the latest version.",
                        style = AmriGoType.Caption,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutCard() {
    SettingsPanel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "AmriGO",
                style = AmriGoType.Title,
                color = AmriGo.OnSurface,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = AmriGo.Primary.copy(alpha = 0.15f),
                contentColor = AmriGo.Primary,
                border = BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.30f)),
            ) {
                Text(
                    text = "Unofficial",
                    style = AmriGoType.Chip,
                    color = AmriGo.Primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        ProfileRow(label = "Version", value = BuildConfig.VERSION_NAME)
        Spacer(Modifier.height(12.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Unofficial student-built Amrita AUMS client. Not affiliated with Amrita Vishwa Vidyapeetham.",
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
        )
    }
}

@Composable
private fun Hairline() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AmriGo.OutlineSubtle),
    )
}

@Composable
private fun SettingsPanel(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = { content() },
        )
    }
}

@Composable
private fun ErrorNote(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AmriGo.Danger.copy(alpha = 0.10f), ControlShape)
            .border(1.dp, AmriGo.Danger.copy(alpha = 0.25f), ControlShape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = AmriGo.Danger,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = AmriGoType.Caption,
            color = AmriGo.Danger,
        )
    }
}

@Composable
private fun EnableAutoLoginDialog(
    state: SettingsUiState,
    onDismiss: () -> Unit,
    onEnable: (String) -> Unit,
) {
    // Deliberately not saveable: the password never survives recreation.
    var password by remember { mutableStateOf("") }
    val busy = state.isUpdatingAutoLogin
    val error = state.autoLoginError

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmriGo.SurfaceContainer,
        titleContentColor = AmriGo.OnSurface,
        textContentColor = AmriGo.OnSurfaceVariant,
        shape = CardShape,
        title = {
            Text(
                text = "Turn on auto-login",
                style = AmriGoType.Wordmark,
                color = AmriGo.OnSurface,
            )
        },
        text = {
            Column {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = AmriGo.OnSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(15.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Confirm your AUMS password once. It will be stored encrypted with Android Keystore on this device only.",
                        style = AmriGoType.Body,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("AUMS password") },
                    singleLine = true,
                    enabled = !busy,
                    shape = ControlShape,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (password.isNotEmpty() && !busy) onEnable(password)
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmriGo.Primary,
                        unfocusedBorderColor = AmriGo.Outline,
                        focusedLabelColor = AmriGo.Primary,
                        unfocusedLabelColor = AmriGo.OnSurfaceVariant,
                        cursorColor = AmriGo.Primary,
                        focusedTextColor = AmriGo.OnSurface,
                        unfocusedTextColor = AmriGo.OnSurface,
                        focusedContainerColor = AmriGo.Surface,
                        unfocusedContainerColor = AmriGo.Surface,
                        disabledContainerColor = AmriGo.Surface,
                        disabledBorderColor = AmriGo.OutlineSubtle,
                    ),
                )
                if (error != null) {
                    Spacer(Modifier.height(12.dp))
                    ErrorNote(text = error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onEnable(password) },
                enabled = password.isNotEmpty() && !busy,
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmriGo.Primary,
                    contentColor = AmriGo.OnPrimary,
                    disabledContainerColor = AmriGo.Primary.copy(alpha = 0.3f),
                    disabledContentColor = AmriGo.OnPrimary.copy(alpha = 0.6f),
                ),
            ) {
                if (busy) {
                    AmriGoLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = AmriGo.OnPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = "Enable",
                    style = AmriGoType.Label,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
            ) {
                Text(
                    text = "Cancel",
                    style = AmriGoType.Label,
                    color = AmriGo.Primary,
                )
            }
        },
    )
}
