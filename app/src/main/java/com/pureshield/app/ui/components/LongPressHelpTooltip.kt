package com.pureshield.app.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable

/**
 * Wraps any button or control so pressing and holding it displays a clear
 * Arabic/English explanation of what the control does.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LongPressHelpTooltip(
    helpText: String,
    content: @Composable () -> Unit
) {
    val tooltipState = rememberTooltipState(isPersistent = false)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Text(
                    text = helpText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        state = tooltipState,
        content = content
    )
}
