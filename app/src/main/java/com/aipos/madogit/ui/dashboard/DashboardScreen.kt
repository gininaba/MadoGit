package com.aipos.madogit.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Source
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.aipos.madogit.R
import com.aipos.madogit.data.auth.AuthState
import com.aipos.madogit.data.database.entities.GitHubNotificationEntity
import com.aipos.madogit.data.database.entities.effectiveTargetUrl
import com.aipos.madogit.data.repository.AssistantSummary
import com.aipos.madogit.data.repository.SyncStatus
import com.aipos.madogit.ui.MainViewModel
import com.aipos.madogit.ui.components.EmptyStateView
import com.aipos.madogit.ui.components.GitHubEventCard
import com.aipos.madogit.ui.components.MadoPullToRefreshBox
import com.aipos.madogit.ui.components.OfflineBanner
import com.aipos.madogit.ui.components.RateLimitGauge
import com.aipos.madogit.ui.components.ResponsiveContentContainer
import com.aipos.madogit.ui.components.SyncButton
import com.aipos.madogit.ui.components.openExternalUrl

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToNotifications: () -> Unit,
    onNavigateToRepositories: () -> Unit,
    onNavigateToAssistant: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToAuth: () -> Unit = {}
) {
    val context = LocalContext.current
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadCount.collectAsStateWithLifecycle()
    val monitoredCount by viewModel.monitoredCount.collectAsStateWithLifecycle()
    val assistantSummary by viewModel.assistantSummary.collectAsStateWithLifecycle()
    // Unfiltered: the Notifications screen filters must not hide activity from the dashboard
    val recentNotifications by viewModel.recentNotifications.collectAsStateWithLifecycle()
    val rateLimitInfo by viewModel.rateLimitInfo.collectAsStateWithLifecycle()
    val rateLimitReset by viewModel.rateLimitReset.collectAsStateWithLifecycle()

    val isSyncing = syncStatus is SyncStatus.Syncing
    val openNotification: (GitHubNotificationEntity) -> Unit = { notification ->
        if (!notification.isRead) {
            viewModel.markNotificationRead(notification.id)
        }
        openExternalUrl(context, notification.effectiveTargetUrl)
    }

    MadoPullToRefreshBox(
        isRefreshing = isSyncing,
        onRefresh = { viewModel.triggerSync() },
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

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useTwoColumnTimeline = maxWidth >= 840.dp
                val syncNowLabel = stringResource(R.string.action_sync_now)

                if (useTwoColumnTimeline) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            AccountCard(
                                authState = authState,
                                monitoredCount = monitoredCount,
                                isSyncing = isSyncing,
                                onSyncClick = { viewModel.triggerSync() },
                                rateLimitInfo = rateLimitInfo,
                                isOffline = isOffline,
                                onManageReposClick = onNavigateToRepositories,
                                onSignInClick = onNavigateToAuth,
                                rateLimitReset = rateLimitReset
                            )
                        }

                        if (assistantSummary.totalActionableItems > 0) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                AssistantBannerCard(
                                    summary = assistantSummary,
                                    onViewAssistantClick = onNavigateToAssistant
                                )
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ActivityMetricsGrid(
                                unreadCount = unreadCount,
                                pendingReviews = assistantSummary.pendingReviewRequests,
                                assignedIssues = assistantSummary.assignedIssues,
                                failedWorkflows = assistantSummary.failedWorkflows,
                                onNavigateToNotifications = onNavigateToNotifications,
                                onNavigateToAssistant = onNavigateToAssistant
                            )
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            TimelineSectionHeader(onNavigateToNotifications = onNavigateToNotifications)
                        }

                        if (recentNotifications.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                EmptyStateView(
                                    icon = Icons.Default.CheckCircle,
                                    title = "You're all caught up!",
                                    description = "No new events or notifications found on your monitored repositories.",
                                    actionButtonLabel = syncNowLabel,
                                    onActionClick = { viewModel.triggerSync() }
                                )
                            }
                        } else {
                            items(recentNotifications, key = { it.id }) { notification ->
                                GitHubEventCard(
                                    notification = notification,
                                    onMarkReadClick = if (!notification.isRead) {
                                        { viewModel.markNotificationRead(notification.id) }
                                    } else null,
                                    onOpenClick = { openNotification(notification) },
                                    testTagPrefix = "timeline_event_card",
                                    modifier = Modifier.animateItem()
                                )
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
                            AccountCard(
                                authState = authState,
                                monitoredCount = monitoredCount,
                                isSyncing = isSyncing,
                                onSyncClick = { viewModel.triggerSync() },
                                rateLimitInfo = rateLimitInfo,
                                isOffline = isOffline,
                                onManageReposClick = onNavigateToRepositories,
                                onSignInClick = onNavigateToAuth,
                                rateLimitReset = rateLimitReset
                            )
                        }

                        if (assistantSummary.totalActionableItems > 0) {
                            item {
                                AssistantBannerCard(
                                    summary = assistantSummary,
                                    onViewAssistantClick = onNavigateToAssistant
                                )
                            }
                        }

                        item {
                            ActivityMetricsGrid(
                                unreadCount = unreadCount,
                                pendingReviews = assistantSummary.pendingReviewRequests,
                                assignedIssues = assistantSummary.assignedIssues,
                                failedWorkflows = assistantSummary.failedWorkflows,
                                onNavigateToNotifications = onNavigateToNotifications,
                                onNavigateToAssistant = onNavigateToAssistant
                            )
                        }

                        item {
                            TimelineSectionHeader(onNavigateToNotifications = onNavigateToNotifications)
                        }

                        if (recentNotifications.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Default.CheckCircle,
                                    title = "You're all caught up!",
                                    description = "No new events or notifications found on your monitored repositories.",
                                    actionButtonLabel = syncNowLabel,
                                    onActionClick = { viewModel.triggerSync() }
                                )
                            }
                        } else {
                            items(recentNotifications, key = { it.id }) { notification ->
                                GitHubEventCard(
                                    notification = notification,
                                    onMarkReadClick = if (!notification.isRead) {
                                        { viewModel.markNotificationRead(notification.id) }
                                    } else null,
                                    onOpenClick = { openNotification(notification) },
                                    testTagPrefix = "timeline_event_card",
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineSectionHeader(onNavigateToNotifications: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Recent Activity Timeline",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
        TextButton(
            onClick = onNavigateToNotifications,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "View All",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun AccountCard(
    authState: AuthState,
    monitoredCount: Int,
    isSyncing: Boolean,
    onSyncClick: () -> Unit,
    rateLimitInfo: Pair<Int, Int>,
    isOffline: Boolean,
    onManageReposClick: () -> Unit,
    onSignInClick: () -> Unit = {},
    rateLimitReset: Long = 0L
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (authState) {
                    is AuthState.Authenticated -> {
                        if (!authState.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = authState.avatarUrl,
                                contentDescription = "User Avatar",
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "User Profile",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(50.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = authState.displayName ?: authState.username,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "@${authState.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Source,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "$monitoredCount repos",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Surface(
                                    color = if (isOffline) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isOffline) {
                                            Icon(
                                                imageVector = Icons.Default.CloudOff,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Offline",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        } else {
                                            Text(
                                                text = "Active",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SyncButton(
                                isSyncing = isSyncing,
                                onSyncClick = onSyncClick
                            )
                            IconButton(onClick = onManageReposClick) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Manage Monitored Repositories",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    else -> {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connect GitHub Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Authenticate to monitor private and public repos",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SyncButton(
                                isSyncing = isSyncing,
                                onSyncClick = onSyncClick
                            )
                            Button(
                                onClick = onSignInClick,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Connect", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            if (authState is AuthState.Authenticated && !isOffline && rateLimitInfo.second > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                RateLimitGauge(
                    remaining = rateLimitInfo.first,
                    limit = rateLimitInfo.second,
                    resetTimestampSeconds = rateLimitReset
                )
            }
        }
    }
}

@Composable
private fun AssistantBannerCard(
    summary: AssistantSummary,
    onViewAssistantClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onViewAssistantClick)
            .testTag("assistant_banner_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "GitHub Assistant Digest",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.totalActionableItems} items require your attention",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.pendingReviewRequests} review requests, ${summary.assignedIssues} issues, ${summary.failedWorkflows} failed runs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private data class DashboardMetric(
    val title: String,
    val count: Int,
    val icon: ImageVector,
    val iconColor: Color,
    val bgColor: Color,
    val onClick: () -> Unit
)

@Composable
private fun ActivityMetricsGrid(
    unreadCount: Int,
    pendingReviews: Int,
    assignedIssues: Int,
    failedWorkflows: Int,
    onNavigateToNotifications: () -> Unit,
    onNavigateToAssistant: () -> Unit
) {
    val metrics = listOf(
        DashboardMetric(
            title = "Unread Alerts",
            count = unreadCount,
            icon = Icons.Default.Notifications,
            iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            bgColor = MaterialTheme.colorScheme.primaryContainer,
            onClick = onNavigateToNotifications
        ),
        DashboardMetric(
            title = "Review Requests",
            count = pendingReviews,
            icon = Icons.Default.PlayArrow,
            iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
            bgColor = MaterialTheme.colorScheme.secondaryContainer,
            onClick = onNavigateToAssistant
        ),
        DashboardMetric(
            title = "Assigned Issues",
            count = assignedIssues,
            icon = Icons.Default.BugReport,
            iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
            bgColor = MaterialTheme.colorScheme.tertiaryContainer,
            onClick = onNavigateToAssistant
        ),
        DashboardMetric(
            title = "Failed CI/CD",
            count = failedWorkflows,
            icon = Icons.Default.Error,
            iconColor = MaterialTheme.colorScheme.onErrorContainer,
            bgColor = MaterialTheme.colorScheme.errorContainer,
            onClick = onNavigateToAssistant
        )
    )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Use 4 columns only when each metric card has >= 180dp so labels never truncate.
        val columns = if (maxWidth >= 760.dp) 4 else 2
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            metrics.chunked(columns).forEach { rowMetrics ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowMetrics.forEach { metric ->
                        MetricCard(
                            metric = metric,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    metric: DashboardMetric,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = metric.onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(metric.bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = metric.icon,
                    contentDescription = null,
                    tint = metric.iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${metric.count}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = metric.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
