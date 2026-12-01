package com.aipos.madogit.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aipos.madogit.R
import com.aipos.madogit.data.database.entities.GitHubNotificationEntity
import com.aipos.madogit.data.database.entities.effectiveTargetUrl
import com.aipos.madogit.data.database.entities.isAssignedIssue
import com.aipos.madogit.data.database.entities.isFailedWorkflow
import com.aipos.madogit.data.database.entities.isPendingReview
import com.aipos.madogit.data.repository.AssistantSummary
import com.aipos.madogit.data.repository.SyncStatus
import com.aipos.madogit.ui.MainViewModel
import com.aipos.madogit.ui.components.EmptyStateView
import com.aipos.madogit.ui.components.GitHubEventCard
import com.aipos.madogit.ui.components.MadoPullToRefreshBox
import com.aipos.madogit.ui.components.MadoScreenHeader
import com.aipos.madogit.ui.components.MadoSwipeToDismissItem
import com.aipos.madogit.ui.components.OfflineBanner
import com.aipos.madogit.ui.components.ResponsiveContentContainer
import com.aipos.madogit.ui.components.SyncButton
import com.aipos.madogit.ui.components.openExternalUrl

@Composable
fun AssistantScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onShowSnackbar: (message: String, actionLabel: String?, onAction: (() -> Unit)?) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val summary by viewModel.assistantSummary.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    var selectedTriageTab by rememberSaveable { mutableIntStateOf(0) }

    val filteredItems = remember(summary.topActionableItems, selectedTriageTab) {
        when (selectedTriageTab) {
            1 -> summary.topActionableItems.filter { it.isPendingReview() }
            2 -> summary.topActionableItems.filter { it.isAssignedIssue() }
            3 -> summary.topActionableItems.filter { it.isFailedWorkflow() }
            else -> summary.topActionableItems
        }
    }

    val isSyncing = syncStatus is SyncStatus.Syncing
    val openAndMarkRead: (GitHubNotificationEntity) -> Unit = { item ->
        if (!item.isRead) {
            viewModel.markNotificationRead(item.id)
        }
        openExternalUrl(context, item.effectiveTargetUrl)
    }
    val onDismissItem: (GitHubNotificationEntity) -> Unit = { dismissedItem ->
        viewModel.deleteNotification(dismissedItem.id)
        onShowSnackbar("Action item dismissed", "Undo") {
            viewModel.restoreNotification(dismissedItem)
        }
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
            OfflineBanner(
                isOffline = isOffline,
                onRetry = { viewModel.triggerSync() }
            )

            Column(modifier = Modifier.fillMaxSize()) {
                MadoScreenHeader(
                    title = stringResource(R.string.header_assistant),
                    subtitle = "Smart triage & pending action items"
                ) {
                    SyncButton(
                        isSyncing = isSyncing,
                        onSyncClick = { viewModel.triggerSync() }
                    )
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useTwoColumns = maxWidth >= 840.dp

                    MadoPullToRefreshBox(
                        isRefreshing = isSyncing,
                        onRefresh = { viewModel.triggerSync() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (useTwoColumns) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    AssistantSummaryCard(summary = summary)
                                }

                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    TriageFilterChipsRow(
                                        summary = summary,
                                        selectedTab = selectedTriageTab,
                                        onSelectTab = { tab ->
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedTriageTab = tab
                                        }
                                    )
                                }

                                if (filteredItems.isEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        AssistantEmptyState(
                                            totalActionable = summary.totalActionableItems,
                                            onSync = { viewModel.triggerSync() }
                                        )
                                    }
                                } else {
                                    items(filteredItems, key = { it.id }) { item ->
                                        MadoSwipeToDismissItem(
                                            onDismissToEnd = {
                                                viewModel.markNotificationRead(item.id)
                                                onShowSnackbar("Marked as read", null, null)
                                            },
                                            onDismissToStart = { onDismissItem(item) },
                                            modifier = Modifier.animateItem()
                                        ) {
                                            GitHubEventCard(
                                                notification = item,
                                                primaryActionLabel = "Action on GitHub",
                                                onOpenClick = { openAndMarkRead(item) },
                                                onMarkReadClick = { viewModel.markNotificationRead(item.id) },
                                                onDeleteClick = { onDismissItem(item) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item {
                                    AssistantSummaryCard(summary = summary)
                                }

                                item {
                                    TriageFilterChipsRow(
                                        summary = summary,
                                        selectedTab = selectedTriageTab,
                                        onSelectTab = { tab ->
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedTriageTab = tab
                                        }
                                    )
                                }

                                if (filteredItems.isEmpty()) {
                                    item {
                                        AssistantEmptyState(
                                            totalActionable = summary.totalActionableItems,
                                            onSync = { viewModel.triggerSync() }
                                        )
                                    }
                                } else {
                                    items(filteredItems, key = { it.id }) { item ->
                                        MadoSwipeToDismissItem(
                                            onDismissToEnd = {
                                                viewModel.markNotificationRead(item.id)
                                                onShowSnackbar("Marked as read", null, null)
                                            },
                                            onDismissToStart = { onDismissItem(item) },
                                            modifier = Modifier.animateItem()
                                        ) {
                                            GitHubEventCard(
                                                notification = item,
                                                primaryActionLabel = "Action on GitHub",
                                                onOpenClick = { openAndMarkRead(item) },
                                                onMarkReadClick = { viewModel.markNotificationRead(item.id) },
                                                onDeleteClick = { onDismissItem(item) }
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
private fun AssistantSummaryCard(summary: AssistantSummary) {
    val hasItems = summary.totalActionableItems > 0
    val containerColor = if (hasItems) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val contentColor = if (hasItems) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
    val borderColor = if (hasItems) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("assistant_summary_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = if (hasItems)
                    "You have ${summary.totalActionableItems} items that may need your attention."
                else
                    "Inbox Zero! 0 urgent items requiring developer attention.",
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            AssistantBreakdownRow(
                icon = Icons.Default.PlayArrow,
                text = "${summary.pendingReviewRequests} pull requests waiting for your review",
                iconColor = contentColor,
                textColor = contentColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            AssistantBreakdownRow(
                icon = Icons.Default.BugReport,
                text = "${summary.assignedIssues} issues assigned to you",
                iconColor = contentColor,
                textColor = contentColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            AssistantBreakdownRow(
                icon = Icons.Default.ErrorOutline,
                text = "${summary.failedWorkflows} failed GitHub Actions workflows",
                iconColor = MaterialTheme.colorScheme.error,
                textColor = contentColor
            )
        }
    }
}

@Composable
private fun TriageFilterChipsRow(
    summary: AssistantSummary,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val filters = listOf(
        Pair("All (${summary.totalActionableItems})", 0),
        Pair("Reviews (${summary.pendingReviewRequests})", 1),
        Pair("Issues (${summary.assignedIssues})", 2),
        Pair("CI Runs (${summary.failedWorkflows})", 3)
    )

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(count = filters.size, key = { filters[it].second }) { index ->
            val (title, tabIndex) = filters[index]
            val isSelected = selectedTab == tabIndex
            FilterChip(
                selected = isSelected,
                onClick = { onSelectTab(tabIndex) },
                label = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                shape = MaterialTheme.shapes.small
            )
        }
    }
}

@Composable
private fun AssistantEmptyState(
    totalActionable: Int,
    onSync: () -> Unit
) {
    EmptyStateView(
        icon = Icons.Default.CheckCircle,
        title = if (totalActionable == 0) "Inbox Zero Achieved!" else "No Items In This Filter",
        description = if (totalActionable == 0)
            "Everything on your monitored repositories is up-to-date, reviewed, and passing CI."
        else "No items found under this triage category.",
        actionButtonLabel = "Sync Latest",
        onActionClick = onSync
    )
}

@Composable
private fun AssistantBreakdownRow(
    icon: ImageVector,
    text: String,
    iconColor: Color,
    textColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor
        )
    }
}
