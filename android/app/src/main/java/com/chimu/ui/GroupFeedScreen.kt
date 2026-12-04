package com.chimu.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chimu.Categories
import com.chimu.ChimuApp
import com.chimu.GroupFilter
import com.chimu.GroupLedger
import com.chimu.GroupSnapshot
import com.chimu.GroupText
import com.chimu.Ledger
import com.chimu.Money
import com.chimu.ReceiptText
import com.chimu.Txn
import com.chimu.TxnType

/**
 * Everyone's entries in one group (RFC-006): the combined feed, newest first, with a Member and a Category filter. The
 * user's own entries open the normal entry screen; someone else's open a view-only detail screen. It was part of the Group
 * tab before v11 and moved here when the tab became a list of groups.
 */
@Composable
fun GroupFeedScreen(
    app: ChimuApp,
    groupId: String,
    onBack: () -> Unit,
    onOpenOwn: (String) -> Unit,
    onOpenShared: (String) -> Unit,
) {
    val snap by app.repo.groups.collectAsState()
    val group = snap.groups.firstOrNull { it.id == groupId }
    LaunchedEffect(group == null) { if (group == null) onBack() }
    if (group == null) return

    val members = remember(snap, group.id) { snap.membersOf(group.id) }

    // Filters belong to one group and survive rotation.
    var memberFilter by rememberSaveable(group.id) { mutableStateOf<String?>(null) }
    var categoryFilter by rememberSaveable(group.id) { mutableStateOf<String?>(null) }
    val activeMember = memberFilter?.takeIf { id -> members.any { it.userId == id } }
    val feed = remember(snap, group.id, activeMember, categoryFilter) {
        GroupLedger.feed(snap.txns, members.map { it.userId }.toSet(), GroupFilter(activeMember, categoryFilter))
    }

    Column(Modifier.fillMaxSize()) {
        FormHeader("Everyone's entries", onBack = onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text(
                    group.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterMenu(
                        title = "Member",
                        valueText = members.firstOrNull { it.userId == activeMember }?.label ?: "Everyone",
                        choices = listOf(Choice(null, "Everyone")) + members.map { Choice(it.userId, it.label) },
                        onSelect = { memberFilter = it },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterMenu(
                        title = "Category",
                        valueText = categoryFilter?.let { Categories.label(it) } ?: "All",
                        choices = listOf(Choice(null, "All")) + Categories.all.map { Choice(it.slug, it.label) },
                        onSelect = { categoryFilter = it },
                    )
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
            }
            if (feed.isEmpty()) {
                item {
                    Text(
                        GroupText.feedEmpty(activeMember != null || categoryFilter != null),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                items(feed, key = { it.id }) { txn ->
                    val mine = txn.ownerId == snap.me
                    FeedRow(snap, txn, mine, onClick = { if (mine) onOpenOwn(txn.id) else onOpenShared(txn.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

/** One entry in the combined feed. Someone else's reads "View only" in words, so it never relies on colour (RULES 21). */
@Composable
private fun FeedRow(snap: GroupSnapshot, txn: Txn, mine: Boolean, onClick: () -> Unit) {
    val who = GroupText.personLabel(snap.names[txn.ownerId], mine)
    val title = when (txn.type) {
        TxnType.TRANSFER -> "Transfer"
        else -> txn.merchant?.takeIf { it.isNotBlank() } ?: Categories.label(txn.category).ifBlank { txn.type.label }
    }
    val detail = when (txn.type) {
        TxnType.TRANSFER -> "$who · ${wallet(snap, txn.walletId)} to ${wallet(snap, txn.toWalletId)}"
        else -> "$who · ${txn.type.label} · ${Categories.label(txn.category).ifBlank { "No category" }}"
    }
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            Text(Ledger.dateLabel(txn.date), style = MaterialTheme.typography.bodySmall)
            // Only the user's own scans carry a reading state; what a member's phone is doing is not synced.
            if (mine) ReceiptText.listNote(txn)?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }
            else Text("View only", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            if (mine) ReceiptText.listAmount(txn) else Money.formatSigned(txn.type, txn.amount),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

private fun wallet(snap: GroupSnapshot, id: String?): String = snap.walletNames[id] ?: "a wallet"
