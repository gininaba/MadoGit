package com.aipos.madogit.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Source
import androidx.compose.ui.graphics.vector.ImageVector
import com.aipos.madogit.R

enum class NavDestination(
    val route: String,
    @StringRes val titleRes: Int,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Default.Dashboard),
    NOTIFICATIONS("notifications", R.string.nav_notifications, Icons.Default.Notifications),
    REPOSITORIES("repositories", R.string.nav_repositories, Icons.Default.Source),
    ASSISTANT("assistant", R.string.nav_assistant, Icons.Default.AutoAwesome),
    SETTINGS("settings", R.string.nav_settings, Icons.Default.Settings)
}
