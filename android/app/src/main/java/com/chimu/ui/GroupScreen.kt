package com.chimu.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chimu.ChimuApp
import com.chimu.Group
import com.chimu.GroupCardMath
import com.chimu.GroupMember
import com.chimu.GroupRules
import com.chimu.GroupText
import com.chimu.Money
import com.chimu.SyncText
import com.chimu.ui.theme.ChimuIcons
import com.chimu.ui.theme.chimu
import java.time.YearMonth

/** Which tab the Add a group screen opens on. */
enum class AddGroupMode { Join, Create }

/**
 * The Group tab, drawn to "A v2 - Card stack with motion" (RFC-006, UI v11): a centred title, one card for each group
 * (rounded-square letter, name and member count, overlapping member letters, and what the members spent this month),
 * then Join with code (dark ink) and Create group (outlined). A card opens the group's options. When there are no groups
 * the three birds, a line about what a group is, the sharing notice and the two buttons are the whole page.
 *
 * Everything is read from what this phone has saved, so it works offline; a small line under the title says when that
 * was last brought up to date, and pulling the page down syncs. The cards rise in one after another and their letters
 * pop in (both skipped when Android's animations are off).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(
    app: ChimuApp,
    onAdd: (AddGroupMode) -> Unit,
    onOpenGroup: (String) -> Unit,
) {
    val snap by app.repo.groups.collectAsState()
    val first by app.groupPrefs.first.collectAsState()
    val sync by app.sync.status.collectAsState()
    val groups = remember(snap.groups, first) { GroupRules.ordered(snap.groups, first) }
    val month = remember { YearMonth.now().toString() }
    val freshness = GroupText.freshness(
        if (sync.running) "Syncing now" else SyncText.lastSynced(sync.lastSyncedAt, System.currentTimeMillis()),
    )

    Box(Modifier.fillMaxSize()) {
        TopWash(Modifier.align(Alignment.TopStart))
        PullToRefreshBox(
            isRefreshing = sync.running,
            onRefresh = { app.sync.requestNow() },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = LocalNavInset.current),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(Modifier.riseIn(true, 0), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                            Text("Groups", style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp))
                        }
                        Text(freshness, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (groups.isEmpty()) {
                    item { NoGroups(onAdd) }
                } else {
                    itemsIndexed(groups, key = { _, g -> g.id }) { index, group ->
                        val members = remember(snap, group.id) { snap.membersOf(group.id) }
                        val spent = remember(snap, group.id, month) { GroupCardMath.spentThisMonth(snap.txns, members, month) }
                        GroupCard(
                            index = index,
                            group = group,
                            members = members,
                            spent = spent,
                            onClick = { onOpenGroup(group.id) },
                            modifier = Modifier.riseIn(true, 90 + index * 70),
                        )
                    }
                    item { AddButtons(onAdd, stacked = false, modifier = Modifier.padding(top = 8.dp).riseIn(true, 330)) }
                }
            }
        }
    }
}

/** No groups yet: the three birds, what a group is, the sharing notice, and the two ways in, one above the other. */
@Composable
private fun NoGroups(onAdd: (AddGroupMode) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ChimuTogether(Modifier.fillMaxWidth().widthIn(max = 320.dp))
        Text(
            "A group lets the people in it see each other's spending and totals, for example your family.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            GroupText.SHARING_NOTICE,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        AddButtons(onAdd, stacked = true, modifier = Modifier.padding(top = 24.dp))
    }
}

/** Join with a code (dark ink, filled) and Create group (outlined): side by side under the cards, one above the other on the empty page. */
@Composable
private fun AddButtons(onAdd: (AddGroupMode) -> Unit, stacked: Boolean, modifier: Modifier = Modifier) {
    val join: @Composable (Modifier) -> Unit = { m ->
        InkButton(onClick = { onAdd(AddGroupMode.Join) }, modifier = m) {
            Icon(ChimuIcons.Ticket, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.chimu.dawning)
            Text("Join with code", style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp), modifier = Modifier.padding(start = 8.dp))
        }
    }
    val create: @Composable (Modifier) -> Unit = { m ->
        OutlinedButton(
            onClick = { onAdd(AddGroupMode.Create) },
            modifier = m.heightIn(min = MinTouchHeight),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) {
            Icon(ChimuIcons.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("Create group", style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp), modifier = Modifier.padding(start = 8.dp))
        }
    }
    if (stacked) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            join(Modifier.fillMaxWidth())
            create(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            join(Modifier.weight(1f))
            create(Modifier.weight(1f))
        }
    }
}

/**
 * One group: a rounded-square letter (periwinkle, soft blue, then dawning, by position), the name and member count, a
 * chevron, then the members' overlapping letters and "Spent this month" at the right. The whole card opens the group's options.
 */
@Composable
private fun GroupCard(index: Int, group: Group, members: List<GroupMember>, spent: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (tileFill, tileInk) = tileColors(index)
    GroupPanel(modifier.clickable(onClickLabel = "Open ${group.name}", role = Role.Button, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialBadge(
                text = GroupText.initial(group.name),
                size = 44.dp,
                fill = tileFill,
                ink = tileInk,
                textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.popIn(150 + index * 70),
            )
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    group.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 24.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    GroupText.memberCount(members.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(ChimuIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarStack(members, baseDelay = 210 + index * 70)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text("Spent this month", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    Money.format(spent),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp, fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

/** Up to four members' letters, 30 dp, overlapping by 8, then "+n" in grey. The member count above says it in words, so this is for the eye only. */
@Composable
private fun AvatarStack(members: List<GroupMember>, baseDelay: Int) {
    val shown = members.take(4)
    val extra = members.size - shown.size
    val letter = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Row(Modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
        shown.forEachIndexed { i, m ->
            InitialBadge(
                text = GroupText.initial(m.label),
                size = 30.dp,
                fill = avatarFill(i),
                ink = MaterialTheme.colorScheme.onSurface,
                textStyle = letter,
                ring = true,
                modifier = Modifier.popIn(baseDelay + i * 50),
            )
        }
        if (extra > 0) {
            InitialBadge(
                text = "+$extra",
                size = 30.dp,
                fill = MaterialTheme.chimu.lossContainer,
                ink = MaterialTheme.colorScheme.onSurface,
                textStyle = letter,
                ring = true,
                modifier = Modifier.popIn(baseDelay + shown.size * 50),
            )
        }
    }
}

/** Puts the invite code on the clipboard. */
internal fun copyInviteCode(context: Context, group: Group) {
    context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText("chimu invite code", group.inviteCode))
}

/** Opens Android's share sheet with the invite message. False if the phone has nothing to share with. */
internal fun shareInvite(context: Context, group: Group): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, GroupText.shareMessage(group))
    }
    return try {
        context.startActivity(Intent.createChooser(send, "Share the invite code"))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
