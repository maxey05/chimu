package com.chimu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chimu.ui.theme.ChimuIcons
import com.chimu.ui.theme.PrimaryWash

/**
 * The sheet that cheers when a savings goal has been reached: Chimu with a pennant, "Goal reached!", the goal's name in a
 * chip, and two ways out. It shows once per goal (see [com.chimu.GoalCelebrations]). The goal's amount is left on the goal's
 * own card, so the mascot is never beside a number (DESIGN.md). Swiping it away or pressing Done both count as seen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalReachedSheet(goalName: String, onDone: () -> Unit, onNewGoal: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDone, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ChimuPoseArt(
                ChimuPose.GoalReached,
                Modifier.width(180.dp),
                description = "Chimu cheering with a little flag",
            )
            Text(
                "Goal reached!",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
            Text(
                "Nice work, everyone.",
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                Modifier
                    .padding(top = 16.dp)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(PrimaryWash)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(ChimuIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(goalName, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(onClick = onDone, modifier = Modifier.padding(top = 24.dp).fillMaxWidth().heightIn(min = MinTouchHeight)) {
                Text("Done")
            }
            TextButton(onClick = onNewGoal, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Start a new goal")
            }
        }
    }
}
