package com.pureshield.app.ui.dashboard

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pureshield.app.BuildConfig
import com.pureshield.app.PureShieldApp
import com.pureshield.app.R
import com.pureshield.app.ui.components.LongPressHelpTooltip
import com.pureshield.app.ui.theme.ShieldError
import com.pureshield.app.ui.theme.ShieldPrimary
import com.pureshield.app.ui.theme.ShieldWarning
import com.pureshield.app.update.ReleaseUpdateInfo
import com.pureshield.app.update.UpdateChecker
import com.pureshield.core.common.permission.PermissionStatusChecker
import com.pureshield.protection.accessibility.PureShieldAccessibilityService
import com.pureshield.protection.admin.PureShieldDeviceAdminReceiver
import com.pureshield.protection.vpn.PureShieldVpnService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    onOpenOnboarding: () -> Unit,
    onOpenPanic: () -> Unit,
    onOpenStrictMode: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as PureShieldApp
    val lifecycleOwner = LocalLifecycleOwner.current

    val accessibilityComponent = remember {
        ComponentName(context, PureShieldAccessibilityService::class.java)
    }
    val deviceAdminComponent = remember {
        ComponentName(context, PureShieldDeviceAdminReceiver::class.java)
    }

    var checklist by remember {
        mutableStateOf(
            PermissionStatusChecker.checkAll(
                context = context,
                accessibilityServiceComponent = accessibilityComponent,
                deviceAdminComponent = deviceAdminComponent
            )
        )
    }
    var vpnActive by remember { mutableStateOf(PureShieldVpnService.isRunning || app.securityPreferences.vpnEnabled) }
    var blockIncognito by remember { mutableStateOf(app.securityPreferences.blockIncognitoMode) }
    var strictLocked by remember { mutableStateOf(app.securityPreferences.strictModeEnabled) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val scope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var updateUpToDate by remember { mutableStateOf(false) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var updateErrorRes by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                checklist = PermissionStatusChecker.checkAll(
                    context = context,
                    accessibilityServiceComponent = accessibilityComponent,
                    deviceAdminComponent = deviceAdminComponent
                )
                vpnActive = PureShieldVpnService.isRunning || app.securityPreferences.vpnEnabled
                strictLocked = app.securityPreferences.strictModeEnabled
                blockIncognito = app.securityPreferences.blockIncognitoMode
                nowMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val elapsedMillis = (nowMillis - app.securityPreferences.streakStartTimestampMillis).coerceAtLeast(0L)
    val totalMinutes = elapsedMillis / 60_000L
    val days = totalMinutes / (60 * 24)
    val hours = (totalMinutes % (60 * 24)) / 60
    val minutes = totalMinutes % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = ShieldPrimary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = stringResource(R.string.home_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (strictLocked) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ShieldPrimary.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = ShieldPrimary, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.nav_strict),
                            style = MaterialTheme.typography.labelMedium,
                            color = ShieldPrimary
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.settings_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Streak Counter Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ShieldPrimary.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.streak_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ShieldPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StreakUnit(value = days, label = stringResource(R.string.streak_days))
                    StreakUnit(value = hours, label = stringResource(R.string.streak_hours))
                    StreakUnit(value = minutes, label = stringResource(R.string.streak_minutes))
                }
                TextButton(
                    onClick = {
                        app.securityPreferences.streakStartTimestampMillis = System.currentTimeMillis()
                        nowMillis = System.currentTimeMillis()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.streak_reset),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Panic Button CTA
        Button(
            onClick = onOpenPanic,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShieldError)
        ) {
            Icon(
                imageVector = Icons.Rounded.Emergency,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = stringResource(R.string.panic_cta),
                style = MaterialTheme.typography.labelLarge
            )
        }

        // Live 4-Layer Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_layers_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LayerStatusRow(Icons.Rounded.VpnLock, stringResource(R.string.layer_vpn_dns), vpnActive && checklist.vpnGranted)
                LayerStatusRow(Icons.Rounded.AccessibilityNew, stringResource(R.string.layer_accessibility), checklist.accessibilityEnabled)
                LayerStatusRow(Icons.Rounded.AdminPanelSettings, stringResource(R.string.layer_device_admin), checklist.deviceAdminActive)
                LayerStatusRow(Icons.Rounded.Schedule, stringResource(R.string.layer_watchdog), checklist.batteryOptimizationIgnored)
            }
        }

        // Quick Controls (Respects Strict Mode Lock)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.toggle_vpn_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.toggle_vpn_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = vpnActive,
                        onCheckedChange = { enable ->
                            if (!enable && strictLocked) {
                                onOpenStrictMode()
                                return@Switch
                            }
                            if (enable) {
                                if (checklist.vpnGranted) {
                                    runCatching { PureShieldVpnService.start(context) }
                                    vpnActive = true
                                } else {
                                    onOpenOnboarding()
                                }
                            } else {
                                runCatching { PureShieldVpnService.stop(context) }
                                vpnActive = false
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = ShieldPrimary)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.toggle_incognito_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.toggle_incognito_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = blockIncognito,
                        onCheckedChange = { checked ->
                            if (!checked && strictLocked) {
                                onOpenStrictMode()
                                return@Switch
                            }
                            blockIncognito = checked
                            app.securityPreferences.blockIncognitoMode = checked
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = ShieldPrimary)
                    )
                }
            }
        }

        LongPressHelpTooltip(helpText = stringResource(R.string.help_open_wizard)) {
            OutlinedButton(
                onClick = onOpenOnboarding,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(text = stringResource(R.string.home_reopen_wizard))
            }
        }

        // In-App GitHub Release Update Checker
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LongPressHelpTooltip(helpText = stringResource(R.string.help_check_updates)) {
                    Button(
                        onClick = {
                            checkingUpdate = true
                            updateUpToDate = false
                            scope.launch {
                                val result = UpdateChecker.checkForUpdate()
                                checkingUpdate = false
                                updateInfo = result
                                if (result != null) {
                                    UpdateChecker.showUpdateNotification(context, result)
                                } else {
                                    updateUpToDate = true
                                }
                            }
                        },
                        enabled = !checkingUpdate,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShieldPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = stringResource(
                                if (checkingUpdate) R.string.update_checking else R.string.btn_check_updates
                            )
                        )
                    }
                }

                updateInfo?.let { info ->
                    Text(
                        text = stringResource(R.string.update_available_title, info.tagName),
                        style = MaterialTheme.typography.titleMedium,
                        color = ShieldPrimary
                    )
                    if (downloadingUpdate) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { downloadProgress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = ShieldPrimary
                            )
                            Text(
                                text = stringResource(R.string.update_downloading, downloadProgress),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                downloadingUpdate = true
                                downloadProgress = 0
                                updateErrorRes = null
                                scope.launch {
                                    val file = UpdateChecker.downloadApk(context, info) { p ->
                                        downloadProgress = p
                                    }
                                    downloadingUpdate = false
                                    if (file == null) {
                                        updateErrorRes = R.string.update_download_failed
                                    } else {
                                        val launched = UpdateChecker.installApk(context, file)
                                        if (!launched) {
                                            updateErrorRes = R.string.update_allow_install
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.update_download_btn))
                        }
                    }
                    updateErrorRes?.let { resId ->
                        Text(
                            text = stringResource(resId),
                            style = MaterialTheme.typography.labelMedium,
                            color = ShieldError
                        )
                    }
                }

                if (updateUpToDate) {
                    Text(
                        text = stringResource(R.string.update_up_to_date, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = stringResource(R.string.help_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StreakUnit(value: Long, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString().padStart(2, '0'),
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LayerStatusRow(
    icon: ImageVector,
    label: String,
    active: Boolean
) {
    val bgColor = if (active) ShieldPrimary.copy(alpha = 0.12f) else ShieldWarning.copy(alpha = 0.10f)
    val accent = if (active) ShieldPrimary else ShieldWarning

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Icon(
            imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
    }
}
