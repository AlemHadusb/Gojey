package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.TicketEntity
import com.example.data.model.EqubSnapshot
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.GojeyCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.GoldBright
import com.example.util.CurrencyFormatter

@Composable
fun PaymentsScreen(
    snapshot: EqubSnapshot,
    onRecordPayment: (ticketId: Long, round: Int, method: String, ref: String, notes: String) -> Unit,
    onReversePayment: (paymentId: Long, reason: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGroups = remember(snapshot.groups) { snapshot.groups.filter { !it.isArchived } }
    var selectedGroupId by remember(activeGroups) { mutableStateOf(activeGroups.firstOrNull()?.id) }
    val selectedGroup = activeGroups.firstOrNull { it.id == selectedGroupId } ?: activeGroups.firstOrNull()
    var selectedRound by remember(selectedGroup) { mutableIntStateOf(selectedGroup?.currentRound ?: 1) }
    var statusFilter by remember { mutableStateOf("UNPAID") } // UNPAID, PAID, ALL
    var searchQuery by remember { mutableStateOf("") }

    var ticketToPay by remember { mutableStateOf<Pair<TicketEntity, EqubEntity>?>(null) }
    var paymentToReverseId by remember { mutableStateOf<Long?>(null) }

    val memberMap = remember(snapshot.members) { snapshot.members.associateBy { it.id } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("payments_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeGroups.isEmpty()) {
            item {
                EmptyStateBanner(
                    title = "ነጥፊ ጉሩፕ የለን",
                    description = "ቅድም ካብ ገፅ 'ጉሩፓት' ጉሩፕ ፍጠሩ እሞ ትኬት ሃቡ።",
                    icon = Icons.Default.Payments
                )
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activeGroups, key = { it.id }) { g ->
                        FilterChip(
                            selected = selectedGroup?.id == g.id,
                            onClick = {
                                selectedGroupId = g.id
                                selectedRound = g.currentRound
                            },
                            label = { Text(g.name) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (selectedGroup != null) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((1..selectedGroup.totalRounds).toList()) { roundNum ->
                            FilterChip(
                                selected = selectedRound == roundNum,
                                onClick = { selectedRound = roundNum },
                                label = { Text("ዙር $roundNum") },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("ብስም ወይ ቁፅሪ ትኬት ድለ...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = statusFilter == "UNPAID",
                            onClick = { statusFilter = "UNPAID" },
                            label = { Text("ዘይከፈሉ") },
                            modifier = Modifier.height(48.dp)
                        )
                        FilterChip(
                            selected = statusFilter == "PAID",
                            onClick = { statusFilter = "PAID" },
                            label = { Text("ዝኸፈሉ") },
                            modifier = Modifier.height(48.dp)
                        )
                        FilterChip(
                            selected = statusFilter == "ALL",
                            onClick = { statusFilter = "ALL" },
                            label = { Text("ኩሎም") },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                val groupTickets = snapshot.tickets.filter { it.groupId == selectedGroup.id && it.isActive }
                val approvedInRound = snapshot.payments.filter {
                    it.groupId == selectedGroup.id && it.roundNumber == selectedRound && it.status == "APPROVED"
                }.associateBy { it.ticketId }

                val q = searchQuery.trim().lowercase()
                val filteredTickets = groupTickets.filter { t ->
                    val mName = memberMap[t.memberId]?.fullName?.lowercase().orEmpty()
                    val matchesQuery = q.isEmpty() || t.ticketNumber.lowercase().contains(q) || mName.contains(q)
                    val isPaid = t.id in approvedInRound
                    val matchesStatus = when (statusFilter) {
                        "UNPAID" -> !isPaid
                        "PAID" -> isPaid
                        else -> true
                    }
                    matchesQuery && matchesStatus
                }

                if (filteredTickets.isEmpty()) {
                    item {
                        EmptyStateBanner(
                            title = "ኣብዚ ዝርዝር ትኬት የለን",
                            description = "ናይቲ ዙር ክፍሊታት ተወዲኦም ወይ ትኬት ኣይተዋህበን።",
                            icon = Icons.Default.Payments
                        )
                    }
                } else {
                    items(filteredTickets, key = { it.id }) { ticket ->
                        val member = memberMap[ticket.memberId]
                        val payment = approvedInRound[ticket.id]
                        val expectedMinor = selectedGroup.amountPerShareMinor * ticket.shareCount.coerceAtLeast(1)

                        GojeyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${member?.fullName ?: "-"} (${ticket.ticketNumber})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "ስልኪ: ${member?.phoneNumber ?: "-"} • ${CurrencyFormatter.formatEtb(expectedMinor)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (payment != null) {
                                        Text(
                                            text = "ተኸፊሉ: ${payment.paymentMethod} • ${CurrencyFormatter.formatDate(payment.paymentDate)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (payment == null) {
                                    Button(
                                        onClick = { ticketToPay = ticket to selectedGroup },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("pay_ticket_${ticket.id}")
                                    ) {
                                        Text("ክፈል")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { paymentToReverseId = payment.id },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.Undo, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("ምለስ")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    ticketToPay?.let { (ticket, group) ->
        RecordPaymentDialog(
            ticket = ticket,
            memberName = memberMap[ticket.memberId]?.fullName ?: "-",
            roundNumber = selectedRound,
            amountMinor = group.amountPerShareMinor * ticket.shareCount.coerceAtLeast(1),
            onDismiss = { ticketToPay = null },
            onConfirm = { method, ref, notes ->
                onRecordPayment(ticket.id, selectedRound, method, ref, notes)
                ticketToPay = null
            }
        )
    }

    paymentToReverseId?.let { payId ->
        ReversePaymentDialog(
            onDismiss = { paymentToReverseId = null },
            onConfirm = { reason ->
                onReversePayment(payId, reason)
                paymentToReverseId = null
            }
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    ticket: TicketEntity,
    memberName: String,
    roundNumber: Int,
    amountMinor: Long,
    onDismiss: () -> Unit,
    onConfirm: (method: String, ref: String, notes: String) -> Unit
) {
    val methods = listOf("CASH", "BANK", "TELEBIRR", "CBE_BIRR", "OTHER")
    var selectedMethod by remember { mutableStateOf("CASH") }
    var refNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ክፍሊት መዝግብ", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KeyValueRow("ዓሚል", memberName)
                KeyValueRow("ትኬት / ዙር", "${ticket.ticketNumber} • ዙር $roundNumber")
                KeyValueRow("መጠን", CurrencyFormatter.formatEtb(amountMinor))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(methods) { m ->
                        FilterChip(
                            selected = selectedMethod == m,
                            onClick = { selectedMethod = m },
                            label = { Text(m) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = refNumber,
                    onValueChange = { refNumber = it },
                    label = { Text("ቁፅሪ መረጋገፂ / Reference (ኣማራፂ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("መዘኻኸሪ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMethod, refNumber, notes) },
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("ክፍሊት ኣፅድቕ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}

@Composable
private fun ReversePaymentDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ምምላስ ክፍሊት (Reversal)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ክፍሊት ብቀጥታ ኣይስረዝን፤ ብምምላስ (Reversal) ኣብ Audit Log ይምዝገብ።")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("ምኽንያት ምምላስ") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("ክፍሊት ምለስ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}

@Composable
fun DrawScreen(
    snapshot: EqubSnapshot,
    onDrawWinner: (groupId: Long, roundNumber: Int, manualTicketId: Long?, markPaid: Boolean, notes: String) -> Unit,
    onApprovePayout: (winnerId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGroups = remember(snapshot.groups) { snapshot.groups.filter { !it.isArchived } }
    var selectedGroupId by remember(activeGroups) { mutableStateOf(activeGroups.firstOrNull()?.id) }
    val selectedGroup = activeGroups.firstOrNull { it.id == selectedGroupId } ?: activeGroups.firstOrNull()
    var markPaidImmediately by remember { mutableStateOf(true) }
    var manualTicketId by remember { mutableStateOf<Long?>(null) }
    var notes by remember { mutableStateOf("") }

    val memberMap = remember(snapshot.members) { snapshot.members.associateBy { it.id } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("draw_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeGroups.isEmpty()) {
            item {
                EmptyStateBanner(
                    title = "ጉሩፕ የለን",
                    description = "ዕጫ ንምውፃእ ቅድም ጉሩፕን ትኬታትን ፍጠሩ።",
                    icon = Icons.Default.Casino
                )
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activeGroups, key = { it.id }) { g ->
                        FilterChip(
                            selected = selectedGroup?.id == g.id,
                            onClick = {
                                selectedGroupId = g.id
                                manualTicketId = null
                            },
                            label = { Text("${g.name} (ዙር ${g.currentRound})") },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (selectedGroup != null) {
                val eligibleTickets = snapshot.tickets.filter {
                    it.groupId == selectedGroup.id && it.isActive && !it.hasWon
                }
                val totalPoolMinor = snapshot.tickets
                    .filter { it.groupId == selectedGroup.id && it.isActive }
                    .sumOf { it.shareCount } * selectedGroup.amountPerShareMinor

                item {
                    GojeyCard {
                        Text(
                            text = "ዕጫ ${selectedGroup.name} - ዙር ${selectedGroup.currentRound}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        KeyValueRow("ንዕጫ ዝበቅዑ ትኬታት", "${eligibleTickets.size}")
                        KeyValueRow("ጠቕላላ ሽልማት ዕቁብ", CurrencyFormatter.formatEtb(totalPoolMinor))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = markPaidImmediately,
                                onCheckedChange = { markPaidImmediately = it }
                            )
                            Text("ሽልማት ብኡንብኡ ከም ዝተኸፈለ ኣፅድቕ (ምፅዳቕ)")
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("መዘኻኸሪ ዕጫ (ኣማራፂ)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            enabled = eligibleTickets.isNotEmpty(),
                            onClick = {
                                onDrawWinner(
                                    selectedGroup.id,
                                    selectedGroup.currentRound,
                                    manualTicketId,
                                    markPaidImmediately,
                                    notes
                                )
                                manualTicketId = null
                                notes = ""
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("draw_winner_button")
                        ) {
                            Icon(Icons.Default.Casino, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (manualTicketId == null) "ዕድለኛ ብዕድል ኣውፅእ" else "ዝተመረፀ ትኬት ዕድለኛ ግበር"
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "ዝበቅዑ ትኬታት (ወይ ብኢድ ምረፅ)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(eligibleTickets, key = { it.id }) { t ->
                    val m = memberMap[t.memberId]
                    val isSelected = manualTicketId == t.id
                    GojeyCard(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${m?.fullName ?: "-"}", fontWeight = FontWeight.Bold)
                                Text("ትኬት: ${t.ticketNumber} • ${m?.phoneNumber ?: "-"}")
                            }
                            OutlinedButton(
                                onClick = { manualTicketId = if (isSelected) null else t.id },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (isSelected) "ተመሪፁ" else "ምረፅ")
                            }
                        }
                    }
                }

                // Pending Winner Payouts
                val pendingWinners = snapshot.winners.filter { it.payoutStatus != "PAID" }
                if (pendingWinners.isNotEmpty()) {
                    item {
                        Text(
                            text = "ምፅዳቕ ዝፅበዩ ዕድለኛታት",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(pendingWinners, key = { "pending_${it.id}" }) { w ->
                        val m = memberMap[w.memberId]
                        GojeyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${m?.fullName ?: "-"} (ዙር ${w.roundNumber})", fontWeight = FontWeight.Bold)
                                    Text(CurrencyFormatter.formatEtb(w.prizeAmountMinor))
                                }
                                Button(
                                    onClick = { onApprovePayout(w.id) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("ምፅዳቕ")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    snapshot: EqubSnapshot,
    onApprovePayout: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val groupMap = remember(snapshot.groups) { snapshot.groups.associateBy { it.id } }
    val memberMap = remember(snapshot.members) { snapshot.members.associateBy { it.id } }
    val ticketMap = remember(snapshot.tickets) { snapshot.tickets.associateBy { it.id } }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("ታሪኽ ዕድለኛታት (${snapshot.winners.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Audit Log (${snapshot.auditLogs.size})") }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (snapshot.winners.isEmpty()) {
                    item {
                        EmptyStateBanner(
                            title = "ታሪኽ ዕድለኛታት የለን",
                            description = "ዕጫ ምስ ወፀ ኩሉ ታሪኽ ዕድለኛታት ኣብዚ ይስነድ።",
                            icon = Icons.Default.EmojiEvents
                        )
                    }
                } else {
                    items(snapshot.winners, key = { it.id }) { w ->
                        val gName = groupMap[w.groupId]?.name ?: "-"
                        val mName = memberMap[w.memberId]?.fullName ?: "-"
                        val tNum = ticketMap[w.ticketId]?.ticketNumber ?: "-"
                        GojeyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("$gName • $tNum • ዙር ${w.roundNumber}")
                                    Text(
                                        text = "ዕለት: ${CurrencyFormatter.formatDate(w.drawDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CurrencyFormatter.formatEtb(w.prizeAmountMinor),
                                        fontWeight = FontWeight.Bold,
                                        color = GoldBright
                                    )
                                    if (w.payoutStatus == "PAID") {
                                        StatusPill(
                                            text = "ተኸፊሉ",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        OutlinedButton(
                                            onClick = { onApprovePayout(w.id) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("ምፅዳቕ")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (snapshot.auditLogs.isEmpty()) {
                    item {
                        EmptyStateBanner(
                            title = "Audit Log ባዶ እዩ",
                            description = "ዝኾነ ፋይናንሳዊ ምንቅስቓስን ምምሕዳራዊ ለውጥን ኣብዚ ይምዝገብ።",
                            icon = Icons.Default.History
                        )
                    }
                } else {
                    items(snapshot.auditLogs, key = { it.id }) { log ->
                        GojeyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatusPill(
                                    text = log.actionType,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = CurrencyFormatter.formatDateTime(log.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
