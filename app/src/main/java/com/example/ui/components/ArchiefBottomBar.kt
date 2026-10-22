package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.navigation.NavDestination

@Composable
fun ArchiefBottomBar(
    currentDestination: NavDestination,
    onNavigate: (NavDestination) -> Unit,
    languageCode: String = "nl"
) {
    val items = listOf(
        NavDestination.HOME,
        NavDestination.DISCOVER,
        NavDestination.AGENDA,
        NavDestination.COMMUNITY,
        NavDestination.PROFILE
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
            thickness = 1.dp
        )
        NavigationBar(
            tonalElevation = 0.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            items.forEach { dest ->
                val isSelected = currentDestination == dest
                val label = when (languageCode) {
                    "en" -> dest.labelEn
                    "de" -> when (dest) {
                        NavDestination.HOME -> "Start"
                        NavDestination.DISCOVER -> "Entdecken"
                        NavDestination.AGENDA -> "Termine"
                        NavDestination.COMMUNITY -> "Forum"
                        NavDestination.PROFILE -> "Profil"
                        else -> dest.labelNl
                    }
                    "fr" -> when (dest) {
                        NavDestination.HOME -> "Accueil"
                        NavDestination.DISCOVER -> "Découvrir"
                        NavDestination.AGENDA -> "Agenda"
                        NavDestination.COMMUNITY -> "Forum"
                        NavDestination.PROFILE -> "Profil"
                        else -> dest.labelNl
                    }
                    "es" -> when (dest) {
                        NavDestination.HOME -> "Inicio"
                        NavDestination.DISCOVER -> "Explorar"
                        NavDestination.AGENDA -> "Eventos"
                        NavDestination.COMMUNITY -> "Foro"
                        NavDestination.PROFILE -> "Perfil"
                        else -> dest.labelNl
                    }
                    else -> dest.labelNl
                }

                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onNavigate(dest) },
                    alwaysShowLabel = true,
                    icon = {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                letterSpacing = (-0.3).sp
                            )
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag(dest.testTag)
                )
            }
        }
    }
}
