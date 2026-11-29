package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.util.AppStrings

enum class NavDestination(
    val route: String,
    val labelNl: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        route = "home",
        labelNl = "Voorpagina",
        labelEn = "Frontpage",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "tab_home"
    ),
    DISCOVER(
        route = "discover",
        labelNl = "Ontdekken",
        labelEn = "Discover",
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "tab_discover"
    ),
    AGENDA(
        route = "agenda",
        labelNl = "Agenda",
        labelEn = "Events",
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "tab_agenda"
    ),
    COMMUNITY(
        route = "community",
        labelNl = "Community",
        labelEn = "Community",
        selectedIcon = Icons.Filled.Forum,
        unselectedIcon = Icons.Outlined.Forum,
        testTag = "tab_community"
    ),
    PROFILE(
        route = "profile",
        labelNl = "Profiel",
        labelEn = "Profile",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "tab_profile"
    ),
    ASSISTANT(
        route = "assistant",
        labelNl = "Archief-Assistent",
        labelEn = "Assistant",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Filled.AutoAwesome,
        testTag = "tab_assistant"
    );

    fun localizedLabel(languageCode: String): String {
        val strings = AppStrings.get(languageCode)
        return when (this) {
            HOME -> strings.navHome
            DISCOVER -> strings.navDiscover
            AGENDA -> strings.navAgenda
            COMMUNITY -> strings.navCommunity
            PROFILE -> strings.navProfile
            ASSISTANT -> strings.navAssistant
        }
    }
}
