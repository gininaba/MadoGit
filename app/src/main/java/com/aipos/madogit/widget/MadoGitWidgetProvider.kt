package com.aipos.madogit.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.aipos.madogit.GitHubNotifierApp
import com.aipos.madogit.MainActivity
import com.aipos.madogit.R
import com.aipos.madogit.data.database.AppDatabase
import com.aipos.madogit.data.database.entities.GitHubNotificationEntity
import com.aipos.madogit.data.database.entities.isFailedWorkflow
import com.aipos.madogit.data.database.entities.isPendingReview
import com.aipos.madogit.data.repository.PreferencesRepository
import com.aipos.madogit.ui.navigation.NavDestination
import com.aipos.madogit.worker.WorkManagerScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MadoGitWidgetProvider : AppWidgetProvider() {

    private data class WidgetSnapshot(
        val unreadCount: Int,
        val pendingReviews: Int,
        val failedCi: Int,
        val accountLogin: String?,
        val footerText: String
    )

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appScope = (context.applicationContext as? GitHubNotifierApp)?.applicationScope
        val fallbackScope = if (appScope == null) CoroutineScope(SupervisorJob() + Dispatchers.IO) else null
        val scope = appScope ?: fallbackScope!!

        scope.launch {
            try {
                val snapshot = loadSnapshot(context)
                for (widgetId in appWidgetIds) {
                    updateWidget(context, appWidgetManager, widgetId, snapshot)
                }
            } finally {
                fallbackScope?.cancel()
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SYNC_FROM_WIDGET) {
            showSyncingState(context)
            WorkManagerScheduler.triggerImmediateSync(context)
        }
    }

    private fun showSyncingState(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
        val componentName = ComponentName(context, MadoGitWidgetProvider::class.java)
        val widgetIds = appWidgetManager.getAppWidgetIds(componentName)
        if (widgetIds.isEmpty()) return
        val syncingViews = RemoteViews(context.packageName, R.layout.widget_madogit).apply {
            setTextViewText(R.id.widget_footer, context.getString(R.string.widget_syncing))
        }
        for (widgetId in widgetIds) {
            appWidgetManager.partiallyUpdateAppWidget(widgetId, syncingViews)
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val app = context.applicationContext as? GitHubNotifierApp
        val database = app?.database ?: AppDatabase.getInstance(context)
        val prefs = app?.preferencesRepository ?: PreferencesRepository(context)

        val unreadNotifications: List<GitHubNotificationEntity> = try {
            database.notificationDao().getUnreadNotifications()
        } catch (_: Exception) {
            emptyList()
        }

        val lastSyncTime = prefs.lastSyncTimestamp.value
        val footerText = if (lastSyncTime > 0L) {
            "Updated " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(lastSyncTime))
        } else {
            context.getString(R.string.widget_tap_to_open)
        }

        return WidgetSnapshot(
            unreadCount = unreadNotifications.size,
            pendingReviews = unreadNotifications.count { it.isPendingReview() },
            failedCi = unreadNotifications.count { it.isFailedWorkflow() },
            accountLogin = prefs.cachedAccountLogin,
            footerText = footerText
        )
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        snapshot: WidgetSnapshot
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_madogit).apply {
            setTextViewText(
                R.id.widget_account,
                if (!snapshot.accountLogin.isNullOrBlank()) "@${snapshot.accountLogin}" else ""
            )
            setTextViewText(R.id.widget_unread_count, snapshot.unreadCount.toString())
            setTextViewText(R.id.widget_reviews_count, snapshot.pendingReviews.toString())
            setTextViewText(R.id.widget_ci_count, snapshot.failedCi.toString())
            setTextViewText(R.id.widget_footer, snapshot.footerText)

            // 1. Root card click -> Open Dashboard
            val rootIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAV_DESTINATION, NavDestination.DASHBOARD.name)
            }
            setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    0,
                    rootIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // 2. Unread card click -> Open Notifications (Inbox)
            val unreadIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAV_DESTINATION, NavDestination.NOTIFICATIONS.name)
            }
            setOnClickPendingIntent(
                R.id.widget_metric_unread,
                PendingIntent.getActivity(
                    context,
                    1,
                    unreadIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // 3. Reviews card click -> Open Assistant
            val reviewsIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAV_DESTINATION, NavDestination.ASSISTANT.name)
            }
            setOnClickPendingIntent(
                R.id.widget_metric_reviews,
                PendingIntent.getActivity(
                    context,
                    2,
                    reviewsIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // 4. CI card click -> Open Assistant
            val ciIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_NAV_DESTINATION, NavDestination.ASSISTANT.name)
            }
            setOnClickPendingIntent(
                R.id.widget_metric_ci,
                PendingIntent.getActivity(
                    context,
                    3,
                    ciIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // 5. Sync button click -> Send Broadcast to trigger sync
            val syncIntent = Intent(context, MadoGitWidgetProvider::class.java).apply {
                action = ACTION_SYNC_FROM_WIDGET
            }
            setOnClickPendingIntent(
                R.id.widget_btn_sync,
                PendingIntent.getBroadcast(
                    context,
                    4,
                    syncIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    companion object {
        const val ACTION_SYNC_FROM_WIDGET = "com.aipos.madogit.ACTION_SYNC_FROM_WIDGET"

        /**
         * Dispatches a broadcast or directly triggers update for all active MadoGit widgets.
         */
        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
            val componentName = ComponentName(context, MadoGitWidgetProvider::class.java)
            val widgetIds = appWidgetManager.getAppWidgetIds(componentName)
            if (widgetIds.isNotEmpty()) {
                val intent = Intent(context, MadoGitWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, widgetIds)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
