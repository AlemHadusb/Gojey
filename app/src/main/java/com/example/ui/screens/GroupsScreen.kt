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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.model.EqubSnapshot
import com.example.data.model.GroupDeletionCheck
import com.example.data.repository.EqubRepository
import com.example.ui.components.CollectionProgressBar
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.GojeyCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.StatusPill
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.launch

@Composable
fun GroupsScreen(
    snapshot: EqubSnapshot,
    onCreateGroup: (name: String, desc: String, amountMinor: Long, freqDays: Int, totalRounds: Int) -> Unit,
    onInspectGroupDeletion: suspend (Long) -> GroupDeletionCheck?,
    onArchiveGroup: (Long) -> Unit,
    onRestoreGroup: (Long) -> Unit,
    onPermanentlyDeleteGroup: (Long) -> Unit,
    onIssueTickets: (groupId: Long, memberId: Long, count: Int, prefix: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showArchived by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var groupForTickets by remember { mutableStateOf<EqubEntity?>(null) }
    var deletionCheck by remember { mutableStateOf<GroupDeletionCheck?>(null) }
    val scope = rememberCoroutineScope()

    val displayedGroups = remember(snapshot.groups, showArchived) {
        snapshot.groups.filter { it.isArchived == showArchived }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (!showArchived) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_group_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "ሓዱሽ ጉሩፕ")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("ነጥፍቲ (${snapshot.groups.count { !it.isArchived }})") },
                        modifier = Modifier.height(48.dp)
                    )
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("Archived (${snapshot.groups.count { it.isArchived }})") },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            if (displayedGroups.isEmpty()) {
                item {
                    EmptyStateBanner(
                        title = if (showArchived) "Archived ጉሩፕ የለን" else "ጉሩፕ ዕቁብ ገና ኣይተፈጠረን",
                        description = if (showArchived) "ዝተዓቀቡ ጉሩፓት ኣብዚ ክረኣዩ እዮም።" else "ሓዱሽ ጉሩፕ ንምፍጣር '+' ጠውቑ።",
                        icon = Icons.Default.Groups
                    )
                }
            } else {
                items(displayedGroups, key = { it.id }) { group ->
                    val summary = remember(group, snapshot.tickets, snapshot.payments, snapshot.winners) {
                        EqubRepository.computeGroupFinancialSummary(
                            group = group,
                            tickets = snapshot.tickets,
                            payments = snapshot.payments,
                            winners = snapshot.winners,
                            roundFilter = group.currentRound
                        )
                    }
                    GojeyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (group.description.isNotBlank()) {
                                    Text(
                                        text = group.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                text = when {
                                    group.isArchived -> "Archived"
                                    group.status == "COMPLETED" -> "ተዛዚሙ"
                                    else -> "ዙር ${group.currentRound}/${group.totalRounds}"
                                },
                                containerColor = if (group.isArchived) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (group.isArchived) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        CollectionProgressBar(
                            collected = summary.totalCollectedMinor,
                            expected = summary.totalExpectedMinor
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        KeyValueRow("ጠቕላላ ዓማዊል", "${summary.totalMembers}")
                        KeyValueRow("ጠቕላላ ብፅሒታት / ትኬታት", "${summary.totalShares}")
                        KeyValueRow("መጠን ሓደ ብፅሒት", CurrencyFormatter.formatEtb(summary.amountPerShareMinor))
                        KeyValueRow("ዝፅበ ኣብዚ ዙር", CurrencyFormatter.formatEtb(summary.totalExpectedMinor))
                        KeyValueRow(
                            "ዝተኣከበ ገንዘብ",
                            CurrencyFormatter.formatEtb(summary.totalCollectedMinor),
                            valueColor = MaterialTheme.colorScheme.primary
                        )
                        KeyValueRow(
                            "ቀሪ ዕዳ",
                            CurrencyFormatter.formatEtb(summary.totalOutstandingMinor),
                            valueColor = if (summary.totalOutstandingMinor > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        KeyValueRow("ዝተኸፈሉ / ዘይተኸፈሉ ትኬታት", "${summary.paidShares} / ${summary.unpaidShares}")
                        KeyValueRow("ጠቕላላ ዕድለኛታት", "${summary.totalWinners}")
                        KeyValueRow("ዝተኸፈለ ሽልማት", CurrencyFormatter.formatEtb(summary.totalPrizePaymentsMinor))
                        KeyValueRow("ቀሪ ባላንስ", CurrencyFormatter.formatEtb(summary.remainingBalanceMinor))

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!group.isArchived) {
                                OutlinedButton(
                                    onClick = { groupForTickets = group },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Default.ConfirmationNumber, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("ትኬት ሃብ")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            deletionCheck = onInspectGroupDeletion(group.id)
                                        }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("delete_group_button_${group.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("ሰርዝ / Archive")
                                }
                            } else {
                                Button(
                                    onClick = { onRestoreGroup(group.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("ካብ Archive ምለስ")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showCreateDialog) {
        CreateGroupDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc, amountMinor, freq, rounds ->
                onCreateGroup(name, desc, amountMinor, freq, rounds)
                showCreateDialog = false
            }
        )
    }

    groupForTickets?.let { group ->
        IssueTicketsDialog(
            group = group,
            activeMembers = snapshot.members.filter { !it.isArchived },
            onDismiss = { groupForTickets = null },
            onConfirm = { memberId, count, prefix ->
                onIssueTickets(group.id, memberId, count, prefix)
                groupForTickets = null
            }
        )
    }

    deletionCheck?.let { check ->
        GroupSafeDeleteDialog(
            check = check,
            onDismiss = { deletionCheck = null },
            onArchive = {
                onArchiveGroup(check.group.id)
                deletionCheck = null
            },
            onPermanentDelete = {
                onPermanentlyDeleteGroup(check.group.id)
                deletionCheck = null
            }
        )
    }
}

@Composable
private fun CreateGroupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("500") }
    var frequencyDays by remember { mutableStateOf("30") }
    var totalRounds by remember { mutableStateOf("12") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ሓዱሽ ጉሩፕ ዕቁብ ፍጠር", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("ስም ጉሩፕ (ንኣብነት: ጎጀይ ዕቁብ 1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("መግለፂ (ኣማራፂ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("መጠን ሓደ ብፅሒት (ETB)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group_amount_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = frequencyDays,
                        onValueChange = { frequencyDays = it },
                        label = { Text("መዓልታት ዙር") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = totalRounds,
                        onValueChange = { totalRounds = it },
                        label = { Text("ብዝሒ ዙራት") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minor = CurrencyFormatter.parseEtbToMinor(amountText)
                    val freq = frequencyDays.toIntOrNull() ?: 30
                    val rounds = totalRounds.toIntOrNull() ?: 12
                    if (name.isBlank() || minor == null || minor <= 0L) {
                        error = "ትኽክለኛ ስምን መጠን ገንዘብን የእትዉ"
                    } else {
                        onConfirm(name, description, minor, freq, rounds)
                    }
                },
                modifier = Modifier.testTag("save_group_button")
            ) {
                Text("ኣቅምጥ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueTicketsDialog(
    group: EqubEntity,
    activeMembers: List<MemberEntity>,
    onDismiss: () -> Unit,
    onConfirm: (memberId: Long, count: Int, prefix: String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedMember by remember { mutableStateOf(activeMembers.firstOrNull()) }
    var countText by remember { mutableStateOf("1") }
    var prefix by remember { mutableStateOf("EQ") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ትኬት ሃብ - ${group.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeMembers.isEmpty()) {
                    Text("ቅድም ካብ ገፅ 'ዓማዊል' ዓሚል መዝግቡ።")
                } else {
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded }
                    ) {
                        OutlinedTextField(
                            value = selectedMember?.let { "${it.fullName} (${it.phoneNumber})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("ዓሚል ምረፅ") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            activeMembers.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text("${member.fullName} (${member.phoneNumber})") },
                                    onClick = {
                                        selectedMember = member
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = countText,
                            onValueChange = { countText = it },
                            label = { Text("ብዝሒ ብፅሒት/ትኬት") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = prefix,
                            onValueChange = { prefix = it },
                            label = { Text("Prefix (EQ)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedMember != null,
                onClick = {
                    val m = selectedMember ?: return@Button
                    val count = (countText.toIntOrNull() ?: 1).coerceIn(1, 50)
                    onConfirm(m.id, count, prefix)
                }
            ) {
                Text("ትኬት ሃብ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}

@Composable
private fun GroupSafeDeleteDialog(
    check: GroupDeletionCheck,
    onDismiss: () -> Unit,
    onArchive: () -> Unit,
    onPermanentDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ምስራዝ / Archive ጉሩፕ: ${check.group.name}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ዓማዊል: ${check.memberCount} • ትኬታት: ${check.ticketCount} • ክፍሊታት: ${check.paymentCount} • ዕድለኛታት: ${check.winnerCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (check.hasFinancialHistory) {
                    Text(
                        text = "መጠንቀቕታ: እዚ ጉሩፕ ታሪኽ ክፍሊት ወይ ዕድለኛ ስለዘለዎ ፋይናንሳዊ ሪፖርታት ከይጠፍኡ ብዘላቂነት ምስራዝ ኣይፍቀድን። ኣብ ክንድኡ 'Archive' ግበሩ።",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = "እዚ ጉሩፕ ታሪኽ ክፍሊት የብሉን። ናብ Archive ከተቐምጥዎ ወይ ብዘላቂነት ክትስርዝዎ ትኽእሉ ኢኹም።",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onArchive) {
                    Icon(Icons.Default.Archive, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Archive")
                }
                if (check.canPermanentlyDelete) {
                    Button(
                        onClick = onPermanentDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("ብዘላቂነት ሰርዝ")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}
