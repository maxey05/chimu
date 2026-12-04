package com.chimu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chimu.ui.theme.IndigoInk
import com.chimu.ui.theme.chimu

/*
 * Shared pieces of the Group screens, drawn to the "A v2 · Card stack with motion" design (canvas 010b4a66, GroupV2).
 */

/** A card: white, 24 dp corners and a hairline edge instead of a shadow (DESIGN.md -> Shape). [padding] is 16 on the list cards and 18 on the invite card. */
@Composable
internal fun GroupPanel(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(padding),
        content = content,
    )
}

/** A screen title in the middle with a back arrow at the left (the Group screens' header; 48 dp touch target). */
@Composable
internal fun CenteredHeader(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).size(48.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 56.dp),
        )
    }
}

/** The main button of the Group screens: dark ink with white text, fully round, a little paler when it can't be pressed yet. */
@Composable
internal fun InkButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = height),
        colors = ButtonDefaults.buttonColors(
            containerColor = IndigoInk,
            contentColor = Color.White,
            disabledContainerColor = IndigoInk.copy(alpha = 0.3f),
            disabledContentColor = Color.White,
        ),
        content = content,
    )
}

/** Fill and ink for the group's letter tile, by position: periwinkle, soft blue, then dawning. */
@Composable
internal fun tileColors(index: Int): Pair<Color, Color> {
    val c = MaterialTheme.chimu
    return when (index % 3) {
        0 -> MaterialTheme.colorScheme.primary to Color.White
        1 -> c.gainContainer to c.gain
        else -> c.dawning to c.onHero
    }
}

/** Fill for a member's round letter, by position: dawning, soft blue, pale lavender. The letter is always ink. */
@Composable
internal fun avatarFill(index: Int): Color {
    val c = MaterialTheme.chimu
    return when (index % 3) {
        0 -> c.dawning
        1 -> c.gainContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
}

/**
 * A badge with one letter in it. The group tiles are rounded squares ([shape]), the people circles. [ring] draws a white edge so
 * overlapping badges stay apart.
 */
@Composable
internal fun InitialBadge(
    text: String,
    size: Dp,
    fill: Color,
    ink: Color,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    ring: Boolean = false,
) {
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(fill)
            .then(if (ring) Modifier.border(2.dp, MaterialTheme.colorScheme.surface, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = textStyle, color = ink)
    }
}

/** A badge's entrance: it grows from 40 % to full size with a small overshoot, a little after [delayMs] (GroupV2's "pop"). Plays once; none when motion is off. */
@Composable
internal fun Modifier.popIn(delayMs: Int): Modifier {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) {
            progress.snapTo(1f)
        } else {
            delay(delayMs.toLong())
            progress.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    return graphicsLayer {
        val p = progress.value
        alpha = (p * 2f).coerceIn(0f, 1f)
        val scale = 0.4f + 0.6f * p
        scaleX = scale
        scaleY = scale
    }
}

/** A character of the invite code falling in from 18 dp above, a little after [delayMs] (GroupV2's "drop"). Plays once; none when motion is off. */
@Composable
internal fun Modifier.dropIn(delayMs: Int): Modifier {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) {
            progress.snapTo(1f)
        } else {
            delay(delayMs.toLong())
            progress.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium))
        }
    }
    val lift = with(LocalDensity.current) { 18.dp.toPx() }
    return graphicsLayer {
        val p = progress.value
        alpha = (p * 3f).coerceIn(0f, 1f)
        translationY = -(1f - p) * lift
    }
}
