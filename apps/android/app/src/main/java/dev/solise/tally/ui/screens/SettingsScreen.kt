package dev.solise.tally.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.solise.tally.BuildConfig
import dev.solise.tally.TallyUiState
import dev.solise.tally.data.CurrencyMode
import dev.solise.tally.data.CurrencyRateSource
import dev.solise.tally.data.Formatters
import dev.solise.tally.data.ThemeMode
import dev.solise.tally.data.ToolCatalog
import dev.solise.tally.data.WebDavSettings
import dev.solise.tally.ui.components.HeroCard
import dev.solise.tally.ui.components.HeroSegmentedControl
import dev.solise.tally.ui.components.ProviderBrandIcon
import dev.solise.tally.ui.theme.LocalTallyPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    uiState: TallyUiState,
    onTestConnection: (WebDavSettings) -> Unit,
    onSaveAndSync: (WebDavSettings) -> Unit,
    onUpdateThemeAndRefresh: (ThemeMode, Int) -> Unit,
    onSelectCurrency: (CurrencyMode) -> Unit,
    onSaveManualRate: (Double?) -> Unit,
    onRefreshLiveRate: () -> Unit,
    onToggleSubChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalTallyPalette.current
    val saved = uiState.settings
    var url by remember(saved.url) { mutableStateOf(saved.url) }
    var remotePath by remember(saved.remotePath) { mutableStateOf(saved.remotePath) }
    var username by remember(saved.username) { mutableStateOf(saved.username) }
    var password by remember(saved.password) { mutableStateOf(saved.password) }
    var showPassword by remember { mutableStateOf(false) }
    var overrideRateText by remember(saved.manualRateOverride) {
        mutableStateOf(saved.manualRateOverride?.toString().orEmpty())
    }

    fun draftSettings(): WebDavSettings = saved.copy(
        url = url.trim(),
        remotePath = remotePath.trim().ifEmpty { "tally-usage" },
        username = username.trim(),
        password = password,
    )

    val devices = uiState.syncState.devices.values.sortedByDescending { it.updatedAt.orEmpty() }
    val fmtTime = remember {
        DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
    }
    val fieldShape = RoundedCornerShape(14.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedContainerColor = palette.surfaceSecondary.copy(alpha = if (palette.isDark) 0.55f else 0.45f),
        unfocusedContainerColor = palette.surfaceSecondary.copy(alpha = if (palette.isDark) 0.40f else 0.35f),
        focusedLabelColor = palette.accentSoft,
        unfocusedLabelColor = palette.textMuted,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. WebDAV Sync Configuration
        item {
            HeroCard {
                Text(
                    text = "WebDAV 同步",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "只读拉取电脑端分片数据（devices/<deviceId>/YYYY-MM.jsonl 与 subscriptions.json）并离线缓存。",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted,
                )
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("服务器地址") },
                    placeholder = { Text("https://dav.jianguoyun.com/dav/") },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = remotePath,
                    onValueChange = { remotePath = it },
                    label = { Text("远端目录") },
                    placeholder = { Text("tally-usage") },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("用户名") },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码 / 应用专用密码") },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                tint = palette.textMuted,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                uiState.testResult?.let { res ->
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (res.ok) palette.positiveBg else palette.negativeBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (res.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (res.ok) palette.positive else palette.negative,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = res.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (res.ok) palette.positive else palette.negative,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onTestConnection(draftSettings()) },
                        enabled = !uiState.testing && !uiState.syncing && url.isNotBlank(),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) {
                        if (uiState.testing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent,
                            )
                        } else {
                            Text("测试连接", color = palette.textPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                    Button(
                        onClick = { onSaveAndSync(draftSettings()) },
                        enabled = !uiState.syncing && !uiState.testing && url.isNotBlank(),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) {
                        if (uiState.syncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Text("保存并同步", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 2. Synced Devices Card
        item {
            HeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "已同步设备 (${devices.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                    )
                    val lastSyncLabel = uiState.syncState.lastSyncAt?.let { raw ->
                        runCatching { fmtTime.format(Instant.parse(raw)) }.getOrDefault(raw)
                    } ?: "从未同步"
                    Text(
                        text = lastSyncLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted,
                    )
                }

                if (!uiState.syncState.lastError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "最近错误：${uiState.syncState.lastError}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.negative,
                    )
                }

                Spacer(Modifier.height(10.dp))
                if (devices.isEmpty()) {
                    Text(
                        text = "尚未拉取到电脑设备数据，请先在电脑端 Tally 开启 WebDAV 并点击「立即同步」。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                    )
                } else {
                    devices.forEachIndexed { idx, dev ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = palette.borderSubtle,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(palette.positive),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dev.deviceName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = dev.deviceId.take(16),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${dev.monthCount} 个月分片",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                )
                                val updated = dev.updatedAt?.let { raw ->
                                    runCatching { fmtTime.format(Instant.parse(raw)) }.getOrDefault("")
                                }.orEmpty()
                                if (updated.isNotEmpty()) {
                                    Text(
                                        text = updated,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = palette.textMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Currency & Cloud FX Calibration Card (1:1 Windows CurrencySettings.tsx parity!)
        item {
            HeroCard {
                Text(
                    text = "显示币种与云端汇率校准",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "只影响展示，原始统计仍以美元计价。自动汇率每 12 小时通过 open.er-api.com 校准。",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
                Spacer(Modifier.height(10.dp))
                HeroSegmentedControl(
                    items = CurrencyMode.entries,
                    selected = saved.currency,
                    labelOf = { "${it.label} ${it.symbol}" },
                    onSelect = onSelectCurrency,
                )

                Spacer(Modifier.height(10.dp))
                val rateDisplay = String.format("%.4f", saved.cnyPerUsd).trimEnd('0').trimEnd('.')
                val rateUpdatedLabel = saved.remoteRateUpdatedAt?.let { raw ->
                    runCatching { " · 更新于 ${fmtTime.format(Instant.parse(raw))}" }.getOrNull()
                }.orEmpty()
                Text(
                    text = "当前汇率 1 USD = $rateDisplay CNY（${saved.rateSource.label}）$rateUpdatedLabel",
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "示例：$10.00 → ${Formatters.formatCost(10.0, saved.currency, saved.cnyPerUsd)}",
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted,
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = overrideRateText,
                        onValueChange = { overrideRateText = it },
                        label = { Text("手动汇率（留空自动）", fontSize = 11.sp) },
                        placeholder = { Text("例如 7.2") },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val trimmed = overrideRateText.trim()
                            if (trimmed.isEmpty()) {
                                onSaveManualRate(null)
                            } else {
                                trimmed.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { onSaveManualRate(it) }
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Text("保存", color = palette.textPrimary, fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onRefreshLiveRate,
                        enabled = !uiState.refreshingRate && saved.rateSource != CurrencyRateSource.MANUAL,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.border),
                    ) {
                        if (uiState.refreshingRate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                                color = palette.accent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = palette.accentSoft,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (uiState.refreshingRate) "正在校准…" else "立即更新云端汇率",
                            fontSize = 12.sp,
                            color = if (saved.rateSource == CurrencyRateSource.MANUAL) palette.textMuted else palette.textPrimary,
                        )
                    }
                    if (saved.rateSource == CurrencyRateSource.MANUAL) {
                        OutlinedButton(
                            onClick = {
                                overrideRateText = ""
                                onSaveManualRate(null)
                            },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Text("恢复自动", fontSize = 12.sp, color = palette.accentSoft)
                        }
                    }
                }

                if (!uiState.rateStatusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = uiState.rateStatusMessage,
                        fontSize = 11.5.sp,
                        color = palette.accentSoft,
                    )
                }
            }
        }

        // 4. Appearance & Auto-Refresh Card
        item {
            HeroCard {
                Text(
                    text = "外观与刷新",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "主题模式",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted,
                )
                Spacer(Modifier.height(6.dp))
                HeroSegmentedControl(
                    items = ThemeMode.entries,
                    selected = saved.themeMode,
                    labelOf = { it.label },
                    onSelect = { mode -> onUpdateThemeAndRefresh(mode, saved.autoRefreshSeconds) },
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "前台自动刷新（准实时同步）",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted,
                )
                Spacer(Modifier.height(6.dp))
                HeroSegmentedControl(
                    items = listOf(0, 30, 60),
                    selected = if (saved.autoRefreshSeconds in listOf(0, 30, 60)) saved.autoRefreshSeconds else 0,
                    labelOf = { sec -> if (sec == 0) "关闭" else "${sec}秒" },
                    onSelect = { sec -> onUpdateThemeAndRefresh(saved.themeMode, sec) },
                )
            }
        }

        // 5. Subscription Channel Visibility Toggles (1:1 Windows SubscriptionChannelSettings parity!)
        item {
            HeroCard {
                Text(
                    text = "订阅卡片显示开关",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "控制概览页展示哪些从电脑端同步的订阅额度与余额卡片。",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                )
                Spacer(Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToolCatalog.subscriptionChannels.forEachIndexed { idx, (channelId, label) ->
                        val enabled = channelId !in saved.hiddenSubChannels
                        if (idx > 0) {
                            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                ProviderBrandIcon(provider = channelId, size = 18.dp)
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    color = palette.textPrimary,
                                )
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { onToggleSubChannel(channelId) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // 6. About Card
        item {
            HeroCard {
                Text(
                    text = "关于 Tally Android",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · ${BuildConfig.APPLICATION_ID}",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "完整对齐 Windows 端数据看板：Token 曲线（全部/详细）、每日堆叠趋势、近一年热力图、项目联动分布、订阅余额/额度、模型价格表与云端汇率校准。",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted,
                )
            }
        }
    }
}
