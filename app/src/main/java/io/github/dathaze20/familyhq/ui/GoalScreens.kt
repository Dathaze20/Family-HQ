package io.github.dathaze20.familyhq.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Goals
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.Money
import io.github.dathaze20.familyhq.data.Reward
import io.github.dathaze20.familyhq.data.Task

/** A reward's picture: the parent's photo if there is one, otherwise its emoji. */
@Composable
fun RewardPicture(reward: Reward, size: Dp, corner: Dp = 18.dp) {
    val image: ImageBitmap? = remember(reward.photo) {
        reward.photo?.let {
            try {
                val bytes = Base64.decode(it, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(corner)).background(HQ.SurfaceRaised),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(image, contentDescription = reward.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(reward.emoji, fontSize = (size.value * 0.5f).sp)
        }
    }
}

@Composable
private fun GoalBar(progress: Float, color: Color) {
    val p by animateFloatAsState(progress, tween(700), label = "goal")
    LinearProgressIndicator(
        progress = { p },
        color = color,
        trackColor = HQ.Outline,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
        modifier = Modifier.fillMaxWidth().height(12.dp),
    )
}

/** On the kid's home screen: the goal they picked, how close they are, and a way into the board. */
@Composable
fun GoalCard(goal: Reward?, balanceCents: Long, color: Color, haptics: Haptics, onOpen: () -> Unit) {
    Panel(
        accent = HQ.Gold,
        modifier = Modifier.clickable {
            haptics.tap()
            onOpen()
        },
    ) {
        if (goal == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🎯", fontSize = 34.sp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Pick a goal", style = MaterialTheme.typography.titleLarge)
                    Text("See what your money can get you.", color = HQ.TextSecondary)
                }
            }
        } else {
            val left = (goal.cents - balanceCents).coerceAtLeast(0)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RewardPicture(goal, 56.dp, 14.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("MY GOAL", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                    Text(goal.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (left == 0L) "You have enough!" else "${Money.format(left)} to go",
                        color = if (left == 0L) HQ.Green else HQ.Gold,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GoalBar(Goals.progress(balanceCents, goal), if (left == 0L) HQ.Green else color)
        }
    }
}

/** Every reward the family set up. Tap one to see the path of jobs that gets you there. */
@Composable
fun GoalBoardScreen(
    vm: AppViewModel,
    kid: Member,
    rewards: List<Reward>,
    balanceCents: Long,
    pendingCents: Long,
    remainingToday: List<Task>,
    dailyCents: Long,
    haptics: Haptics,
    speaker: Speaker,
) {
    BackHandler { vm.go(Screen.KidHome(kid.id)) }
    val color = HQ.profileColor(kid.colorIndex)
    var open by remember { mutableStateOf<Reward?>(null) }
    val sorted = rewards.sortedWith(compareBy({ it.cents }, { it.order }))

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            IconButton(onClick = { haptics.tick(); vm.go(Screen.KidHome(kid.id)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text("Goal Board", style = MaterialTheme.typography.headlineSmall)
                Text("I have ${Money.format(balanceCents)}", color = HQ.Green, fontWeight = FontWeight.Bold)
            }
            Avatar(kid.name, kid.avatar, color, size = 40.dp, ring = 2.dp)
        }

        if (sorted.isEmpty()) {
            Text(
                "No rewards yet. Ask Mom or Dad to add some.",
                color = HQ.TextSecondary,
                modifier = Modifier.padding(24.dp),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(sorted, key = { it.id }) { r ->
                    val isGoal = kid.goalRewardId == r.id
                    val affordable = balanceCents >= r.cents
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(HQ.Surface)
                            .border(if (isGoal) 2.dp else 1.dp, if (isGoal) HQ.Gold else HQ.Outline, RoundedCornerShape(22.dp))
                            .clickable { haptics.tap(); open = r }
                            .padding(12.dp),
                    ) {
                        Box {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) { RewardPicture(r, 400.dp) }
                            if (isGoal) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "My goal",
                                    tint = HQ.Gold,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(CircleShape).background(HQ.Ground).padding(4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Money.format(r.cents), color = if (affordable) HQ.Green else HQ.Gold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        GoalBar(Goals.progress(balanceCents, r), if (affordable) HQ.Green else color)
                    }
                }
            }
        }
    }

    open?.let { r ->
        RewardDialog(
            reward = r,
            isGoal = kid.goalRewardId == r.id,
            path = Goals.path(balanceCents, pendingCents, r, remainingToday, dailyCents),
            balanceCents = balanceCents,
            color = color,
            haptics = haptics,
            speaker = speaker,
            onDismiss = { open = null },
            onToggleGoal = {
                vm.setGoal(kid.id, if (kid.goalRewardId == r.id) null else r.id)
                haptics.success()
                open = null
            },
        )
    }
}

@Composable
private fun RewardDialog(
    reward: Reward,
    isGoal: Boolean,
    path: Goals.Path,
    balanceCents: Long,
    color: Color,
    haptics: Haptics,
    speaker: Speaker,
    onDismiss: () -> Unit,
    onToggleGoal: () -> Unit,
) {
    val canAfford = balanceCents >= reward.cents
    val summary = when {
        canAfford -> "You have enough for ${reward.title}! Ask Mom or Dad when you can go."
        path.needCents == 0L -> "Once Mom or Dad checks today's steps, you'll have enough!"
        path.coveredToday -> "You need ${Money.format(path.needCents)} more. Finish these today and you'll have it."
        path.moreMornings > 0 -> "You need ${Money.format(path.needCents)} more. That's today plus about ${path.moreMornings} more " +
            (if (path.moreMornings == 1) "morning." else "mornings.")
        else -> "You need ${Money.format(path.needCents)} more."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HQ.Surface,
        title = null,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RewardPicture(reward, 120.dp, 24.dp)
                Text(reward.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(Money.format(reward.cents), style = MaterialTheme.typography.titleLarge, color = HQ.Gold)
                GoalBar(Goals.progress(balanceCents, reward), if (canAfford) HQ.Green else color)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(summary, color = HQ.TextPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = { haptics.tick(); speaker.say(summary) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read it to me", tint = color)
                    }
                }
                if (!canAfford && path.todaySteps.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HQ.SurfaceRaised).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("DO THESE TODAY", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                        path.todaySteps.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t.emoji, fontSize = 20.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(t.title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("+" + Money.format(t.cents), color = HQ.Green, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onToggleGoal) { Text(if (isGoal) "Stop saving for this" else "Make this my goal", color = HQ.Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
