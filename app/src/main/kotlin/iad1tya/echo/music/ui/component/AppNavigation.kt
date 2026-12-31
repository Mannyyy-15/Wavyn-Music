package iad1tya.echo.music.ui.component

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import iad1tya.echo.music.multiplatform.PlatformMode
import iad1tya.echo.music.multiplatform.rememberPlatformCapabilities
import iad1tya.echo.music.ui.icons.BitChordIcons
import iad1tya.echo.music.ui.screens.Screens

@Composable
fun AppNavigationBar(
    navigationItems: List<Screens>,
    slimNav: Boolean,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
    isSelected: (Screens) -> Boolean,
    onItemClick: (Screens, Boolean) -> Unit,
    onItemLongClick: ((Screens) -> Unit)? = null,
) {
    val platform = rememberPlatformCapabilities()
    val isTv = platform.mode == PlatformMode.TV
    val isWatch = platform.mode == PlatformMode.WATCH
    val iconSize = when {
        isTv -> 28.dp
        isWatch -> 20.dp
        else -> 24.dp
    }
    // TV remote/D-pad benefits from larger targets; phones keep existing M3 defaults.
    val itemMinHeight = when {
        isTv -> 64.dp
        isWatch -> 40.dp
        else -> 0.dp
    }
    val showLabels = when {
        isWatch -> false
        else -> !slimNav
    }

    NavigationBar(
        modifier = modifier,
        containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (pureBlack) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        navigationItems.forEach { screen ->
            val selected = isSelected(screen)
            NavigationBarItem(
                selected = selected,
                onClick = { onItemClick(screen, selected) },
                modifier = if (itemMinHeight > 0.dp) Modifier.heightIn(min = itemMinHeight) else Modifier,
                icon = {
                    val bitChordIcon = when (screen) {
                        Screens.Home -> BitChordIcons.Home
                        Screens.Search -> BitChordIcons.TabSearch
                        Screens.Library -> BitChordIcons.TabLibrary
                        Screens.Party -> BitChordIcons.TabRadio
                        Screens.Settings -> BitChordIcons.Performance
                        else -> null
                    }
                    if (bitChordIcon != null) {
                        Icon(
                            imageVector = bitChordIcon,
                            contentDescription = stringResource(screen.titleId),
                            modifier = Modifier.size(iconSize),
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = if (selected) screen.iconIdActive else screen.iconIdInactive),
                            contentDescription = stringResource(screen.titleId),
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                label = if (showLabels) {
                    {
                        Text(
                            text = stringResource(screen.titleId),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}
