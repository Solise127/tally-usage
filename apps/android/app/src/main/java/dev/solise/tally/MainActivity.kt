package dev.solise.tally

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.solise.tally.ui.components.TallyBrandMark
import dev.solise.tally.ui.components.TallyReceiptDialog
import dev.solise.tally.ui.screens.BreakdownScreen
import dev.solise.tally.ui.screens.OverviewScreen
import dev.solise.tally.ui.screens.SettingsScreen
import dev.solise.tally.ui.theme.TallyTheme

class MainActivity : ComponentActivity() {
    private val viewModel: TallyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TallyTheme(themeMode = uiState.settings.themeMode) {
                TallyApp(
                    uiState = uiState,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TallyApp(
    uiState: TallyUiState,
    viewModel: TallyViewModel,
) {
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage ?: return@LaunchedEffect
        snackbarHost.showSnackbar(msg)
        viewModel.clearToast()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TallyBrandMark(size = 26.dp, withBackground = true)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Tally",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.toggleCurrency() }) {
                        Text(
                            text = uiState.settings.currency.code,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(onClick = { viewModel.setShowReceipt(true) }) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = "打印小票")
                    }
                    IconButton(
                        onClick = { viewModel.syncNow(force = false, silent = false) },
                        enabled = !uiState.syncing,
                    ) {
                        if (uiState.syncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = "同步 WebDAV")
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null) },
                    label = { Text("概览") },
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                    label = { Text("明细") },
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("设置") },
                )
            }
        },
    ) { innerPadding ->
        when (activeTab) {
            0 -> OverviewScreen(
                uiState = uiState,
                onSelectRange = viewModel::selectRange,
                onSelectDevice = viewModel::selectDevice,
                onGoSettings = { activeTab = 2 },
                onGoBreakdown = { activeTab = 1 },
                modifier = Modifier.padding(innerPadding),
            )
            1 -> BreakdownScreen(
                uiState = uiState,
                onOpenReceipt = { viewModel.setShowReceipt(true) },
                modifier = Modifier.padding(innerPadding),
            )
            else -> SettingsScreen(
                uiState = uiState,
                onTestConnection = viewModel::testConnection,
                onSaveAndSync = viewModel::saveAndSync,
                onUpdateAppearance = viewModel::updateAppearance,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }

    if (uiState.showReceipt) {
        val deviceLabel = uiState.selectedDeviceId?.let { id ->
            uiState.syncState.devices[id]?.deviceName ?: id.take(8)
        } ?: if (uiState.syncState.devices.isNotEmpty()) {
            "全部设备 (${uiState.syncState.devices.size})"
        } else {
            "Tally"
        }
        TallyReceiptDialog(
            snapshot = uiState.snapshot,
            deviceLabel = deviceLabel,
            currency = uiState.settings.currency,
            cnyPerUsd = uiState.settings.cnyPerUsd,
            onDismiss = { viewModel.setShowReceipt(false) },
        )
    }
}
