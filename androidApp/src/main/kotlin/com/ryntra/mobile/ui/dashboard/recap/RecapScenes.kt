package com.ryntra.mobile.ui.dashboard.recap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.ryntra.mobile.ui.theme.RyntraDesign
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.graphics.Canvas as BitmapCanvas

/**
 * The art behind each story. Every scene says something about its figure (arrows fall
 * for downloads, waves run for the months, light falls on the project of the year) and
 * moves slowly on its own clock; with reduced motion it holds one still frame.
 */
internal enum class RecapScene { Burst, Poster, Arrows, Waves, Spotlight, Podium, Ripples, Blocks, Confetti, Orbits }

@Composable
internal fun RecapBackdrop(palette: RecapPalette, scene: RecapScene, modifier: Modifier = Modifier) {
    val time = rememberSceneTime(isAnimated = !RyntraDesign.motion.isReduced)
    val grain = rememberGrain()
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(palette.base)
        val t = time.value
        when (scene) {
            RecapScene.Burst -> drawBurst(palette, t)
            RecapScene.Poster -> drawSeal(palette, t, center = at(0.98f, 0.4f), radius = unit * 0.62f)
            RecapScene.Arrows -> drawArrows(palette, t)
            RecapScene.Waves -> drawWaves(palette, t)
            RecapScene.Spotlight -> drawSpotlight(palette, t)
            RecapScene.Podium -> drawPodium(palette, t)
            RecapScene.Ripples -> drawRipples(palette, t)
            RecapScene.Blocks -> drawBlocks(palette, t)
            RecapScene.Confetti -> drawConfetti(palette, t)
            RecapScene.Orbits -> drawOrbits(palette, t)
        }
        drawRect(
            Brush.radialGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)),
                center = center,
                radius = hypot(size.width, size.height) * 0.6f,
            ),
        )
        drawRect(grain, alpha = GRAIN_ALPHA)
    }
}

/** Seconds since the scene appeared, read in the draw phase so a frame only redraws. */
@Composable
private fun rememberSceneTime(isAnimated: Boolean): State<Float> = produceState(STILL_FRAME_SECONDS, isAnimated) {
    if (!isAnimated) return@produceState
    val start = withFrameNanos { it }
    while (true) {
        withFrameNanos { frame -> value = STILL_FRAME_SECONDS + (frame - start) / 1_000_000_000f }
    }
}

/** Film grain, tiled from one small noise texture built once. */
@Composable
private fun rememberGrain(): ShaderBrush = remember {
    val bitmap = ImageBitmap(GRAIN_SIZE, GRAIN_SIZE)
    val canvas = BitmapCanvas(bitmap)
    val random = Random(GRAIN_SEED)
    val light = ArrayList<Offset>()
    val dark = ArrayList<Offset>()
    repeat(GRAIN_SIZE * GRAIN_SIZE / 2) {
        val point = Offset(random.nextInt(GRAIN_SIZE) + 0.5f, random.nextInt(GRAIN_SIZE) + 0.5f)
        if (random.nextBoolean()) light += point else dark += point
    }
    canvas.drawPoints(PointMode.Points, light, Paint().apply { color = Color.White })
    canvas.drawPoints(PointMode.Points, dark, Paint().apply { color = Color.Black })
    ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
}

private val DrawScope.unit: Float get() = min(size.width, size.height)

private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

/** A soft many-lobed seal, the shape bold recap posters keep coming back to. */
private fun cookie(center: Offset, radius: Float, lobes: Int, depth: Float, rotation: Float): Path = Path().apply {
    val steps = 180
    for (step in 0..steps) {
        val angle = 2 * PI.toFloat() * step / steps
        val r = radius * (1f + depth * cos(lobes * angle))
        val x = center.x + r * cos(angle + rotation)
        val y = center.y + r * sin(angle + rotation)
        if (step == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun sparkle(center: Offset, radius: Float): Path = Path().apply {
    moveTo(center.x, center.y - radius)
    quadraticTo(center.x, center.y, center.x + radius, center.y)
    quadraticTo(center.x, center.y, center.x, center.y + radius)
    quadraticTo(center.x, center.y, center.x - radius, center.y)
    quadraticTo(center.x, center.y, center.x, center.y - radius)
    close()
}

private fun DrawScope.drawSparkles(color: Color, t: Float, spots: List<Offset>, scale: Float = 1f) {
    spots.forEachIndexed { index, spot ->
        val twinkle = 0.5f + 0.5f * sin(t * 1.7f + index * 1.9f)
        drawPath(
            sparkle(at(spot.x, spot.y), unit * 0.03f * scale * (0.55f + 0.45f * twinkle)),
            color.copy(alpha = 0.3f + 0.6f * twinkle),
        )
    }
}

private fun DrawScope.drawBurst(p: RecapPalette, t: Float) {
    drawSeal(p, t)
    val small = at(0.08f, 0.1f)
    drawPath(cookie(small, unit * 0.15f, lobes = 8, depth = 0.1f, rotation = -t * 0.3f), p.shapes[2])
    drawCircle(p.shapes[1], unit * 0.035f, at(0.86f, 0.16f) + Offset(0f, sin(t * 1.1f) * unit * 0.02f))
}

/** The big rotating seal, in the corner unless a layout asks for it elsewhere. */
private fun DrawScope.drawSeal(
    p: RecapPalette,
    t: Float,
    center: Offset = at(1.02f, 1.04f),
    radius: Float = unit * 0.58f,
) {
    val big = center
    val bigRadius = radius
    for (ring in 1..3) {
        drawCircle(
            color = p.ink.copy(alpha = 0.09f),
            radius = bigRadius * (1.08f + 0.16f * ring) + sin(t * 0.8f + ring) * unit * 0.012f,
            center = big,
            style = Stroke(width = unit * 0.004f),
        )
    }
    drawPath(
        cookie(big, bigRadius, lobes = 12, depth = 0.055f, rotation = t * 0.1f),
        Brush.linearGradient(listOf(p.shapes[1], p.shapes[0]), start = big - Offset(bigRadius, bigRadius), end = big),
    )
    drawCircle(p.base.copy(alpha = 0.2f), bigRadius * 0.62f, big, style = Stroke(width = unit * 0.03f))
    drawCircle(p.base.copy(alpha = 0.2f), bigRadius * 0.36f, big, style = Stroke(width = unit * 0.03f))
    drawSparkles(p.ink, t, listOf(Offset(0.72f, 0.1f), Offset(0.18f, 0.32f), Offset(0.9f, 0.48f), Offset(0.42f, 0.9f)))
}

private fun DrawScope.drawArrows(p: RecapPalette, t: Float) {
    val tray = at(0.1f, 1.02f)
    drawCircle(p.shapes[1], unit * 0.5f, tray)
    drawCircle(p.shapes[0].copy(alpha = 0.25f), unit * 0.68f, tray, style = Stroke(width = unit * 0.012f))
    drawCircle(p.shapes[0].copy(alpha = 0.15f), unit * 0.84f, tray, style = Stroke(width = unit * 0.012f))

    val spacing = size.height * 0.26f
    val length = size.height * 0.11f
    val stroke = Stroke(width = unit * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    listOf(0.14f, 0.38f, 0.62f, 0.86f).forEachIndexed { column, x ->
        val speed = size.height * (0.05f + 0.022f * (column % 3))
        val offset = (t * speed + column * spacing * 0.41f) % spacing
        var y = offset - spacing
        while (y < size.height + spacing) {
            val top = Offset(size.width * x, y)
            val tip = top + Offset(0f, length)
            val wing = length * 0.4f
            val arrow = Path().apply {
                moveTo(top.x, top.y)
                lineTo(tip.x, tip.y)
                moveTo(tip.x - wing, tip.y - wing)
                lineTo(tip.x, tip.y)
                lineTo(tip.x + wing, tip.y - wing)
            }
            drawPath(arrow, p.shapes[0].copy(alpha = 0.12f), style = stroke)
            y += spacing
        }
    }
}

private fun DrawScope.drawWaves(p: RecapPalette, t: Float) {
    drawCircle(p.shapes[2], unit * 0.55f, at(1.05f, 0.5f) + Offset(0f, sin(t * 0.4f) * unit * 0.03f))
    drawCircle(p.shapes[0].copy(alpha = 0.35f), unit * 0.18f, at(0.04f, 0.42f))
    val stroke = Stroke(width = unit * 0.02f, cap = StrokeCap.Round)
    listOf(0.05f, 0.79f).forEach { band ->
        for (ribbon in 0 until 5) {
            val baseline = size.height * (band + ribbon * 0.036f)
            val amplitude = size.height * 0.024f
            val frequency = 1.3f + ribbon * 0.17f
            val wave = Path()
            val steps = 64
            for (step in 0..steps) {
                val x = size.width * step / steps
                val y = baseline + amplitude * sin(
                    x / size.width * 2 * PI.toFloat() * frequency + t * (1.1f + ribbon * 0.13f) + ribbon * 0.7f,
                )
                if (step == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
            }
            val color = lerp(p.shapes[0], p.shapes[1], ribbon / 4f)
            drawPath(wave, color.copy(alpha = 0.95f - ribbon * 0.14f), style = stroke)
        }
    }
}

private fun DrawScope.drawSpotlight(p: RecapPalette, t: Float) {
    val origin = at(0.5f, -0.14f)
    val length = size.height * 1.5f
    val sway = sin(t * 0.35f) * 0.12f
    val rays = 11
    val spread = 1.9f
    val width = 0.075f
    val glow = Brush.radialGradient(
        listOf(p.shapes[0].copy(alpha = 0.6f), p.shapes[0].copy(alpha = 0f)),
        center = origin,
        radius = length,
    )
    for (ray in 0 until rays) {
        val angle = PI.toFloat() / 2 - spread / 2 + spread * ray / (rays - 1) + sway
        val beam = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(origin.x + cos(angle - width) * length, origin.y + sin(angle - width) * length)
            lineTo(origin.x + cos(angle + width) * length, origin.y + sin(angle + width) * length)
            close()
        }
        drawPath(beam, glow)
    }
    val sun = at(0.8f, 0.3f)
    val radius = unit * 0.2f * (1f + 0.03f * sin(t * 1.2f))
    drawCircle(p.shapes[1], radius * 1.25f, sun)
    drawCircle(p.shapes[0], radius, sun)
    drawCircle(p.shapes[2].copy(alpha = 0.3f), radius * 1.6f, sun, style = Stroke(width = unit * 0.006f))
    drawCircle(p.shapes[2].copy(alpha = 0.18f), radius * 2f, sun, style = Stroke(width = unit * 0.006f))
    drawSparkles(p.ink, t, listOf(Offset(0.12f, 0.2f), Offset(0.64f, 0.12f), Offset(0.9f, 0.62f), Offset(0.2f, 0.86f)))
}

private fun DrawScope.drawPodium(p: RecapPalette, t: Float) {
    val stripe = unit * 0.07f
    val period = stripe * 2.4f
    val shift = (t * unit * 0.03f) % period
    val reach = hypot(size.width, size.height)
    rotate(-28f, pivot = center) {
        var x = -reach + shift
        while (x < reach) {
            drawRect(p.shapes[0].copy(alpha = 0.07f), Offset(center.x + x, center.y - reach), Size(stripe, reach * 2))
            x += period
        }
    }
    // Second, first and third place, left to right, the way podiums stand
    val places = listOf(Triple(0.26f, 0.1f, p.shapes[0]), Triple(0.5f, 0.15f, p.shapes[1]), Triple(0.74f, 0.07f, p.shapes[2]))
    val blockWidth = size.width * 0.22f
    places.forEachIndexed { index, (x, height, color) ->
        val rise = size.height * height * (0.94f + 0.06f * sin(t * 0.9f + index))
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * x - blockWidth / 2, size.height - rise),
            size = Size(blockWidth, rise + unit * 0.05f),
            cornerRadius = CornerRadius(unit * 0.035f),
        )
    }
    drawSparkles(p.shapes[1], t, listOf(Offset(0.5f, 0.78f), Offset(0.84f, 0.14f), Offset(0.1f, 0.3f)), scale = 1.2f)
}

private fun DrawScope.drawRipples(p: RecapPalette, t: Float) {
    val gap = unit * 0.065f
    val dots = ArrayList<Offset>()
    var y = gap / 2
    while (y < size.height) {
        var x = gap / 2
        while (x < size.width) {
            dots += Offset(x, y)
            x += gap
        }
        y += gap
    }
    drawPoints(dots, PointMode.Points, p.ink.copy(alpha = 0.12f), strokeWidth = unit * 0.009f, cap = StrokeCap.Round)

    val source = at(0.84f, 0.86f)
    val waves = 7
    repeat(waves) { index ->
        val phase = (t * 0.14f + index / waves.toFloat()) % 1f
        drawCircle(
            color = p.ink.copy(alpha = (1f - phase) * 0.45f),
            radius = unit * 0.1f + phase * unit * 1.35f,
            center = source,
            style = Stroke(width = unit * 0.008f),
        )
    }
    drawCircle(p.shapes[1], unit * 0.15f * (1f + 0.05f * sin(t * 2f)), source)
    drawCircle(p.shapes[0], unit * 0.07f, source)

    val echo = at(0.1f, 0.12f)
    repeat(3) { index ->
        val phase = (t * 0.2f + index / 3f) % 1f
        drawCircle(p.shapes[0].copy(alpha = (1f - phase) * 0.5f), unit * 0.03f + phase * unit * 0.3f, echo, style = Stroke(width = unit * 0.006f))
    }
    drawCircle(p.shapes[0], unit * 0.03f, echo)
}

private fun DrawScope.drawBlocks(p: RecapPalette, t: Float) {
    val edge = unit * 0.085f
    val origin = at(0.7f, 0.1f)
    // Stack heights on a 3x3 grid, read back to front
    val stacks = listOf(listOf(3, 2, 1), listOf(2, 1, 0), listOf(1, 0, 1))
    val cells = (0 until 3).flatMap { i -> (0 until 3).map { j -> i to j } }.sortedBy { (i, j) -> i + j }
    cells.forEach { (i, j) ->
        val height = stacks[i][j]
        for (level in 0..height) {
            val isTop = level == height
            val bob = if (isTop) sin(t * 1.3f + i + j * 1.7f) * edge * 0.12f else 0f
            val top = origin + Offset((i - j) * edge * 0.866f, (i + j) * edge * 0.5f - level * edge + bob)
            drawCube(top, edge, p)
        }
    }
    listOf(Triple(0.14f, 0.84f, 0.9f), Triple(0.9f, 0.9f, 0.6f), Triple(0.1f, 0.14f, 0.5f), Triple(0.5f, 0.94f, 0.45f))
        .forEachIndexed { index, (x, y, scale) ->
            val float = sin(t * 0.9f + index * 2.1f) * unit * 0.025f
            drawCube(at(x, y) + Offset(0f, float), edge * scale, p)
        }
}

/** An isometric block whose top face is centred on [top]. */
private fun DrawScope.drawCube(top: Offset, edge: Float, p: RecapPalette) {
    val dx = edge * 0.866f
    val half = edge * 0.5f
    fun face(points: List<Offset>) = Path().apply {
        moveTo(points[0].x, points[0].y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    val north = top + Offset(0f, -half)
    val east = top + Offset(dx, 0f)
    val south = top + Offset(0f, half)
    val west = top + Offset(-dx, 0f)
    drawPath(face(listOf(west, south, south + Offset(0f, edge), west + Offset(0f, edge))), p.shapes[1])
    drawPath(face(listOf(east, south, south + Offset(0f, edge), east + Offset(0f, edge))), p.shapes[2])
    drawPath(face(listOf(north, east, south, west)), p.shapes[0])
    drawPath(face(listOf(north, east, south, west)), p.base.copy(alpha = 0.25f), style = Stroke(width = edge * 0.03f))
}

private class ConfettiPiece(
    val x: Float,
    val start: Float,
    val speed: Float,
    val size: Float,
    val spin: Float,
    val phase: Float,
    val isRound: Boolean,
    val color: Int,
)

private val confetti = Random(CONFETTI_SEED).let { random ->
    List(CONFETTI_COUNT) {
        ConfettiPiece(
            x = random.nextFloat(),
            start = random.nextFloat(),
            speed = 0.04f + random.nextFloat() * 0.06f,
            size = 0.018f + random.nextFloat() * 0.022f,
            spin = (random.nextFloat() - 0.5f) * 3f,
            phase = random.nextFloat() * 6.28f,
            isRound = random.nextInt(4) == 0,
            color = random.nextInt(4),
        )
    }
}

private fun DrawScope.drawConfetti(p: RecapPalette, t: Float) {
    val star = at(0.84f, 0.16f)
    rotate(t * 18f, pivot = star) {
        drawPath(sparkle(star, unit * 0.2f), p.shapes[0])
    }
    drawCircle(p.shapes[1], unit * 0.34f, at(-0.05f, 0.98f))
    drawCircle(p.shapes[1].copy(alpha = 0.3f), unit * 0.46f, at(-0.05f, 0.98f), style = Stroke(width = unit * 0.012f))
    val travel = size.height * 1.2f
    confetti.forEach { piece ->
        val y = (piece.start * travel + t * piece.speed * size.height) % travel - size.height * 0.1f
        val x = piece.x * size.width + sin(t * 1.2f + piece.phase) * unit * 0.03f
        val side = unit * piece.size
        val color = p.shapes[piece.color % p.shapes.size].copy(alpha = 0.85f)
        val position = Offset(x, y)
        rotate(degrees = (t * piece.spin + piece.phase) * 57.3f, pivot = position) {
            if (piece.isRound) {
                drawCircle(color, side / 2, position)
            } else {
                drawRoundRect(
                    color = color,
                    topLeft = position - Offset(side / 2, side * 0.3f),
                    size = Size(side, side * 0.6f),
                    cornerRadius = CornerRadius(side * 0.12f),
                )
            }
        }
    }
}

private fun DrawScope.drawOrbits(p: RecapPalette, t: Float) {
    val core = at(0.72f, 0.26f)
    drawCircle(
        Brush.radialGradient(listOf(p.shapes[1].copy(alpha = 0.3f), Color.Transparent), core, unit * 0.7f),
        radius = unit * 0.7f,
        center = core,
    )
    rotate(-18f, pivot = core) {
        for (orbit in 0 until 3) {
            val rx = unit * (0.3f + orbit * 0.15f)
            val ry = rx * 0.38f
            drawOval(
                color = p.shapes[1].copy(alpha = 0.25f),
                topLeft = core - Offset(rx, ry),
                size = Size(rx * 2, ry * 2),
                style = Stroke(width = unit * 0.004f),
            )
            repeat(2) { coin ->
                val angle = t * (0.5f - orbit * 0.12f) + coin * PI.toFloat() + orbit
                val depth = (sin(angle) + 1f) / 2f
                drawCoin(core + Offset(cos(angle) * rx, sin(angle) * ry), unit * 0.035f * (0.7f + 0.5f * depth), p.shapes[0])
            }
        }
    }
    drawCoin(core, unit * 0.1f * (1f + 0.03f * sin(t * 1.4f)), p.shapes[0])
    drawSparkles(p.shapes[0], t, listOf(Offset(0.12f, 0.12f), Offset(0.9f, 0.6f), Offset(0.3f, 0.9f)))
}

private fun DrawScope.drawCoin(center: Offset, radius: Float, gold: Color) {
    drawCircle(lerp(gold, Color.Black, 0.3f), radius, center + Offset(radius * 0.12f, radius * 0.12f))
    drawCircle(gold, radius, center)
    drawCircle(lerp(gold, Color.Black, 0.22f), radius * 0.7f, center, style = Stroke(width = radius * 0.13f))
    drawCircle(Color.White.copy(alpha = 0.4f), radius * 0.22f, center - Offset(radius * 0.38f, radius * 0.38f))
}

// The still frame shown with reduced motion: late enough that ripples and confetti are spread out
private const val STILL_FRAME_SECONDS = 4f
private const val GRAIN_SIZE = 160
private const val GRAIN_SEED = 7
private const val GRAIN_ALPHA = 0.07f
private const val CONFETTI_SEED = 11
private const val CONFETTI_COUNT = 40
