package id.situs.omonomon.ui

import android.graphics.BitmapFactory
import android.provider.Settings
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.situs.omonomon.Ghost
import id.situs.omonomon.R
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The colours of the website (app/styles/app.css), which has one theme only: dark.
val Back = Color(0xFF1B1D23)
val Ink = Color(0xFF14151A)
val Words = Color(0xFFE4E7ED)
val Muted = Color(0xFF8A92A1)
val Soft = Color(0xFFCFD4DE)
val Preview = Color(0xFFB6BCC9)
val Panel = Color(0xFF262932)
val RowBack = Color(0xFF20232B)
val Line = Color(0xFF2A2D36)
val Edge = Color(0xFF3A3E4A)
val Menu = Color(0xFF2B2F39)
val MenuLine = Color(0xFF3D4250)
val Paper = Color(0xFFEEF1F8)
val Candle = Color(0xFFFFB454)
val Good = Color(0xFF7BD88F)
val Bad = Color(0xFFFF6B81)
val LinkInk = Color(0xFFC9B3EE)
val Brand = Color(0xFFA47FD0)

/** Every page is this wide at most. */
val PAGE = 520.dp

val Comic = FontFamily(Font(R.font.comic_neue, FontWeight.Bold))

val Ghost.color get() = Color(accent)

/** [part] of [a], the rest [b]: color-mix(in srgb, a part, b). */
fun mix(a: Color, part: Float, b: Color) = Color(a.red * part + b.red * (1 - part), a.green * part + b.green * (1 - part), a.blue * part + b.blue * (1 - part))

fun type(size: TextUnit = 16.sp, color: Color = Words, weight: FontWeight = FontWeight.Normal, line: Float = 1.4f, family: FontFamily = FontFamily.Default) = TextStyle(
    color = color, fontSize = size, fontWeight = weight, fontFamily = family, lineHeight = size * line,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

fun comic(size: TextUnit = 16.sp, color: Color = Words, line: Float = 1.35f) = type(size, color, FontWeight.Bold, line, Comic)

@Composable
fun Label(text: String, modifier: Modifier = Modifier, style: TextStyle = type(), maxLines: Int = Int.MAX_VALUE) =
    BasicText(text, modifier, style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** The small title over a part of a page. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Label(text.uppercase(Locale.ROOT), modifier.padding(top = 18.dp, bottom = 8.dp).semantics { heading() }, type(13.6.sp, Muted, FontWeight.Bold).copy(letterSpacing = 0.8.sp))

@Composable
fun Icon(@DrawableRes icon: Int, tint: Color, size: Dp = 21.dp) = Image(painterResource(icon), null, Modifier.size(size), colorFilter = ColorFilter.tint(tint))

@Composable
fun IconButton(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, tint: Color = Words, back: Color = Color.Transparent, icons: Dp = 22.dp, onClick: () -> Unit) = Box(
    modifier.size(44.dp).clip(CircleShape).background(back).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { Icon(icon, tint, icons) }

/** A button with a thin line around it. */
@Composable
fun Outlined(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, faint: Boolean = !enabled, onClick: () -> Unit) {
    val part = if (faint) 0.55f else 1f
    Box(
        modifier.clip(CircleShape).border(1.dp, Muted.copy(alpha = part), CircleShape).clickable(enabled, role = Role.Button, onClick = onClick).heightIn(min = 36.dp).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, style = type(13.sp, Words.copy(alpha = part)), maxLines = 1) }
}

/** The bar on top of a page, with the way back. */
@Composable
fun AppBar(title: String, back: String?, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (back != null) IconButton(R.drawable.ic_arrow_left, back, onClick = onBack)
    Label(title, Modifier.weight(1f).padding(start = if (back == null) 10.dp else 0.dp).semantics { heading() }, type(20.sp, weight = FontWeight.Bold), maxLines = 1)
    actions()
}

/** Whether the phone is set to show no animations. */
@Composable
fun isStill(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

// ---- pictures ----

private val art = mutableMapOf<String, ImageBitmap>()

/** A picture of the app itself: face-, head- or stage- and the ghost's number. */
@Composable
fun Art(name: String, modifier: Modifier = Modifier, label: String? = null) {
    val context = LocalContext.current
    val picture = remember(name) { art.getOrPut(name) { context.assets.open("$name.webp").use { BitmapFactory.decodeStream(it) }.asImageBitmap() } }
    Image(picture, label, modifier, contentScale = ContentScale.Fit)
}

/** Her face in a circle. [line] is the ring around it. */
@Composable
fun Face(ghost: Ghost, size: Dp, modifier: Modifier = Modifier, line: Dp = 0.dp, head: Boolean = false, frame: String? = null) = Art(
    if (head) "head-${ghost.id}" else "face-${ghost.id}",
    modifier.frame(frame).size(size).clip(CircleShape).background(Paper).then(if (line > 0.dp) Modifier.border(line, ghost.color, CircleShape) else Modifier),
)

private val FRAMES = mapOf(
    "frame-gold" to listOf(0xFFF5C542), "frame-ember" to listOf(0xFFFF7A45), "frame-moon" to listOf(0xFFCFE3FF), "frame-rainbow" to listOf(0xFFFF6B9D, 0xFFFFD166, 0xFF6BD6FF),
    "frame-ribbon-1" to listOf(0xFFA47FD0), "frame-ribbon-2" to listOf(0xFF4EC9B0), "frame-ribbon-3" to listOf(0xFFF28FB5), "frame-ribbon-4" to listOf(0xFF8FD16B),
)

/** A profile frame from the shop: rings around the picture, with a glow. */
private fun Modifier.frame(id: String?): Modifier {
    val rings = FRAMES[id]?.map(::Color) ?: return this
    return drawBehind {
        val radius = size.minDimension / 2
        val ring = 3.dp.toPx()
        if (rings.size == 1) {
            val far = radius + 14.dp.toPx()
            drawCircle(Brush.radialGradient(radius / far to rings[0].copy(alpha = 0.6f), 1f to Color.Transparent, center = center, radius = far), far)
        }
        rings.forEachIndexed { i, color -> drawCircle(color, radius + ring * (i + 0.5f), style = Stroke(ring + 0.5f)) }
    }
}

private val web = object : LruCache<String, ImageBitmap>(48 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = maxOf(1, value.width * value.height / 256) // KB, at 4 bytes a pixel
}

/** [failed]: it cannot be had. Until it is there, both are empty. */
class WebPicture(val image: ImageBitmap?, val failed: Boolean)

/** A picture from the web, at most about [width] pixels wide. */
@Composable
fun webPicture(url: String, width: Int): WebPicture {
    val state by produceState(WebPicture(web[url], false), url) {
        if (value.image != null) return@produceState
        val image = withContext(Dispatchers.IO) {
            runCatching {
                val conn = URL(url).openConnection().apply { connectTimeout = 15_000; readTimeout = 20_000 }
                val bytes = conn.getInputStream().use { it.readBytes() }
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
                var small = 1
                while (size.outWidth / (small * 2) >= width) small *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = small })?.asImageBitmap()
            }.getOrNull()
        }
        if (image != null) web.put(url, image)
        value = WebPicture(image, image == null)
    }
    return state
}

/** A progress bar with [part] of it done. */
@Composable
fun Bar(part: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) = Box(
    modifier.fillMaxWidth().clip(CircleShape).background(Edge).drawBehind { drawRect(color, Offset.Zero, size.copy(width = size.width * part)) }.heightIn(min = height),
)
