package com.chimu.ui

import kotlin.math.PI
import kotlin.math.cos

/**
 * How the perch-shaped Chimu moves (DESIGN.md -> Mascot -> The perch shape). Every move is a plain function of time in
 * milliseconds, so the picture only redraws and never recomposes, and so each curve can be unit tested.
 *
 * Two kinds of move live here. The calm ones repeat for as long as the bird is on screen: a blink every 3.6 s, a breath
 * every 2.2 s, a tail flick every 4 s, a crown bob every 3 s and a small wing flutter every 5 s. The louder ones (the rise-in,
 * a wave, two hops, a head tilt, a heart, a sparkle, a ta-da, a landing and bow, a burst of confetti) play once and settle, as the Mascot rules ask. By [SETTLED_MS] all of
 * them are over, which is the time a still frame is drawn at when Android's animations are off.
 *
 * Distances are in the bird's own drawing units (the bird is about 230 units wide), not dp.
 */
object BirdMotion {
    /** By this time every one-off move has finished. */
    const val SETTLED_MS = 4000L

    /** A bird's position and squash at one moment: [alpha] 0 means not on screen yet, [dy] is up (negative) or down, [sx] and [sy] stretch it from its feet. */
    data class Pose(val alpha: Float, val dy: Float, val sx: Float, val sy: Float)

    private val REST = Pose(1f, 0f, 1f, 1f)

    private const val HOP_MS = 640L
    private const val HOP_RISE = 70f
    private const val WAVE_MS = 1400L
    private const val LEAN_MS = 900L
    private const val RISE_MS = 800L
    private const val HEART_MS = 900L
    private const val SPARK_MS = 1600L
    private const val CHEER_PERIOD_MS = 760L
    private const val TADA_MS = 1000L
    private const val CROWN_MS = 900L
    private const val LAND_MS = 1000L
    private const val BOW_MS = 1300L
    private const val CONFETTI_MS = 1400L

    /** How much later the second wing throws itself open in the ta-da than the first. */
    const val TADA_SECOND_WING_MS = 70L

    /** Where [p] (0 to 1) falls on the line through [keys], each a (position, value) pair in order. Before the first key and after the last the value holds. */
    internal fun sample(p: Float, vararg keys: Pair<Float, Float>): Float {
        if (p <= keys.first().first) return keys.first().second
        for (i in 1 until keys.size) {
            val (p1, v1) = keys[i]
            if (p <= p1) {
                val (p0, v0) = keys[i - 1]
                return v0 + (v1 - v0) * ((p - p0) / (p1 - p0))
            }
        }
        return keys.last().second
    }

    /** Where [tMs] plus [offsetMs] falls in a loop of [periodMs], from 0 up to (not including) 1. */
    internal fun cycle(tMs: Long, offsetMs: Long, periodMs: Long): Float {
        val m = (tMs + offsetMs) % periodMs
        return (if (m < 0) m + periodMs else m).toFloat() / periodMs
    }

    private fun wave01(tMs: Long, offsetMs: Long, periodMs: Long): Float =
        0.5f * (1f - cos(2.0 * PI * cycle(tMs, offsetMs, periodMs)).toFloat())

    /** The eyes' height: 1 open, down to 0.08 in the middle of a 120 ms blink that comes once every 3.6 s. */
    fun blinkScaleY(tMs: Long, offsetMs: Long = 0L): Float {
        val ms = cycle(tMs, offsetMs, 3600L) * 3600f
        if (ms < 3480f) return 1f
        val x = (ms - 3480f) / 60f // 0 to 2
        val closed = if (x < 1f) x else 2f - x
        return 1f - 0.92f * closed
    }

    /** 0 to 1 and back every 2.2 s. The bird grows by [BREATHE_X] across and [BREATHE_Y] up at 1, from its feet. */
    fun breathe(tMs: Long, offsetMs: Long = 0L): Float = wave01(tMs, offsetMs, 2200L)
    const val BREATHE_X = 0.012f
    const val BREATHE_Y = 0.022f

    /** The tail flicks for about a second out of every four, a few small swings that settle. Degrees, clockwise positive. */
    fun tailDegrees(tMs: Long, offsetMs: Long = 0L): Float =
        sample(cycle(tMs, offsetMs, 4000L), 0f to 0f, .62f to 0f, .70f to 9f, .78f to -4f, .86f to 5f, .93f to -1f, 1f to 0f)

    /** The crown of three feathers nods back and forth, up to 6 degrees, every 3 s. */
    fun tuftDegrees(tMs: Long, offsetMs: Long = 0L): Float = -6f * wave01(tMs, offsetMs, 3000L)

    /** A short wing flutter near the end of every 5 s. Degrees for the left wing; the right one mirrors it. */
    fun flutterDegrees(tMs: Long, offsetMs: Long = 0L): Float =
        sample(cycle(tMs, offsetMs, 5000L), 0f to 0f, .80f to 0f, .84f to -12f, .88f to 3f, .92f to -8f, .96f to 1f, 1f to 0f)

    /** Rising into place from below, with a springy squash. 800 ms after [delayMs]; not on screen before that. */
    fun rise(tMs: Long, delayMs: Long): Pose {
        val local = tMs - delayMs
        if (local < 0) return Pose(0f, 60f, 0.6f, 0.5f)
        if (local >= RISE_MS) return REST
        val p = local.toFloat() / RISE_MS
        return Pose(
            alpha = sample(p, 0f to 0f, .55f to 1f, 1f to 1f),
            dy = sample(p, 0f to 60f, .55f to -8f, .78f to 0f, 1f to 0f),
            sx = sample(p, 0f to .6f, .55f to .96f, .78f to 1.05f, 1f to 1f),
            sy = sample(p, 0f to .5f, .55f to 1.06f, .78f to .95f, 1f to 1f),
        )
    }

    /** Two hops in a row, 640 ms each, squashing before and after each. Nothing before [startMs] or after the second. */
    fun hop(tMs: Long, startMs: Long): Pose {
        val local = tMs - startMs
        if (local < 0 || local >= 2 * HOP_MS) return REST
        val p = (local % HOP_MS).toFloat() / HOP_MS
        return Pose(
            alpha = 1f,
            dy = sample(p, 0f to 0f, .15f to 0f, .5f to -HOP_RISE, .85f to 0f, 1f to 0f),
            sx = sample(p, 0f to 1f, .15f to 1.06f, .5f to .97f, .85f to 1.05f, 1f to 1f),
            sy = sample(p, 0f to 1f, .15f to .94f, .5f to 1.04f, .85f to .95f, 1f to 1f),
        )
    }

    /** How wide the ground shadow is while hopping: 1 at rest, 0.62 at the top of a hop. */
    fun hopShadow(tMs: Long, startMs: Long): Float {
        val local = tMs - startMs
        if (local < 0 || local >= 2 * HOP_MS) return 1f
        val p = (local % HOP_MS).toFloat() / HOP_MS
        return sample(p, 0f to 1f, .5f to .62f, 1f to 1f)
    }

    /** The waving wing's extra swing, in degrees: two swings in 1.4 s, once, then still. */
    fun waveDegrees(tMs: Long, startMs: Long): Float {
        val local = tMs - startMs
        if (local < 0 || local >= WAVE_MS) return 0f
        return sample(local.toFloat() / WAVE_MS, 0f to 0f, .20f to -16f, .45f to 12f, .70f to -16f, .88f to 10f, 1f to 0f)
    }

    /** The head tilt: eases from upright to 7 degrees counter-clockwise over 900 ms and stays. */
    fun leanDegrees(tMs: Long, startMs: Long): Float {
        val p = ((tMs - startMs).toFloat() / LEAN_MS).coerceIn(0f, 1f)
        val ease = 1f - (1f - p) * (1f - p) * (1f - p)
        return -7f * ease
    }

    /** The wings' swing while cheering, in degrees: back and forth during the two hops, then up and still. */
    fun cheerDegrees(tMs: Long, startMs: Long): Float {
        val local = tMs - startMs
        if (local < 0 || local >= 2 * HOP_MS) return 0f
        val s = 0.5f * (1f - cos(2.0 * PI * local / CHEER_PERIOD_MS).toFloat())
        return 6f - 20f * s
    }

    /** A small heart popping up and staying: fades in over the first 30 %, overshoots to 1.1 and settles. */
    fun heart(tMs: Long, startMs: Long): Pose {
        val local = tMs - startMs
        if (local < 0) return Pose(0f, 18f, 0.3f, 0.3f)
        val p = (local.toFloat() / HEART_MS).coerceIn(0f, 1f)
        val s = sample(p, 0f to .3f, .7f to 1.1f, 1f to 1f)
        return Pose(sample(p, 0f to 0f, .3f to 1f, 1f to 1f), sample(p, 0f to 18f, 1f to 0f), s, s)
    }

    /** A sparkle that grows, glints and fades once over 1.6 s. Not visible before [startMs] or after it ends. */
    fun spark(tMs: Long, startMs: Long): Pose {
        val local = tMs - startMs
        if (local < 0 || local >= SPARK_MS) return Pose(0f, 0f, 0.2f, 0.2f)
        val p = local.toFloat() / SPARK_MS
        val s = sample(p, 0f to .2f, .4f to 1.15f, .7f to .9f, 1f to .2f)
        return Pose(sample(p, 0f to 0f, .4f to 1f, .7f to .9f, 1f to 0f), 0f, s, s)
    }

    /**
     * The ta-da: a wing's extra turn in degrees on top of its resting angle. It starts swung back over the head (-78), is
     * thrown out past the rest (+10), swings back a little (-5) and settles at 0, once, over 1 s. Before [startMs] it holds
     * the swung-back start, so the wings are already up while the bird rises.
     */
    fun tadaDegrees(tMs: Long, startMs: Long): Float {
        val local = tMs - startMs
        if (local <= 0) return -78f
        if (local >= TADA_MS) return 0f
        return sample(local.toFloat() / TADA_MS, 0f to -78f, .55f to 10f, .75f to -5f, 1f to 0f)
    }

    /** The crown's extra tilt for the ta-da, in degrees: starts at -10, flicks to +6 and settles at 0 over 900 ms. It holds -10 until [startMs]. */
    fun crownDegrees(tMs: Long, startMs: Long): Float {
        val local = tMs - startMs
        if (local <= 0) return -10f
        if (local >= CROWN_MS) return 0f
        return sample(local.toFloat() / CROWN_MS, 0f to -10f, .6f to 6f, 1f to 0f)
    }

    /**
     * Dropping in from above and landing: it hangs 150 units up while it fades in (the first 40 %), falls, squashes wide
     * on landing (70 %), stretches a little (84 %) and settles at 1 s. Not on screen before [delayMs]. Replaces [rise] for a bird that lands.
     */
    fun land(tMs: Long, delayMs: Long): Pose {
        val local = tMs - delayMs
        if (local < 0) return Pose(0f, -150f, .94f, 1.06f)
        if (local >= LAND_MS) return REST
        val p = local.toFloat() / LAND_MS
        return Pose(
            alpha = sample(p, 0f to 0f, .40f to 1f, 1f to 1f),
            dy = sample(p, 0f to -150f, .46f to -150f, .70f to 0f, 1f to 0f),
            sx = sample(p, 0f to .94f, .46f to .94f, .70f to 1.10f, .84f to .97f, 1f to 1f),
            sy = sample(p, 0f to 1.06f, .46f to 1.06f, .70f to .88f, .84f to 1.04f, 1f to 1f),
        )
    }

    /** The ground shadow of a landing bird: faint and narrow while it is up (alpha .2, width .5), full and a touch wide when it lands (70 %), then normal. [Pose.sx] is the width, [Pose.alpha] the strength. */
    fun landShadow(tMs: Long, delayMs: Long): Pose {
        val local = tMs - delayMs
        if (local < 0) return Pose(.2f, 0f, .5f, 1f)
        if (local >= LAND_MS) return REST
        val p = local.toFloat() / LAND_MS
        return Pose(sample(p, 0f to .2f, .46f to .2f, .70f to 1f, 1f to 1f), 0f, sample(p, 0f to .5f, .46f to .5f, .70f to 1.08f, 1f to 1f), 1f)
    }

    /**
     * How far into its bow the bird is, 0 upright to 1 fully bowed: down over the first 30 % of 1.3 s, held to 62 %, then back up.
     * A bird at 1 sits 6 units lower, 4 % wider, 10 % shorter and tipped 3 degrees ([BOW_DY], [BOW_SX], [BOW_SY], [BOW_DEGREES]), and its crown dips 18 degrees ([BOW_CROWN_DEGREES]).
     */
    fun bow(tMs: Long, startMs: Long): Float {
        val local = tMs - startMs
        if (local <= 0 || local >= BOW_MS) return 0f
        val x = sample(local.toFloat() / BOW_MS, 0f to 0f, .30f to 1f, .62f to 1f, 1f to 0f)
        return x * x * (3f - 2f * x) // smoothstep, so it eases into and out of the bow
    }
    const val BOW_DY = 6f
    const val BOW_SX = 0.04f
    const val BOW_SY = -0.10f
    const val BOW_DEGREES = -3f
    const val BOW_CROWN_DEGREES = -18f

    /** One piece of confetti: [alpha] how visible, [travel] how much of its start offset is left (1 at the bird, 0 in its final place), [scale] its size. */
    data class Burst(val alpha: Float, val travel: Float, val scale: Float)

    /** Confetti flying out of the bird to its place over 1.4 s, fast at first and then slowing, growing from 20 % to full size and fading in over the first 35 %. It stays where it lands. */
    fun confetti(tMs: Long, startMs: Long): Burst {
        val local = tMs - startMs
        if (local <= 0) return Burst(0f, 1f, .2f)
        val p = (local.toFloat() / CONFETTI_MS).coerceIn(0f, 1f)
        val eased = 1f - (1f - p) * (1f - p) * (1f - p) * (1f - p) * (1f - p) // fast start, long gentle stop
        return Burst((p / .35f).coerceIn(0f, 1f), 1f - eased, .2f + .8f * eased)
    }
}
