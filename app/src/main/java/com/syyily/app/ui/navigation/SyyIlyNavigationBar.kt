package com.syyily.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.syyily.app.R

enum class TopLevelTab(@param:StringRes val labelRes: Int) {
    HOME(R.string.nav_home),
    RULES(R.string.nav_rules),
    HISTORY(R.string.nav_history),
}

@Composable
fun SyyIlyNavigationBar(
    selected: TopLevelTab,
    onSelect: (TopLevelTab) -> Unit,
) {
    NavigationBar {
        TopLevelTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        painter = painterResource(tab.iconRes()),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                label = { Text(stringResource(tab.labelRes)) },
            )
        }
    }
}

@DrawableRes
private fun TopLevelTab.iconRes(): Int = when (this) {
    TopLevelTab.HOME -> R.drawable.ic_nav_home
    TopLevelTab.RULES -> R.drawable.ic_nav_rules
    TopLevelTab.HISTORY -> R.drawable.ic_nav_history
}
