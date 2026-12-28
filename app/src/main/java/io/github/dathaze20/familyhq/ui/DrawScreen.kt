package io.github.dathaze20.familyhq.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Drawing
import io.github.dathaze20.familyhq.data.Member
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import io.github.dathaze20.familyhq.data.Stroke as BoardStroke

private val BoardColor = Color(0xFF0B0F1F)

/** The colors to draw with. Index 8 is the board itself: that's what the eraser paints. */
private val Inks = listOf(Color.White, HQ.Cyan, HQ.Violet, HQ.Pink, HQ.Gold, HQ.Green, HQ.Orange, HQ.Red, BoardColor)
private const val ERASER = 8
private val Widths = listOf(5f, 10f, 22f)

/** Pen kinds ride along in the saved color number (kind * 100 + color), so old lines stay plain markers. */
private const val MARKER = 0
private const val NEON = 1
private const val GLITTER = 2
private fun inkOf(code: Int) = Inks[(code % 100).mod(Inks.size)]
private fun penOf(code: Int) = (code / 100).coerceIn(0, 2)

/**
 * A shared family board. Every phone signed in to the family sees each line appear live.
 * Pen and eraser, undo your own last line, save a finished drawing to the family gallery (and to
 * the phone's photos), then start fresh. Idea credited to NetworkChuck's The Burrow; written
 * fresh here.
 */
@Composable
fun DrawScreen(
    vm: AppViewModel,
    strokes: List<BoardStroke>,
    drawings: List<Drawing>,
    artist: Member?,
    back: Screen,
    parent: Boolean,
    haptics: Haptics,
) {
    var showGallery by remember { mutableStateOf(false) }
    BackHandler { if (showGallery) showGallery = false else vm.go(back) }
    if (showGallery) {
        GalleryView(vm, drawings, parent, haptics) { showGallery = false }
        return
    }

    val context = LocalContext.current
    val party = LocalCelebrate.current
    val me = artist?.id ?: "family"
    var ink by remember { mutableIntStateOf(1) }
    var pen by remember { mutableIntStateOf(NEON) }
    var erasing by remember { mutableStateOf(false) }
    var width by remember { mutableFloatStateOf(Widths[1]) }
    var askClear by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val live = remember { mutableStateListOf<Offset>() }
    // The eraser removes whole lines it touches, so nothing is left behind. While the finger is
    // down, touched lines vanish right away; on lift they're deleted for everyone.
    val erasedNow = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var lastErased by remember { mutableStateOf<List<BoardStroke>>(emptyList()) }
    var eraserAt by remember { mutableStateOf<Offset?>(null) }
    val penWidth = width
    val eraserRadius = width * 1.6f + 10f
    val shown = if (erasedNow.isEmpty()) strokes else strokes.filter { it.id !in erasedNow }
    val myLast = strokes.lastOrNull { it.by == me }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
        RoomHeader("Drawing Board", haptics, { vm.go(back) }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(HQ.Pink.copy(alpha = 0.18f))
                    .border(1.dp, HQ.Pink, RoundedCornerShape(50))
                    .clickable { haptics.tap(); showGallery = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text("🖼️", fontSize = 18.sp)
                Spacer(Modifier.width(6.dp))
                Text("Gallery" + if (drawings.isNotEmpty()) " ${drawings.size}" else "", fontWeight = FontWeight.Bold)
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BoardColor)
                .border(2.dp, if (erasing) HQ.Pink else Inks[ink].copy(alpha = 0.6f), RoundedCornerShape(24.dp)),
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(ink, pen, width, erasing, strokes) {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        fun eraseAt(p: Offset) {
                            eraserAt = p
                            val left = strokes.filter { it.id !in erasedNow }
                            val hit = io.github.dathaze20.familyhq.data.Eraser.hits(left, listOf(p.x / w, p.y / h), eraserRadius / w, h / w)
                            if (hit.isNotEmpty()) {
                                erasedNow.addAll(hit)
                                haptics.tick()
                            }
                        }
                        detectDragGestures(
                            onDragStart = {
                                if (erasing) eraseAt(it) else { live.clear(); live.add(it) }
                            },
                            onDrag = { change, _ ->
                                if (erasing) eraseAt(change.position) else live.add(change.position)
                            },
                            onDragEnd = {
                                if (erasing) {
                                    if (erasedNow.isNotEmpty()) {
                                        lastErased = strokes.filter { it.id in erasedNow }
                                        vm.eraseStrokes(erasedNow.toList())
                                        saved = false
                                    }
                                    erasedNow.clear()
                                    eraserAt = null
                                } else {
                                    val pts = simplify(live.toList()).flatMap { listOf(it.x / w, it.y / h) }
                                    if (pts.size >= 2) {
                                        vm.addStroke(pen * 100 + ink, penWidth / w, pts.map { (it * 10000).toInt() / 10000f }, me)
                                        haptics.tick()
                                        saved = false
                                        lastErased = emptyList()
                                    }
                                    live.clear()
                                }
                            },
                            onDragCancel = { live.clear(); erasedNow.clear(); eraserAt = null },
                        )
                    },
            ) {
                shown.forEach { s ->
                    val pts = s.points.chunked(2).filter { it.size == 2 }.map { Offset(it[0] * size.width, it[1] * size.height) }
                    drawPen(pts, inkOf(s.colorIndex), s.width * size.width, penOf(s.colorIndex), s.id.hashCode())
                }
                drawPen(live.toList(), Inks[ink], penWidth, pen, 7)
                eraserAt?.let { p ->
                    drawCircle(Color.White.copy(alpha = 0.18f), eraserRadius, p)
                    drawCircle(Color.White.copy(alpha = 0.8f), eraserRadius, p, style = Stroke(width = 3f))
                }
            }
            if (strokes.isEmpty() && live.isEmpty()) {
                Text(
                    "Draw something! Everyone in the family sees it live. ✨",
                    color = HQ.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        // Tools: pen, eraser, undo, save, new.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(58.dp)) {
            ToolButton("✏️", "Pen", !erasing, Inks[ink], haptics, Modifier.weight(1f)) { erasing = false }
            ToolButton("", "Eraser", erasing, HQ.Pink, haptics, Modifier.weight(1f), icon = { EraserIcon() }) { erasing = true }
            ToolButton("↩️", "Undo", false, HQ.Gold, haptics, Modifier.weight(1f), enabled = lastErased.isNotEmpty() || myLast != null) {
                // Undo brings back what the eraser just took, or else takes back your last line.
                if (lastErased.isNotEmpty()) {
                    vm.restoreStrokes(lastErased)
                    lastErased = emptyList()
                } else {
                    myLast?.let { vm.deleteStroke(it.id) }
                }
            }
            ToolButton(if (saving) "⏳" else "💾", if (saved) "Saved" else "Save", saved, HQ.Green, haptics, Modifier.weight(1f), enabled = strokes.isNotEmpty() && !saving && !saved) {
                saving = true
                val full = renderBoard(strokes, 900, 1200)
                val thumb = renderBoard(strokes, 300, 400)
                vm.saveDrawing(encodeJpeg(thumb, 75), encodeJpeg(full, 85), artist?.name ?: "Family", artist?.colorIndex ?: 0) {
                    saving = false
                    saved = true
                    haptics.celebrate()
                    party.huge("🖼️")
                }
                saveToPhone(context, full)
            }
            ToolButton("📄", "Fresh page", false, HQ.Violet, haptics, Modifier.weight(1f), enabled = strokes.isNotEmpty()) {
                if (saved) { vm.clearBoard(); haptics.success(); saved = false; lastErased = emptyList() } else askClear = true
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Inks.take(ERASER).forEachIndexed { i, c ->
                val on = i == ink && !erasing
                Box(
                    Modifier
                        .weight(1f)
                        .height(if (on) 40.dp else 34.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (on) 3.dp else 1.dp, if (on) Color.White else HQ.Outline, CircleShape)
                        .clickable { haptics.tick(); ink = i; erasing = false },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            // Pen kinds: plain marker, glowing neon, sparkly glitter.
            listOf(MARKER to "Marker", NEON to "Neon", GLITTER to "Glitter").forEach { (k, label) ->
                val on = pen == k && !erasing
                Box(
                    Modifier
                        .weight(1.3f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) Inks[ink].copy(alpha = 0.22f) else HQ.Surface)
                        .border(if (on) 2.dp else 1.dp, if (on) Inks[ink] else HQ.Outline, RoundedCornerShape(14.dp))
                        .clickable { haptics.tick(); pen = k; erasing = false },
                    contentAlignment = Alignment.Center,
                ) {
                    FitText(
                        when (k) { NEON -> "✨ $label"; GLITTER -> "💫 $label"; else -> label },
                        MaterialTheme.typography.labelLarge,
                        color = if (on) HQ.TextPrimary else HQ.TextSecondary,
                    )
                }
            }
            Widths.forEach { w ->
                Box(
                    Modifier
                        .weight(0.8f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (w == width) HQ.SurfaceRaised else HQ.Surface)
                        .border(1.dp, if (w == width) HQ.Pink else HQ.Outline, RoundedCornerShape(14.dp))
                        .clickable { haptics.tick(); width = w },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size((w * 0.9f).dp.coerceAtMost(26.dp)).clip(CircleShape).background(if (erasing) HQ.TextSecondary else Inks[ink]))
                }
            }
        }
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text(if (saved) "Start a new drawing?" else "Start over without saving?") },
            text = {
                Text(
                    if (saved) "This one is safe in the Gallery. The board clears for everyone."
                    else "This drawing isn't saved yet. Tap Save first to keep it in the Gallery.",
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.clearBoard(); haptics.success(); askClear = false; saved = false; lastErased = emptyList() }) {
                    Text(if (saved) "New drawing" else "Clear anyway", color = if (saved) HQ.Green else HQ.Red)
                }
            },
            dismissButton = { TextButton(onClick = { askClear = false }) { Text("Keep drawing") } },
        )
    }
}

@Composable
private fun ToolButton(
    emoji: String,
    label: String,
    on: Boolean,
    accent: Color,
    haptics: Haptics,
    modifier: Modifier,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) accent.copy(alpha = 0.28f) else HQ.Surface)
            .border(if (on) 2.dp else 1.dp, if (on) accent else HQ.Outline, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { haptics.tap(); onClick() }
            .padding(2.dp),
    ) {
        if (icon != null) icon() else Text(emoji, fontSize = 18.sp, color = if (enabled) Color.Unspecified else HQ.Outline)
        FitText(label, MaterialTheme.typography.labelSmall, color = if (enabled) HQ.TextPrimary else HQ.Outline)
    }
}

/** Every saved drawing, newest first. Tap one to see it big, save it to the phone, or (parents) delete. */
@Composable
private fun GalleryView(vm: AppViewModel, drawings: List<Drawing>, parent: Boolean, haptics: Haptics, onBack: () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf<Drawing?>(null) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
        RoomHeader("Gallery", haptics, onBack)
        if (drawings.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No drawings yet. Make one and tap 💾 Save!", color = HQ.TextSecondary, textAlign = TextAlign.Center)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                itemsIndexed(drawings, key = { _, d -> d.id }) { i, d ->
                    val img = remember(d.id) { decodeImage(d.thumb) }
                    val c = HQ.profileColor(d.byColor)
                    // The gallery is a wall: each drawing hangs a little crooked in a glowing frame,
                    // with a pin at the top.
                    Box(Modifier.graphicsLayer { rotationZ = if (i % 2 == 0) -2.5f else 2f }.padding(top = 6.dp)) {
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(HQ.Glass)
                            .border(4.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(c, HQ.Gold, c)), RoundedCornerShape(10.dp))
                            .clickable { haptics.tap(); open = d }
                            .padding(10.dp),
                    ) {
                        if (img != null) {
                            Image(img, contentDescription = "Drawing by ${d.byName}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(12.dp)))
                        }
                        Spacer(Modifier.height(6.dp))
                        FitText("by ${d.byName}", MaterialTheme.typography.labelLarge, color = c)
                        FitText(dateLabel(d.at), MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                    }
                    Box(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).size(14.dp).clip(CircleShape).background(HQ.Red).border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape))
                    }
                }
            }
        }
    }

    open?.let { d ->
        var full by remember(d.id) { mutableStateOf<ImageBitmap?>(null) }
        var raw by remember(d.id) { mutableStateOf<Bitmap?>(null) }
        var confirmDelete by remember(d.id) { mutableStateOf(false) }
        LaunchedEffect(d.id) {
            val b64 = vm.drawingImage(d.id)
            val bmp = b64?.let { runCatching { Base64.decode(it, Base64.DEFAULT) }.getOrNull() }?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            raw = bmp
            full = bmp?.asImageBitmap()
        }
        AlertDialog(
            onDismissRequest = { open = null },
            title = { FitText("by ${d.byName} · ${dateLabel(d.at)}", MaterialTheme.typography.titleMedium) },
            text = {
                Box(Modifier.fillMaxWidth().aspectRatio(0.75f), contentAlignment = Alignment.Center) {
                    val f = full
                    if (f != null) Image(f, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)))
                    else CircularProgressIndicator(color = HQ.Pink)
                }
            },
            confirmButton = {
                TextButton(enabled = raw != null, onClick = { raw?.let { saveToPhone(context, it) }; haptics.success(); open = null }) { Text("Save to phone") }
            },
            dismissButton = {
                if (parent) TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = HQ.Red) }
                else TextButton(onClick = { open = null }) { Text("Close") }
            },
        )
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Delete this drawing?") },
                text = { Text("It's gone from the Gallery on every phone. Copies saved to a phone's photos stay.") },
                confirmButton = { TextButton(onClick = { vm.deleteDrawing(d.id); confirmDelete = false; open = null }) { Text("Delete", color = HQ.Red) } },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
            )
        }
    }
}

private fun dateLabel(at: Long): String =
    Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("EEE MMM d"))

private fun decodeImage(b64: String): ImageBitmap? = runCatching {
    val bytes = Base64.decode(b64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

/** Draws the board into a picture at any size, the same way the screen does. */
private fun renderBoard(strokes: List<BoardStroke>, w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(BoardColor.toArgb())
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    strokes.forEach { s ->
        val pts = s.points.chunked(2).filter { it.size == 2 }.map { it[0] * w to it[1] * h }
        if (pts.isEmpty()) return@forEach
        val kind = penOf(s.colorIndex)
        val col = inkOf(s.colorIndex)
        paint.color = col.toArgb()
        paint.strokeWidth = s.width * w
        if (pts.size == 1) {
            paint.style = android.graphics.Paint.Style.FILL
            c.drawCircle(pts[0].first, pts[0].second, paint.strokeWidth / 2, paint)
            paint.style = android.graphics.Paint.Style.STROKE
            return@forEach
        }
        val path = android.graphics.Path().apply {
            moveTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) {
                quadTo(pts[i - 1].first, pts[i - 1].second, (pts[i - 1].first + pts[i].first) / 2, (pts[i - 1].second + pts[i].second) / 2)
            }
            lineTo(pts.last().first, pts.last().second)
        }
        when (kind) {
            NEON -> {
                // Soft halo, then the color, then a bright core: a glowing tube.
                val base = paint.strokeWidth
                paint.color = col.copy(alpha = 0.22f).toArgb(); paint.strokeWidth = base * 3f; c.drawPath(path, paint)
                paint.color = col.copy(alpha = 0.45f).toArgb(); paint.strokeWidth = base * 1.8f; c.drawPath(path, paint)
                paint.color = col.toArgb(); paint.strokeWidth = base; c.drawPath(path, paint)
                paint.color = Color.White.copy(alpha = 0.85f).toArgb(); paint.strokeWidth = base * 0.4f; c.drawPath(path, paint)
            }
            GLITTER -> {
                paint.color = col.copy(alpha = 0.75f).toArgb(); c.drawPath(path, paint)
                val dot = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                sparkles(pts.map { Offset(it.first, it.second) }, paint.strokeWidth, s.id.hashCode()).forEach { (p, r, white) ->
                    dot.color = (if (white) Color.White else HQ.Gold).toArgb()
                    c.drawCircle(p.x, p.y, r, dot)
                }
            }
            else -> c.drawPath(path, paint)
        }
    }
    return bmp
}

private fun encodeJpeg(bmp: Bitmap, quality: Int): String {
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

/** Puts a copy in the phone's Photos, in a "Family HQ" album. Android 10 and newer, no permission needed. */
private fun saveToPhone(context: Context, bmp: Bitmap) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "family-hq-drawing-${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Family HQ")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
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


/** A real eraser: pink rubber on one end, blue on the other, tilted like it's mid-rub. */
@Composable
private fun EraserIcon() {
    Canvas(Modifier.size(width = 30.dp, height = 22.dp)) {
        rotate(-30f) {
            val w = size.width * 0.9f
            val h = size.height * 0.62f
            val left = (size.width - w) / 2
            val top = (size.height - h) / 2
            val r = androidx.compose.ui.geometry.CornerRadius(h * 0.25f)
            drawRoundRect(Color(0xFF60A5FA), Offset(left, top), androidx.compose.ui.geometry.Size(w, h), r)
            drawRoundRect(Color(0xFFF9A8D4), Offset(left, top), androidx.compose.ui.geometry.Size(w * 0.58f, h), r)
            drawRect(Color.White.copy(alpha = 0.85f), Offset(left + w * 0.52f, top), androidx.compose.ui.geometry.Size(w * 0.1f, h))
            drawRoundRect(Color.White, Offset(left, top), androidx.compose.ui.geometry.Size(w, h), r, style = Stroke(width = 2.5f))
        }
    }
}

/** Draws one line in its pen kind: marker as is, neon with a glow and bright core, glitter with sparkles. */
private fun DrawScope.drawPen(pts: List<Offset>, color: Color, w: Float, kind: Int, seed: Int) {
    when (kind) {
        NEON -> {
            drawLine(pts, color.copy(alpha = 0.22f), w * 3f)
            drawLine(pts, color.copy(alpha = 0.45f), w * 1.8f)
            drawLine(pts, color, w)
            drawLine(pts, Color.White.copy(alpha = 0.85f), w * 0.4f)
        }
        GLITTER -> {
            drawLine(pts, color.copy(alpha = 0.75f), w)
            sparkles(pts, w, seed).forEach { (p, r, white) -> drawCircle(if (white) Color.White else HQ.Gold, r, p) }
        }
        else -> drawLine(pts, color, w)
    }
}

/** Sparkle dots scattered along a line, the same every time for the same line (seeded). */
private fun sparkles(pts: List<Offset>, w: Float, seed: Int): List<Triple<Offset, Float, Boolean>> {
    if (pts.isEmpty()) return emptyList()
    val rnd = java.util.Random(seed.toLong())
    val out = ArrayList<Triple<Offset, Float, Boolean>>()
    pts.forEachIndexed { i, p ->
        if (i % 2 == 0) {
            val dx = (rnd.nextFloat() - 0.5f) * w * 1.4f
            val dy = (rnd.nextFloat() - 0.5f) * w * 1.4f
            out += Triple(Offset(p.x + dx, p.y + dy), w * (0.10f + rnd.nextFloat() * 0.16f), rnd.nextBoolean())
        }
    }
    return out
}
