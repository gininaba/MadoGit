package com.aipos.madogit.ui.notifications

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aipos.madogit.R
import com.aipos.madogit.data.database.entities.GitHubNotificationEntity
import com.aipos.madogit.data.database.entities.effectiveTargetUrl
import com.aipos.madogit.data.repository.SyncStatus
import com.aipos.madogit.ui.MainViewModel
import com.aipos.madogit.ui.components.EmptyStateView
import com.aipos.madogit.ui.components.GitHubEventCard
import com.aipos.madogit.ui.components.MadoPullToRefreshBox
import com.aipos.madogit.ui.components.MadoScreenHeader
import com.aipos.madogit.ui.components.MadoSearchBar
import com.aipos.madogit.ui.components.MadoSwipeToDismissItem
import com.aipos.madogit.ui.components.OfflineBanner
import com.aipos.madogit.ui.components.ResponsiveContentContainer
import com.aipos.madogit.ui.components.SyncButton
import com.aipos.madogit.ui.components.notificationDayBucket
import com.aipos.madogit.ui.components.openExternalUrl

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotificationsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onShowSnackbar: (message: String, actionLabel: String?, onAction: (() -> Unit)?) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val notifications by viewModel.filteredNotifications.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadCount.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val searchQuery by viewModel.notificationSearchQuery.collectAsStateWithLifecycle()
    val unreadOnly by viewModel.unreadOnlyFilter.collectAsStateWithLifecycle()

    val categories = remember { listOf("ALL", "PR", "ISSUE", "WORKFLOW", "RELEASE", "ACTIVITY") }
    var showClearAllDialog by remember { mutableStateOf(false) }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.dialog_clear_all_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_clear_all_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllDialog = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.clearAllNotifications()
                        onShowSnackbar("All notifications cleared", null, null)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_all),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val groupedNotifications = remember(notifications) {
        val now = System.currentTimeMillis()
        notifications.groupBy { item -> notificationDayBucket(item.timestamp, now) }
    }

    val hasActiveFilter = searchQuery.isNotEmpty() || unreadOnly || !selectedCategory.equals("ALL", ignoreCase = true)

    val onDismissNotification: (GitHubNotificationEntity) -> Unit = { dismissedItem ->
        viewModel.deleteNotification(dismissedItem.id)
        onShowSnackbar("Notification dismissed", "Undo") {
            viewModel.restoreNotification(dismissedItem)
        }
    }

    val isSyncing = syncStatus is SyncStatus.Syncing

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ResponsiveContentContainer(
            maxWidth = 1120.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            OfflineBanner(
                isOffline = isOffline,
                onRetry = { viewModel.triggerSync() }
            )

            Column(modifier = Modifier.fillMaxSize()) {
                MadoScreenHeader(
                    title = stringResource(R.string.header_inbox),
                    subtitle = if (unreadCount > 0) "$unreadCount unread alert${if (unreadCount > 1) "s" else ""}" else "All caught up",
                    subtitleColor = if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    if (unreadCount > 0) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.markAllNotificationsRead()
                                onShowSnackbar("All notifications marked as read", null, null)
                            },
                            modifier = Modifier.testTag("mark_all_read_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = "Mark all as read",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showClearAllDialog = true
                        },
                        modifier = Modifier.testTag("clear_all_notifications_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear all notifications",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    SyncButton(
                        isSyncing = isSyncing,
                        onSyncClick = { viewModel.triggerSync() }
                    )
                }

                MadoSearchBar(
                    query = searchQuery,
                    onQueryChange = { viewModel.setNotificationSearchQuery(it) },
                    placeholder = "Search by title, repository, author...",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Filter Chips Row
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = unreadOnly,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleUnreadOnlyFilter()
                            },
                            label = {
                                Text(
                                    text = "Unread ($unreadCount)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (unreadOnly) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = if (unreadOnly) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary,
                                enabled = true,
                                selected = unreadOnly
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("filter_chip_unread_toggle")
                        )
                    }

                    items(categories) { category ->
                        val isSelected = selectedCategory.equals(category, ignoreCase = true)
                        val label = when (category) {
                            "PR" -> "Pull Requests"
                            "ISSUE" -> "Issues"
                            "WORKFLOW" -> "Actions"
                            "RELEASE" -> "Releases"
                            "ACTIVITY" -> "Activity"
                            else -> "All Events"
                        }

                        val icon: ImageVector? = when (category) {
                            "PR" -> Icons.AutoMirrored.Filled.CallMerge
                            "ISSUE" -> Icons.Default.Adjust
                            "WORKFLOW" -> Icons.Default.PlayCircle
                            "RELEASE" -> Icons.Default.LocalOffer
                            "ACTIVITY" -> Icons.Default.AlternateEmail
                            else -> null
                        }

                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setNotificationCategory(category)
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = if (icon != null) {
                                {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary,
                                enabled = true,
                                selected = isSelected
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("filter_chip_$category")
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useTwoColumns = maxWidth >= 840.dp
                    val syncNowLabel = stringResource(R.string.action_sync_now)

                    MadoPullToRefreshBox(
                        isRefreshing = isSyncing,
                        onRefresh = { viewModel.triggerSync() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (notifications.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Default.NotificationsNone,
                                title = if (hasActiveFilter) "No matching notifications" else "Your inbox is empty",
                                description = if (hasActiveFilter) "Try adjusting your search query or clearing the active filters."
                                else "Pull down to sync or monitor more repositories to receive alerts.",
                                actionButtonLabel = if (hasActiveFilter) "Clear Filters" else syncNowLabel,
                                onActionClick = {
                                    if (hasActiveFilter) {
                                        viewModel.setNotificationSearchQuery("")
                                        viewModel.setUnreadOnlyFilter(false)
                                        viewModel.setNotificationCategory("ALL")
                                    } else {
                                        viewModel.triggerSync()
                                    }
                                }
                            )
                        } else if (useTwoColumns) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                groupedNotifications.forEach { (dateHeader, itemsInGroup) ->
                                    item(
                                        key = "header_$dateHeader",
                                        span = { GridItemSpan(maxLineSpan) }
                                    ) {
                                        DateGroupHeader(dateHeader)
                                    }
                                    items(itemsInGroup, key = { it.id }) { item ->
                                        MadoSwipeToDismissItem(
                                            onDismissToEnd = {
                                                viewModel.markNotificationRead(item.id)
                                                onShowSnackbar("Marked as read", null, null)
                                            },
                                            onDismissToStart = { onDismissNotification(item) },
                                            modifier = Modifier.animateItem()
                                        ) {
                                            GitHubEventCard(
                                                notification = item,
                                                primaryActionLabel = "Open",
                                                onOpenClick = {
                                                    if (!item.isRead) {
                                                        viewModel.markNotificationRead(item.id)
                                                    }
                                                    openExternalUrl(context, item.effectiveTargetUrl)
                                                },
                                                onMarkReadClick = { viewModel.markNotificationRead(item.id) },
                                                onDeleteClick = { onDismissNotification(item) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                groupedNotifications.forEach { (dateHeader, itemsInGroup) ->
                                    stickyHeader(key = "header_$dateHeader") {
                                        DateGroupHeader(dateHeader)
                                    }
                                    items(itemsInGroup, key = { it.id }) { item ->
                                        MadoSwipeToDismissItem(
                                            onDismissToEnd = {
                                                viewModel.markNotificationRead(item.id)
                                                onShowSnackbar("Marked as read", null, null)
                                            },
                                            onDismissToStart = { onDismissNotification(item) },
                                            modifier = Modifier.animateItem()
                                        ) {
                                            GitHubEventCard(
                                                notification = item,
                                                primaryActionLabel = "Open",
                                                onOpenClick = {
                                                    if (!item.isRead) {
                                                        viewModel.markNotificationRead(item.id)
                                                    }
                                                    openExternalUrl(context, item.effectiveTargetUrl)
                                                },
                                                onMarkReadClick = { viewModel.markNotificationRead(item.id) },
                                                onDeleteClick = { onDismissNotification(item) }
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
    }
}

@Composable
private fun DateGroupHeader(dateHeader: String) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = dateHeader.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        )
    }
}
