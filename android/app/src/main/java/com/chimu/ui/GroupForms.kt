package com.chimu.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.chimu.ui.theme.chimu
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chimu.ChimuApp
import com.chimu.Group
import com.chimu.GroupResult
import com.chimu.GroupRules
import com.chimu.GroupText
import com.chimu.ui.theme.ChimuIcons
import kotlinx.coroutines.launch

/**
 * "Add a group" (RFC-006, redrawn in v11 to GroupV2): a centred title, a sliding two-tab track (Join with code, Create new), the
 * three-bird picture, the field, the sharing notice, and one dark button pinned to the bottom above the keyboard. Both tabs say, in words and always visible, that everyone in the group sees everything you log, income included
 * (RULES 23). A group that has just been made shows its invite code with Copy and Share. Joining and creating need the
 * internet and change nothing if they can't reach the server (RULES 16, 20).
 */
@Composable
fun AddGroupScreen(app: ChimuApp, initial: AddGroupMode, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var joinTab by rememberSaveable { mutableStateOf(initial == AddGroupMode.Join) }
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var joined by remember { mutableStateOf<Group?>(null) }
    var created by remember { mutableStateOf<Group?>(null) }
    var notSynced by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            if (joinTab) {
                when (val result = app.groups.join(code)) {
                    is GroupResult.Done -> {
                        joined = result.group
                        notSynced = !result.synced
                    }
                    is GroupResult.Failed -> error = result.words
                }
            } else {
                when (val result = app.groups.create(name)) {
                    is GroupResult.Done -> {
                        created = result.group
                        notSynced = !result.synced
                    }
                    is GroupResult.Failed -> error = result.words
                }
            }
            busy = false
        }
    }

    val finished = joined ?: created
    val formReady = if (joinTab) code.length == GroupRules.CODE_LENGTH else name.isNotBlank()
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(Modifier.riseIn(true, 0)) { CenteredHeader("Add a group", onBack = onClose) }
            if (finished == null) {
                SegmentedPill(
                    labels = listOf("Join with code", "Create new"),
                    selected = if (joinTab) 0 else 1,
                    onSelect = {
                        joinTab = it == 0
                        error = null
                    },
                    modifier = Modifier.riseIn(true, 60),
                )
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ChimuTogether(Modifier.fillMaxWidth().widthIn(max = 300.dp))
                Text(
                    "chimu means team.",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp).riseIn(true, 900),
                )
            }

            when {
                joined != null -> JoinedPanel(joined!!, notSynced, onDone = onClose)
                created != null -> CreatedPanel(created!!, notSynced, onDone = onClose)
                joinTab -> {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FieldLabel("Invite code")
                        InviteCodeField(code, onChange = { code = it; error = null }, enabled = !busy, onDone = { if (formReady) submit() })
                    }
                    SharingNotice()
                    ErrorText(error, Modifier.fillMaxWidth())
                }
                else -> {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FieldLabel("Group name")
                        val scheme = MaterialTheme.colorScheme
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; error = null },
                            placeholder = { Text("Reyes Family") },
                            singleLine = true,
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = scheme.outline,
                                focusedBorderColor = scheme.primary,
                            ),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (formReady) submit() }),
                            modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchHeight),
                        )
                    }
                    SharingNotice()
                    ErrorText(error, Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (finished == null) {
            // The one button stays at the bottom, above the keyboard, as in v2.
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp)) {
                InkButton(
                    onClick = ::submit,
                    enabled = !busy && formReady,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (joinTab) (if (busy) "Joining..." else "Join group") else (if (busy) "Creating..." else "Create group"),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp),
                    )
                }
            }
        }
    }
}

/** The small heading above a field: 14 sp, semibold, in the quiet ink. */
@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A new group is ready: its name, its invite code with Copy and Share, and Done. */
@Composable
private fun CreatedPanel(group: Group, notSynced: Boolean, onDone: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${group.name} is ready.", style = MaterialTheme.typography.titleLarge)
        Text("Give people this code. They enter it under Group, then Join with code.", style = MaterialTheme.typography.bodyLarge)
        InviteCodeCard(group, onError = { error = it })
        ErrorText(error)
        if (notSynced) Text("The group will show on the Group tab after the next sync.", style = MaterialTheme.typography.bodyMedium)
        InkButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp)) }
    }
}

@Composable
private fun JoinedPanel(group: Group, notSynced: Boolean, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("You joined ${group.name}.", style = MaterialTheme.typography.titleLarge)
        Text(
            if (notSynced) "Its entries will show on the Group tab after the next sync." else "You can see its members and entries on the Group tab.",
            style = MaterialTheme.typography.bodyLarge,
        )
        InkButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp)) }
    }
}

/** The sharing notice, always visible above the button, in words (RULES 23): a quiet grey panel, an eye in periwinkle, plain 15 sp text. */
@Composable
private fun SharingNotice(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.chimu.lossContainer)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(ChimuIcons.Eye, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp).size(22.dp))
        Text(
            GroupText.SHARING_NOTICE,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

/**
 * Two choices in one grey round track. A white pill slides under the chosen one (380 ms; it jumps when Android's animations
 * are off) and the chosen label turns periwinkle. Each choice is 44 dp tall inside the 4 dp padding, so 52 dp in all.
 */
@Composable
private fun SegmentedPill(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    val bias by animateFloatAsState(
        targetValue = if (selected == 0) -1f else 1f,
        animationSpec = if (reduce) snap() else tween(380),
        label = "tab thumb",
    )
    Box(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.chimu.lossContainer)
            .padding(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.5f)
                .height(44.dp)
                .align(BiasAlignment(bias, 0f))
                .shadow(2.dp, CircleShape)
                .background(scheme.surface, CircleShape),
        )
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                val ink by animateColorAsState(
                    if (on) scheme.primary else scheme.onSurfaceVariant,
                    animationSpec = if (reduce) snap() else tween(300),
                    label = "tab ink",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = ink)
                }
            }
        }
    }
}

/**
 * The invite code as six boxes, three and three. One hidden text field takes the typing (so the keyboard, paste and
 * screen readers work as they do anywhere); the boxes only draw what it holds. Letters and digits only, upper case, six at most.
 * A code that has a character the server never uses (0, 1, I or O) is caught when the button is pressed, with the usual help text.
 */
@Composable
private fun InviteCodeField(code: String, onChange: (String) -> Unit, enabled: Boolean, onDone: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    BasicTextField(
        value = code,
        onValueChange = { raw -> onChange(raw.filter { it.isLetterOrDigit() }.uppercase().take(GroupRules.CODE_LENGTH)) },
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = "Invite code" },
        decorationBox = { inner ->
            Box {
                Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                    for (i in 0 until GroupRules.CODE_LENGTH) {
                        if (i == 3) {
                            Text("\u2013", modifier = Modifier.width(20.dp), color = scheme.outline, textAlign = TextAlign.Center)
                        } else if (i > 0) {
                            Spacer(Modifier.width(6.dp))
                        }
                        val active = focused && i == code.length
                        Box(
                            Modifier
                                .width(44.dp)
                                .height(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) scheme.primaryContainer else scheme.surface)
                                .border(if (active) 2.dp else 1.dp, if (active) scheme.primary else scheme.outline, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (i < code.length) {
                                Text(
                                    code[i].toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 22.sp),
                                    color = scheme.onSurface,
                                    modifier = Modifier.popIn(0),
                                )
                            } else if (active) {
                                Caret()
                            }
                        }
                    }
                }
                // The real field sits over the boxes, invisible, so a tap anywhere on them opens the keyboard.
                Box(Modifier.matchParentSize().alpha(0f)) { inner() }
            }
        },
    )
}

/** The blinking bar in the box that takes the next character. It stays lit when Android's animations are off. */
@Composable
private fun Caret() {
    val reduce = rememberReduceMotion()
    val alpha = if (reduce) {
        1f
    } else {
        val blink by rememberInfiniteTransition(label = "caret").animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(530), RepeatMode.Reverse),
            label = "caret alpha",
        )
        blink
    }
    Box(Modifier.width(2.dp).height(24.dp).alpha(alpha).background(MaterialTheme.colorScheme.primary))
}
