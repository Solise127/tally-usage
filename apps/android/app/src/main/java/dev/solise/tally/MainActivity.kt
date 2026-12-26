package dev.solise.tally

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.ui.components.FloatingGlassNavBar
import dev.solise.tally.ui.components.FloatingNavTab
import dev.solise.tally.ui.components.HeroChromeIconButton
import dev.solise.tally.ui.components.HeroChromePill
import dev.solise.tally.ui.components.TallyBrandMark
import dev.solise.tally.ui.components.TallyReceiptDialog
import dev.solise.tally.ui.screens.BreakdownScreen
import dev.solise.tally.ui.screens.OverviewScreen
import dev.solise.tally.ui.screens.PricingScreen
import dev.solise.tally.ui.screens.SettingsScreen
import dev.solise.tally.ui.theme.LocalTallyPalette
import dev.solise.tally.ui.theme.TallyTheme

class MainActivity : ComponentActivity() {
    private val viewModel: TallyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TallyTheme(themeMode = uiState.settings.themeMode) {
                val palette = LocalTallyPalette.current
                LaunchedEffect(palette.isDark) {
                    val style = if (palette.isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                TallyApp(
                    uiState = uiState,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun TallyApp(
    uiState: TallyUiState,
    viewModel: TallyViewModel,
) {
    val palette = LocalTallyPalette.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHost = remember { SnackbarHostState() }
    val hazeState = remember { HazeState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
    }

    val navTabs = remember {
        listOf(
            FloatingNavTab(0, "概览", Icons.Rounded.GridView),
            FloatingNavTab(1, "明细", Icons.Rounded.BarChart),
            FloatingNavTab(2, "价格", Icons.Rounded.Payments),
            FloatingNavTab(3, "设置", Icons.Rounded.Settings),
        )
    }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage ?: return@LaunchedEffect
        snackbarHost.showSnackbar(msg)
        viewModel.clearToast()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TallyBrandMark(size = 28.dp, withBackground = true)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Tally",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        color = palette.textPrimary,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val currencyLabel = when (uiState.settings.currency) {
                        CurrencyMode.USD -> "$ USD"
                        CurrencyMode.CNY -> "¥ CNY"
                        CurrencyMode.BOTH -> "$ ≈ ¥"
                    }
                    HeroChromePill(
                        text = currencyLabel,
                        onClick = { viewModel.toggleCurrency() },
                    )
                    HeroChromeIconButton(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = "打印小票",
                        onClick = { viewModel.setShowReceipt(true) },
                    )
                    if (uiState.syncing) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.surface)
                                .border(1.dp, palette.border, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent,
                            )
                        }
                    } else {
                        HeroChromeIconButton(
                            icon = Icons.Rounded.Sync,
                            contentDescription = "同步 WebDAV",
                            onClick = { viewModel.syncNow(force = false, silent = false) },
                        )
                    }
                }
            }

            Crossfade(
                targetState = activeTab,
                animationSpec = tween(durationMillis = 180),
                modifier = Modifier.weight(1f),
                label = "mainTabCrossfade",
            ) { tab ->
                when (tab) {
                    0 -> OverviewScreen(
                        uiState = uiState,
                        onSelectRange = viewModel::selectRange,
                        onSelectDate = viewModel::selectDate,
                        onSelectDevice = viewModel::selectDevice,
                        onToggleSource = viewModel::toggleSource,
                        onClearSources = viewModel::clearSources,
                        onSelectProject = viewModel::selectProject,
                        onToggleHideProjectNames = viewModel::setHideProjectNames,
                        onRefresh = { viewModel.syncNow(force = false, silent = false) },
                        onGoSettings = { activeTab = 3 },
                        onGoBreakdown = { activeTab = 1 },
                    )
                    1 -> BreakdownScreen(
                        uiState = uiState,
                        onRefresh = { viewModel.syncNow(force = false, silent = false) },
                        onOpenReceipt = { viewModel.setShowReceipt(true) },
                    )
                    2 -> PricingScreen(uiState = uiState)
                    else -> SettingsScreen(
                        uiState = uiState,
                        onTestConnection = viewModel::testConnection,
                        onSaveAndSync = viewModel::saveAndSync,
                        onUpdateThemeAndRefresh = viewModel::updateThemeAndRefresh,
                        onSelectCurrency = viewModel::setCurrencyMode,
                        onSaveManualRate = viewModel::setManualExchangeRate,
                        onRefreshLiveRate = { viewModel.refreshExchangeRate(force = true, silent = false) },
                        onToggleSubChannel = viewModel::toggleSubChannelVisibility,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp, start = 16.dp, end = 16.dp),
        )

        FloatingGlassNavBar(
            tabs = navTabs,
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (uiState.showReceipt) {
        val activityContext = LocalContext.current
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
            theme = uiState.receiptTheme,
            busy = uiState.receiptBusy,
            feedbackMessage = uiState.receiptFeedback,
            feedbackIsError = uiState.receiptFeedbackError,
            onSelectTheme = viewModel::setReceiptTheme,
            onSavePng = { viewModel.saveReceiptToGallery(activityContext, deviceLabel) },
            onSharePng = { viewModel.shareReceiptImage(activityContext, deviceLabel) },
            onDismiss = { viewModel.setShowReceipt(false) },
        )
    }
}
