package com.aipos.madogit.ui.navigation

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aipos.madogit.R
import com.aipos.madogit.data.auth.AuthState
import com.aipos.madogit.data.repository.SyncStatus
import com.aipos.madogit.ui.MainViewModel
import com.aipos.madogit.ui.assistant.AssistantScreen
import com.aipos.madogit.ui.auth.AuthScreen
import com.aipos.madogit.ui.dashboard.DashboardScreen
import com.aipos.madogit.ui.notifications.NotificationsScreen
import com.aipos.madogit.ui.onboarding.OnboardingScreen
import com.aipos.madogit.ui.repositories.RepositoriesScreen
import com.aipos.madogit.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

@Composable
fun AppNavigation(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val isFirstLaunch by viewModel.isFirstLaunch.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadCount.collectAsStateWithLifecycle()
    val assistantSummary by viewModel.assistantSummary.collectAsStateWithLifecycle()

    val animationsDisabled = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    var currentDestination by rememberSaveable { mutableStateOf(NavDestination.DASHBOARD) }

    // Onboarding is pinned once started so that signing in on step 1 advances to the completion step
    // instead of immediately swapping the whole flow out for the dashboard.
    var onboardingInProgress by rememberSaveable {
        mutableStateOf(isFirstLaunch && authState !is AuthState.Authenticated)
    }

    // Intercept system back gesture when not on Dashboard: return to Dashboard first before exiting app
    BackHandler(
        enabled = !onboardingInProgress &&
            authState is AuthState.Authenticated &&
            currentDestination != NavDestination.DASHBOARD
    ) {
        currentDestination = NavDestination.DASHBOARD
    }

    // Users who were already signed in (e.g. upgraded installs) never need onboarding again.
    LaunchedEffect(isFirstLaunch, authState, onboardingInProgress) {
        if (isFirstLaunch && authState is AuthState.Authenticated && !onboardingInProgress) {
            viewModel.completeFirstLaunch()
        }
    }

    // Navigation requested from outside the UI (e.g. "View in App" on a system notification).
    val pendingNavigation by viewModel.pendingNavigation.collectAsStateWithLifecycle()
    val isSignedIn = authState is AuthState.Authenticated
    LaunchedEffect(pendingNavigation, isSignedIn, onboardingInProgress) {
        val target = pendingNavigation
        if (target != null && isSignedIn && !onboardingInProgress) {
            currentDestination = target
            viewModel.consumePendingNavigation()
        }
    }

    if (onboardingInProgress) {
        OnboardingScreen(
            viewModel = viewModel,
            onComplete = {
                onboardingInProgress = false
                currentDestination = NavDestination.DASHBOARD
            },
            modifier = modifier
        )
        return
    }

    // If unauthenticated after first launch (e.g. signed out), show AuthScreen directly
    if (authState !is AuthState.Authenticated) {
        AuthScreen(
            viewModel = viewModel,
            onAuthSuccess = {
                currentDestination = NavDestination.DASHBOARD
            },
            modifier = modifier
        )
        return
    }

    // Single app-wide SnackbarHost prevents overlapping snackbars across screens and sync notices.
    val snackbarHostState = remember { SnackbarHostState() }
    val userMessage by viewModel.userMessage.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    var lastShownNoticeTimestamp by rememberSaveable { mutableLongStateOf(0L) }

    LaunchedEffect(userMessage) {
        userMessage?.let {
            viewModel.consumeUserMessage()
            snackbarHostState.showSnackbar(it)
        }
    }
    LaunchedEffect(syncStatus) {
        val success = syncStatus as? SyncStatus.Success ?: return@LaunchedEffect
        val notice = success.notice
        if (!notice.isNullOrBlank() && success.timestamp > lastShownNoticeTimestamp) {
            lastShownNoticeTimestamp = success.timestamp
            snackbarHostState.showSnackbar(notice)
        }
    }

    val showSnackbar: (String, String?, (() -> Unit)?) -> Unit = { message, actionLabel, onAction ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onAction?.invoke()
            }
        }
    }

    val onSelectDestination: (NavDestination) -> Unit = { destination ->
        if (currentDestination != destination) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentDestination = destination
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val usePermanentDrawer = maxWidth >= 1200.dp
        val useNavigationRail = maxWidth >= 600.dp && !usePermanentDrawer

        when {
            usePermanentDrawer -> {
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet(
                            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            windowInsets = WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Vertical + WindowInsetsSides.Start
                            ),
                            modifier = Modifier.width(240.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 16.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                NavDestination.entries.forEach { destination ->
                                    val isSelected = currentDestination == destination
                                    val title = stringResource(destination.titleRes)
                                    val badgeCount = badgeCountFor(
                                        destination,
                                        unreadCount,
                                        assistantSummary.totalActionableItems
                                    )
                                    NavigationDrawerItem(
                                        selected = isSelected,
                                        onClick = { onSelectDestination(destination) },
                                        icon = {
                                            Icon(
                                                imageVector = destination.icon,
                                                contentDescription = null
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        badge = if (badgeCount > 0) {
                                            {
                                                val isAssistant = destination == NavDestination.ASSISTANT
                                                Badge(
                                                    containerColor = if (isAssistant) {
                                                        MaterialTheme.colorScheme.tertiary
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    },
                                                    contentColor = if (isAssistant) {
                                                        MaterialTheme.colorScheme.onTertiary
                                                    } else {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (badgeCount > 99) "99+" else "$badgeCount",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                        colors = NavigationDrawerItemDefaults.colors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier
                                            .padding(vertical = 2.dp)
                                            .testTag("nav_item_${destination.route}")
                                    )
                                }
                            }
                        }
                    }
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.End
                        )
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            ScreenContent(
                                destination = currentDestination,
                                viewModel = viewModel,
                                animationsDisabled = animationsDisabled,
                                onNavigate = { currentDestination = it },
                                onShowSnackbar = showSnackbar
                            )
                        }
                    }
                }
            }

            useNavigationRail -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        windowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.Start
                        ),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            NavDestination.entries.forEach { destination ->
                                val isSelected = currentDestination == destination
                                val title = stringResource(destination.titleRes)
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { onSelectDestination(destination) },
                                    label = {
                                        Text(
                                            text = title,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    icon = {
                                        DestinationIcon(
                                            destination = destination,
                                            title = title,
                                            unreadCount = unreadCount,
                                            actionableCount = assistantSummary.totalActionableItems
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_item_${destination.route}")
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.End
                        )
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            ScreenContent(
                                destination = currentDestination,
                                viewModel = viewModel,
                                animationsDisabled = animationsDisabled,
                                onNavigate = { currentDestination = it },
                                onShowSnackbar = showSnackbar
                            )
                        }
                    }
                }
            }

            else -> {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 3.dp
                        ) {
                            NavDestination.entries.forEach { destination ->
                                val isSelected = currentDestination == destination
                                val title = stringResource(destination.titleRes)
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { onSelectDestination(destination) },
                                    label = {
                                        Text(
                                            text = title,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    icon = {
                                        DestinationIcon(
                                            destination = destination,
                                            title = title,
                                            unreadCount = unreadCount,
                                            actionableCount = assistantSummary.totalActionableItems
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_item_${destination.route}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        ScreenContent(
                            destination = currentDestination,
                            viewModel = viewModel,
                            animationsDisabled = animationsDisabled,
                            onNavigate = { currentDestination = it },
                            onShowSnackbar = showSnackbar
                        )
                    }
                }
            }
        }
    }
}

private fun badgeCountFor(
    destination: NavDestination,
    unreadCount: Int,
    actionableCount: Int
): Int = when (destination) {
    NavDestination.NOTIFICATIONS -> unreadCount
    NavDestination.ASSISTANT -> actionableCount
    else -> 0
}

@Composable
private fun DestinationIcon(
    destination: NavDestination,
    title: String,
    unreadCount: Int,
    actionableCount: Int
) {
    val badgeCount = badgeCountFor(destination, unreadCount, actionableCount)
    if (badgeCount <= 0) {
        Icon(destination.icon, contentDescription = title)
        return
    }
    val isAssistant = destination == NavDestination.ASSISTANT
    BadgedBox(
        badge = {
            Badge(
                containerColor = if (isAssistant) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                contentColor = if (isAssistant) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else "$badgeCount",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        Icon(destination.icon, contentDescription = "$title, $badgeCount new")
    }
}

@Composable
private fun ScreenContent(
    destination: NavDestination,
    viewModel: MainViewModel,
    animationsDisabled: Boolean,
    onNavigate: (NavDestination) -> Unit,
    onShowSnackbar: (String, String?, (() -> Unit)?) -> Unit
) {
    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            if (animationsDisabled) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                val forward = targetState.ordinal > initialState.ordinal
                if (forward) {
                    (slideInHorizontally { width -> width / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> -width / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { width -> -width / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> width / 4 } + fadeOut())
                }
            }
        },
        label = "screen_animated_content"
    ) { target ->
        when (target) {
            NavDestination.DASHBOARD -> DashboardScreen(
                viewModel = viewModel,
                onNavigateToNotifications = { onNavigate(NavDestination.NOTIFICATIONS) },
                onNavigateToRepositories = { onNavigate(NavDestination.REPOSITORIES) },
                onNavigateToAssistant = { onNavigate(NavDestination.ASSISTANT) }
            )
            NavDestination.NOTIFICATIONS -> NotificationsScreen(
                viewModel = viewModel,
                onShowSnackbar = onShowSnackbar
            )
            NavDestination.REPOSITORIES -> RepositoriesScreen(viewModel = viewModel)
            NavDestination.ASSISTANT -> AssistantScreen(
                viewModel = viewModel,
                onShowSnackbar = onShowSnackbar
            )
            NavDestination.SETTINGS -> SettingsScreen(
                viewModel = viewModel,
                onSignOut = { onNavigate(NavDestination.DASHBOARD) },
                onShowSnackbar = onShowSnackbar
            )
        }
    }
}
