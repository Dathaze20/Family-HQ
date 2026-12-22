package io.github.dathaze20.familyhq.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.dathaze20.familyhq.update.UpdateState

/**
 * Shows up by itself when a new release is out. One tap downloads it and opens Android's
 * installer; Android always asks for that last confirm on apps installed outside the Play Store.
 */
@Composable
fun UpdateBanner(state: UpdateState, vm: AppViewModel, haptics: Haptics, modifier: Modifier = Modifier) {
    val (title, detail, action) = when (state) {
        is UpdateState.Available -> Triple(
            "Update ready: v${state.update.versionName}",
            state.update.readableSize.ifEmpty { "New features and fixes" },
            "Update" to { vm.installUpdate() },
        )
        is UpdateState.Downloading -> Triple("Downloading update… ${state.percent}%", "", null)
        UpdateState.NeedsInstallPermission -> Triple(
            "Allow Family HQ to install updates",
            "Turn on \"Allow from this source\", come back, then tap Try again.",
            "Try again" to { vm.retryUpdate() },
        )
        is UpdateState.Failed -> Triple("Update didn't finish", state.message, "Retry" to { vm.retryUpdate() })
        UpdateState.UpToDate -> Triple("Family HQ is up to date", "Version ${vm.versionName}", null)
        else -> return
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HQ.SurfaceRaised)
            .border(1.dp, HQ.Cyan.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = HQ.Cyan)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(title, fontWeight = FontWeight.Bold)
                if (detail.isNotEmpty()) Text(detail, color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (action != null) {
                TextButton(onClick = { haptics.tap(); action.second() }) { Text(action.first, color = HQ.Cyan, fontWeight = FontWeight.Bold) }
            }
            if (state !is UpdateState.Downloading) {
                IconButton(onClick = { haptics.tick(); vm.dismissUpdate() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Hide", tint = HQ.TextSecondary)
                }
            }
        }
        if (state is UpdateState.Downloading) {
            LinearProgressIndicator(
                progress = { state.percent / 100f },
                color = HQ.Cyan,
                trackColor = HQ.Outline,
                modifier = Modifier.fillMaxWidth().padding(end = 10.dp, bottom = 6.dp).height(6.dp),
            )
        }
    }
}

/**
 * The always-visible update button, like the other apps: tap to check now. A dot means an update
 * is ready, and tapping then installs it.
 */
@Composable
fun UpdateButton(state: UpdateState, vm: AppViewModel, haptics: Haptics) {
    val ready = state is UpdateState.Available
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (ready) HQ.Cyan.copy(alpha = 0.2f) else HQ.SurfaceRaised)
            .border(1.dp, if (ready) HQ.Cyan else HQ.Outline, RoundedCornerShape(50))
            .clickable {
                haptics.tap()
                if (ready) vm.installUpdate() else vm.checkForUpdate(force = true)
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (state is UpdateState.Checking) {
            CircularProgressIndicator(Modifier.size(18.dp), color = HQ.Cyan, strokeWidth = 2.dp)
        } else {
            Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = if (ready) HQ.Cyan else HQ.TextSecondary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            when (state) {
                is UpdateState.Available -> "Update"
                is UpdateState.Downloading -> "${state.percent}%"
                else -> "v${vm.versionName}"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (ready) HQ.Cyan else HQ.TextSecondary,
        )
    }
}
