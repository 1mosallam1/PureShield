package com.pureshield.app.ui.home

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pureshield.app.PureShieldApp
import com.pureshield.app.R
import com.pureshield.app.ui.theme.ShieldPrimary
import com.pureshield.app.ui.theme.ShieldWarning
import com.pureshield.core.common.permission.PermissionStatusChecker
import com.pureshield.protection.accessibility.PureShieldAccessibilityService
import com.pureshield.protection.admin.PureShieldDeviceAdminReceiver
import com.pureshield.protection.vpn.PureShieldVpnService

@Composable
fun HomePlaceholderScreen(
    onOpenOnboarding: () -> Unit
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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                checklist = PermissionStatusChecker.checkAll(
                    context = context,
                    accessibilityServiceComponent = accessibilityComponent,
                    deviceAdminComponent = deviceAdminComponent
                )
                vpnActive = PureShieldVpnService.isRunning || app.securityPreferences.vpnEnabled
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = ShieldPrimary,
                    modifier = Modifier.size(34.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.home_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.home_phase1_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = ShieldPrimary
                    )
                }
            }

            // Live 4-Layer Status Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_layers_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    LayerStatusRow(
                        icon = Icons.Rounded.VpnLock,
                        label = stringResource(R.string.layer_vpn_dns),
                        active = vpnActive && checklist.vpnGranted
                    )
                    LayerStatusRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        label = stringResource(R.string.layer_accessibility),
                        active = checklist.accessibilityEnabled
                    )
                    LayerStatusRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        label = stringResource(R.string.layer_device_admin),
                        active = checklist.deviceAdminActive
                    )
                    LayerStatusRow(
                        icon = Icons.Rounded.Schedule,
                        label = stringResource(R.string.layer_watchdog),
                        active = checklist.batteryOptimizationIgnored
                    )
                }
            }

            // VPN & Incognito Quick Controls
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
                            Text(
                                text = stringResource(R.string.toggle_vpn_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.toggle_vpn_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = vpnActive,
                            onCheckedChange = { enable ->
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
                            Text(
                                text = stringResource(R.string.toggle_incognito_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.toggle_incognito_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = blockIncognito,
                            onCheckedChange = { checked ->
                                blockIncognito = checked
                                app.securityPreferences.blockIncognitoMode = checked
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = ShieldPrimary)
                        )
                    }
                }
            }

            Text(
                text = stringResource(
                    R.string.home_permissions_summary,
                    checklist.grantedCount,
                    checklist.totalCount
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onOpenOnboarding,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ShieldPrimary)
            ) {
                Text(text = stringResource(R.string.home_reopen_wizard))
            }

            OutlinedButton(
                onClick = {
                    if (checklist.vpnGranted) {
                        runCatching { PureShieldVpnService.start(context) }
                        vpnActive = true
                    } else {
                        onOpenOnboarding()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(text = stringResource(R.string.home_restart_vpn))
            }
        }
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
            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
