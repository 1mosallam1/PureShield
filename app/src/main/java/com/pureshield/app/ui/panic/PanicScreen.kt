package com.pureshield.app.ui.panic

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pureshield.app.R
import com.pureshield.app.ui.theme.ShieldPrimary
import com.pureshield.app.ui.theme.ShieldSecondary
import com.pureshield.protection.overlay.BlockerOverlayManager
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun PanicScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = Locale.getDefault().language.startsWith("ar")

    var breathingRunning by remember { mutableStateOf(false) }
    var phaseIndex by remember { mutableIntStateOf(0) } // 0=inhale(4s), 1=hold(7s), 2=exhale(8s)
    var secondsLeft by remember { mutableIntStateOf(4) }
    var cooldownMessage by remember { mutableStateOf(false) }

    val checklistItems = remember(isArabic) {
        if (isArabic) {
            listOf(
                "اترك الهاتف فورًا وغير مكانك",
                "اغسل وجهك بماء بارد",
                "اشرب كوب ماء وتنفّس بعمق",
                "قم بمشي قصير أو 15 ضغطة"
            )
        } else {
            listOf(
                "Put the phone down and leave the room",
                "Splash cold water on your face",
                "Drink a glass of water slowly",
                "Take a short walk or do 15 push-ups"
            )
        }
    }
    val checkedStates = remember { mutableStateListOf(false, false, false, false) }

    LaunchedEffect(breathingRunning) {
        if (!breathingRunning) return@LaunchedEffect
        val durations = listOf(4, 7, 8)
        phaseIndex = 0
        secondsLeft = durations[0]
        while (breathingRunning) {
            delay(1000L)
            secondsLeft -= 1
            if (secondsLeft <= 0) {
                phaseIndex = (phaseIndex + 1) % 3
                secondsLeft = durations[phaseIndex]
            }
        }
    }

    val phaseLabel = when (phaseIndex) {
        0 -> stringResource(R.string.panic_inhale)
        1 -> stringResource(R.string.panic_hold)
        else -> stringResource(R.string.panic_exhale)
    }

    val circleSize by animateDpAsState(
        targetValue = when {
            !breathingRunning -> 150.dp
            phaseIndex == 0 -> 190.dp
            phaseIndex == 1 -> 190.dp
            else -> 125.dp
        },
        animationSpec = tween(durationMillis = 900),
        label = "breathingCircle"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text(
                text = stringResource(R.string.panic_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Text(
            text = stringResource(R.string.panic_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Box(
            modifier = Modifier
                .size(210.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(ShieldSecondary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SelfImprovement, contentDescription = null, tint = ShieldSecondary)
                    Text(
                        text = secondsLeft.toString(),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ShieldSecondary
                    )
                }
            }
        }

        Button(
            onClick = { breathingRunning = !breathingRunning },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ShieldPrimary)
        ) {
            Text(
                text = stringResource(
                    if (breathingRunning) R.string.panic_stop_breathing else R.string.panic_start_breathing
                )
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.panic_checklist_title),
                    style = MaterialTheme.typography.titleMedium
                )
                checklistItems.forEachIndexed { idx, label ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = checkedStates[idx],
                            onCheckedChange = { checkedStates[idx] = it }
                        )
                        Text(text = label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                cooldownMessage = true
                BlockerOverlayManager.show(
                    context = context,
                    titleText = if (isArabic) "تهدئة لمدة 10 دقائق" else "10-Minute Cooldown",
                    messageText = if (isArabic) {
                        "اترك الهاتف جانبًا الآن وخذ نفسًا عميقًا.\nهذه الرغبة ستمر قريبًا."
                    } else {
                        "Step away from your phone and breathe.\nThis urge will pass."
                    }
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(text = stringResource(R.string.panic_cooldown_btn))
        }

        if (cooldownMessage) {
            Text(
                text = stringResource(R.string.panic_cooldown_active),
                style = MaterialTheme.typography.labelMedium,
                color = ShieldPrimary
            )
        }
    }
}
