/*
 * Copyright (C) 2025 LooKeR & Contributors
 * Copyright (C) 2026 H7Night <h7night@gmail.com>
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.h7night.tore.ui.feature.settings.navigation

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import com.h7night.tore.ui.feature.settings.PermissionsScreen
import com.h7night.tore.ui.feature.settings.Settings
import com.h7night.tore.ui.navigation.tabEnter
import com.h7night.tore.ui.navigation.tabExit
import com.h7night.tore.ui.navigation.tabPopEnter
import com.h7night.tore.ui.navigation.tabPopExit
import kotlinx.serialization.Serializable

@Serializable
object SettingsRoute

@Serializable
object PermissionsRoute

fun NavController.navigateToSettings(navOptions: NavOptions? = null) {
    navigate(SettingsRoute, navOptions)
}

fun NavGraphBuilder.settings(
    onTagManagementClick: () -> Unit,
    onBackupClick: () -> Unit,
    onPermissionsClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    composable<SettingsRoute>(
        enterTransition = { tabEnter() },
        exitTransition = { tabExit() },
        popEnterTransition = { tabPopEnter() },
        popExitTransition = { tabPopExit() },
        deepLinks = listOf(navDeepLink { uriPattern = "kenko://settings" }),
    ) {
        Settings(
            onTagManagementClick = onTagManagementClick,
            onBackupClick = onBackupClick,
            onPermissionsClick = onPermissionsClick,
            onAboutClick = onAboutClick,
            viewModel = hiltViewModel(),
        )
    }
}

fun NavGraphBuilder.permissions(onBackPress: () -> Unit, onBackupClick: () -> Unit) {
    composable<PermissionsRoute> { PermissionsScreen(onBackPress, onBackupClick) }
}
