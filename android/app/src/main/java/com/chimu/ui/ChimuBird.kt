package com.chimu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.withFrameMillis

/*
 * The perch-shaped Chimu (DESIGN.md -> Mascot -> The perch shape): a plump pear body, two tail feathers, a crown of three
 * feathers and side wings. No halo and no outline; the only dark thing under it is a soft ground shadow. The face is the
 * Peek face (oval eyes with a glint, cheeks, a beak that is also the mouth). The artwork is drawn in the design's own
 * units: the body is about 184 wide and the whole bird, tail feathers included, fills x 12..243 and y 31..281.
 *
 * Compose has no blur, so the soft wing shadows from the design canvas are left out and the cheeks, rim light and ground
 * shadow are round gradients squeezed into ovals instead.
 */

private val Ink = Color(0xFF10182F)
private val BeakInk = Color(0xFF2A3358)
private val CheekPink = Color(0xFFEBC6E0)
private val RimLight = Color(0xFFE2D3F2)
private val AmbientShade = Color(0xFFCDB9E3)
private val Lavender = Color(0xFFB295C9)
private val Rose = Color(0xFFE2A9CA)

private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

private val BodyPath = svg("M104 56C154 56 190 90 193 136C196 180 184 220 150 239C132 248 76 248 58 239C24 220 12 180 15 136C18 90 54 56 104 56Z")
private val TailLong = svg("M140 218C164 232 196 252 216 270C220 274 214 280 208 276C184 262 158 244 134 230Z")
private val TailShort = svg("M146 206C174 212 212 228 238 246C243 250 239 257 232 255C204 245 170 232 142 222Z")
private val WingDown = svg("M32 124C14 148 12 190 34 224C46 214 58 192 60 166C61 148 52 132 32 124Z")
private val WingUp = svg("M0 0C-15 6-21 40-12 74C-6 88 6 88 12 74C21 40 15 6 0 0Z")
private val TuftPaths = listOf(
    svg("M94 64C88 54 80 50 72 52C80 56 86 60 88 67Z"),
    svg("M110 62C114 50 124 44 134 46C126 50 120 56 118 64Z"),
    svg("M100 62C94 46 100 34 112 31C107 40 106 50 110 61Z"),
)
private val FeetPath = svg("M90 236L87 252M87 252L81 254M87 252L91 255M118 236L121 252M121 252L127 254M121 252L117 255")
private val HappyEyes = svg("M70 134Q79 121 88 134M118 134Q127 121 136 134")
private val BeakShut = svg("M95.5 139Q103 135.5 110.5 139Q106 150 103 150Q100 150 95.5 139Z")
private val BeakUpper = svg("M95 138Q103 134.5 111 138Q107 143.5 103 143.5Q99 143.5 95 138Z")
private val BeakLower = svg("M98.5 146Q103 144.5 107.5 146Q105.5 152.5 103 152.5Q100.5 152.5 98.5 146Z")
private val SparkPath = svg("M0-10Q1.8-1.8 10 0Q1.8 1.8 0 10Q-1.8 1.8-10 0Q-1.8-1.8 0-10Z")
private val HeartPath = svg("M0 12C-9 6-14 1-14-5c0-4 3-7 7-7 3 0 5 2 7 4 2-2 4-4 7-4 4 0 7 3 7 7 0 6-5 11-14 17z")

/** A gradient laid across a shape's bounding box, the way the design's SVG gradients are (0 to 1 on each side). */
private fun Path.linearBrush(x1: Float, y1: Float, x2: Float, y2: Float, vararg stops: Pair<Float, Color>): Brush {
    val b = getBounds()
    return Brush.linearGradient(
        *stops,
        start = Offset(b.left + x1 * b.width, b.top + y1 * b.height),
        end = Offset(b.left + x2 * b.width, b.top + y2 * b.height),
    )
}

private fun Path.radialBrush(cx: Float, cy: Float, r: Float, vararg stops: Pair<Float, Color>): Brush {
    val b = getBounds()
    return Brush.radialGradient(
        *stops,
        center = Offset(b.left + cx * b.width, b.top + cy * b.height),
        radius = r * (b.width + b.height) / 2f,
    )
}

private val BodyBrush = Brush.radialGradient(
    0f to Color(0xFFFFFFFF), 0.55f to Color(0xFFFEFDFF), 0.84f to Color(0xFFF1EBF8), 1f to Color(0xFFDCCFEC),
    center = Offset(82f, 104f), radius = 156f,
)
private val WingDownBrush = WingDown.linearBrush(.3f, 0f, .7f, 1f, 0f to Color(0xFFFFFFFF), .5f to Color(0xFFF3EDF9), 1f to Color(0xFFD3C3E8))
private val WingUpBrush = WingUp.linearBrush(.3f, 0f, .7f, 1f, 0f to Color(0xFFFFFFFF), .5f to Color(0xFFF3EDF9), 1f to Color(0xFFD3C3E8))
private val TailLongBrush = TailLong.linearBrush(0f, 0f, 1f, .4f, 0f to Color(0xFFF8F4FC), .55f to Color(0xFFE2D6F0), 1f to Color(0xFFBDA7D8))
private val TailShortBrush = TailShort.linearBrush(0f, 0f, 1f, .4f, 0f to Color(0xFFF8F4FC), .55f to Color(0xFFE2D6F0), 1f to Color(0xFFBDA7D8))
private val TuftBrushes = TuftPaths.map {
    it.radialBrush(.4f, .3f, .8f, 0f to Color(0xFFFFFFFF), .65f to Color(0xFFF2ECF8), 1f to Color(0xFFD6C8EA))
}

/** Which way the wings are. */
enum class PerchWings {
    /** Both wings hang at the sides and flutter now and then. */
    Down,

    /** The right wing is up and waves, the left hangs. */
    WaveRight,

    /** Both wings are up and swing while the bird cheers. */
    BothUp,
}

/** How one bird looks: its face, wings and the angle of its crown. */
data class PerchLook(
    val wings: PerchWings = PerchWings.Down,
    /** Eyes look up and to the side, towards something (the heart). */
    val gazeUp: Boolean = false,
    /** 1 draws the happy (^ ^) eyes, 0 the open ones; anything between is a crossfade. */
    val happy: Float = 0f,
    val beakOpen: Boolean = false,
    /** The crown's resting tilt in degrees, before it bobs. */
    val tuftDegrees: Float = -10f,
)

/** When the one-off moves of one bird happen, in milliseconds from when the picture first shows. Null means that move never happens. */
data class PerchScript(
    val riseDelayMs: Long = 0L,
    val hopAtMs: Long? = null,
    val waveAtMs: Long? = null,
    val leanAtMs: Long? = null,
    /** Shifts the calm loops so a group of birds does not blink and breathe in step. */
    val idleOffsetMs: Long = 0L,
)

/** The time the artwork is drawn at, in milliseconds. It is a function so only the picture redraws, never the screen around it. */
@Composable
fun rememberBirdClock(): () -> Long {
    val still = rememberReduceMotion()
    val ms = remember { mutableLongStateOf(if (still) BirdMotion.SETTLED_MS else 0L) }
    if (!still) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            while (true) withFrameMillis { ms.longValue = it - start }
        }
    }
    return { ms.longValue }
}

// One bird's own box: the tail feathers reach furthest right and down, the crown highest.
private const val PERCH_LEFT = 12f
private const val PERCH_TOP = 28f
private const val PERCH_W = 236f
private const val PERCH_H = 256f

/**
 * One perch-shaped Chimu. Give it a width; the height follows. With Android's "remove animations" on it draws the settled
 * pose and nothing moves. A screen that uses it must say what it shows in words too (DESIGN.md: every mascot image has a
 * text twin), so it is hidden from screen readers unless [description] is given.
 */
@Composable
fun ChimuPerch(
    modifier: Modifier = Modifier,
    look: PerchLook = PerchLook(),
    script: PerchScript = PerchScript(),
    description: String? = null,
) {
    val clock = rememberBirdClock()
    val still = rememberReduceMotion()
    val semanticsModifier = if (description != null) Modifier.semantics { contentDescription = description } else Modifier
    Canvas(modifier.aspectRatio(PERCH_W / PERCH_H).then(semanticsModifier)) {
        val k = size.width / PERCH_W
        scale(k, k, pivot = Offset.Zero) {
            translate(-PERCH_LEFT, -PERCH_TOP) { drawPerch(look, script, clock(), still) }
        }
    }
}

// Eye positions: level, or looking up and across.
private class EyeSpot(val leftX: Float, val rightX: Float, val cy: Float, val glintDx: Float, val glintDy: Float)

private val LevelEyes = EyeSpot(79f, 127f, 130f, 2.8f, -3.6f)
private val UpEyes = EyeSpot(82f, 130f, 125f, 3f, -4f)

private const val EYE_RX = 8.6f
private const val EYE_RY = 9.8f

/** Draws the same shape facing the other way round the body's middle line (x = 104). */
private inline fun DrawScope.mirrored(block: DrawScope.() -> Unit) {
    withTransform({
        translate(208f, 0f)
        scale(-1f, 1f, pivot = Offset.Zero)
    }) { block() }
}

/** One bird in the design's units, at [t] ms. Not on screen yet means nothing is drawn. */
private fun DrawScope.drawPerch(look: PerchLook, script: PerchScript, t: Long, still: Boolean) {
    val rise = BirdMotion.rise(t, script.riseDelayMs)
    if (rise.alpha <= 0f) return

    val hop = script.hopAtMs?.let { BirdMotion.hop(t, it) } ?: BirdMotion.Pose(1f, 0f, 1f, 1f)
    val shadowWidth = script.hopAtMs?.let { BirdMotion.hopShadow(t, it) } ?: 1f
    val idleOffset = script.idleOffsetMs
    val breathe = if (still) 0f else BirdMotion.breathe(t, idleOffset)
    val blink = if (still) 1f else BirdMotion.blinkScaleY(t, idleOffset)
    val tail = if (still) 0f else BirdMotion.tailDegrees(t, idleOffset)
    val bob = if (still) 0f else BirdMotion.tuftDegrees(t, idleOffset)
    val flutter = if (still) 0f else BirdMotion.flutterDegrees(t, idleOffset)
    val wave = script.waveAtMs?.let { BirdMotion.waveDegrees(t, it) } ?: 0f
    val lean = script.leanAtMs?.let { BirdMotion.leanDegrees(t, it) } ?: 0f
    val cheer = script.hopAtMs?.let { BirdMotion.cheerDegrees(t, it) } ?: 0f

    val fade = rise.alpha < 1f
    if (fade) drawContext.canvas.saveLayer(Rect(-60f, 0f, 320f, 330f), Paint().apply { alpha = rise.alpha })

    // The ground shadow stays on the ground while the bird hops above it.
    withTransform({ translate(104f, 256f); scale(shadowWidth, 1f, pivot = Offset.Zero) }) {
        drawOval(
            Brush.radialGradient(
                0f to Ink.copy(0.14f), 0.45f to Ink.copy(0.10f), 1f to Ink.copy(0f),
                center = Offset.Zero, radius = 72f,
            ),
            topLeft = Offset(-72f, -8f),
            size = Size(144f, 16f),
        )
    }

    withTransform({
        translate(0f, rise.dy + hop.dy)
        scale(rise.sx * hop.sx * (1f + BirdMotion.BREATHE_X * breathe), rise.sy * hop.sy * (1f + BirdMotion.BREATHE_Y * breathe), pivot = Offset(104f, 256f))
        rotate(lean, pivot = Offset(104f, 256f))
    }) {
        // Tail feathers sit behind everything and flick from where they join the body.
        rotate(tail, pivot = Offset(138f, 218f)) {
            drawPath(TailLong, TailLongBrush)
            drawPath(TailShort, TailShortBrush)
        }

        // Raised wings are behind the body.
        when (look.wings) {
            PerchWings.Down -> Unit
            PerchWings.WaveRight -> drawRaisedWing(wave)
            PerchWings.BothUp -> {
                drawRaisedWing(cheer)
                mirrored { drawRaisedWing(cheer) }
            }
        }

        drawPath(FeetPath, BeakInk, style = Stroke(4.5f, cap = StrokeCap.Round))

        // The crown of three feathers, tilted and bobbing from its base.
        rotate(look.tuftDegrees + bob, pivot = Offset(103f, 64f)) {
            TuftPaths.forEachIndexed { i, p -> drawPath(p, TuftBrushes[i]) }
        }

        drawBody()

        // Hanging wings are in front of the body.
        if (look.wings == PerchWings.Down) {
            drawHangingWing(flutter)
            mirrored { drawHangingWing(flutter) }
        } else if (look.wings == PerchWings.WaveRight) {
            drawHangingWing(flutter)
        }

        drawFace(look, blink)
    }

    if (fade) drawContext.canvas.restore()
}

/** A wing held up from the shoulder, turned by [extraDegrees] about its top. */
private fun DrawScope.drawRaisedWing(extraDegrees: Float) {
    withTransform({
        translate(176f, 131f)
        rotate(-140f + extraDegrees, pivot = Offset.Zero)
    }) { drawPath(WingUp, WingUpBrush) }
}

/** The left wing at rest, turned by [degrees] about where it joins the body. */
private fun DrawScope.drawHangingWing(degrees: Float) {
    rotate(degrees, pivot = Offset(44f, 130f)) { drawPath(WingDown, WingDownBrush) }
}

/** The body with its light and shade, clipped to its own outline. */
private fun DrawScope.drawBody() {
    drawPath(BodyPath, BodyBrush)
    clipPath(BodyPath) {
        softOval(104f, 248f, 96f, 34f, AmbientShade, 0.45f, solid = 0.25f)
        softOval(190f, 150f, 22f, 66f, RimLight, 0.7f, solid = 0.4f)
        softOval(72f, 88f, 48f, 26f, Color.White, 0.95f, solid = 0.45f)
        softOval(104f, 196f, 58f, 40f, Color.White, 0.52f, solid = 0.45f)
    }
}

private fun DrawScope.drawFace(look: PerchLook, blink: Float) {
    softOval(62f, 147f, 12f, 7.5f, CheekPink, 0.75f, solid = 0.4f)
    softOval(142f, 147f, 12f, 7.5f, CheekPink, 0.75f, solid = 0.4f)

    val happy = look.happy.coerceIn(0f, 1f)
    if (happy > 0f) drawPath(HappyEyes, Ink, alpha = happy, style = Stroke(5f, cap = StrokeCap.Round))
    if (happy < 1f) {
        val spot = if (look.gazeUp) UpEyes else LevelEyes
        scale(1f, blink, pivot = Offset(103f, spot.cy)) {
            for (cx in listOf(spot.leftX, spot.rightX)) {
                drawOval(
                    Brush.radialGradient(
                        0f to Color(0xFF3B4672), 1f to Ink,
                        center = Offset(cx - EYE_RX + 0.35f * 2f * EYE_RX, spot.cy - EYE_RY + 0.30f * 2f * EYE_RY),
                        radius = 0.7f * 2f * EYE_RX,
                    ),
                    topLeft = Offset(cx - EYE_RX, spot.cy - EYE_RY),
                    size = Size(EYE_RX * 2f, EYE_RY * 2f),
                    alpha = 1f - happy,
                )
                drawCircle(Color.White, 2.9f, Offset(cx + spot.glintDx, spot.cy + spot.glintDy), alpha = 1f - happy)
            }
        }
    }

    if (look.beakOpen) {
        drawPath(BeakUpper, BeakInk)
        drawPath(BeakLower, BeakInk)
    } else {
        drawPath(BeakShut, BeakInk)
    }
}

/** A round gradient squeezed into an oval: full [alpha] out to [solid] of the radius, then fading out. Stands in for the design's blur. */
private fun DrawScope.softOval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float, solid: Float) {
    withTransform({
        translate(cx, cy)
        scale(rx, ry, pivot = Offset.Zero)
    }) {
        drawCircle(
            Brush.radialGradient(0f to color.copy(alpha), solid to color.copy(alpha), 1f to color.copy(0f), center = Offset.Zero, radius = 1f),
            radius = 1f,
            center = Offset.Zero,
        )
    }
}

// The three-bird picture (Add group screen): the design canvas is 346 x 216, starting 8 units left of x = 0.
private const val TOGETHER_W = 346f
private const val TOGETHER_H = 216f
private const val TOGETHER_LEFT = -8f

private val LeftBird = PerchLook(wings = PerchWings.BothUp, happy = 1f, beakOpen = true, tuftDegrees = -14f)
private val RightBird = PerchLook(gazeUp = true, tuftDegrees = -10f)
private val CentreBird = PerchLook(wings = PerchWings.WaveRight, happy = 0f, beakOpen = true, tuftDegrees = 8f)

private val LeftScript = PerchScript(riseDelayMs = 120L, hopAtMs = 1000L, idleOffsetMs = 700L)
private val RightScript = PerchScript(riseDelayMs = 240L, leanAtMs = 1100L, idleOffsetMs = 1500L)
private val CentreScript = PerchScript(riseDelayMs = 0L, waveAtMs = 900L, idleOffsetMs = 0L)

private const val HEART_AT_MS = 1300L
private const val SPARK_LEFT_AT_MS = 1200L
private const val SPARK_RIGHT_AT_MS = 1700L

/**
 * Three chimu birds close together, small and big, with a heart and two sparkles: the picture on the Add group screen
 * ("chimu means team."). The big one waves, the small one hops twice, the third tilts its head to a heart, then everything
 * settles and only the calm loops go on. Give it a width; the height follows. Birds overlap on purpose: a flock, not a row.
 */
@Composable
fun ChimuTogether(
    modifier: Modifier = Modifier,
    description: String = "Three chimu birds together, one waving, one hopping, one looking at a heart.",
) {
    val clock = rememberBirdClock()
    val still = rememberReduceMotion()
    Canvas(modifier.aspectRatio(TOGETHER_W / TOGETHER_H).semantics { contentDescription = description }) {
        val k = size.width / TOGETHER_W
        val t = clock()
        scale(k, k, pivot = Offset.Zero) {
            translate(-TOGETHER_LEFT, 0f) {
                drawSparkle(30f, 50f, 0.8f, Lavender, BirdMotion.spark(t, SPARK_LEFT_AT_MS), still)
                drawSparkle(318f, 30f, 0.55f, Rose, BirdMotion.spark(t, SPARK_RIGHT_AT_MS), still)

                // Back to front: the two small birds are drawn first so the big one overlaps them a little.
                withTransform({ translate(22f, 86f); scale(0.44f, 0.44f, pivot = Offset.Zero) }) {
                    drawPerch(LeftBird, LeftScript, t, still)
                }
                withTransform({ translate(186f, 78f); scale(0.48f, 0.48f, pivot = Offset.Zero) }) {
                    drawPerch(RightBird, RightScript, t, still)
                }
                drawHeart(258f, 52f, BirdMotion.heart(t, HEART_AT_MS))
                withTransform({ translate(78f, 16f); scale(0.64f, 0.64f, pivot = Offset.Zero) }) {
                    drawPerch(CentreBird, CentreScript, t, still)
                }
            }
        }
    }
}

private fun DrawScope.drawSparkle(x: Float, y: Float, base: Float, color: Color, pose: BirdMotion.Pose, still: Boolean) {
    if (still || pose.alpha <= 0f) return
    withTransform({ translate(x, y); scale(base * pose.sx, base * pose.sy, pivot = Offset.Zero) }) {
        drawPath(SparkPath, color, alpha = pose.alpha)
    }
}

private fun DrawScope.drawHeart(x: Float, y: Float, pose: BirdMotion.Pose) {
    if (pose.alpha <= 0f) return
    withTransform({
        translate(x, y + pose.dy)
        scale(pose.sx, pose.sy, pivot = Offset(0f, 12f))
    }) { drawPath(HeartPath, Rose, alpha = pose.alpha) }
}
