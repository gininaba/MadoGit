package com.aipos.madogit.ui.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aipos.madogit.BuildConfig
import com.aipos.madogit.R
import com.aipos.madogit.data.auth.AuthState
import com.aipos.madogit.data.database.entities.SyncLogEntity
import com.aipos.madogit.data.repository.NotificationPreferences
import com.aipos.madogit.data.repository.SyncPreferences
import com.aipos.madogit.data.repository.ThemeMode
import com.aipos.madogit.notifications.NotificationHelper
import com.aipos.madogit.ui.MainViewModel
import com.aipos.madogit.ui.components.MadoScreenHeader
import com.aipos.madogit.ui.components.RateLimitGauge
import com.aipos.madogit.ui.components.ResponsiveContentContainer
import com.aipos.madogit.ui.components.formatRelativeTime
import com.aipos.madogit.ui.components.openExternalUrl
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onShowSnackbar: (message: String, actionLabel: String?, onAction: (() -> Unit)?) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val notificationPrefs by viewModel.notificationPrefs.collectAsStateWithLifecycle()
    val syncPrefs by viewModel.syncPrefs.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
    val rateLimitInfo by viewModel.rateLimitInfo.collectAsStateWithLifecycle()
    val rateLimitReset by viewModel.rateLimitReset.collectAsStateWithLifecycle()
    val lastSyncTime by viewModel.lastSyncTimestamp.collectAsStateWithLifecycle()
    val monitoredCount by viewModel.monitoredCount.collectAsStateWithLifecycle()
    val recentSyncLogs by viewModel.recentSyncLogs.collectAsStateWithLifecycle()

    var showDisconnectDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    val formattedLastSync = remember(lastSyncTime) {
        if (lastSyncTime > 0) SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(lastSyncTime))
        else "Never"
    }

    val backgroundEngineLabel = remember(syncPrefs) {
        if (syncPrefs.intervalMinutes <= 0L) {
            "Manual Only"
        } else {
            val intervalText = when (syncPrefs.intervalMinutes) {
                15L -> "15m"
                30L -> "30m"
                60L -> "1h"
                120L -> "2h"
                360L -> "6h"
                else -> "${syncPrefs.intervalMinutes}m"
            }
            val networkText = if (syncPrefs.wifiOnly) "Wi-Fi" else "Any Net"
            "WorkManager ($intervalText • $networkText)"
        }
    }

    if (showDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.dialog_disconnect_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_disconnect_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisconnectDialog = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.disconnect()
                        onSignOut()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_disconnect),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.dialog_clear_cache_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_clear_cache_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.clearCache()
                        onShowSnackbar("Local cache & logs cleared", null, null)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_cache),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val accountSection: @Composable () -> Unit = {
        AccountSettingsCard(
            authState = authState,
            onRequestDisconnect = { showDisconnectDialog = true },
            onSignIn = onSignOut
        )
    }

    val appearanceSection: @Composable () -> Unit = {
        AppearanceSettingsCard(
            themeMode = themeMode,
            dynamicColor = dynamicColor,
            onSelectThemeMode = { viewModel.setThemeMode(it) },
            onToggleDynamicColor = { viewModel.setDynamicColor(it) }
        )
    }

    val notificationSection: @Composable () -> Unit = {
        NotificationSettingsCard(
            notificationPrefs = notificationPrefs,
            onUpdatePrefs = { viewModel.updateNotificationPreferences(it) },
            onOpenChannel = { channelId -> NotificationHelper.openChannelSettings(context, channelId) },
            onOpenAppSettings = { NotificationHelper.openAppNotificationSettings(context) },
            onSendTestNotification = {
                viewModel.sendTestNotification()
                onShowSnackbar("Test notification dispatched!", null, null)
            }
        )
    }

    val syncSection: @Composable () -> Unit = {
        BackgroundSyncSettingsCard(
            syncPrefs = syncPrefs,
            onUpdateSyncPrefs = { viewModel.updateSyncPreferences(it, context) }
        )
    }

    val diagnosticsSection: @Composable () -> Unit = {
        DiagnosticsSettingsCard(
            rateLimitInfo = rateLimitInfo,
            rateLimitReset = rateLimitReset,
            monitoredCount = monitoredCount,
            formattedLastSync = formattedLastSync,
            backgroundEngineLabel = backgroundEngineLabel,
            recentSyncLogs = recentSyncLogs,
            onRequestClearCache = { showClearCacheDialog = true }
        )
    }

    val aboutSection: @Composable () -> Unit = {
        AboutSettingsCard(onOpenUrl = { url -> openExternalUrl(context, url) })
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ResponsiveContentContainer(
            maxWidth = 1120.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                MadoScreenHeader(title = stringResource(R.string.header_settings))

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useTwoColumns = maxWidth >= 840.dp

                    if (useTwoColumns) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    accountSection()
                                    appearanceSection()
                                    syncSection()
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    notificationSection()
                                    diagnosticsSection()
                                    aboutSection()
                                }
                            }
                            SettingsFooter()
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item { accountSection() }
                            item { appearanceSection() }
                            item { notificationSection() }
                            item { syncSection() }
                            item { diagnosticsSection() }
                            item { aboutSection() }
                            item { SettingsFooter() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountSettingsCard(
    authState: AuthState,
    onRequestDisconnect: () -> Unit,
    onSignIn: () -> Unit
) {
    SettingsSectionCard(
        title = stringResource(R.string.settings_section_account),
        icon = Icons.Default.Security
    ) {
        when (val state = authState) {
            is AuthState.Authenticated -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.displayName ?: state.username,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${state.username}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = onRequestDisconnect,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_disconnect),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No GitHub account connected.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = onSignIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("connect_account_button")
                    ) {
                        Text("Connect Account", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettingsCard(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    SettingsSectionCard(
        title = stringResource(R.string.settings_section_appearance),
        icon = Icons.Default.Palette
    ) {
        Text(
            text = "Customize the theme mode and wallpaper-driven dynamic coloring.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        val modes = listOf(
            Pair(ThemeMode.LIGHT, "Light Mode"),
            Pair(ThemeMode.DARK, "Dark Mode"),
            Pair(ThemeMode.SYSTEM, "System Default")
        )

        Column(modifier = Modifier.selectableGroup()) {
            modes.forEach { (mode, label) ->
                val isSelected = themeMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = isSelected,
                            onClick = { onSelectThemeMode(mode) },
                            role = Role.RadioButton
                        )
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary,
                            unselectedColor = MaterialTheme.colorScheme.outline
                        )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

            CategoryMasterToggle(
                title = "Material You Dynamic Color",
                subtitle = "Extract dynamic Monet palette from your device wallpaper",
                enabled = dynamicColor,
                onToggle = onToggleDynamicColor
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 12.dp))

        PalettePreviewRow()
    }
}

@Composable
private fun NotificationSettingsCard(
    notificationPrefs: NotificationPreferences,
    onUpdatePrefs: (NotificationPreferences) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenAppSettings: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    SettingsSectionCard(
        title = stringResource(R.string.settings_section_notifications),
        icon = Icons.Default.Notifications
    ) {
        Text(
            text = "Customize which GitHub events generate system push notifications on your device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        CategoryMasterToggle(
            title = "Pull Requests",
            enabled = notificationPrefs.prMaster,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(prMaster = it)) }
        )
        if (notificationPrefs.prMaster) {
            Column(modifier = Modifier.padding(start = 16.dp, top = 4.dp)) {
                SubOptionCheckbox("PR opened", notificationPrefs.prOpened) {
                    onUpdatePrefs(notificationPrefs.copy(prOpened = it))
                }
                SubOptionCheckbox("Review requested from you", notificationPrefs.prReviewRequested) {
                    onUpdatePrefs(notificationPrefs.copy(prReviewRequested = it))
                }
                SubOptionCheckbox("Review approved", notificationPrefs.prApproved) {
                    onUpdatePrefs(notificationPrefs.copy(prApproved = it))
                }
                SubOptionCheckbox("Changes requested", notificationPrefs.prChangesRequested) {
                    onUpdatePrefs(notificationPrefs.copy(prChangesRequested = it))
                }
                SubOptionCheckbox("PR merged", notificationPrefs.prMerged) {
                    onUpdatePrefs(notificationPrefs.copy(prMerged = it))
                }
                SubOptionCheckbox("PR closed without merge", notificationPrefs.prClosed) {
                    onUpdatePrefs(notificationPrefs.copy(prClosed = it))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

        CategoryMasterToggle(
            title = "Issues & Discussions",
            enabled = notificationPrefs.issueMaster,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(issueMaster = it)) }
        )
        if (notificationPrefs.issueMaster) {
            Column(modifier = Modifier.padding(start = 16.dp, top = 4.dp)) {
                SubOptionCheckbox("New issue opened", notificationPrefs.issueOpened) {
                    onUpdatePrefs(notificationPrefs.copy(issueOpened = it))
                }
                SubOptionCheckbox("Assigned to me", notificationPrefs.issueAssigned) {
                    onUpdatePrefs(notificationPrefs.copy(issueAssigned = it))
                }
                SubOptionCheckbox("Mentioned in issue/comment", notificationPrefs.issueMentioned) {
                    onUpdatePrefs(notificationPrefs.copy(issueMentioned = it))
                }
                SubOptionCheckbox("New comments on threads", notificationPrefs.issueCommented) {
                    onUpdatePrefs(notificationPrefs.copy(issueCommented = it))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

        CategoryMasterToggle(
            title = "GitHub Actions (CI/CD)",
            enabled = notificationPrefs.actionMaster,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(actionMaster = it)) }
        )
        if (notificationPrefs.actionMaster) {
            Column(modifier = Modifier.padding(start = 16.dp, top = 4.dp)) {
                SubOptionCheckbox("Workflow failed (critical)", notificationPrefs.actionFailed) {
                    onUpdatePrefs(notificationPrefs.copy(actionFailed = it))
                }
                SubOptionCheckbox("Workflow succeeded", notificationPrefs.actionSucceeded) {
                    onUpdatePrefs(notificationPrefs.copy(actionSucceeded = it))
                }
                SubOptionCheckbox("Workflow cancelled", notificationPrefs.actionCancelled) {
                    onUpdatePrefs(notificationPrefs.copy(actionCancelled = it))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

        CategoryMasterToggle(
            title = "Releases published",
            enabled = notificationPrefs.releaseMaster,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(releaseMaster = it)) }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

        CategoryMasterToggle(
            title = "Repository Activity",
            enabled = notificationPrefs.activityMaster,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(activityMaster = it)) }
        )
        if (notificationPrefs.activityMaster) {
            Column(modifier = Modifier.padding(start = 16.dp, top = 4.dp)) {
                SubOptionCheckbox("Commits pushed", notificationPrefs.activityCommits) {
                    onUpdatePrefs(notificationPrefs.copy(activityCommits = it))
                }
                SubOptionCheckbox("Commit comments", notificationPrefs.activityComments) {
                    onUpdatePrefs(notificationPrefs.copy(activityComments = it))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

        CategoryMasterToggle(
            title = "Sound enabled",
            enabled = notificationPrefs.soundEnabled,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(soundEnabled = it)) }
        )
        CategoryMasterToggle(
            title = "Vibration enabled",
            enabled = notificationPrefs.vibrationEnabled,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(vibrationEnabled = it)) }
        )
        CategoryMasterToggle(
            title = "Group notifications",
            enabled = notificationPrefs.groupingEnabled,
            onToggle = { onUpdatePrefs(notificationPrefs.copy(groupingEnabled = it)) }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 12.dp))

        Text(
            text = "Customize Sounds, Vibrations & Banners per Category",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Configure distinct alert tones, vibrations, and lock-screen priorities directly in Android system settings:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        val channels = listOf(
            Pair("Pull Requests", NotificationHelper.CHANNEL_PR),
            Pair("Issues & Mentions", NotificationHelper.CHANNEL_ISSUES),
            Pair("GitHub Actions", NotificationHelper.CHANNEL_ACTIONS),
            Pair("Releases", NotificationHelper.CHANNEL_RELEASES),
            Pair("Repo Activity", NotificationHelper.CHANNEL_ACTIVITY)
        )

        channels.chunked(2).forEach { rowChannels ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowChannels.forEach { (name, channelId) ->
                    OutlinedButton(
                        onClick = { onOpenChannel(channelId) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (rowChannels.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = onOpenAppSettings,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("system_notification_settings_button")
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "All System Notification Settings",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onSendTestNotification,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.primary
            ),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("send_test_notification_button")
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Send Test Notification",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun BackgroundSyncSettingsCard(
    syncPrefs: SyncPreferences,
    onUpdateSyncPrefs: (SyncPreferences) -> Unit
) {
    SettingsSectionCard(
        title = stringResource(R.string.settings_section_sync),
        icon = Icons.Default.Schedule
    ) {
        Text(
            text = "Android WorkManager periodically queries GitHub in the background according to battery and network conditions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Sync Frequency",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(8.dp))

        val intervals = listOf(
            Pair(15L, "15 min (Recommended)"),
            Pair(30L, "30 min"),
            Pair(60L, "1 hour"),
            Pair(120L, "2 hours"),
            Pair(360L, "6 hours"),
            Pair(0L, "Manual Only")
        )

        Column(modifier = Modifier.selectableGroup()) {
            intervals.forEach { (minutes, label) ->
                val isSelected = syncPrefs.intervalMinutes == minutes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onUpdateSyncPrefs(syncPrefs.copy(intervalMinutes = minutes)) }
                        )
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary,
                            unselectedColor = MaterialTheme.colorScheme.outline
                        )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

        CategoryMasterToggle(
            title = "Sync on Wi-Fi Only",
            enabled = syncPrefs.wifiOnly,
            onToggle = { onUpdateSyncPrefs(syncPrefs.copy(wifiOnly = it)) }
        )
        CategoryMasterToggle(
            title = "Auto-monitor newly discovered repos",
            enabled = syncPrefs.monitorAllByDefault,
            onToggle = { onUpdateSyncPrefs(syncPrefs.copy(monitorAllByDefault = it)) }
        )
    }
}

@Composable
private fun DiagnosticsSettingsCard(
    rateLimitInfo: Pair<Int, Int>,
    rateLimitReset: Long,
    monitoredCount: Int,
    formattedLastSync: String,
    backgroundEngineLabel: String,
    recentSyncLogs: List<SyncLogEntity>,
    onRequestClearCache: () -> Unit
) {
    SettingsSectionCard(
        title = stringResource(R.string.settings_section_diagnostics),
        icon = Icons.Default.BugReport
    ) {
        RateLimitGauge(
            remaining = rateLimitInfo.first,
            limit = rateLimitInfo.second,
            resetTimestampSeconds = rateLimitReset,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(bottom = 10.dp))

        DiagnosticItem("API Rate Limit Remaining", "${rateLimitInfo.first} / ${rateLimitInfo.second}")
        if (rateLimitReset > 0L) {
            val resetFormatted = remember(rateLimitReset) {
                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(rateLimitReset * 1000))
            }
            DiagnosticItem("API Quota Resets At", resetFormatted)
        }
        DiagnosticItem("Monitored Repositories", "$monitoredCount repos")
        DiagnosticItem("Last Synchronized", formattedLastSync)
        DiagnosticItem("Background Engine", backgroundEngineLabel)

        if (recentSyncLogs.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))
            Text(
                text = "Recent Sync Activity",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            recentSyncLogs.take(5).forEach { log ->
                val isSuccess = log.status.equals("SUCCESS", ignoreCase = true)
                val detailText = if (isSuccess) {
                    if (log.newNotificationsCount > 0) "+${log.newNotificationsCount} new" else "Up to date"
                } else {
                    log.errorMessage?.take(36) ?: "Failed"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${if (isSuccess) "OK" else "ERR"} • $detailText",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSuccess) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatRelativeTime(log.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onRequestClearCache,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.error
            ),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("clear_cache_button")
        ) {
            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Clear Local Cache & Event History", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AboutSettingsCard(onOpenUrl: (String) -> Unit) {
    SettingsSectionCard(
        title = stringResource(R.string.settings_section_about),
        icon = Icons.Default.Info
    ) {
        Text(
            text = "MadoGit v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Mado (窓 = window) — A minimal window into your GitHub activity. Built with Jetpack Compose Material You, Room persistence, and Android WorkManager.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { onOpenUrl("https://github.com/gininaba") }
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Developed by gininaba",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "github.com/gininaba",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { onOpenUrl("https://github.com/gininaba/MadoGit") }
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Source Code & Feedback",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "github.com/gininaba/MadoGit",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "Experimental",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "Apache 2.0 License",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "MadoGit • Developed by gininaba",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}
