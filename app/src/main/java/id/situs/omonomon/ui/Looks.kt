package id.situs.omonomon.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import id.situs.omonomon.DayPart
import id.situs.omonomon.Ghost

// The comic stage behind a ghost: the looks of app/styles/app.css of the website.

/** Dots [step] apart, the first at [first] (both in dp). */
private fun DrawScope.dots(color: Color, step: Float, radius: Float, first: Offset = Offset(step / 2, step / 2)) {
    val gap = step * density
    val (wide, high) = size
    val points = buildList {
        var y = first.y * density
        while (y < high + gap) {
            var x = first.x * density
            while (x < wide + gap) {
                add(Offset(x, y))
                x += gap
            }
            y += gap
        }
    }
    drawPoints(points, PointMode.Points, color, radius * 2 * density, StrokeCap.Round)
}

/** Slanted bands: [band] of every [step] is coloured (in dp, along the top). */
internal fun DrawScope.bands(color: Color, band: Float, step: Float, down: Boolean) {
    val h = size.height
    var x = if (down) -h else 0f
    val end = if (down) size.width else size.width + h
    while (x < end) {
        val to = x + band * density
        drawPath(Path().apply { moveTo(x, 0f); lineTo(to, 0f); lineTo(if (down) to + h else to - h, h); lineTo(if (down) x + h else x - h, h); close() }, color)
        x += step * density
    }
}

private fun DrawScope.moon(color: Color, x: Float, y: Float, radius: Float) = drawCircle(color, radius * density, Offset(size.width * x, size.height * y))

private fun DrawScope.paint(ghost: Ghost, look: String?, own: Boolean) {
    val accent = ghost.color
    fun base(part: Float = 0.28f) = drawRect(mix(accent, part, Color.White))
    when (look) {
        "stage-stripes" -> {
            base()
            bands(accent.copy(alpha = 0.35f), 14f, 31f, down = false)
        }
        "stage-grid" -> {
            drawRect(Color(0xFFFFFDF4))
            val step = 20 * density
            val line = accent.copy(alpha = 0.4f)
            generateSequence(0f) { it + step }.takeWhile { it < size.width }.forEach { drawRect(line, Offset(it, 0f), Size(density, size.height)) }
            generateSequence(0f) { it + step }.takeWhile { it < size.height }.forEach { drawRect(line, Offset(0f, it), Size(size.width, density)) }
        }
        "stage-stars" -> {
            drawRect(Color(0xFF1B1F3A))
            dots(Color.White, 37f, 1.2f)
            dots(Color(0xFFFFE9A8), 61f, 1.5f, Offset(48f, 52f))
        }
        "stage-dusk" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF3A2A4D), mix(accent, 0.45f, Color(0xFFF4A36B)))))
            moon(Color(0xFFFFF3C4), 0.78f, 0.2f, 19f)
        }
        else -> {
            base(if (own && ghost.id == "1") 0.35f else 0.28f)
            dots(accent.copy(alpha = if (own && ghost.id in setOf("2", "3")) 0.45f else 0.55f), 14f, 1.8f)
            if (own) when (ghost.id) {
                "1" -> moon(Color(0xFFFFF8D8), 0.8f, 0.18f, 23f)
                "2" -> generateSequence(0f) { it + 28 * density }.takeWhile { it < size.height }.forEach { drawRect(accent.copy(alpha = 0.35f), Offset(0f, it), Size(size.width, 2 * density)) }
                "3" -> listOf(Offset(18f, 27f) to 90f, Offset(84f, 72f) to 120f).forEach { (first, step) ->
                    generateSequence(first.y) { it + step }.takeWhile { it * density < size.height }.forEach { y ->
                        generateSequence(first.x) { it + step }.takeWhile { it * density < size.width }.forEach { x -> drawOval(mix(accent, 0.7f, Color.White), Offset((x - 7) * density, (y - 4) * density), Size(14 * density, 8 * density)) }
                    }
                }
                "4" -> drawPath(Path().apply { moveTo(size.width, size.height * 0.45f); lineTo(size.width, size.height); lineTo(0f, size.height); lineTo(0f, size.height * 0.78f); close() }, accent.copy(alpha = 0.4f))
            }
        }
    }
    when (DayPart.at(System.currentTimeMillis())) { // it is late in Jakarta
        DayPart.NIGHT -> drawRect(Color(0x4D0C0C30))
        DayPart.EVENING -> drawRect(Color(0x1A461E46))
        else -> {}
    }
}

/** [look] is what is worn from the shop; [own]: her own look, a present of the bond. */
fun Modifier.stage(ghost: Ghost, look: String?, own: Boolean): Modifier = drawBehind { paint(ghost, look, own) }
