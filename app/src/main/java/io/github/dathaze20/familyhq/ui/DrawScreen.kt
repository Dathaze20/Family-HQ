package io.github.dathaze20.familyhq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.github.dathaze20.familyhq.data.Stroke as BoardStroke

/** Board colors: the neon set plus white, and the background color as an eraser. */
private val Inks = listOf(Color.White, HQ.Cyan, HQ.Violet, HQ.Pink, HQ.Gold, HQ.Green, HQ.Orange, HQ.Red, Color(0xFF0B0F1F))
private val Widths = listOf(5f, 10f, 22f)

/**
 * A shared family board. Every phone signed in to the family sees each line appear live.
 * Points are stored as fractions of the board so any screen size draws the same picture.
 * Idea credited to NetworkChuck's The Burrow; written fresh here.
 */
@Composable
fun DrawScreen(vm: AppViewModel, strokes: List<BoardStroke>, back: Screen, parent: Boolean, haptics: Haptics) {
    BackHandler { vm.go(back) }
    var ink by remember { mutableIntStateOf(1) }
    var width by remember { mutableFloatStateOf(Widths[1]) }
    var clearing by remember { mutableStateOf(false) }
    val live = remember { mutableStateListOf<Offset>() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
        RoomHeader("Drawing Board", haptics, { vm.go(back) }) {
            if (parent) {
                IconButton(onClick = { haptics.tap(); clearing = true }) { Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear the board", tint = HQ.TextSecondary) }
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF0B0F1F))
                .border(1.dp, HQ.Outline, RoundedCornerShape(24.dp)),
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(ink, width) {
                        detectDragGestures(
                            onDragStart = { live.clear(); live.add(it) },
                            onDrag = { change, _ -> live.add(change.position) },
                            onDragEnd = {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val pts = simplify(live.toList()).flatMap { listOf(it.x / w, it.y / h) }
                                if (pts.size >= 4) {
                                    vm.addStroke(ink, width / w, pts.map { (it * 10000).toInt() / 10000f })
                                    haptics.tick()
                                }
                                live.clear()
                            },
                            onDragCancel = { live.clear() },
                        )
                    },
            ) {
                strokes.forEach { s ->
                    val pts = s.points.chunked(2).filter { it.size == 2 }.map { Offset(it[0] * size.width, it[1] * size.height) }
                    drawLine(pts, Inks[s.colorIndex.mod(Inks.size)], s.width * size.width)
                }
                drawLine(live.toList(), Inks[ink], width)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Inks.forEachIndexed { i, c ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (i == ink) 3.dp else 1.dp, if (i == ink) Color.White else HQ.Outline, CircleShape)
                        .clickable { haptics.tick(); ink = i },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Widths.forEach { w ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (w == width) HQ.SurfaceRaised else HQ.Surface)
                        .border(1.dp, if (w == width) HQ.Pink else HQ.Outline, RoundedCornerShape(14.dp))
                        .clickable { haptics.tick(); width = w },
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    Box(Modifier.size((w * 0.9f).dp.coerceAtMost(26.dp)).clip(CircleShape).background(Inks[ink].takeIf { ink != Inks.lastIndex } ?: HQ.TextSecondary))
                }
            }
        }
    }

    if (clearing) {
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text("Clear the board for everyone?") },
            confirmButton = { TextButton(onClick = { vm.clearBoard(); haptics.success(); clearing = false }) { Text("Clear", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { clearing = false }) { Text("Keep") } },
        )
    }
}

private fun DrawScope.drawLine(pts: List<Offset>, color: Color, w: Float) {
    if (pts.isEmpty()) return
    if (pts.size == 1) {
        drawCircle(color, w / 2, pts[0])
        return
    }
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            val mid = Offset((pts[i - 1].x + pts[i].x) / 2, (pts[i - 1].y + pts[i].y) / 2)
            quadraticTo(pts[i - 1].x, pts[i - 1].y, mid.x, mid.y)
        }
        lineTo(pts.last().x, pts.last().y)
    }
    drawPath(path, color, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Drops points closer than a few pixels apart so a line stays small in the database. */
private fun simplify(pts: List<Offset>): List<Offset> {
    if (pts.size < 3) return pts
    val out = mutableListOf(pts.first())
    for (p in pts.drop(1)) if ((p - out.last()).getDistance() > 4f) out += p
    if (out.last() != pts.last()) out += pts.last()
    return out.take(400)
}
