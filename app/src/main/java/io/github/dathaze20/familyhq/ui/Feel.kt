package io.github.dathaze20.familyhq.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Money
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Text that shrinks itself until it fits, instead of wrapping into a tower or getting cut off.
 * This is what keeps every screen working on small phones and with big font or zoom settings.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
    minScale: Float = 0.55f,
) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    var ready by remember(text, style) { mutableStateOf(false) }
    Text(
        text,
        style = style.copy(
            fontSize = style.fontSize * scale,
            lineHeight = if (style.lineHeight.isSp) style.lineHeight * scale else style.lineHeight,
        ),
        color = color,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = if (scale <= minScale) TextOverflow.Ellipsis else TextOverflow.Clip,
        textAlign = textAlign,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.hasVisualOverflow && scale > minScale) scale = (scale * 0.9f).coerceAtLeast(minScale) else ready = true
        },
    )
}

/** Money that counts up (or down) to its new value, so earning feels like something. */
@Composable
fun CountUpMoney(cents: Long, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val shown by animateIntAsState(cents.toInt(), tween(900), label = "money")
    FitText(Money.format(shown.toLong()), style, modifier, color)
}

/**
 * Celebrations: confetti and a floating "+$0.25". Any screen fires one through [LocalCelebrate];
 * [CelebrationLayer] in AppRoot draws it over everything.
 */
@Stable
class Celebrate {
    var tick by mutableIntStateOf(0)
        private set
    var big by mutableStateOf(false)
        private set
    var label by mutableStateOf<String?>(null)
        private set

    fun small(label: String? = null) {
        big = false
        this.label = label
        tick++
    }

    fun huge(label: String? = null) {
        big = true
        this.label = label
        tick++
    }
}

val LocalCelebrate = staticCompositionLocalOf { Celebrate() }

private data class Bit(val angle: Float, val speed: Float, val spin: Float, val color: Color, val w: Float, val h: Float)

private val Party = listOf(HQ.Cyan, HQ.Violet, HQ.Pink, HQ.Gold, HQ.Green, HQ.Orange, Color.White)

@Composable
fun CelebrationLayer(c: Celebrate) {
    if (c.tick == 0) return
    val t = remember { Animatable(1f) }
    val bits = remember(c.tick) {
        val r = Random(c.tick)
        val n = if (c.big) 140 else 46
        List(n) {
            // Mostly upward fan for a small one, full burst for a big one.
            val spread = if (c.big) 6.283f else 2.2f
            val base = if (c.big) 0f else -1.571f - spread / 2
            Bit(base + r.nextFloat() * spread, 0.5f + r.nextFloat(), r.nextFloat() * 720f - 360f, Party[r.nextInt(Party.size)], 8f + r.nextFloat() * 10f, 5f + r.nextFloat() * 6f)
        }
    }
    LaunchedEffect(c.tick) {
        t.snapTo(0f)
        t.animateTo(1f, tween(if (c.big) 2200 else 1300, easing = LinearEasing))
    }
    val p = t.value
    if (p >= 1f) return
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val origin = if (c.big) Offset(size.width / 2, size.height * 0.42f) else Offset(size.width / 2, size.height * 0.82f)
            val reach = size.minDimension * (if (c.big) 0.75f else 0.55f)
            val gravity = size.height * 0.9f
            bits.forEach { b ->
                val d = reach * b.speed * p
                val x = origin.x + cos(b.angle) * d
                val y = origin.y + sin(b.angle) * d + gravity * p * p * 0.5f
                val a = (1f - p).coerceIn(0f, 1f)
                rotate(b.spin * p, Offset(x, y)) {
                    drawRect(b.color.copy(alpha = a), Offset(x - b.w / 2, y - b.h / 2), Size(b.w * density / 2, b.h * density / 2))
                }
            }
        }
        c.label?.let { label ->
            Text(
                label,
                style = TextStyle(fontSize = if (c.big) 44.sp else 34.sp, fontWeight = FontWeight.Black),
                color = HQ.Green,
                modifier = Modifier
                    .align(if (c.big) Alignment.Center else Alignment.BottomCenter)
                    .graphicsLayer {
                        translationY = -size.height * 2.5f * p - (if (c.big) 0f else 260f)
                        val s = 0.6f + 0.6f * kotlin.math.min(1f, p * 4f)
                        scaleX = s
                        scaleY = s
                    }
                    .alpha((1f - p * 1.1f).coerceIn(0f, 1f)),
            )
        }
    }
}


/**
 * Words that light up as they're read, like song lyrics following along. [part] is where this text
 * sits inside what's being read ([offset] = its first letter's position); words already said stay
 * bright, the word being said glows, the rest wait dimmed. Sizes itself to fit like [FitText].
 */
@Composable
fun KaraokeText(
    text: String,
    style: TextStyle,
    reading: Speaker.Reading?,
    whole: String,
    offset: Int,
    glow: Color,
    modifier: Modifier = Modifier,
    color: Color = HQ.TextPrimary,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
    minScale: Float = 0.55f,
) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    var ready by remember(text, style) { mutableStateOf(false) }
    val active = reading != null && reading.text == whole
    val said = if (active) (reading!!.start - offset).coerceIn(0, text.length) else 0
    val wordEnd = if (active) (reading!!.end - offset).coerceIn(0, text.length) else 0
    val shown = androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        if (active) {
            addStyle(androidx.compose.ui.text.SpanStyle(color = color), 0, said)
            if (wordEnd > said) {
                addStyle(androidx.compose.ui.text.SpanStyle(color = Color.White, background = glow.copy(alpha = 0.55f), fontWeight = androidx.compose.ui.text.font.FontWeight.Black), said, wordEnd)
            }
            addStyle(androidx.compose.ui.text.SpanStyle(color = color.copy(alpha = 0.45f)), wordEnd, text.length)
        }
    }
    Text(
        shown,
        style = style.copy(
            fontSize = style.fontSize * scale,
            lineHeight = if (style.lineHeight.isSp) style.lineHeight * scale else style.lineHeight,
        ),
        color = color,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = if (scale <= minScale) TextOverflow.Ellipsis else TextOverflow.Clip,
        textAlign = textAlign,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.hasVisualOverflow && scale > minScale) scale = (scale * 0.9f).coerceAtLeast(minScale) else ready = true
        },
    )
}
