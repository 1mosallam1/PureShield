package com.pureshield.app.ui.strict

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.pureshield.app.PureShieldApp
import com.pureshield.app.R
import com.pureshield.app.ui.theme.ShieldError
import com.pureshield.app.ui.theme.ShieldPrimary
import com.pureshield.app.ui.theme.ShieldWarning
import com.pureshield.core.common.model.UnlockMode
import com.pureshield.core.database.entity.BlockedDomainEntity
import com.pureshield.protection.filter.BlocklistManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StrictModeScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as PureShieldApp
    val prefs = app.securityPreferences
    val domainDao = app.database.blockedDomainDao()
    val scope = rememberCoroutineScope()

    var strictEnabled by remember { mutableStateOf(prefs.strictModeEnabled) }
    var selectedMode by remember { mutableStateOf(prefs.unlockMode) }
    var cooldownHours by remember { mutableIntStateOf(prefs.cooldownDurationHours) }
    var unlockRequestTs by remember { mutableLongStateOf(prefs.unlockRequestTimestampMillis) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var newDomain by remember { mutableStateOf("") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val customDomains by domainDao.observeAll().collectAsState(initial = emptyList())

    LaunchedEffect(strictEnabled, unlockRequestTs) {
        if (strictEnabled && unlockRequestTs > 0L) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val cooldownTargetMillis = unlockRequestTs + (cooldownHours * 3_600_000L)
    val remainingMillis = (cooldownTargetMillis - nowMillis).coerceAtLeast(0L)
    val cooldownComplete = unlockRequestTs > 0L && remainingMillis == 0L

    val pinErrorLength = stringResource(R.string.strict_pin_error)
    val pinErrorWrong = stringResource(R.string.strict_pin_wrong)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (strictEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = if (strictEnabled) ShieldPrimary else ShieldWarning
            )
            Text(
                text = stringResource(R.string.strict_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Text(
            text = stringResource(R.string.strict_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (strictEnabled) ShieldPrimary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(16.dp)
                ),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(
                        if (strictEnabled) R.string.strict_status_on else R.string.strict_status_off
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (strictEnabled) ShieldPrimary else ShieldWarning
                )

                if (!strictEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedMode == UnlockMode.DELAY_TIMER,
                            onClick = { selectedMode = UnlockMode.DELAY_TIMER; pinError = null },
                            label = { Text(stringResource(R.string.strict_mode_timer)) }
                        )
                        FilterChip(
                            selected = selectedMode == UnlockMode.PARTNER_PIN,
                            onClick = { selectedMode = UnlockMode.PARTNER_PIN; pinError = null },
                            label = { Text(stringResource(R.string.strict_mode_pin)) }
                        )
                    }

                    if (selectedMode == UnlockMode.DELAY_TIMER) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(24, 48, 72).forEach { hrs ->
                                FilterChip(
                                    selected = cooldownHours == hrs,
                                    onClick = { cooldownHours = hrs },
                                    label = { Text("${hrs}h") }
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text(stringResource(R.string.strict_pin_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    pinError?.let {
                        Text(text = it, color = ShieldError, style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = {
                            if (selectedMode == UnlockMode.PARTNER_PIN) {
                                if (pinInput.length != 6) {
                                    pinError = pinErrorLength
                                    return@Button
                                }
                                prefs.setPartnerPin(pinInput)
                            } else {
                                prefs.cooldownDurationHours = cooldownHours
                            }
                            prefs.unlockMode = selectedMode
                            prefs.unlockRequestTimestampMillis = 0L
                            prefs.strictModeEnabled = true
                            strictEnabled = true
                            unlockRequestTs = 0L
                            pinInput = ""
                            pinError = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShieldPrimary)
                    ) {
                        Text(stringResource(R.string.strict_enable_btn))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.strict_locked_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (prefs.unlockMode == UnlockMode.DELAY_TIMER) {
                        if (unlockRequestTs == 0L) {
                            OutlinedButton(
                                onClick = {
                                    val ts = System.currentTimeMillis()
                                    prefs.unlockRequestTimestampMillis = ts
                                    unlockRequestTs = ts
                                    nowMillis = ts
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.strict_request_unlock))
                            }
                        } else if (!cooldownComplete) {
                            val totalSec = remainingMillis / 1000L
                            val h = totalSec / 3600L
                            val m = (totalSec % 3600L) / 60L
                            val s = totalSec % 60L
                            val formatted = String.format("%02d:%02d:%02d", h, m, s)
                            Text(
                                text = stringResource(R.string.strict_cooldown_remaining, formatted),
                                style = MaterialTheme.typography.titleMedium,
                                color = ShieldWarning
                            )
                        } else {
                            Button(
                                onClick = {
                                    prefs.strictModeEnabled = false
                                    prefs.unlockRequestTimestampMillis = 0L
                                    strictEnabled = false
                                    unlockRequestTs = 0L
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = ShieldPrimary)
                            ) {
                                Text(stringResource(R.string.strict_unlock_now))
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text(stringResource(R.string.strict_pin_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        pinError?.let {
                            Text(text = it, color = ShieldError, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = {
                                if (prefs.verifyPartnerPin(pinInput)) {
                                    prefs.strictModeEnabled = false
                                    prefs.clearPartnerPin()
                                    strictEnabled = false
                                    pinInput = ""
                                    pinError = null
                                } else {
                                    pinError = pinErrorWrong
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ShieldPrimary)
                        ) {
                            Text(stringResource(R.string.strict_unlock_now))
                        }
                    }
                }
            }
        }

        // Custom Blocked Domains (Adding allowed always; Deleting locked in Strict Mode)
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
                    text = stringResource(R.string.custom_domains_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newDomain,
                        onValueChange = { newDomain = it },
                        placeholder = { Text(stringResource(R.string.custom_domain_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newDomain.trim().lowercase()
                                .removePrefix("https://")
                                .removePrefix("http://")
                                .substringBefore("/")
                            if (clean.contains(".")) {
                                scope.launch {
                                    domainDao.insert(BlockedDomainEntity(domain = clean))
                                    BlocklistManager.reload(context)
                                }
                                newDomain = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ShieldPrimary)
                    ) {
                        Text(stringResource(R.string.add_btn))
                    }
                }

                customDomains.forEach { entity ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = entity.domain, style = MaterialTheme.typography.bodyMedium)
                        IconButton(
                            onClick = {
                                if (!strictEnabled) {
                                    scope.launch {
                                        domainDao.delete(entity)
                                        BlocklistManager.reload(context)
                                    }
                                }
                            },
                            enabled = !strictEnabled
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = if (strictEnabled) MaterialTheme.colorScheme.outline else ShieldError
                            )
                        }
                    }
                }
            }
        }
    }
}
