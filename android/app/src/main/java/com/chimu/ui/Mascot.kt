package com.chimu.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

// The mascot's colours (DESIGN.md -> Mascot, "Peek" pose). They belong to the artwork, not to the app theme.
private val Navy = Color(0xFF10182F)
private val WingLight = Color(0xFFD6C8EA)
private val Cheek = Color(0xFFEBC6E0)
private val DetailInk = Color(0xFF2A3358) // beak and feet

// Props (DESIGN.md -> Mascot -> Expression kit): palette colours only.
private val PropBlue = Color(0xFF455799)
private val Dawning = Color(0xFFFEF5EE)
private val PaperEdge = Color(0xFFD9D0E6)
private val PaperLine = Color(0xFFB9BED3)
private val LedgeFill = Color(0xFFEEE7F6)
private val LedgeEdge = Color(0xFFE0D5EE)
private val PennantFrom = Color(0xFFE2A9CA)
private val PennantTo = Color(0xFFFFE0B9)
private val ConfettiLavender = Color(0xFFB295C9)
private val ConfettiRose = Color(0xFFE2A9CA)

private val BodyBrushStops = arrayOf(
    0f to Color(0xFFFFFFFF), 0.55f to Color(0xFFFEFDFF), 0.84f to Color(0xFFF1EBF8), 1f to Color(0xFFDCCFEC),
)

private val CurlPath = Path().apply {
    moveTo(98f, 60f)
    cubicTo(92f, 46f, 100f, 34f, 114f, 33f)
    cubicTo(109f, 41f, 107f, 50f, 110f, 60f)
    close()
}

private val BeakPath = Path().apply {
    moveTo(95.5f, 139f)
    quadraticTo(103f, 135.5f, 110.5f, 139f)
    quadraticTo(106f, 150f, 103f, 150f)
    quadraticTo(100f, 150f, 95.5f, 139f)
    close()
}

// An open beak is two pieces with a gap between them.
private val BeakUpperOpen = Path().apply {
    moveTo(95f, 138f)
    quadraticTo(103f, 134.5f, 111f, 138f)
    quadraticTo(107f, 143.5f, 103f, 143.5f)
    quadraticTo(99f, 143.5f, 95f, 138f)
    close()
}

private val BeakLowerOpen = Path().apply {
    moveTo(98.5f, 146f)
    quadraticTo(103f, 144.5f, 107.5f, 146f)
    quadraticTo(105.5f, 152.5f, 103f, 152.5f)
    quadraticTo(100.5f, 152.5f, 98.5f, 146f)
    close()
}

private val BodyPath = Path().apply { addOval(Rect(12f, 54f, 196f, 246f)) }

private val LeftRim = Path().apply {
    moveTo(24f, 136f)
    cubicTo(30f, 100f, 52f, 78f, 78f, 68f)
}

private val RightRim = Path().apply {
    moveTo(186f, 136f)
    cubicTo(180f, 100f, 158f, 78f, 132f, 68f)
}

// The happy (^ ^) and asleep (‿ ‿) eyes are strokes, not ovals.
private val HappyArcs = Path().apply {
    moveTo(70f, 134f)
    quadraticTo(79f, 121f, 88f, 134f)
    moveTo(118f, 134f)
    quadraticTo(127f, 121f, 136f, 134f)
}

private val AsleepArcs = Path().apply {
    moveTo(70f, 129f)
    quadraticTo(79f, 138f, 88f, 129f)
    moveTo(118f, 129f)
    quadraticTo(127f, 138f, 136f, 129f)
}

// Two tiny feet, three toes each, for the full-body poses.
private val FeetPath = Path().apply {
    moveTo(90f, 238f); lineTo(87f, 252f)
    moveTo(87f, 252f); lineTo(81f, 254f)
    moveTo(87f, 252f); lineTo(91f, 255f)
    moveTo(118f, 238f); lineTo(121f, 252f)
    moveTo(121f, 252f); lineTo(127f, 254f)
    moveTo(121f, 252f); lineTo(117f, 255f)
}

// A receipt with a torn bottom edge, 68 wide.
private val ReceiptPath = Path().apply {
    moveTo(70f, 162f)
    lineTo(138f, 162f)
    lineTo(138f, 236f)
    lineTo(131.2f, 242f)
    lineTo(124.4f, 236f)
    lineTo(117.6f, 242f)
    lineTo(110.8f, 236f)
    lineTo(104f, 242f)
    lineTo(97.2f, 236f)
    lineTo(90.4f, 242f)
    lineTo(83.6f, 236f)
    lineTo(76.8f, 242f)
    lineTo(70f, 236f)
    close()
}

// The little flag the "Goal reached" pose waves: a pennant on a short pole.
private val PennantPath = Path().apply {
    moveTo(1f, 42f)
    lineTo(44f, 54f)
    lineTo(2.4f, 70f)
    close()
}

// A four-point sparkle, 20 across, drawn around the origin.
private val SparkPath = Path().apply {
    moveTo(0f, -10f)
    quadraticTo(1.8f, -1.8f, 10f, 0f)
    quadraticTo(1.8f, 1.8f, 0f, 10f)
    quadraticTo(-1.8f, 1.8f, -10f, 0f)
    quadraticTo(-1.8f, -1.8f, 0f, -10f)
    close()
}

/** Where Chimu's eyes look, or how they are shaped (DESIGN.md -> Mascot -> Expression kit). */
enum class ChimuEyes { Open, Down, Up, Side, Happy, Asleep }

/** Chimu's beak: shut at rest, open when it smiles or speaks. */
enum class ChimuBeak { Shut, Open }

/** An oval pair of eyes: where they sit, how big they are, and where the glint goes. */
private class OvalEyes(
    val leftX: Float,
    val rightX: Float,
    val cy: Float,
    val rx: Float,
    val ry: Float,
    val glintDx: Float,
    val glintDy: Float,
    val glintR: Float,
)

private val OpenEyes = OvalEyes(79f, 127f, 130f, 8.6f, 9.8f, 2.8f, -3.6f, 2.9f)
private val DownEyes = OvalEyes(79f, 127f, 135f, 8.6f, 8.4f, 2.6f, -2.8f, 2.5f)
private val UpEyes = OvalEyes(82f, 130f, 125f, 8.6f, 9.8f, 3f, -4f, 2.9f)
private val SideEyes = OvalEyes(83f, 131f, 130f, 8.6f, 9.8f, 3.2f, -3.6f, 2.9f)

private fun ovalEyesFor(eyes: ChimuEyes): OvalEyes? = when (eyes) {
    ChimuEyes.Open -> OpenEyes
    ChimuEyes.Down -> DownEyes
    ChimuEyes.Up -> UpEyes
    ChimuEyes.Side -> SideEyes
    ChimuEyes.Happy, ChimuEyes.Asleep -> null
}

/**
 * Chimu, the soft round mascot, drawn from the design's 200 x 200 artwork (the "Peek" pose: a round body, a curl,
 * two wing nubs, eyes and a small beak). It fills the square it is given and draws past the edges when pushed, so a
 * parent that clips (the loading screen's tile) is what cuts the round body off.
 *
 * [curlDegrees] tilts the curl and [eyeScaleY] squashes the eyes for a blink. They are functions, not values, so
 * the animation only redraws this picture and never recomposes it. [eyes] and [beak] pick the face, and [nubs]
 * hides the two wing nubs for a pose that draws free wings of its own. The defaults are the original Peek face.
 */
@Composable
fun ChimuMascot(
    modifier: Modifier = Modifier,
    curlDegrees: () -> Float = { 0f },
    eyeScaleY: () -> Float = { 1f },
    eyes: ChimuEyes = ChimuEyes.Open,
    beak: ChimuBeak = ChimuBeak.Shut,
    nubs: Boolean = true,
) {
    Canvas(modifier) {
        val k = size.minDimension / 200f
        scale(k, k, pivot = Offset.Zero) {
            drawChimu(curlDegrees(), eyeScaleY(), eyes, beak, nubs)
        }
    }
}

/** The poses that are built so far. The rest are drawn on the design canvas and added here as screens need them. */
enum class ChimuPose(val description: String) {
    /** Holding a receipt, eyes down, a scan line sweeping it: a scan that is waiting to be read. */
    Reading("Chimu holding a receipt and reading it."),

    /** Peeking over the edge of an empty tray: the empty Inbox. */
    CaughtUp("Chimu peeking into an empty tray."),


    /** Cheering with a small pennant and confetti: a savings goal has been reached. */
    GoalReached("Chimu cheering with a small pennant, confetti around."),
}

// The pose artwork is a 256 x 264 box that starts 24 units left of the body's own 200-unit square.
private const val POSE_W = 256f
private const val POSE_H = 264f
private const val POSE_LEFT = 24f

/**
 * A full-body Chimu in one of the [ChimuPose]s, as a picture of its own on a white screen (not cropped by a tile).
 * Give it a width; the height follows. It carries its own content description ([description] says it differently when a
 * screen needs other words), and the screen it sits on must also say the message in words (DESIGN.md: every mascot image
 * has a text twin).
 *
 * Reading sweeps its scan line up and down (1.4 s a loop). With Android's "remove animations" on, the line rests.
 */
@Composable
fun ChimuPoseArt(pose: ChimuPose, modifier: Modifier = Modifier, description: String = pose.description) {
    val reduce = rememberReduceMotion()
    val sweeps = pose == ChimuPose.Reading && !reduce
    // Read inside the draw block below, so each tick redraws the picture and never recomposes it.
    val sweep: State<Float> = if (sweeps) {
        rememberInfiniteTransition(label = "chimu-scan").animateFloat(
            initialValue = -22f,
            targetValue = 24f,
            animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "scan-offset",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    Canvas(
        modifier
            .aspectRatio(POSE_W / POSE_H)
            .semantics { contentDescription = description },
    ) {
        val k = size.width / POSE_W
        scale(k, k, pivot = Offset.Zero) {
            translate(POSE_LEFT, 0f) {
                when (pose) {
                    ChimuPose.Reading -> drawReading(sweep.value)
                    ChimuPose.CaughtUp -> drawCaughtUp()
                    ChimuPose.GoalReached -> drawGoalReached()
                }
            }
        }
    }
}

/** Reading: feet, eyes down, the receipt held in both wings with a periwinkle line sweeping it by [scanOffset]. */
private fun DrawScope.drawReading(scanOffset: Float) {
    softOval(104f, 257f, 64f, 7f, Navy, 0.12f, solid = 0.4f)
    drawPath(FeetPath, DetailInk, style = Stroke(4.5f, cap = StrokeCap.Round))
    drawChimu(-6f, 1f, ChimuEyes.Down, ChimuBeak.Shut, nubs = false)

    withTransform({ rotate(-5f, pivot = Offset(104f, 200f)) }) {
        translate(0f, 2f) { drawPath(ReceiptPath, Navy, alpha = 0.10f) }
        drawPath(ReceiptPath, Dawning)
        drawPath(ReceiptPath, PaperEdge, style = Stroke(1.5f))
        drawRoundRect(PaperLine, Offset(80f, 174f), Size(34f, 4f), CornerRadius(2f))
        drawRoundRect(PaperLine, Offset(80f, 186f), Size(48f, 4f), CornerRadius(2f))
        drawRoundRect(PaperLine, Offset(80f, 198f), Size(40f, 4f), CornerRadius(2f))
        drawRoundRect(PaperLine, Offset(80f, 216f), Size(20f, 5f), CornerRadius(2.5f))
        drawRoundRect(PaperLine, Offset(108f, 216f), Size(20f, 5f), CornerRadius(2.5f))
        drawRoundRect(PropBlue, Offset(66f, 194f + scanOffset), Size(76f, 3f), CornerRadius(1.5f), alpha = 0.55f)
    }

    drawFreeWing(70f, 204f, -20f, 0.85f)
    drawFreeWing(140f, 198f, 20f, 0.85f)
}

/** Caught up: eyes open over the lip of an empty tray, both wings resting on it. */
private fun DrawScope.drawCaughtUp() {
    drawChimu(0f, 1f, ChimuEyes.Open, ChimuBeak.Shut, nubs = false)
    drawRoundRect(LedgeFill, Offset(-16f, 172f), Size(240f, 84f), CornerRadius(22f))
    drawRoundRect(LedgeEdge, Offset(-16f, 172f), Size(240f, 84f), CornerRadius(22f), style = Stroke(2f))
    drawFreeWing(62f, 175f, 90f, 0.8f)
    drawFreeWing(146f, 175f, -90f, 0.8f)
}

/**
 * Goal reached: a happy face and an open beak, one wing up with a pennant, the other out to the side, and a few
 * pieces of confetti around. The whole figure sits 10 units higher than the standing poses, as on the design canvas.
 */
private fun DrawScope.drawGoalReached() {
    softOval(104f, 257f, 64f * 0.8f, 7f * 0.8f, Navy, 0.12f, solid = 0.4f)
    translate(0f, -10f) {
        drawFreeWing(186f, 130f, 38f, 1f)
        drawLine(DetailInk, Offset(12f, 160f), Offset(0f, 40f), strokeWidth = 4f, cap = StrokeCap.Round)
        drawPath(
            PennantPath,
            Brush.linearGradient(0f to PennantFrom, 1f to PennantTo, start = Offset(1f, 42f), end = Offset(44f, 70f)),
        )
        drawFreeWing(16f, 150f, -18f, 1f)
        drawPath(FeetPath, DetailInk, style = Stroke(4.5f, cap = StrokeCap.Round))
        drawChimu(-14f, 1f, ChimuEyes.Happy, ChimuBeak.Open, nubs = false)
    }
    drawConfetti(62f, 14f, 9f, 30f, ConfettiLavender)
    drawConfetti(148f, 10f, 9f, -24f, ConfettiRose)
    drawConfetti(206f, 82f, 9f, 50f, PropBlue)
    drawConfetti(-14f, 104f, 9f, -40f, ConfettiRose)
    drawConfetti(178f, 26f, 7f, 12f, ConfettiLavender)
    withTransform({
        translate(206f, 40f)
        scale(0.9f, 0.9f, pivot = Offset.Zero)
    }) {
        drawPath(SparkPath, PennantFrom)
    }
}

/** One strip of confetti, [w] by 4, turned about its own middle. */
private fun DrawScope.drawConfetti(x: Float, y: Float, w: Float, degrees: Float, color: Color) {
    rotate(degrees, pivot = Offset(x + w / 2f, y + 2f)) {
        drawRoundRect(color, Offset(x, y), Size(w, 4f), CornerRadius(2f))
    }
}

/** The one free wing shape (an oval 40 x 62 around the origin): in front of the body to hold, behind it to wave. */
private fun DrawScope.drawFreeWing(x: Float, y: Float, degrees: Float, wingScale: Float) {
    withTransform({
        translate(x, y)
        rotate(degrees, pivot = Offset.Zero)
        scale(wingScale, wingScale, pivot = Offset.Zero)
    }) {
        softOval(0f, 2f, 22f, 33f, Navy, 0.18f, solid = 0.5f)
        drawOval(wingBrush(0f, -15.5f, 34f), Offset(-20f, -31f), Size(40f, 62f))
    }
}

private fun wingBrush(cx: Float, cy: Float, r: Float): Brush = Brush.radialGradient(
    0f to Color(0xFFFFFFFF), 0.65f to Color(0xFFF2ECF8), 1f to WingLight,
    center = Offset(cx, cy), radius = r,
)

/** The body, curl, face and (unless [nubs] is false) wing nubs, in the 200-unit artwork space. */
private fun DrawScope.drawChimu(
    curlDegrees: Float,
    eyeScaleY: Float,
    eyes: ChimuEyes,
    beak: ChimuBeak,
    nubs: Boolean,
) {
    // A soft ring of shadow under the whole shape.
    softOval(104f, 154f, 104f, 108f, Navy, 0.30f, solid = 0.85f)

    // The curl, drawn first so the body overlaps its base.
    rotate(curlDegrees, pivot = Offset(103f, 60f)) {
        drawPath(CurlPath, wingBrush(104.5f, 39.8f, 20f))
    }

    // The body: a ball lit from the top left.
    drawOval(
        brush = Brush.radialGradient(*BodyBrushStops, center = Offset(82f, 108f), radius = 144f),
        topLeft = Offset(12f, 54f),
        size = Size(184f, 192f),
    )

    // Shading and the wing nubs stay inside the body.
    clipPath(BodyPath) {
        for ((w, a) in listOf(30f to 0.10f, 22f to 0.14f, 14f to 0.18f)) {
            drawPath(LeftRim, WingLight, alpha = a, style = Stroke(w, cap = StrokeCap.Round))
            drawPath(RightRim, WingLight, alpha = a, style = Stroke(w, cap = StrokeCap.Round))
        }
        softOval(190f, 150f, 22f, 66f, Color(0xFFE2D3F2), 0.7f, solid = 0.4f)
        softOval(72f, 88f, 48f, 26f, Color(0xFFFFFFFF), 0.95f, solid = 0.45f)
        if (nubs) {
            rotate(-25f, pivot = Offset(30f, 202f)) {
                drawOval(wingBrush(30f, 186f, 41f), Offset(6f, 170f), Size(48f, 64f))
            }
            rotate(25f, pivot = Offset(178f, 202f)) {
                drawOval(wingBrush(178f, 186f, 41f), Offset(154f, 170f), Size(48f, 64f))
            }
        }
    }

    // Cheeks.
    softOval(62f, 147f, 12f, 7.5f, Cheek, 0.75f, solid = 0.4f)
    softOval(142f, 147f, 12f, 7.5f, Cheek, 0.75f, solid = 0.4f)

    drawEyes(eyes, eyeScaleY)
    drawBeak(beak)
}

/** Eyes. [blinkScaleY] squashes the oval ones towards their middle line for a blink; the arc eyes are already shut. */
private fun DrawScope.drawEyes(eyes: ChimuEyes, blinkScaleY: Float) {
    val oval = ovalEyesFor(eyes)
    if (oval == null) {
        val arcs = if (eyes == ChimuEyes.Happy) HappyArcs else AsleepArcs
        drawPath(arcs, Navy, style = Stroke(5f, cap = StrokeCap.Round))
        return
    }
    val w = oval.rx * 2f
    val h = oval.ry * 2f
    scale(1f, blinkScaleY, pivot = Offset(103f, oval.cy)) {
        for (cx in listOf(oval.leftX, oval.rightX)) {
            drawOval(
                Brush.radialGradient(
                    0f to Color(0xFF3B4672), 1f to Navy,
                    center = Offset(cx - oval.rx + 0.35f * w, oval.cy - oval.ry + 0.30f * h),
                    radius = 0.7f * w,
                ),
                Offset(cx - oval.rx, oval.cy - oval.ry),
                Size(w, h),
            )
            drawCircle(Color.White, radius = oval.glintR, center = Offset(cx + oval.glintDx, oval.cy + oval.glintDy))
        }
    }
}

private fun DrawScope.drawBeak(beak: ChimuBeak) {
    when (beak) {
        ChimuBeak.Shut -> drawPath(BeakPath, DetailInk)
        ChimuBeak.Open -> {
            drawPath(BeakUpperOpen, DetailInk)
            drawPath(BeakLowerOpen, DetailInk)
        }
    }
}

/**
 * A soft-edged oval (the design blurs these). It is a round gradient squeezed into [rx] by [ry]: full [alpha] out to
 * [solid] of the radius, then fading to nothing at the edge.
 */
private fun DrawScope.softOval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float, solid: Float = 0.5f) {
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
