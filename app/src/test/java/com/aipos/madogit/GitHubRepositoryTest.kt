package com.aipos.madogit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aipos.madogit.data.auth.TokenManager
import com.aipos.madogit.data.database.AppDatabase
import com.aipos.madogit.data.database.entities.GitHubNotificationEntity
import com.aipos.madogit.data.repository.GitHubRepository
import com.aipos.madogit.data.repository.PreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GitHubRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: GitHubRepository
    private lateinit var tokenManager: TokenManager
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var fakeApi: FakeGitHubApiService
    private lateinit var dispatcher: RecordingDispatcher

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tokenManager = TokenManager(context)
        prefsRepo = PreferencesRepository(context)
        fakeApi = FakeGitHubApiService()
        dispatcher = RecordingDispatcher()
        repository = GitHubRepository(db, tokenManager, prefsRepo, dispatcher, fakeApi)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `parseIsoDate parses UTC format correctly`() {
        val iso = "2026-09-29T12:00:00Z"
        val millis = repository.parseIsoDate(iso)
        assertTrue(millis > 0)
    }

    @Test
    fun `parseIsoDate parses millisecond ISO format correctly`() {
        val iso = "2026-09-29T12:00:00.500Z"
        val millis = repository.parseIsoDate(iso)
        assertTrue(millis > 0)
    }

    @Test
    fun `parseIsoDate parses timezone offset format correctly`() {
        val iso = "2026-09-29T12:00:00+08:00"
        val millis = repository.parseIsoDate(iso)
        assertTrue(millis > 0)
    }

    @Test
    fun `parseIsoDate falls back safely on invalid string`() {
        val before = System.currentTimeMillis()
        val millis = repository.parseIsoDate("invalid-date-string")
        val after = System.currentTimeMillis()
        assertTrue(millis in before..after)
    }

    @Test
    fun `getAssistantSummary computes actionable items and triage breakdown accurately`() = runBlocking {
        val notifDao = db.notificationDao()

        // 1. Review requested PR
        notifDao.insert(
            GitHubNotificationEntity(
                id = "pr_1",
                eventType = "REVIEW_REQUESTED",
                category = "PR",
                repoFullName = "owner/repo",
                title = "PR #1",
                body = "Review needed",
                author = "dev1",
                avatarUrl = null,
                targetUrl = "https://github.com/owner/repo/pull/1",
                timestamp = 1000L,
                isRead = false,
                actionState = "REVIEW_REQUESTED"
            )
        )

        // 2. Assigned issue
        notifDao.insert(
            GitHubNotificationEntity(
                id = "issue_1",
                eventType = "ASSIGNED",
                category = "ISSUE",
                repoFullName = "owner/repo",
                title = "Issue #2",
                body = "You were assigned",
                author = "dev2",
                avatarUrl = null,
                targetUrl = "https://github.com/owner/repo/issues/2",
                timestamp = 2000L,
                isRead = false,
                actionState = "ASSIGNED"
            )
        )

        // 3. Failed CI workflow run
        notifDao.insert(
            GitHubNotificationEntity(
                id = "run_1",
                eventType = "WORKFLOW_FAILED",
                category = "WORKFLOW",
                repoFullName = "owner/repo",
                title = "Build #3",
                body = "Failed",
                author = "owner",
                avatarUrl = null,
                targetUrl = "https://github.com/owner/repo/actions/runs/3",
                timestamp = 3000L,
                isRead = false,
                actionState = "FAILED"
            )
        )

        // 4. Normal unread notification (e.g. general release)
        notifDao.insert(
            GitHubNotificationEntity(
                id = "rel_1",
                eventType = "RELEASE_PUBLISHED",
                category = "RELEASE",
                repoFullName = "owner/repo",
                title = "Release v1.0",
                body = "New release",
                author = "owner",
                avatarUrl = null,
                targetUrl = "https://github.com/owner/repo/releases/1",
                timestamp = 4000L,
                isRead = false,
                actionState = "PUBLISHED"
            )
        )

        val summary = repository.getAssistantSummary()

        assertEquals(1, summary.pendingReviewRequests)
        assertEquals(1, summary.assignedIssues)
        assertEquals(1, summary.failedWorkflows)
        assertEquals(4, summary.unreadNotifications)
        assertEquals(3, summary.totalActionableItems)
        assertEquals(3, summary.topActionableItems.size)
    }

    @Test
    fun `getNotificationsByCategory filters by category properly`() = runBlocking {
        val notifDao = db.notificationDao()
        notifDao.insert(
            GitHubNotificationEntity(
                id = "pr_1",
                eventType = "REVIEW_REQUESTED",
                category = "PR",
                repoFullName = "owner/repo",
                title = "PR",
                body = "",
                author = "dev",
                avatarUrl = null,
                targetUrl = "",
                timestamp = 1000L
            )
        )
        notifDao.insert(
            GitHubNotificationEntity(
                id = "issue_1",
                eventType = "ASSIGNED",
                category = "ISSUE",
                repoFullName = "owner/repo",
                title = "Issue",
                body = "",
                author = "dev",
                avatarUrl = null,
                targetUrl = "",
                timestamp = 2000L
            )
        )

        val prList = repository.getNotificationsByCategory("PR").first()
        assertEquals(1, prList.size)
        assertEquals("PR", prList[0].category)

        val allList = repository.getNotificationsByCategory("ALL").first()
        assertEquals(2, allList.size)
    }

    @Test
    fun `clearCache wipes notifications processed events and logs`() = runBlocking {
        val notifDao = db.notificationDao()
        notifDao.insert(
            GitHubNotificationEntity(
                id = "item_1",
                eventType = "TEST",
                category = "PR",
                repoFullName = "owner/repo",
                title = "Test",
                body = "",
                author = "dev",
                avatarUrl = null,
                targetUrl = "",
                timestamp = 1000L
            )
        )

        assertEquals(1, notifDao.getTotalNotificationCount())
        repository.clearCache()
        assertEquals(0, notifDao.getTotalNotificationCount())
    }

    @Test
    fun `markNotificationAsRead updates notification state to read`() = runBlocking {
        val notifDao = db.notificationDao()
        notifDao.insert(
            GitHubNotificationEntity(
                id = "gh_thread_123",
                eventType = "TEST",
                category = "PR",
                repoFullName = "owner/repo",
                title = "Test PR",
                body = "",
                author = "dev",
                avatarUrl = null,
                targetUrl = "https://github.com/owner/repo/pull/123",
                timestamp = 1000L,
                isRead = false
            )
        )

        assertEquals(false, notifDao.getNotificationById("gh_thread_123")?.isRead)
        repository.markNotificationAsRead("gh_thread_123")
        assertEquals(true, notifDao.getNotificationById("gh_thread_123")?.isRead)
    }

    @Test
    fun `markAllNotificationsAsRead marks all notifications as read`() = runBlocking {
        val notifDao = db.notificationDao()
        notifDao.insert(
            GitHubNotificationEntity(
                id = "gh_thread_1",
                eventType = "TEST",
                category = "PR",
                repoFullName = "owner/repo",
                title = "Test 1",
                body = "",
                author = "dev",
                avatarUrl = null,
                targetUrl = "",
                timestamp = 1000L,
                isRead = false
            )
        )
        notifDao.insert(
            GitHubNotificationEntity(
                id = "gh_thread_2",
                eventType = "TEST",
                category = "ISSUE",
                repoFullName = "owner/repo",
                title = "Test 2",
                body = "",
                author = "dev",
                avatarUrl = null,
                targetUrl = "",
                timestamp = 2000L,
                isRead = false
            )
        )

        assertEquals(2, notifDao.getUnreadNotifications().size)
        repository.markAllNotificationsAsRead()
        assertEquals(0, notifDao.getUnreadNotifications().size)
    }

    @Test
    fun `default theme mode is LIGHT on fresh preferences`() {
        assertEquals(com.aipos.madogit.data.repository.ThemeMode.LIGHT, prefsRepo.themeMode.value)
    }

    @Test
    fun `restoreNotification restores a previously deleted notification entity`() = runBlocking {
        val notifDao = db.notificationDao()
        val notif = GitHubNotificationEntity(
            id = "restore_test_1",
            eventType = "ISSUE_OPENED",
            category = "ISSUE",
            repoFullName = "owner/repo",
            title = "Test restore",
            body = "Will be deleted and restored",
            author = "dev",
            avatarUrl = null,
            targetUrl = "https://github.com/owner/repo/issues/1",
            timestamp = 1000L,
            isRead = false
        )
        notifDao.insert(notif)
        assertEquals(1, notifDao.getAllNotificationsFlow().first().size)

        repository.deleteNotification("restore_test_1")
        assertEquals(0, notifDao.getAllNotificationsFlow().first().size)

        repository.restoreNotification(notif)
        val restored = notifDao.getNotificationById("restore_test_1")
        assertEquals(notif.id, restored?.id)
        assertEquals(notif.title, restored?.title)
    }

    @Test
    fun `updateRateLimit persists remaining limit and reset timestamp`() {
        assertEquals(Pair(5000, 5000), prefsRepo.rateLimitInfo.value)
        assertEquals(0L, prefsRepo.rateLimitReset.value)

        prefsRepo.updateRateLimit(remaining = 4321, limit = 5000, resetEpochSeconds = 1770000000L)

        assertEquals(Pair(4321, 5000), prefsRepo.rateLimitInfo.value)
        assertEquals(1770000000L, prefsRepo.rateLimitReset.value)
    }

    @Test
    fun `resetSyncState resets lastSyncTime rateLimitInfo and rateLimitReset`() {
        prefsRepo.updateLastSyncTime(12345678L)
        prefsRepo.updateRateLimit(100, 5000, 1770000000L)

        assertEquals(12345678L, prefsRepo.lastSyncTimestamp.value)
        assertEquals(Pair(100, 5000), prefsRepo.rateLimitInfo.value)
        assertEquals(1770000000L, prefsRepo.rateLimitReset.value)

        prefsRepo.resetSyncState()

        assertEquals(0L, prefsRepo.lastSyncTimestamp.value)
        assertEquals(Pair(5000, 5000), prefsRepo.rateLimitInfo.value)
        assertEquals(0L, prefsRepo.rateLimitReset.value)
    }

    @Test
    fun `computeAssistantSummary ignores read items and matches database summary`() = runBlocking {
        val unreadPr = GitHubNotificationEntity(
            id = "pr_unread", eventType = "REVIEW_REQUESTED", category = "PR",
            repoFullName = "owner/repo", title = "Review me", body = "", author = "dev",
            avatarUrl = null, targetUrl = "https://github.com/owner/repo/pull/10",
            timestamp = 1000L, isRead = false, actionState = "REVIEW_REQUESTED"
        )
        val readPr = unreadPr.copy(id = "pr_read", isRead = true)
        val startupFailure = GitHubNotificationEntity(
            id = "run_sf", eventType = "WORKFLOW_FAILED", category = "WORKFLOW",
            repoFullName = "owner/repo", title = "CI #9: STARTUP_FAILURE", body = "",
            author = "owner", avatarUrl = null, targetUrl = "https://github.com/owner/repo/actions/runs/9",
            timestamp = 2000L, isRead = false, actionState = "STARTUP_FAILURE"
        )
        db.notificationDao().insert(unreadPr)
        db.notificationDao().insert(readPr)
        db.notificationDao().insert(startupFailure)

        val computed = repository.computeAssistantSummary(listOf(unreadPr, readPr, startupFailure))
        val queried = repository.getAssistantSummary()

        assertEquals(queried, computed)
        assertEquals(1, computed.pendingReviewRequests)
        assertEquals(1, computed.failedWorkflows)
        assertEquals(2, computed.totalActionableItems)
    }

    @Test
    fun `workflow notification filtering distinguishes succeeded threads and startup failures`() {
        val prefs = com.aipos.madogit.data.repository.NotificationPreferences(
            actionMaster = true,
            actionFailed = true,
            actionSucceeded = false,
            actionCancelled = false
        )
        val startupFailure = GitHubNotificationEntity(
            id = "gh_run_9", eventType = "WORKFLOW_FAILED", category = "WORKFLOW",
            repoFullName = "owner/repo", title = "CI #9: STARTUP_FAILURE", body = "",
            author = "owner", avatarUrl = null, targetUrl = "", timestamp = 1L,
            actionState = "STARTUP_FAILURE"
        )
        val succeededThread = GitHubNotificationEntity(
            id = "gh_thread_9", eventType = "SUBSCRIBED", category = "WORKFLOW",
            repoFullName = "owner/repo", title = "CI workflow succeeded on main", body = "",
            author = "owner", avatarUrl = null, targetUrl = "", timestamp = 2L,
            actionState = "UNREAD"
        )

        assertTrue(com.aipos.madogit.notifications.NotificationHelper.shouldNotify(startupFailure, prefs))
        org.junit.Assert.assertFalse(
            com.aipos.madogit.notifications.NotificationHelper.shouldNotify(succeededThread, prefs)
        )
        assertTrue(
            com.aipos.madogit.notifications.NotificationHelper.shouldNotify(
                succeededThread,
                prefs.copy(actionSucceeded = true)
            )
        )
    }

    @Test
    fun `executeGraphQL sends query and returns string body`() = runBlocking {
        fakeApi.graphQLResponseString = """{"data":{"viewer":{"login":"octocat"}}}"""
        val response = repository.executeGraphQL("query { viewer { login } }")
        assertTrue(response?.contains("octocat") == true)
    }

    @Test
    fun `openChannelSettings and openAppNotificationSettings execute safely without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.aipos.madogit.notifications.NotificationHelper.openChannelSettings(
            context,
            com.aipos.madogit.notifications.NotificationHelper.CHANNEL_PR
        )
        com.aipos.madogit.notifications.NotificationHelper.openAppNotificationSettings(context)
    }

    @Test
    fun `updateAllWidgets executes safely without active widgets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.aipos.madogit.widget.MadoGitWidgetProvider.updateAllWidgets(context)
    }

    @Test
    fun `evaluateScopeWarning flags missing classic scopes and allows fine-grained tokens`() {
        org.junit.Assert.assertNull(repository.evaluateScopeWarning(null))
        org.junit.Assert.assertNull(repository.evaluateScopeWarning("repo, notifications, workflow, read:user"))
        val warning = repository.evaluateScopeWarning("read:user")
        org.junit.Assert.assertNotNull(warning)
        assertTrue(warning!!.contains("notifications"))
        assertTrue(warning.contains("repo"))
    }

    @Test
    fun `openNotificationFromSystem clears unreadOnly and search filters so tapped item is visible`() {
        val vm = com.aipos.madogit.ui.MainViewModel(repository, tokenManager, prefsRepo)
        vm.setNotificationCategory("PR")
        vm.setUnreadOnlyFilter(true)
        vm.setNotificationSearchQuery("urgent")

        vm.openNotificationFromSystem("gh_thread_123")

        assertEquals("ALL", vm.selectedCategory.value)
        org.junit.Assert.assertFalse(vm.unreadOnlyFilter.value)
        assertEquals("", vm.notificationSearchQuery.value)
        assertEquals(com.aipos.madogit.ui.navigation.NavDestination.NOTIFICATIONS, vm.pendingNavigation.value)
    }
}



