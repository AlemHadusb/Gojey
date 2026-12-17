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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.GuarantorEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.model.EqubSnapshot
import com.example.data.model.MemberDeletionCheck
import com.example.data.model.MemberPaymentReport
import com.example.data.pdf.PdfReportGenerator
import com.example.data.repository.EqubRepository
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.GojeyCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.StatusPill
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.launch

@Composable
fun MembersScreen(
    snapshot: EqubSnapshot,
    onCreateMember: (
        fullName: String,
        phone: String,
        address: String,
        nationalId: String,
        notes: String,
        guarantorName: String,
        guarantorPhone: String,
        guarantorRelation: String
    ) -> Unit,
    onUpdateMember: (
        member: MemberEntity,
        guarantorName: String,
        guarantorPhone: String,
        guarantorRelation: String
    ) -> Unit,
    onInspectMemberDeletion: suspend (Long) -> MemberDeletionCheck?,
    onArchiveMember: (Long) -> Unit,
    onRestoreMember: (Long) -> Unit,
    onPermanentlyDeleteMember: (Long) -> Unit,
    onSaveMemberExcel: (MemberPaymentReport) -> Unit,
    onSaveMemberPdf: (MemberPaymentReport) -> Unit,
    onShareMemberPdf: (MemberPaymentReport) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Pair<MemberEntity, GuarantorEntity?>?>(null) }
    var reportMember by remember { mutableStateOf<MemberEntity?>(null) }
    var deletionCheck by remember { mutableStateOf<MemberDeletionCheck?>(null) }
    val scope = rememberCoroutineScope()

    val filteredMembers = remember(snapshot, searchQuery, showArchived) {
        val q = searchQuery.trim().lowercase()
        snapshot.members
            .filter { it.isArchived == showArchived }
            .filter { member ->
                if (q.isEmpty()) true
                else {
                    val memberTickets = snapshot.tickets.filter { it.memberId == member.id }
                    member.fullName.lowercase().contains(q) ||
                        member.phoneNumber.lowercase().contains(q) ||
                        memberTickets.any { it.ticketNumber.lowercase().contains(q) }
                }
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (!showArchived) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_member_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "ሓዱሽ ዓሚል")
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("ብስም፣ ስልኪ ወይ ትኬት ድለ...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "ድለ") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_search_input")
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("ነጥፍቲ (${snapshot.members.count { !it.isArchived }})") },
                        modifier = Modifier.height(48.dp)
                    )
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("Archived (${snapshot.members.count { it.isArchived }})") },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            if (filteredMembers.isEmpty()) {
                item {
                    EmptyStateBanner(
                        title = "ዝተረኽበ ዓሚል የለን",
                        description = if (showArchived) "Archived ዓማዊል ኣብዚ ክረኣዩ እዮም።" else "ሓዱሽ ዓሚል ንምምዝጋብ '+' ጠውቑ።",
                        icon = Icons.Default.People
                    )
                }
            } else {
                items(filteredMembers, key = { it.id }) { member ->
                    val report = remember(member, snapshot) {
                        EqubRepository.computeMemberPaymentReport(member, snapshot)
                    }
                    val guarantor = report.guarantors.firstOrNull()

                    GojeyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.fullName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ስልኪ: ${member.phoneNumber}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (guarantor != null) {
                                    Text(
                                        text = "ዋሓስ: ${guarantor.fullName} (${guarantor.phoneNumber})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (!member.isArchived) {
                                IconButton(
                                    onClick = { editingMember = member to guarantor }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "ኣመሓይሽ")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        KeyValueRow(
                            "ትኬታት (${report.totalShares})",
                            report.allTickets.joinToString(", ") { it.ticket.ticketNumber }.ifEmpty { "-" }
                        )
                        KeyValueRow(
                            "ጠቕላላ ዝተኸፈለ",
                            CurrencyFormatter.formatEtb(report.totalPaidMinor),
                            valueColor = MaterialTheme.colorScheme.primary
                        )
                        KeyValueRow(
                            "ቀሪ ዕዳ",
                            CurrencyFormatter.formatEtb(report.totalOutstandingMinor),
                            valueColor = if (report.totalOutstandingMinor > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { reportMember = member },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("member_report_button_${member.id}")
                            ) {
                                Icon(Icons.Default.Assessment, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("ሪፖርት ክፍሊት")
                            }
                            if (!member.isArchived) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            deletionCheck = onInspectMemberDeletion(member.id)
                                        }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("delete_member_button_${member.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "ሰርዝ / Archive")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onRestoreMember(member.id) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = "ምለስ")
                                    Spacer(Modifier.width(4.dp))
                                    Text("ምለስ")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showAddDialog) {
        MemberFormDialog(
            initialMember = null,
            initialGuarantor = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, addr, natId, notes, gName, gPhone, gRel ->
                onCreateMember(name, phone, addr, natId, notes, gName, gPhone, gRel)
                showAddDialog = false
            }
        )
    }

    editingMember?.let { (member, guarantor) ->
        MemberFormDialog(
            initialMember = member,
            initialGuarantor = guarantor,
            onDismiss = { editingMember = null },
            onSave = { name, phone, addr, natId, notes, gName, gPhone, gRel ->
                onUpdateMember(
                    member.copy(
                        fullName = name,
                        phoneNumber = phone,
                        address = addr,
                        nationalId = natId,
                        notes = notes
                    ),
                    gName,
                    gPhone,
                    gRel
                )
                editingMember = null
            }
        )
    }

    reportMember?.let { member ->
        val fullReport = remember(member, snapshot) {
            EqubRepository.computeMemberPaymentReport(member, snapshot)
        }
        IndividualMemberReportDialog(
            report = fullReport,
            onDismiss = { reportMember = null },
            onSaveExcel = { onSaveMemberExcel(fullReport) },
            onSavePdf = { onSaveMemberPdf(fullReport) },
            onSharePdf = { onShareMemberPdf(fullReport) }
        )
    }

    deletionCheck?.let { check ->
        MemberSafeDeleteDialog(
            check = check,
            onDismiss = { deletionCheck = null },
            onArchive = {
                onArchiveMember(check.member.id)
                deletionCheck = null
            },
            onPermanentDelete = {
                onPermanentlyDeleteMember(check.member.id)
                deletionCheck = null
            }
        )
    }
}

@Composable
private fun MemberFormDialog(
    initialMember: MemberEntity?,
    initialGuarantor: GuarantorEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String) -> Unit
) {
    var fullName by remember { mutableStateOf(initialMember?.fullName ?: "") }
    var phone by remember { mutableStateOf(initialMember?.phoneNumber ?: "") }
    var address by remember { mutableStateOf(initialMember?.address ?: "") }
    var nationalId by remember { mutableStateOf(initialMember?.nationalId ?: "") }
    var notes by remember { mutableStateOf(initialMember?.notes ?: "") }
    var guarantorName by remember { mutableStateOf(initialGuarantor?.fullName ?: "") }
    var guarantorPhone by remember { mutableStateOf(initialGuarantor?.phoneNumber ?: "") }
    var guarantorRelation by remember { mutableStateOf(initialGuarantor?.relationship ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialMember == null) "ሓዱሽ ዓሚል መዝግብ" else "ሓበሬታ ዓሚል ኣመሓይሽ",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; error = null },
                    label = { Text("ሙሉእ ስም ዓሚል") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; error = null },
                    label = { Text("ቁፅሪ ስልኪ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_phone_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("ኣድራሻ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nationalId,
                    onValueChange = { nationalId = it },
                    label = { Text("መንነት / National ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "ዋሓስ (Guarantor)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = guarantorName,
                    onValueChange = { guarantorName = it },
                    label = { Text("ስም ዋሓስ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guarantorPhone,
                    onValueChange = { guarantorPhone = it },
                    label = { Text("ስልኪ ዋሓስ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guarantorRelation,
                    onValueChange = { guarantorRelation = it },
                    label = { Text("ዝምድና") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("መዘኻኸሪ") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fullName.isBlank() || phone.isBlank()) {
                        error = "ስምን ስልክን ዓሚል ግድን የእትዉ"
                    } else {
                        onSave(fullName, phone, address, nationalId, notes, guarantorName, guarantorPhone, guarantorRelation)
                    }
                },
                modifier = Modifier.testTag("save_member_button")
            ) {
                Text("ኣቅምጥ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}

@Composable
fun IndividualMemberReportDialog(
    report: MemberPaymentReport,
    onDismiss: () -> Unit,
    onSaveExcel: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("ውልቃዊ ሪፖርት ክፍሊት ዓሚል", fontWeight = FontWeight.Bold)
                Text(
                    text = "${report.member.fullName} • ${report.member.phoneNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KeyValueRow("ጉሩፓት", report.groupBreakdowns.joinToString(", ") { it.group.name }.ifEmpty { "-" })
                KeyValueRow("ብዝሒ ብፅሒት (Shares)", "${report.totalShares}")
                KeyValueRow("ትኬታት", report.allTickets.joinToString(", ") { it.ticket.ticketNumber }.ifEmpty { "-" })
                KeyValueRow("ዝፅበ ኣብ ዙር", CurrencyFormatter.formatEtb(report.totalExpectedPerRoundMinor))
                KeyValueRow(
                    "ክሳብ ሎሚ ዝተኸፈለ",
                    CurrencyFormatter.formatEtb(report.totalPaidMinor),
                    valueColor = MaterialTheme.colorScheme.primary
                )
                KeyValueRow(
                    "ቀሪ ዕዳ",
                    CurrencyFormatter.formatEtb(report.totalOutstandingMinor),
                    valueColor = if (report.totalOutstandingMinor > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                KeyValueRow("ብዝሒ ክፍሊታት", "${report.totalPaymentsCount}")
                KeyValueRow("መወዳእታ ክፍሊት", report.lastPaymentDate?.let { CurrencyFormatter.formatDate(it) } ?: "-")
                KeyValueRow("መንገዲ ክፍሊት", report.paymentMethodsUsed.joinToString(", ").ifEmpty { "-" })

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Text("ሰንጠረዥ ታሪኽ ክፍሊት", fontWeight = FontWeight.Bold)

                if (report.paymentHistory.isEmpty()) {
                    Text(
                        text = "ክሳብ ሕዚ ዝተመዝገበ ክፍሊት የለን።",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    report.paymentHistory.forEach { row ->
                        GojeyCard(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "ዙር ${row.roundNumber} | ${row.ticketNumber}",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = CurrencyFormatter.formatEtb(row.amountMinor),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${row.groupName} • ${row.paymentMethod} • ${CurrencyFormatter.formatDate(row.paymentDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveExcel,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Excel")
                    }
                    OutlinedButton(
                        onClick = onSavePdf,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("PDF")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSharePdf,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ኣካፍል")
                    }
                    OutlinedButton(
                        onClick = {
                            val pdfModel = PdfReportGenerator.buildMemberReportPdfModel(report)
                            PdfReportGenerator.printPdfReport(
                                context = context,
                                jobName = "${report.member.fullName}_Payment_Report",
                                report = pdfModel
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("ፕሪንት")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("ዕፀው") }
        }
    )
}

@Composable
private fun MemberSafeDeleteDialog(
    check: MemberDeletionCheck,
    onDismiss: () -> Unit,
    onArchive: () -> Unit,
    onPermanentDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ምስራዝ / Archive ዓሚል: ${check.member.fullName}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ትኬታት: ${check.ticketNumbers.joinToString(", ").ifEmpty { "የለን" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "ክፍሊታት: ${check.paymentCount} • ዕድለኛነት: ${check.winnerCount}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (check.hasFinancialHistory) {
                    Text(
                        text = "እዚ ዓሚል ታሪኽ ክፍሊት ወይ ዕድለኛ ስለዘለዎ ኩሉ ታሪኽን ሪፖርታትን ተዓቂቡ ንምሕላው 'Archive' ይግበሩ።",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        text = "ዝኾነ ፋይናንሳዊ ምንቅስቓስ ስለዘይብሉ ብዘላቂነት ክስረዝ ወይ Archive ክኸውን ይኽእል እዩ።",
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
