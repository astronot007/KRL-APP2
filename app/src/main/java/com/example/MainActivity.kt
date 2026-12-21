package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.KrlViewModel
import com.example.ui.PickerTarget
import com.example.ui.components.StationPickerSheet
import com.example.ui.screens.PositionScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.WidgetSettingsScreen
import com.example.ui.theme.JadwalKrlTheme

class MainActivity : ComponentActivity() {

    private var appViewModel: KrlViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JadwalKrlTheme {
                val vm: KrlViewModel = viewModel()
                appViewModel = vm
                JadwalKrlApp(viewModel = vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appViewModel?.syncWithActivePreferences()
    }
}

private data class NavTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
private fun JadwalKrlApp(viewModel: KrlViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val tabs = remember {
        listOf(
            NavTab(R.string.nav_schedule, Icons.Rounded.Schedule, Icons.Outlined.Schedule, "tab_schedule"),
            NavTab(R.string.nav_position, Icons.Rounded.Route, Icons.Outlined.Route, "tab_position"),
            NavTab(R.string.nav_widget, Icons.Rounded.Widgets, Icons.Outlined.Widgets, "tab_widget")
        )
    }

    // Handle Android back button on secondary tabs
    BackHandler(enabled = uiState.selectedTab != 0) {
        viewModel.selectTab(0)
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = uiState.selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(idx) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = uiState.selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(idx) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (uiState.selectedTab) {
                        0 -> ScheduleScreen(
                            uiState = uiState,
                            onOpenPicker = { viewModel.openPicker(it) },
                            onSwapStations = { viewModel.swapStations() },
                            onRefresh = { viewModel.refreshJourney() },
                            onToggleFavorite = { viewModel.toggleCurrentFavorite() },
                            onPinWidget = { viewModel.requestPinWidget() },
                            onOpenPositionTab = { viewModel.selectTab(1) }
                        )
                        1 -> PositionScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.refreshJourney() }
                        )
                        2 -> WidgetSettingsScreen(
                            uiState = uiState,
                            onPinWidget = { viewModel.requestPinWidget() },
                            onSelectThemeMode = { viewModel.setWidgetTheme(it) },
                            onSelectSyncInterval = { viewModel.setSyncInterval(it) },
                            onActivateFavorite = { viewModel.activateFavorite(it) },
                            onRemoveFavorite = { viewModel.removeFavorite(it) }
                        )
                    }
                }
            }
        }
    }

    // Searchable Station Picker Modal Bottom Sheet
    uiState.activePicker?.let { target ->
        StationPickerSheet(
            title = if (target == PickerTarget.ORIGIN) "Pilih Stasiun Asal" else "Pilih Stasiun Tujuan",
            stations = uiState.stations,
            linesMap = uiState.linesMap,
            selectedStationId = if (target == PickerTarget.ORIGIN) uiState.originId else uiState.destinationId,
            isLoading = uiState.isLoadingStations,
            onSelect = { viewModel.selectStation(it) },
            onDismiss = { viewModel.dismissPicker() }
        )
    }
}
