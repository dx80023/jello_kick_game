package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import com.example.data.GameRepository
import com.example.game.GamePhase
import com.example.game.GameViewModel
import com.example.ui.screens.ArenaScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.theme.JelloKickTheme

private enum class AppTab {
    PLAY,
    SCORES,
    CATALOG,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JelloKickTheme {
                JelloKickApp()
            }
        }
    }
}

@Composable
fun JelloKickApp() {
    val context = LocalContext.current.applicationContext
    val repository = remember {
        GameRepository(AppDatabase.getInstance(context).gameDao())
    }
    val gameViewModel: GameViewModel = viewModel(
        factory = GameViewModel.Factory(repository)
    )

    val gameState by gameViewModel.uiState.collectAsStateWithLifecycle()
    val stats by gameViewModel.playerStats.collectAsStateWithLifecycle()
    val recentRuns by gameViewModel.recentRuns.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(AppTab.PLAY) }

    if (gameState.phase != GamePhase.IDLE) {
        ArenaScreen(
            state = gameState,
            viewModel = gameViewModel,
            onExitToLobby = { activeTab = AppTab.PLAY },
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = { TabIcon(tab, selected) },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                    TabContent(
                        activeTab = activeTab,
                        stats = stats,
                        recentRuns = recentRuns,
                        gameViewModel = gameViewModel,
                        onSelectPlayTab = { activeTab = AppTab.PLAY },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Scaffold(
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = { TabIcon(tab, selected) },
                                    label = { Text(tabLabel(tab)) },
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    TabContent(
                        activeTab = activeTab,
                        stats = stats,
                        recentRuns = recentRuns,
                        gameViewModel = gameViewModel,
                        onSelectPlayTab = { activeTab = AppTab.PLAY },
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    activeTab: AppTab,
    stats: com.example.data.PlayerStatsEntity,
    recentRuns: List<com.example.data.GameRunEntity>,
    gameViewModel: GameViewModel,
    onSelectPlayTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (activeTab) {
        AppTab.PLAY -> LobbyScreen(
            stats = stats,
            onStartGame = { mode -> gameViewModel.startNewRun(mode) },
            modifier = modifier,
        )

        AppTab.SCORES -> HistoryScreen(
            stats = stats,
            runs = recentRuns,
            onClearHistory = { gameViewModel.clearHistory() },
            onNavigateHome = onSelectPlayTab,
            modifier = modifier,
        )

        AppTab.CATALOG -> CatalogScreen(
            stats = stats,
            onNavigateHome = onSelectPlayTab,
            modifier = modifier,
        )
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean) {
    val imageVector = when (tab) {
        AppTab.PLAY -> if (selected) Icons.Filled.SportsSoccer else Icons.Outlined.SportsSoccer
        AppTab.SCORES -> if (selected) Icons.Filled.EmojiEvents else Icons.Outlined.EmojiEvents
        AppTab.CATALOG -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
    }
    Icon(imageVector = imageVector, contentDescription = tabLabel(tab))
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.PLAY -> stringResource(R.string.nav_play)
    AppTab.SCORES -> stringResource(R.string.nav_history)
    AppTab.CATALOG -> stringResource(R.string.nav_catalog)
}
