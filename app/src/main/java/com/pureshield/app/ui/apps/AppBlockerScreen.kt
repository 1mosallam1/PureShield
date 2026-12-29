package com.pureshield.app.ui.apps

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pureshield.app.PureShieldApp
import com.pureshield.app.R
import com.pureshield.core.database.entity.BlockedAppEntity
import kotlinx.coroutines.launch

private data class InstalledAppItem(
    val packageName: String,
    val label: String
)

@Composable
fun AppBlockerScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as PureShieldApp
    val blockedAppDao = app.database.blockedAppDao()
    val strictLocked = app.securityPreferences.strictModeEnabled
    val scope = rememberCoroutineScope()

    val rules by blockedAppDao.observeAll().collectAsState(initial = emptyList())
    val ruleMap = remember(rules) { rules.associateBy { it.packageName } }

    val installedApps = remember {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        runCatching {
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .map { info ->
                    val pkg = info.activityInfo.packageName
                    val label = info.loadLabel(pm).toString()
                    InstalledAppItem(packageName = pkg, label = label)
                }
                .filter { it.packageName != context.packageName }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.apps_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.apps_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(installedApps, key = { it.packageName }) { item ->
                val rule = ruleMap[item.packageName]
                val permBlocked = rule?.blockPermanently == true
                val nightBlocked = rule?.scheduleEnabled == true

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.packageName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = permBlocked,
                                onClick = {
                                    if (permBlocked && strictLocked) return@FilterChip
                                    scope.launch {
                                        blockedAppDao.upsert(
                                            BlockedAppEntity(
                                                id = rule?.id ?: 0,
                                                packageName = item.packageName,
                                                appLabel = item.label,
                                                blockPermanently = !permBlocked,
                                                scheduleEnabled = nightBlocked
                                            )
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.apps_perm_block)) }
                            )
                            FilterChip(
                                selected = nightBlocked,
                                onClick = {
                                    if (nightBlocked && strictLocked) return@FilterChip
                                    scope.launch {
                                        blockedAppDao.upsert(
                                            BlockedAppEntity(
                                                id = rule?.id ?: 0,
                                                packageName = item.packageName,
                                                appLabel = item.label,
                                                blockPermanently = permBlocked,
                                                scheduleEnabled = !nightBlocked,
                                                scheduleStartMinutes = 23 * 60,
                                                scheduleEndMinutes = 6 * 60
                                            )
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.apps_night_block)) }
                            )
                        }
                    }
                }
            }
        }
    }
}
