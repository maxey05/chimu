package com.chimu.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.chimu.ui.theme.chimu

/**
 * Two small icon buttons that switch a chart between two views; a white pill slides under the chosen one. Home uses it for
 * the line and the bars, the Dashboard for the donut and the bars. [secondSelected] says which one is chosen; [onChange]
 * is told whether the second was pressed. Each button is 44 dp inside a 3 dp frame and has a spoken name.
 */
@Composable
fun ChartSwitch(
    first: ImageVector,
    firstName: String,
    second: ImageVector,
    secondName: String,
    secondSelected: Boolean,
    onChange: (second: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val x by animateDpAsState(if (secondSelected) 44.dp else 0.dp, tween(320, easing = DashboardEase), label = "chartSwitch")
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.chimu.detailWash)
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary), RoundedCornerShape(10.dp)),
        )
        Row {
            SwitchButton(first, firstName, !secondSelected) { onChange(false) }
            SwitchButton(second, secondName, secondSelected) { onChange(true) }
        }
    }
}

@Composable
private fun SwitchButton(icon: ImageVector, name: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = name,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.chimu.outlineStrong,
            modifier = Modifier.size(20.dp),
        )
    }
}
