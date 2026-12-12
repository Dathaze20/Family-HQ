package io.github.dathaze20.familyhq.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Four-digit keypad. [onComplete] gets the PIN and returns true if it was accepted; a wrong
 * PIN buzzes and clears.
 */
@Composable
fun PinPadDialog(
    title: String,
    accent: Color,
    haptics: Haptics,
    onDismiss: () -> Unit,
    onComplete: (String) -> Boolean,
) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    fun press(d: String) {
        if (pin.length >= 4) return
        haptics.tick()
        wrong = false
        pin += d
        if (pin.length == 4) {
            val accepted = onComplete(pin)
            if (!accepted) {
                haptics.error()
                wrong = true
            }
            // Cleared either way, so a two-step flow (type it, type it again) starts fresh.
            pin = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { i ->
                        Box(
                            Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (i < pin.length) accent else HQ.Outline),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (wrong) "Wrong PIN. Try again." else " ",
                    color = HQ.Red,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "<"))
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(if (key.isEmpty()) Color.Transparent else HQ.SurfaceRaised)
                                    .clickable(enabled = key.isNotEmpty()) {
                                        if (key == "<") {
                                            haptics.tick()
                                            pin = pin.dropLast(1)
                                        } else {
                                            press(key)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                when (key) {
                                    "<" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete")
                                    else -> Text(key, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}
