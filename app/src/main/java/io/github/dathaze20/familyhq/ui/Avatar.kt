package io.github.dathaze20.familyhq.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream

/** The round profile picture, ringed in the member's color. Falls back to their initial. */
@Composable
fun Avatar(name: String, avatar: String?, color: Color, size: Dp, ring: Dp = 4.dp, holo: Boolean = false) {
    val emoji = avatar?.removePrefix(EMOJI_PREFIX)?.takeIf { avatar.startsWith(EMOJI_PREFIX) }
    val image: ImageBitmap? = remember(avatar) { avatar?.takeIf { emoji == null }?.let(::decodeAvatar) }
    Box(
        modifier = Modifier
            .size(size)
            .then(
                // Holographic ring: the person's color sweeping into white light and back.
                if (holo) Modifier.border(ring, androidx.compose.ui.graphics.Brush.sweepGradient(listOf(color, Color.White.copy(alpha = 0.85f), color, HQ.Violet, color)), CircleShape)
                else Modifier.border(ring, color, CircleShape),
            )
            .padding(ring + 3.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        if (emoji != null) {
            Text(emoji, fontSize = (size.value * 0.5f).sp)
        } else if (image != null) {
            Image(
                bitmap = image,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Text(
                text = name.take(1).uppercase(),
                color = color,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.4f).sp,
            )
        }
    }
}

/** A profile picture can be a character emoji instead of a photo: stored as "emoji:🦖". */
const val EMOJI_PREFIX = "emoji:"

/** Characters kids can be. Bright, fun, no brands. */
val AvatarEmojis = listOf(
    "🦖", "🦈", "🐯", "🦁", "🐼", "🦊", "🐺", "🐲", "🦄", "🐙", "🦅", "🐸",
    "🚀", "🛸", "🤖", "👾", "🎮", "⚽", "🏀", "🏈", "🛹", "🎸", "🔥", "⚡",
    "🌟", "🌈", "🍕", "🍩", "😎", "🥷", "🦸", "🧙",
)

private fun decodeAvatar(b64: String): ImageBitmap? = try {
    val bytes = Base64.decode(b64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
} catch (_: Exception) {
    null
}

/**
 * Turns a picked photo into a small square JPEG, base64. About 20 to 40 KB, which keeps
 * profile pictures in Firestore and avoids a paid Storage bucket.
 */
fun encodeAvatar(context: Context, uri: Uri, side: Int = 320): String? = try {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val full = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val w = info.size.width
        val h = info.size.height
        val scale = side.toFloat() / minOf(w, h)
        if (scale < 1f) decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
    }
    val s = minOf(full.width, full.height)
    val square = Bitmap.createBitmap(full, (full.width - s) / 2, (full.height - s) / 2, s, s)
    val out = ByteArrayOutputStream()
    square.compress(Bitmap.CompressFormat.JPEG, 82, out)
    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
} catch (_: Exception) {
    null
}
