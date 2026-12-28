package io.github.dathaze20.familyhq.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.RadioMessage
import io.github.dathaze20.familyhq.data.Role
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val Shell = Color(0xFF22E3FF)
private val ShellDark = Color(0xFFC75A00)
private val Grill = Color(0xFF1B1F33)
private val Lcd = Color(0xFFB8F5A0)

/** The short radio beep: "over". Built into Android, no sound files needed. */
fun radioBeep() {
    runCatching {
        val t = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
        t.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ t.release() }, 400)
    }
}

/** How someone shows up on the radio: parents by Mom or Dad, kids by name. */
fun radioName(m: Member) = if (m.role == Role.PARENT) m.title.ifBlank { "Parent" } else m.name

/**
 * The family walkie-talkie. Pick who's talking, hold the big button, talk, let go: it beeps and
 * plays on the other family phones a moment later. Messages clear themselves after a day.
 */
@Composable
fun WalkieScreen(vm: AppViewModel, members: List<Member>, back: Screen, haptics: Haptics) {
    BackHandler { vm.go(back) }
    val context = LocalContext.current
    val voice = LocalVoice.current
    val radio by vm.radio.collectAsState()
    val prefs = remember { context.getSharedPreferences("family_hq_device", Context.MODE_PRIVATE) }
    var me by remember { mutableStateOf(prefs.getString("talker", null)?.let { id -> members.firstOrNull { it.id == id } } ?: members.firstOrNull { it.role == Role.PARENT } ?: members.firstOrNull()) }
    var talking by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf<String?>(null) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val pulse by rememberInfiniteTransition(label = "led").animateFloat(0.3f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "ledPulse")

    LaunchedEffect(sent) { if (sent) { kotlinx.coroutines.delay(1500); sent = false } }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
        RoomHeader("Walkie-talkie", haptics, { vm.go(back) })
        // Who's talking.
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            members.forEach { m ->
                val on = m.id == me?.id
                val c = HQ.profileColor(m.colorIndex)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) c.copy(alpha = 0.3f) else HQ.Surface)
                        .border(if (on) 2.dp else 1.dp, if (on) c else HQ.Outline, RoundedCornerShape(50))
                        .clickable { haptics.tick(); me = m; prefs.edit().putString("talker", m.id).apply() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Avatar(radioName(m), m.avatar, c, size = 28.dp, ring = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(radioName(m), fontWeight = FontWeight.Bold, color = if (on) HQ.TextPrimary else HQ.TextSecondary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // The walkie itself: Nova as a radio. The picture switches to his talking face while someone
        // holds the button or a message plays; the words on his visor and button are live.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val h = minOf(maxHeight, maxWidth * 1.5f)
            val w = h / 1.5f
            val busy = talking || playingId != null
            Box(Modifier.size(width = w, height = h)) {
                androidx.compose.animation.Crossfade(busy, label = "walkieFace") { b ->
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(if (b) io.github.dathaze20.familyhq.R.drawable.walkie_talk else io.github.dathaze20.familyhq.R.drawable.walkie_idle),
                        contentDescription = "Nova walkie-talkie",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // Antenna light: blinks red while talking, green while a message plays.
                if (busy) {
                    Box(
                        Modifier
                            .offset(x = w * 0.80f, y = h * 0.055f)
                            .size(w * 0.11f)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf((if (talking) Color(0xFFFF4D6D) else Color(0xFF3BFF7A)).copy(alpha = pulse), Color.Transparent))),
                    )
                }
                // The visor word, glowing cyan like his eyes.
                Box(Modifier.offset(y = h * 0.205f).fillMaxWidth().height(h * 0.07f).padding(horizontal = w * 0.26f), contentAlignment = Alignment.Center) {
                    FitText(
                        when {
                            talking -> "TALKING"
                            sent -> "SENT ✓"
                            playingId != null -> ((radio.firstOrNull { it.id == playingId }?.name ?: "") + " SAYS").uppercase()
                            else -> "READY"
                        },
                        MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF22E3FF), blurRadius = 18f),
                        ),
                        color = Color(0xFF8FF8FF),
                    )
                }
                // The big push-to-talk button: hold to talk, let go to send.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(x = w * 0.27f, y = h * 0.53f)
                        .size(w * 0.46f)
                        .clip(CircleShape)
                        .pointerInput(me?.id) {
                            detectTapGestures(onPress = {
                                val who = me ?: return@detectTapGestures
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                    askMic.launch(Manifest.permission.RECORD_AUDIO)
                                    return@detectTapGestures
                                }
                                if (voice == null || !voice.start()) return@detectTapGestures
                                haptics.tap()
                                talking = true
                                tryAwaitRelease()
                                talking = false
                                val clip = voice.stop()
                                if (clip != null) {
                                    vm.sendRadio(who.id, radioName(who), clip)
                                    radioBeep()
                                    haptics.success()
                                    sent = true
                                } else {
                                    haptics.error()
                                }
                            })
                        },
                ) {
                    FitText(
                        if (talking) "LET GO\nTO SEND" else "HOLD\nTO TALK",
                        MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black, lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified),
                        color = Color.White,
                        maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(w * 0.05f),
                    )
                }
                Text(
                    "Talking as " + (me?.let { radioName(it) } ?: ""),
                    color = HQ.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        // The last few messages, newest first: tap one to hear it again.
        val recent = radio.takeLast(4).reversed()
        if (recent.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recent.forEach { msg -> RadioRow(msg, msg.id == playingId, mine = msg.device == vm.deviceId, haptics) {
                    if (voice == null) return@RadioRow
                    if (playingId == msg.id) { voice.stopPlaying(); playingId = null }
                    else { playingId = msg.id; voice.play(msg.clip) { playingId = null } }
                } }
            }
        } else {
            Text("No messages yet. Hold the button and say hi!", color = HQ.TextSecondary, modifier = Modifier.padding(vertical = 12.dp).align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun RadioRow(msg: RadioMessage, playing: Boolean, mine: Boolean, haptics: Haptics, onTap: () -> Unit) {
    val time = remember(msg.at) { DateTimeFormatter.ofPattern("h:mm a").format(Instant.ofEpochMilli(msg.at).atZone(ZoneId.systemDefault())) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(HQ.Glass)
            .background(if (playing) Shell.copy(alpha = 0.25f) else Color.Transparent)
            .clickable { haptics.tick(); onTap() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(if (playing) "⏸" else "▶", color = Shell, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(10.dp))
        FitText((if (mine) "You (" + msg.name + ")" else msg.name), MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(time, color = HQ.TextSecondary, style = MaterialTheme.typography.labelMedium)
    }
}
