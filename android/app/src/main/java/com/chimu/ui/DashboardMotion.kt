package com.chimu.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

/**
 * The Dashboard's small motion helpers (v10). All of them use [DashboardEase], and all of them settle at once when Android's
 * "remove animations" is on ([rememberReduceMotion]). Several take a `play` flag: the pager keeps the Dashboard composed
 * before it is swiped to, and an entrance that ran off-screen would never be seen, so each waits until the tab is in view.
 */

/** A total counting up from 0 to [target] over 700 ms. Counts again when [target] changes. Holds at 0 until [play]. */
@Composable
fun rememberCountUp(target: Long, play: Boolean): Long {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(target, play, reduce) {
        when {
            reduce -> progress.snapTo(1f)
            !play -> progress.snapTo(0f)
            else -> {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(700, easing = DashboardEase))
            }
        }
    }
    val p = progress.value
    // A Double, and the exact target at the end: a Float cannot hold a large centavo amount.
    return if (p >= 1f) target else (target.toDouble() * p).roundToLong()
}

/** The page's entrance: hidden until [visible], then fades in and rises 18 dp over 720 ms after [delayMs]. Plays once. */
@Composable
fun Modifier.riseIn(visible: Boolean, delayMs: Int): Modifier {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(visible, reduce) {
        if (reduce) {
            progress.snapTo(1f)
        } else if (visible && progress.value < 1f) {
            delay(delayMs.toLong())
            progress.animateTo(1f, tween(720, easing = DashboardEase))
        }
    }
    val rise = with(LocalDensity.current) { 18.dp.toPx() }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * rise
    }
}

/**
 * A row in a dropdown: fades in and slides down 6 dp, a little after the one above it (40 ms apart, the first after 90 ms;
 * past the ninth row they all arrive together). Plays each time the dropdown opens, because its rows are composed then.
 */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) {
            progress.snapTo(1f)
        } else {
            delay(90L + 40L * minOf(index, 8))
            progress.animateTo(1f, tween(320, easing = DashboardEase))
        }
    }
    val slide = with(LocalDensity.current) { 6.dp.toPx() }
    return graphicsLayer {
        alpha = progress.value
        translationY = (progress.value - 1f) * slide
    }
}

/** Asks a [ProgressTrack] to grow from empty once [play] is true, after [delayMs]. */
class BarReveal(val play: Boolean, val delayMs: Int)

/** 0 to 1 as a bar fills in (760 ms). Without a [reveal], always 1: the bar is simply drawn. */
@Composable
fun rememberBarGrow(reveal: BarReveal?): Float {
    val reduce = rememberReduceMotion()
    val grow = remember { Animatable(if (reveal == null || reduce) 1f else 0f) }
    LaunchedEffect(reveal?.play, reduce) {
        if (reveal == null) return@LaunchedEffect
        if (reduce) {
            grow.snapTo(1f)
        } else if (reveal.play && grow.value < 1f) {
            delay(reveal.delayMs.toLong())
            grow.animateTo(1f, tween(760, easing = DashboardEase))
        }
    }
    return grow.value
}

/**
 * The 12 dp rounded bar behind a budget or a goal: a track with a fill [fraction] (0..1) of its width. Just the bar; the
 * words belong to whoever draws it. Budgets, Goals and the Dashboard's Plan ahead cards all use this one.
 */
@Composable
fun ProgressTrack(fraction: Float, fillColor: Color, modifier: Modifier = Modifier, reveal: BarReveal? = null) {
    val grow = rememberBarGrow(reveal)
    Box(
        modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.outlineVariant),
    ) {
        val shown = fraction.coerceIn(0f, 1f) * grow
        if (shown > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(shown)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(fillColor),
            )
        }
    }
}
