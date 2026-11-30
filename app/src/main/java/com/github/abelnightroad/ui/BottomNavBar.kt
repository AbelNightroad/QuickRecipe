package com.github.abelnightroad.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.abelnightroad.R

@Composable
internal fun QuickCookingBottomBar(
    current: Screen,
    onSelect: (Screen) -> Unit,
) {
    NavigationBar(
        modifier = Modifier.navigationBarsPadding().height(64.dp),
        windowInsets = WindowInsets(0.dp),
    ) {
        NavigationBarItem(
            selected = current == Screen.Main,
            onClick = { onSelect(Screen.Main) },
            icon = {
                Icon(
                    painterResource(R.drawable.ic_home),
                    contentDescription = stringResource(R.string.nav_home),
                    modifier = Modifier.size(24.dp),
                )
            },
        )
        NavigationBarItem(
            selected = current == Screen.Discover,
            onClick = { onSelect(Screen.Discover) },
            icon = {
                Icon(
                    painterResource(R.drawable.ic_discover),
                    contentDescription = stringResource(R.string.nav_discover),
                    modifier = Modifier.size(24.dp),
                )
            },
        )
        NavigationBarItem(
            selected = current == Screen.Settings,
            onClick = { onSelect(Screen.Settings) },
            icon = {
                Icon(
                    painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.settings),
                    modifier = Modifier.size(24.dp),
                )
            },
        )
    }
}
