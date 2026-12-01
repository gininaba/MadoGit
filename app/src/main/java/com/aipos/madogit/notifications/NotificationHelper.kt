package com.aipos.madogit.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.aipos.madogit.MainActivity
import com.aipos.madogit.R
import com.aipos.madogit.data.database.entities.GitHubNotificationEntity
import com.aipos.madogit.data.database.entities.WORKFLOW_FAILED_STATES
import com.aipos.madogit.data.database.entities.effectiveTargetUrl
import com.aipos.madogit.data.database.entities.isFailedWorkflow
import com.aipos.madogit.data.repository.NotificationPreferences

object NotificationHelper {
    const val CHANNEL_PR = "channel_pull_requests"
    const val CHANNEL_ISSUES = "channel_issues"
    const val CHANNEL_ACTIONS = "channel_actions"
    const val CHANNEL_RELEASES = "channel_releases"
    const val CHANNEL_ACTIVITY = "channel_repo_activity"

    private const val GROUP_GITHUB_NOTIFICATIONS = "group_github_notifications"
    private const val GROUP_SUMMARY_NOTIFICATION_ID = 9001

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val channels = listOf(
                NotificationChannel(
                    CHANNEL_PR,
                    "Pull Requests",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for new PRs, reviews requested, approvals, merges, and changes"
                    enableLights(true)
                    lightColor = Color.GREEN
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_ISSUES,
                    "Issues & Mentions",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for new issues, assignments, mentions, and issue comments"
                    enableLights(true)
                    lightColor = Color.BLUE
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_ACTIONS,
                    "GitHub Actions",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for workflow runs (success, failure, cancellation)"
                    enableLights(true)
                    lightColor = Color.RED
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_RELEASES,
                    "Releases",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when new releases or tags are published"
                    enableLights(true)
                    lightColor = Color.MAGENTA
                },
                NotificationChannel(
                    CHANNEL_ACTIVITY,
                    "Repository Activity",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "New commits, comments, and monitored repo activity"
                }
            )

            channels.forEach { notificationManager.createNotificationChannel(it) }
        }
    }

    fun shouldNotify(item: GitHubNotificationEntity, prefs: NotificationPreferences): Boolean {
        return when (item.category) {
            "PR" -> {
                if (!prefs.prMaster) return false
                when (item.eventType) {
                    "REVIEW_REQUESTED" -> prefs.prReviewRequested
                    "APPROVED" -> prefs.prApproved
                    "CHANGES_REQUESTED" -> prefs.prChangesRequested
                    "MERGED" -> prefs.prMerged
                    "CLOSED" -> prefs.prClosed
                    else -> prefs.prOpened
                }
            }
            "ISSUE" -> {
                if (!prefs.issueMaster) return false
                when (item.eventType) {
                    "ASSIGNED" -> prefs.issueAssigned
                    "MENTION" -> prefs.issueMentioned
                    "COMMENT" -> prefs.issueCommented
                    else -> prefs.issueOpened
                }
            }
            "WORKFLOW" -> {
                if (!prefs.actionMaster) return false
                val action = item.actionState?.uppercase()
                when {
                    action in WORKFLOW_FAILED_STATES -> prefs.actionFailed
                    action == "SUCCESS" -> prefs.actionSucceeded
                    action == "CANCELLED" -> prefs.actionCancelled
                    item.isFailedWorkflow() -> prefs.actionFailed
                    item.title.contains("succeeded", ignoreCase = true) ||
                        item.title.contains("passed", ignoreCase = true) -> prefs.actionSucceeded
                    item.title.contains("cancelled", ignoreCase = true) ||
                        item.title.contains("canceled", ignoreCase = true) -> prefs.actionCancelled
                    else -> prefs.actionFailed
                }
            }
            "RELEASE" -> {
                prefs.releaseMaster && prefs.releasePublished
            }
            else -> {
                if (!prefs.activityMaster) return false
                when {
                    item.eventType == "COMMENT" -> prefs.activityComments
                    // Thread eventTypes come from GitHub's `reason`, so commit threads are recognised by URL.
                    item.eventType == "COMMIT" || item.eventType == "PUSH" ||
                        item.targetUrl.contains("/commit/") -> prefs.activityCommits
                    else -> true
                }
            }
        }
    }

    fun postNotification(
        context: Context,
        notification: GitHubNotificationEntity,
        prefs: NotificationPreferences
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (permission != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        if (!shouldNotify(notification, prefs)) {
            return
        }

        val channelId = when (notification.category) {
            "PR" -> CHANNEL_PR
            "ISSUE" -> CHANNEL_ISSUES
            "WORKFLOW" -> CHANNEL_ACTIONS
            "RELEASE" -> CHANNEL_RELEASES
            else -> CHANNEL_ACTIVITY
        }

        // Tap intent: opens the target GitHub URL in browser or app
        val parsedUri = notification.effectiveTargetUrl.toUri()
        val safeUri = if (parsedUri.scheme?.lowercase() in listOf("https", "http")) {
            parsedUri
        } else {
            "https://github.com/${notification.repoFullName}".toUri()
        }

        val notificationId = notificationIntId(notification.id)
        val viewIntent = Intent(Intent.ACTION_VIEW, safeUri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            viewIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Main app launch intent as alternative action
        val appIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NOTIFICATION_ID, notification.id)
        }
        val appPendingIntent = PendingIntent.getActivity(
            context,
            (notification.id + "_app").hashCode(),
            appIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("[${notification.repoFullName}] ${notification.title}")
            .setContentText(notification.body)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${notification.body}\n\nAuthor: @${notification.author}")
                    .setSummaryText(notification.repoFullName)
            )
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .addAction(
                android.R.drawable.ic_menu_view,
                "Open in GitHub",
                contentPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_info_details,
                "View in App",
                appPendingIntent
            )
            .setGroup(if (prefs.groupingEnabled) GROUP_GITHUB_NOTIFICATIONS else null)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setPriority(
                if (notification.category == "WORKFLOW" || notification.category == "PR" || notification.category == "ISSUE")
                    NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )

        if (!prefs.soundEnabled) {
            builder.setSilent(true)
        }
        if (!prefs.vibrationEnabled) {
            builder.setVibrate(longArrayOf(0))
        }

        try {
            val manager = NotificationManagerCompat.from(context)
            manager.notify(notificationId, builder.build())

            // If grouping enabled, post silent group summary notification so children don't double-alert
            if (prefs.groupingEnabled) {
                val summaryNotification = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setStyle(NotificationCompat.InboxStyle().setSummaryText("GitHub Alerts"))
                    .setGroup(GROUP_GITHUB_NOTIFICATIONS)
                    .setGroupSummary(true)
                    .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                    .setAutoCancel(true)
                    .build()
                manager.notify(GROUP_SUMMARY_NOTIFICATION_ID, summaryNotification)
            }
        } catch (_: SecurityException) {
            // Handled safely if permission is revoked mid-flight
        }
    }

    private fun notificationIntId(id: String): Int {
        val raw = id.hashCode()
        return if (raw == GROUP_SUMMARY_NOTIFICATION_ID) raw + 1 else raw
    }

    fun cancelNotification(context: Context, notificationId: String) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(notificationIntId(notificationId))
        // Drop the group summary once no grouped child remains, otherwise an empty summary lingers.
        try {
            val systemManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val active = systemManager?.activeNotifications
            val hasGroupedChildren = active?.any {
                it.id != GROUP_SUMMARY_NOTIFICATION_ID && it.notification?.group == GROUP_GITHUB_NOTIFICATIONS
            } ?: false
            if (!hasGroupedChildren) manager.cancel(GROUP_SUMMARY_NOTIFICATION_ID)
        } catch (_: Exception) {
            // Defensive against OEM status bar inspection errors
        }
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }

    /**
     * Opens Android System Notification Channel Settings directly for custom sound, vibration,
     * lock screen visibility, and pop-up banners per category.
     */
    fun openChannelSettings(context: Context, channelId: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                return
            }
        } catch (_: Exception) {
            // fallback
        }
        openAppNotificationSettings(context)
    }

    /**
     * Opens Android App Notification Settings for global app alerts control.
     */
    fun openAppNotificationSettings(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                return
            }
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }
}

