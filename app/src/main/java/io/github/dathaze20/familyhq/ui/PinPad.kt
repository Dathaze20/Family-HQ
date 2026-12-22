package io.github.dathaze20.familyhq.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Four-digit keypad, built to feel like a vault door: glowing keys that press in, dots that pop
 * as you type, and a shake with a red flash on a wrong PIN. [onComplete] gets the PIN and returns
 * true if it was accepted.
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
    var shakes by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakes) {
        if (shakes == 0) return@LaunchedEffect
        for (x in listOf(-22f, 20f, -16f, 12f, -6f, 0f)) shake.animateTo(x, spring(stiffness = 4000f))
    }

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
                shakes++
            }
            // Cleared either way, so a two-step flow (type it, type it again) starts fresh.
            pin = ""
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier
                .padding(18.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), HQ.Surface, HQ.Ground)))
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(32.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            // Keys shrink on short screens so the whole pad always fits.
            val key = minOf(78.dp, (maxWidth - 40.dp) / 3, (maxHeight - 260.dp) / 4).coerceAtLeast(52.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)).border(2.dp, accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Lock, contentDescription = null, tint = accent) }
                Spacer(Modifier.height(12.dp))
                FitText(title, MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 2)
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.graphicsLayer { translationX = shake.value },
                ) {
                    repeat(4) { i ->
                        val filled = i < pin.length
                        val pop by animateFloatAsState(if (filled) 1.25f else 1f, spring(dampingRatio = 0.35f, stiffness = 700f), label = "dot")
                        Box(
                            Modifier
                                .size(20.dp)
                                .scale(pop)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        wrong -> HQ.Red
                                        filled -> accent
                                        else -> Color.Transparent
                                    },
                                )
                                .border(2.dp, if (wrong) HQ.Red else accent.copy(alpha = if (filled) 1f else 0.55f), CircleShape),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (wrong) "Not quite. Try again." else " ",
                    color = HQ.Red,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "<"))
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        row.forEach { k -> PinKey(k, key, accent) { if (k == "<") { haptics.tick(); pin = pin.dropLast(1) } else press(k) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) { Text("Cancel", color = HQ.TextSecondary, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun PinKey(key: String, size: androidx.compose.ui.unit.Dp, accent: Color, onPress: () -> Unit) {
    if (key.isEmpty()) {
        Spacer(Modifier.size(size))
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.4f, stiffness = 900f), label = "key")
    Box(
        modifier = Modifier
            .size(size)
            .scale(s)
            .clip(CircleShape)
            .background(
                if (pressed) Brush.radialGradient(listOf(accent.copy(alpha = 0.7f), accent.copy(alpha = 0.25f)))
                else Brush.radialGradient(listOf(HQ.SurfaceRaised, HQ.Surface)),
            )
            .border(1.5.dp, accent.copy(alpha = if (pressed) 1f else 0.45f), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onPress),
        contentAlignment = Alignment.Center,
    ) {
        if (key == "<") {
            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete", tint = accent)
        } else {
            Text(key, fontSize = (size.value * 0.36f).sp, fontWeight = FontWeight.Black, color = HQ.TextPrimary)
        }
    }
}
