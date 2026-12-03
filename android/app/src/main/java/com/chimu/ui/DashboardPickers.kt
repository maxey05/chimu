package com.chimu.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.chimu.ui.theme.ChimuIcons
import com.chimu.ui.theme.Lavender
import com.chimu.ui.theme.chimu

/** The ease the Dashboard's motion uses (the same curve as the Transactions menus). */
internal val DashboardEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Room left round a menu so its shadow is not cut off by the popup window. */
private val MenuShadowRoom = 12.dp
private val PillHeight = 48.dp
private val RowHeight = 48.dp

/**
 * A pill that names one choice (a month, or a year) and drops a list from itself when tapped. The list grows out of the
 * pill's edge while its rows fade in one after another and the chevron turns over; the chosen row is ticked (not just
 * coloured), so the state never rests on colour (RULES 21). Tapping outside, or Back, closes it. With Android's animations
 * turned off it simply appears. The same look as the Transactions filter menus.
 *
 * [title] is what a screen reader calls the pill ("Month"), [valueText] is what is written on it ("December").
 */
@Composable
internal fun PickerPill(
    title: String,
    valueText: String,
    choices: List<String>,
    selectedIndex: Int,
    menuWidth: Dp,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = rememberReduceMotion()
    val state = remember { MutableTransitionState(false) }
    val open = state.targetState
    val density = LocalDensity.current
    val chevron by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = if (reduce) snap<Float>() else tween<Float>(320, easing = DashboardEase),
        label = "pickerChevron",
    )

    Box(modifier) {
        Row(
            Modifier
                .height(PillHeight)
                .clip(CircleShape)
                .background(if (open) Lavender.copy(alpha = 0.16f) else Color.Transparent)
                .border(
                    BorderStroke(if (open) 1.5.dp else 1.dp, if (open) MaterialTheme.colorScheme.primary else MaterialTheme.chimu.outlineStrong),
                    CircleShape,
                )
                .clickable(role = Role.DropdownList) { state.targetState = !state.targetState }
                .semantics { contentDescription = "$title: $valueText" }
                .padding(start = 18.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                valueText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Icon(
                ChimuIcons.ChevronDown,
                contentDescription = null,
                tint = MaterialTheme.chimu.outlineStrong,
                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = chevron },
            )
        }

        // The popup stays composed until the closing animation has finished.
        if (state.currentState || state.targetState) {
            val sideRoom = with(density) { MenuShadowRoom.roundToPx() }
            val y = with(density) { (PillHeight + 8.dp - MenuShadowRoom).roundToPx() }
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(-sideRoom, y),
                onDismissRequest = { state.targetState = false },
                properties = PopupProperties(focusable = true),
            ) {
                val origin = TransformOrigin(0.15f, 0f)
                AnimatedVisibility(
                    visibleState = state,
                    enter = if (reduce) EnterTransition.None else
                        fadeIn(tween(180)) +
                            scaleIn(tween(340, easing = DashboardEase), initialScale = 0.94f, transformOrigin = origin) +
                            slideInVertically(tween(340, easing = DashboardEase)) { -it / 14 },
                    exit = if (reduce) ExitTransition.None else
                        fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.96f, transformOrigin = origin),
                ) {
                    PickerMenu(
                        choices = choices,
                        selectedIndex = selectedIndex,
                        menuWidth = menuWidth,
                        open = open,
                        reduce = reduce,
                        onPick = { index ->
                            state.targetState = false
                            onSelect(index)
                        },
                    )
                }
            }
        }
    }
}

/** The list itself: one 48 dp row per choice, scrolled so the chosen row is in view when the list is tall. */
@Composable
private fun PickerMenu(
    choices: List<String>,
    selectedIndex: Int,
    menuWidth: Dp,
    open: Boolean,
    reduce: Boolean,
    onPick: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val tint = Lavender.copy(alpha = 0.16f)
    val firstVisible = (selectedIndex - 2).coerceAtLeast(0)
    val scroll = rememberScrollState(with(density) { (RowHeight * firstVisible).roundToPx() })
    Box(Modifier.padding(MenuShadowRoom)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.width(menuWidth),
        ) {
            Column(
                Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(scroll)
                    .padding(6.dp),
            ) {
                choices.forEachIndexed { i, label ->
                    val on = i == selectedIndex
                    // Each row fades in a little after the one above it, but never later than the sixth.
                    val shown by animateFloatAsState(
                        targetValue = if (open) 1f else 0f,
                        animationSpec = if (reduce) snap<Float>() else tween<Float>(
                            durationMillis = if (open) 240 else 100,
                            delayMillis = if (open) 70 + minOf(i, 6) * 28 else 0,
                            easing = DashboardEase,
                        ),
                        label = "pickerRow$i",
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(RowHeight)
                            .graphicsLayer {
                                alpha = shown
                                translationY = (1f - shown) * -4.dp.toPx()
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) tint else Color.Transparent)
                            .selectable(selected = on, role = Role.RadioButton, onClick = { onPick(i) })
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            ChimuIcons.Check,
                            contentDescription = if (on) "Selected" else null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp).alpha(if (on) 1f else 0f),
                        )
                    }
                }
            }
        }
    }
}
