package com.chimu.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.chimu.ChimuApp
import com.chimu.Group
import com.chimu.GroupLedger
import com.chimu.GroupMember
import com.chimu.GroupResult
import com.chimu.GroupRules
import com.chimu.GroupSnapshot
import com.chimu.GroupText
import com.chimu.Money
import com.chimu.ui.theme.ChimuIcons
import com.chimu.ui.theme.chimu
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * One group's options, drawn to "A v2 - Card stack with motion" (RFC-006, UI v11), top to bottom: the group's name
 * centred under a back arrow; the invite code, large, with Copy and Share; the members (a letter, the name, their role
 * and this month's totals, and an outlined Remove for the person who started the group); then a hairline and the
 * settings rows, "Everyone's entries" (where v2 has Rename group, which chimu has no server call for), "Open this group
 * first", and Leave group.
 *
 * Remove and Leave still ask first, because the server cannot undo them (RULES 17), so there is no Undo bar; the dark
 * bar at the bottom confirms what was done. When the group is gone from this phone (left, or the person who started it
 * removed you) the screen closes itself, once.
 */
@Composable
fun GroupOptionsScreen(app: ChimuApp, groupId: String, onBack: () -> Unit, onOpenFeed: () -> Unit) {
    val snap by app.repo.groups.collectAsState()
    val first by app.groupPrefs.first.collectAsState()
    val group = snap.groups.firstOrNull { it.id == groupId }

    // Leaving finishes the sync before it answers, which also removes the group from the snapshot: both paths close the screen, so close once.
    var closed by remember { mutableStateOf(false) }
    val close = {
        if (!closed) {
            closed = true
            onBack()
        }
    }
    LaunchedEffect(group == null) { if (group == null) close() }

    if (group != null) {
        OptionsContent(
            app = app,
            snap = snap,
            group = group,
            showFirst = first == group.id,
            onBack = close,
            onOpenFeed = onOpenFeed,
        )
    }
}

@Composable
private fun OptionsContent(
    app: ChimuApp,
    snap: GroupSnapshot,
    group: Group,
    showFirst: Boolean,
    onBack: () -> Unit,
    onOpenFeed: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val month = remember { YearMonth.now().toString() }
    val members = remember(snap, group.id) { snap.membersOf(group.id) }
    val totals = remember(snap, group.id, month) { GroupLedger.memberTotals(snap.txns, members, month).associateBy { it.member.userId } }

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<GroupMember?>(null) }

    // The dark confirmation bar stays four seconds.
    LaunchedEffect(message) {
        if (message != null) {
            delay(4000)
            message = null
        }
    }

    fun perform(call: suspend () -> GroupResult, done: String, onDone: () -> Unit = {}) {
        busy = true
        message = null
        error = null
        scope.launch {
            when (val result = call()) {
                is GroupResult.Done -> {
                    message = if (result.synced) done else "$done The lists will update at the next sync."
                    onDone()
                }
                is GroupResult.Failed -> error = result.words
            }
            busy = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(Modifier.riseIn(true, 0)) { CenteredHeader(group.name, onBack = onBack) }

            InviteCodeCard(group, onError = { error = it }, modifier = Modifier.riseIn(true, 60))
            ErrorText(error)

            Column {
                Text(
                    "Members",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp).riseIn(true, 140),
                )
                members.forEachIndexed { index, member ->
                    MemberRow(
                        index = index,
                        member = member,
                        spent = totals[member.userId]?.totals?.spent ?: 0,
                        income = totals[member.userId]?.totals?.income ?: 0,
                        canRemove = GroupRules.canRemove(members, member),
                        busy = busy,
                        onRemove = { removing = member },
                        modifier = Modifier.riseIn(true, 200 + index * 60),
                    )
                }
            }

            Column(Modifier.fillMaxWidth().riseIn(true, 360)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                SettingRow(onClick = onOpenFeed) {
                    Text("Everyone's entries", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Icon(ChimuIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = MinTouchHeight).toggleable(
                        value = showFirst,
                        role = Role.Switch,
                        onValueChange = { app.groupPrefs.toggleFirst(group.id) },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Open this group first", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    val scheme = MaterialTheme.colorScheme
                    Switch(
                        checked = showFirst,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = scheme.primary,
                            checkedBorderColor = scheme.primary,
                            checkedThumbColor = Color.White,
                            uncheckedTrackColor = scheme.surface,
                            uncheckedBorderColor = scheme.outline,
                            uncheckedThumbColor = scheme.outline,
                        ),
                    )
                }
                if (GroupRules.canLeave(members)) {
                    OutlinedButton(
                        onClick = { confirmLeave = true },
                        enabled = !busy,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text("Leave group", style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp)) }
                } else {
                    Text(
                        "You started this group, so you can leave once everyone else has left or been removed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(88.dp))
        }

        message?.let { Snack(it, Modifier.align(Alignment.BottomCenter)) }
    }

    if (confirmLeave) {
        val alone = members.size == 1
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave ${group.name}?") },
            text = {
                Text(
                    if (alone) {
                        "You are the only member, so leaving deletes the group and its invite code."
                    } else {
                        "You will stop seeing the other members' entries, and they will stop seeing yours. What you logged stays yours."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        perform({ app.groups.leave(group.id) }, "You left ${group.name}.", onDone = onBack)
                    },
                    modifier = Modifier.heightIn(min = MinTouchHeight),
                ) { Text("Leave group") }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }, modifier = Modifier.heightIn(min = MinTouchHeight)) { Text("Stay") } },
        )
    }

    removing?.let { target ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${target.label}?") },
            text = { Text("They will stop seeing your entries, and you will stop seeing theirs, unless you share another group.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        removing = null
                        perform({ app.groups.remove(group.id, target.userId) }, "${target.label} was removed.")
                    },
                    modifier = Modifier.heightIn(min = MinTouchHeight),
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }, modifier = Modifier.heightIn(min = MinTouchHeight)) { Text("Keep") } },
        )
    }
}

/** A plain settings row: 56 dp tall, text at the left and something small at the right, the whole row pressable. */
@Composable
private fun SettingRow(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinTouchHeight).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** The dark bar at the bottom that says what was just done. It has no Undo, because Remove and Leave can't be undone. */
@Composable
private fun Snack(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.onSurface)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = MaterialTheme.chimu.dawning)
    }
}

/**
 * One member: a 36 dp round letter, the name, their role, and this month's totals; an outlined Remove (36 dp pill in a
 * 48 dp touch target, dark red text) when the person who started the group may remove them.
 */
@Composable
private fun MemberRow(
    index: Int,
    member: GroupMember,
    spent: Long,
    income: Long,
    canRemove: Boolean,
    busy: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        InitialBadge(
            text = GroupText.initial(member.label),
            size = 36.dp,
            fill = avatarFill(index),
            ink = MaterialTheme.colorScheme.onSurface,
            textStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        )
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 10.dp, bottom = 10.dp)) {
            Text(member.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                GroupText.roleLabel(member.role),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Spent ${Money.format(spent)} · Income ${Money.format(income)} this month",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (canRemove) {
            Box(
                Modifier.heightIn(min = 48.dp).clickable(enabled = !busy, role = Role.Button, onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .height(36.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Remove",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/**
 * The invite code card: "Invite code" in the small heading face, the code at 30 sp with its characters falling in one
 * after another and a dash between the halves, then Copy (outlined, turns pale blue with a tick and says "Copied" for
 * two seconds) and Share (dark ink). It carries no explanation under it: the sharing notice is on the screens where
 * someone joins (RULES 23). Used here and on the screen that shows a new group's code.
 */
@Composable
internal fun InviteCodeCard(group: Group, onError: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    var copied by remember(group.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    val spec = if (reduce) snap<Color>() else tween<Color>(250)
    val copyFill by animateColorAsState(if (copied) scheme.primaryContainer else Color.Transparent, spec, label = "copy fill")
    val copyEdge by animateColorAsState(if (copied) scheme.primary else scheme.outline, spec, label = "copy edge")
    val copyInk by animateColorAsState(if (copied) scheme.primary else scheme.onSurface, spec, label = "copy ink")

    GroupPanel(modifier, padding = 18.dp) {
        Text("Invite code", style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp), color = scheme.onSurfaceVariant)
        Row(
            Modifier
                .padding(top = 14.dp)
                .clearAndSetSemantics { contentDescription = "Invite code ${group.inviteCode.toList().joinToString(" ")}" },
        ) {
            GroupText.codeWithDash(group.inviteCode).forEachIndexed { i, ch ->
                Text(
                    ch.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 30.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.18.em,
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.dropIn(220 + i * 60),
                )
            }
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    copyInviteCode(context, group)
                    copied = true
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                border = BorderStroke(1.dp, copyEdge),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = copyFill, contentColor = copyInk),
            ) {
                Icon(if (copied) ChimuIcons.Check else ChimuIcons.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(if (copied) "Copied" else "Copy", style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), modifier = Modifier.padding(start = 8.dp))
            }
            InkButton(
                onClick = { if (!shareInvite(context, group)) onError("This phone has no app to share with. Copy the code instead.") },
                modifier = Modifier.weight(1f),
                height = 48.dp,
            ) {
                Icon(ChimuIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.chimu.dawning)
                Text("Share", style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
