package com.chimu.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chimu.DashboardMath
import com.chimu.DonutModel
import com.chimu.Money
import kotlinx.coroutines.delay

/**
 * The month's spending as bars, the other half of the donut / bar switch (v10). The same categories and the same colours as
 * the donut, smallest on the left and biggest on the right. Each bar grows up from the baseline, 45 ms after the one before;
 * its amount fades in as it grows. The chart is exactly as tall as the donut (248 dp), so switching does not move the page.
 *
 * Labels are short ("Grocery", "Transit"): the full names are in the list below and in the spoken description, which is
 * all a screen reader hears (the picture is not the only way to read it, RULES 21).
 */
@Composable
fun SpendBars(model: DonutModel, play: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val bars = remember(model) { DashboardMath.barOrder(model.segments) }
    val largest = bars.maxOfOrNull { it.spent } ?: 0L
    val shown = rememberCountUp(model.spent, play)

    Column(
        modifier
            .fillMaxWidth()
            .height(248.dp)
            .clearAndSetSemantics { contentDescription = DashboardMath.barsDescription(model) },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(Money.format(shown), fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                DashboardMath.donutLimitLine(model),
                fontSize = 14.sp,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            // Room for the amount above the tallest bar.
            val barMax = (maxHeight - 28.dp).coerceAtLeast(0.dp)
            if (bars.isEmpty()) {
                Text("Nothing spent yet", fontSize = 16.sp, color = scheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center))
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                bars.forEachIndexed { index, segment ->
                    BarColumn(
                        amount = DashboardMath.compactMoney(segment.spent),
                        color = colorFor(model, segment),
                        fraction = DashboardMath.barFraction(segment.spent, largest),
                        maxHeight = barMax,
                        index = index,
                        play = play,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bars.forEach { segment ->
                Text(
                    DashboardMath.barLabel(segment),
                    fontSize = 14.sp,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** One bar with its amount above it. It grows from the baseline (scaled from its bottom edge) once [play] is true. */
@Composable
private fun BarColumn(
    amount: String,
    color: Color,
    fraction: Float,
    maxHeight: Dp,
    index: Int,
    play: Boolean,
    modifier: Modifier,
) {
    val reduce = rememberReduceMotion()
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(play, reduce) {
        when {
            reduce -> grow.snapTo(1f)
            !play -> grow.snapTo(0f)
            else -> {
                grow.snapTo(0f)
                delay(60L + 45L * index)
                grow.animateTo(1f, tween(520, easing = DashboardEase))
            }
        }
    }
    // The amount appears once the bar is 40% grown.
    val labelAlpha = ((grow.value - 0.4f) / 0.6f).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp)

    Column(modifier.fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            amount,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(bottom = 4.dp).graphicsLayer { alpha = labelAlpha },
        )
        androidx.compose.foundation.layout.Box(
            Modifier
                .width(40.dp)
                .height(maxHeight * fraction)
                .graphicsLayer {
                    scaleY = grow.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .shadow(6.dp, shape, clip = false, ambientColor = color.copy(alpha = 0.25f), spotColor = color.copy(alpha = 0.25f))
                .clip(shape)
                .background(color),
        )
    }
}
