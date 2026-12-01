package com.aipos.madogit.data.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "monitored_repos",
    indices = [
        Index("isMonitored"),
        Index("lastSyncedAt")
    ]
)
data class MonitoredRepoEntity(
    @PrimaryKey val id: Long,
    val fullName: String,
    val name: String,
    val owner: String,
    val isPrivate: Boolean,
    val description: String?,
    val stargazersCount: Int,
    val forksCount: Int = 0,
    val defaultBranch: String,
    val htmlUrl: String,
    val isMonitored: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val language: String? = null
)

@Entity(
    tableName = "notifications",
    indices = [
        Index("timestamp"),
        Index("category"),
        Index("isRead"),
        Index("targetUrl")
    ]
)
data class GitHubNotificationEntity(
    @PrimaryKey val id: String,
    val eventType: String,
    val category: String,
    val repoFullName: String,
    val title: String,
    val body: String,
    val author: String,
    val avatarUrl: String?,
    val targetUrl: String,
    val timestamp: Long,
    val isRead: Boolean = false,
    val isNotified: Boolean = false,
    val actionState: String? = null
)

val WORKFLOW_FAILED_STATES = setOf("FAILURE", "FAILED", "TIMED_OUT", "STARTUP_FAILURE", "ERROR")

val GitHubNotificationEntity.effectiveTargetUrl: String
    get() = if (targetUrl.isNotBlank()) targetUrl else "https://github.com/$repoFullName"

fun GitHubNotificationEntity.isFailedWorkflow(): Boolean {
    val action = actionState?.uppercase()
    return category == "WORKFLOW" && (
        eventType == "WORKFLOW_FAILED" ||
            action in WORKFLOW_FAILED_STATES ||
            (id.startsWith("gh_thread_") && title.contains("failed", ignoreCase = true))
    )
}

fun GitHubNotificationEntity.isPendingReview(): Boolean {
    return category == "PR" && (actionState == "REVIEW_REQUESTED" || eventType.contains("REVIEW"))
}

fun GitHubNotificationEntity.isAssignedIssue(): Boolean {
    return category == "ISSUE" && (eventType == "ASSIGNED" || actionState == "ASSIGNED")
}

@Entity(
    tableName = "processed_events",
    indices = [
        Index("repoFullName")
    ]
)
data class ProcessedEventEntity(
    @PrimaryKey val eventId: String,
    val eventType: String,
    val repoFullName: String,
    val processedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sync_logs",
    indices = [
        Index("timestamp")
    ]
)
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String,
    val itemsFound: Int,
    val newNotificationsCount: Int,
    val errorMessage: String? = null
)

