package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.excel.ExcelCell
import com.example.data.excel.ExcelSheet
import com.example.data.model.EqubSnapshot
import com.example.data.model.GroupFinancialSummary
import com.example.data.pdf.PdfReportGenerator
import com.example.data.pdf.PdfTableReport
import com.example.data.repository.EqubRepository
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.GojeyCard
import com.example.ui.components.KeyValueRow
import com.example.util.CurrencyFormatter
import java.util.Calendar

enum class ReportType(val tigrinyaTitle: String) {
    GROUP_SUMMARY("ፋይናንሳዊ ፀብፃብ ጉሩፓት"),
    MEMBER_SUMMARY("ውልቃዊ ፀብፃብ ዓሚል"),
    DAILY_COLLECTION("መዓልታዊ ኣታዊ"),
    WEEKLY_COLLECTION("ሰሙናዊ ኣታዊ"),
    MONTHLY_COLLECTION("ወርሓዊ ኣታዊ"),
    ANNUAL_COLLECTION("ዓመታዊ ኣታዊ"),
    OUTSTANDING("ዘይተኸፈለ ዕዳ"),
    PAID_MEMBERS("ዝኸፈሉ ዓማዊል"),
    UNPAID_MEMBERS("ዘይከፈሉ ዓማዊል"),
    WINNER_HISTORY("ታሪኽ ዕድለኛታት"),
    FULL_PAYMENT_HISTORY("ምሉእ ታሪኽ ክፍሊት")
}

private data class BuiltReportData(
    val title: String,
    val subtitle: String,
    val summaryPairs: List<Pair<String, String>>,
    val headers: List<String>,
    val stringRows: List<List<String>>,
    val excelSheet: ExcelSheet,
    val pdfReport: PdfTableReport
)

@Composable
fun ReportingCenterScreen(
    snapshot: EqubSnapshot,
    onExportExcel: (suggestedName: String, sheet: ExcelSheet) -> Unit,
    onExportPdf: (suggestedName: String, report: PdfTableReport) -> Unit,
    onSharePdf: (fileName: String, report: PdfTableReport) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedType by remember { mutableStateOf(ReportType.GROUP_SUMMARY) }
    var selectedGroupId by remember { mutableStateOf<Long?>(null) }
    var roundFilterText by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    val builtReport = remember(snapshot, selectedType, selectedGroupId, roundFilterText, searchQuery) {
        buildReportData(
            snapshot = snapshot,
            type = selectedType,
            groupIdFilter = selectedGroupId,
            roundFilter = roundFilterText.toIntOrNull(),
            searchQuery = searchQuery.trim()
        )
    }

    val groupSummaries = remember(snapshot, selectedGroupId, roundFilterText) {
        val roundFilter = roundFilterText.toIntOrNull()
        snapshot.groups
            .filter { selectedGroupId == null || it.id == selectedGroupId }
            .map { g ->
                EqubRepository.computeGroupFinancialSummary(
                    group = g,
                    tickets = snapshot.tickets,
                    payments = snapshot.payments,
                    winners = snapshot.winners,
                    roundFilter = roundFilter ?: g.currentRound
                )
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("reporting_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "ማእኸል ሪፖርት (100% Offline)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "ካብ ትኽክለኛ ዳታቤዝ ዝተሰልዐ ፋይናንሳዊ ፀብፃብ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Report Selector Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportType.entries) { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.tigrinyaTitle) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        // Filters: Search + Group + Round
        item {
            GojeyCard {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("ድለ (ስም፣ ስልኪ፣ ትኬት ወይ ጉሩፕ)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = roundFilterText,
                        onValueChange = { roundFilterText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("ዙር (ኣማራፂ)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedGroupId == null,
                            onClick = { selectedGroupId = null },
                            label = { Text("ኩሎም ጉሩፓት") },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                    items(snapshot.groups, key = { it.id }) { g ->
                        FilterChip(
                            selected = selectedGroupId == g.id,
                            onClick = { selectedGroupId = g.id },
                            label = { Text(g.name) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }

        // Action Bar: Excel, PDF, Share, Print
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val fileName = "Gojey_${selectedType.name}_${CurrencyFormatter.formatFileDate()}.xlsx"
                        onExportExcel(fileName, builtReport.excelSheet)
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("report_save_excel_btn")
                ) {
                    Icon(Icons.Default.TableView, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Excel")
                }
                OutlinedButton(
                    onClick = {
                        val fileName = "Gojey_${selectedType.name}_${CurrencyFormatter.formatFileDate()}.pdf"
                        onExportPdf(fileName, builtReport.pdfReport)
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("report_save_pdf_btn")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("PDF")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val fileName = "Gojey_${selectedType.name}_${CurrencyFormatter.formatFileDate()}.pdf"
                        onSharePdf(fileName, builtReport.pdfReport)
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("ኣካፍል")
                }
                OutlinedButton(
                    onClick = {
                        PdfReportGenerator.printPdfReport(
                            context = context,
                            jobName = "Gojey_${selectedType.name}",
                            report = builtReport.pdfReport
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

        // Visual Chart when Group Summary is selected
        if (selectedType == ReportType.GROUP_SUMMARY && groupSummaries.isNotEmpty()) {
            item {
                GroupCollectionBarChart(summaries = groupSummaries)
            }
        }

        // Report Summary Card
        item {
            GojeyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                Text(builtReport.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(builtReport.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                builtReport.summaryPairs.forEach { (k, v) ->
                    KeyValueRow(k, v)
                }
            }
        }

        // Report Table Rows
        if (builtReport.stringRows.isEmpty()) {
            item {
                EmptyStateBanner(
                    title = "ዝርዝር ሪፖርት የለን",
                    description = "ንዝተመረፀ መፅረዪ (Filter) መዝገብ ኣይተረኽበን።",
                    icon = Icons.Default.Assessment
                )
            }
        } else {
            items(builtReport.stringRows.withIndex().toList(), key = { "row_${it.index}" }) { (_, row) ->
                GojeyCard {
                    builtReport.headers.forEachIndexed { idx, header ->
                        val cellVal = row.getOrNull(idx) ?: "-"
                        KeyValueRow(header, cellVal)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCollectionBarChart(summaries: List<GroupFinancialSummary>) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val goldColor = MaterialTheme.colorScheme.secondary
    val maxVal = summaries.maxOfOrNull { maxOf(it.totalExpectedMinor, it.totalCollectedMinor) }?.coerceAtLeast(1L) ?: 1L

    GojeyCard {
        Text("ቻርት ኣታዊ ጉሩፓት (Collected vs Expected)", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        summaries.take(6).forEach { s ->
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(s.group.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${CurrencyFormatter.formatEtb(s.totalCollectedMinor)} / ${CurrencyFormatter.formatEtb(s.totalExpectedMinor)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                ) {
                    val expectedW = (s.totalExpectedMinor.toFloat() / maxVal.toFloat()) * size.width
                    val collectedW = (s.totalCollectedMinor.toFloat() / maxVal.toFloat()) * size.width
                    drawRect(
                        color = goldColor.copy(alpha = 0.28f),
                        topLeft = Offset.Zero,
                        size = Size(expectedW.coerceAtLeast(4f), size.height)
                    )
                    drawRect(
                        color = primaryColor,
                        topLeft = Offset.Zero,
                        size = Size(collectedW.coerceAtLeast(2f), size.height)
                    )
                }
            }
        }
    }
}

private fun buildReportData(
    snapshot: EqubSnapshot,
    type: ReportType,
    groupIdFilter: Long?,
    roundFilter: Int?,
    searchQuery: String
): BuiltReportData {
    val q = searchQuery.lowercase()
    val groupMap = snapshot.groups.associateBy { it.id }
    val memberMap = snapshot.members.associateBy { it.id }
    val ticketMap = snapshot.tickets.associateBy { it.id }
    val approvedPayments = snapshot.payments.filter { it.status == "APPROVED" }

    val filteredGroups = snapshot.groups.filter { g ->
        (groupIdFilter == null || g.id == groupIdFilter) &&
            (q.isEmpty() || g.name.lowercase().contains(q))
    }

    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun paymentsSince(startMillis: Long) = approvedPayments.filter { p ->
        p.paymentDate >= startMillis &&
            (groupIdFilter == null || p.groupId == groupIdFilter) &&
            (roundFilter == null || p.roundNumber == roundFilter) &&
            (q.isEmpty() ||
                (memberMap[p.memberId]?.fullName?.lowercase()?.contains(q) == true) ||
                (ticketMap[p.ticketId]?.ticketNumber?.lowercase()?.contains(q) == true) ||
                (groupMap[p.groupId]?.name?.lowercase()?.contains(q) == true))
    }

    return when (type) {
        ReportType.GROUP_SUMMARY -> {
            val summaries = filteredGroups.map { g ->
                EqubRepository.computeGroupFinancialSummary(
                    group = g,
                    tickets = snapshot.tickets,
                    payments = approvedPayments,
                    winners = snapshot.winners,
                    roundFilter = roundFilter ?: g.currentRound
                )
            }
            val headers = listOf("ጉሩፕ", "ዓማዊል", "ብፅሒት", "ዝፅበ (ETB)", "ዝተኣከበ (ETB)", "ዕዳ (ETB)", "ዝኸፈሉ/ዘይከፈሉ")
            val rows = summaries.map { s ->
                listOf(
                    s.group.name,
                    "${s.totalMembers}",
                    "${s.totalShares}",
                    CurrencyFormatter.formatEtb(s.totalExpectedMinor),
                    CurrencyFormatter.formatEtb(s.totalCollectedMinor),
                    CurrencyFormatter.formatEtb(s.totalOutstandingMinor),
                    "${s.paidShares}/${s.unpaidShares}"
                )
            }
            val excelRows = summaries.map { s ->
                listOf(
                    ExcelCell.Text(s.group.name),
                    ExcelCell.Integer(s.totalMembers.toLong()),
                    ExcelCell.Integer(s.totalShares.toLong()),
                    ExcelCell.CurrencyEtb(s.totalExpectedMinor),
                    ExcelCell.CurrencyEtb(s.totalCollectedMinor),
                    ExcelCell.CurrencyEtb(s.totalOutstandingMinor),
                    ExcelCell.Text("${s.paidShares}/${s.unpaidShares}")
                )
            }
            val totalCollected = summaries.sumOf { it.totalCollectedMinor }
            val totalExpected = summaries.sumOf { it.totalExpectedMinor }
            val totalOutstanding = summaries.sumOf { it.totalOutstandingMinor }
            val pairs = listOf(
                "ብዝሒ ጉሩፓት" to "${summaries.size}",
                "ዝፅበ" to CurrencyFormatter.formatEtb(totalExpected),
                "ዝተኣከበ" to CurrencyFormatter.formatEtb(totalCollected),
                "ዘይተኸፈለ ዕዳ" to CurrencyFormatter.formatEtb(totalOutstanding)
            )
            BuiltReportData(
                title = type.tigrinyaTitle,
                subtitle = "ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
                summaryPairs = pairs,
                headers = headers,
                stringRows = rows,
                excelSheet = ExcelSheet(
                    name = "Group Financial",
                    headers = headers,
                    rows = excelRows,
                    totalRow = listOf(
                        ExcelCell.Text("TOTAL"),
                        ExcelCell.Integer(summaries.sumOf { it.totalMembers }.toLong()),
                        ExcelCell.Integer(summaries.sumOf { it.totalShares }.toLong()),
                        ExcelCell.CurrencyEtb(totalExpected),
                        ExcelCell.CurrencyEtb(totalCollected),
                        ExcelCell.CurrencyEtb(totalOutstanding),
                        ExcelCell.Text("")
                    )
                ),
                pdfReport = PdfTableReport(
                    title = "ጎጀይ ዕቁብ - ${type.tigrinyaTitle}",
                    subtitle = "ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
                    summaryPairs = pairs,
                    headers = headers,
                    rows = rows,
                    footerTotalLine = "ዝተኣከበ: ${CurrencyFormatter.formatEtb(totalCollected)} | ዕዳ: ${CurrencyFormatter.formatEtb(totalOutstanding)}"
                )
            )
        }

        ReportType.MEMBER_SUMMARY -> {
            val reports = snapshot.members
                .filter { m ->
                    q.isEmpty() ||
                        m.fullName.lowercase().contains(q) ||
                        m.phoneNumber.lowercase().contains(q) ||
                        snapshot.tickets.any { it.memberId == m.id && it.ticketNumber.lowercase().contains(q) }
                }
                .map { EqubRepository.computeMemberPaymentReport(it, snapshot) }
            val headers = listOf("ዓሚል", "ስልኪ", "ብፅሒት", "ዝተኸፈለ (ETB)", "ዕዳ (ETB)", "ክፍሊታት")
            val rows = reports.map { r ->
                listOf(
                    r.member.fullName,
                    r.member.phoneNumber,
                    "${r.totalShares}",
                    CurrencyFormatter.formatEtb(r.totalPaidMinor),
                    CurrencyFormatter.formatEtb(r.totalOutstandingMinor),
                    "${r.totalPaymentsCount}"
                )
            }
            val excelRows = reports.map { r ->
                listOf(
                    ExcelCell.Text(r.member.fullName),
                    ExcelCell.Text(r.member.phoneNumber),
                    ExcelCell.Integer(r.totalShares.toLong()),
                    ExcelCell.CurrencyEtb(r.totalPaidMinor),
                    ExcelCell.CurrencyEtb(r.totalOutstandingMinor),
                    ExcelCell.Integer(r.totalPaymentsCount.toLong())
                )
            }
            val totalPaid = reports.sumOf { it.totalPaidMinor }
            val totalOut = reports.sumOf { it.totalOutstandingMinor }
            val pairs = listOf(
                "ብዝሒ ዓማዊል" to "${reports.size}",
                "ጠቕላላ ዝተኸፈለ" to CurrencyFormatter.formatEtb(totalPaid),
                "ጠቕላላ ዕዳ" to CurrencyFormatter.formatEtb(totalOut)
            )
            BuiltReportData(
                title = type.tigrinyaTitle,
                subtitle = "ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
                summaryPairs = pairs,
                headers = headers,
                stringRows = rows,
                excelSheet = ExcelSheet("Member Summary", headers, excelRows),
                pdfReport = PdfTableReport("ጎጀይ ዕቁብ - ${type.tigrinyaTitle}", "", pairs, headers, rows)
            )
        }

        ReportType.DAILY_COLLECTION,
        ReportType.WEEKLY_COLLECTION,
        ReportType.MONTHLY_COLLECTION,
        ReportType.ANNUAL_COLLECTION,
        ReportType.FULL_PAYMENT_HISTORY -> {
            val since = when (type) {
                ReportType.DAILY_COLLECTION -> todayStart
                ReportType.WEEKLY_COLLECTION -> todayStart - 6L * 86_400_000L
                ReportType.MONTHLY_COLLECTION -> todayStart - 29L * 86_400_000L
                ReportType.ANNUAL_COLLECTION -> todayStart - 364L * 86_400_000L
                else -> 0L
            }
            val list = paymentsSince(since).sortedByDescending { it.paymentDate }
            val headers = listOf("ዓሚል", "ጉሩፕ", "ትኬት", "ዙር", "መጠን (ETB)", "መንገዲ", "ዕለት")
            val rows = list.map { p ->
                listOf(
                    memberMap[p.memberId]?.fullName ?: "-",
                    groupMap[p.groupId]?.name ?: "-",
                    ticketMap[p.ticketId]?.ticketNumber ?: "-",
                    "ዙር ${p.roundNumber}",
                    CurrencyFormatter.formatEtb(p.amountMinor),
                    p.paymentMethod,
                    CurrencyFormatter.formatDate(p.paymentDate)
                )
            }
            val excelRows = list.map { p ->
                listOf(
                    ExcelCell.Text(memberMap[p.memberId]?.fullName ?: "-"),
                    ExcelCell.Text(groupMap[p.groupId]?.name ?: "-"),
                    ExcelCell.Text(ticketMap[p.ticketId]?.ticketNumber ?: "-"),
                    ExcelCell.Integer(p.roundNumber.toLong()),
                    ExcelCell.CurrencyEtb(p.amountMinor),
                    ExcelCell.Text(p.paymentMethod),
                    ExcelCell.DateMillis(p.paymentDate)
                )
            }
            val totalAmt = list.sumOf { it.amountMinor }
            val pairs = listOf(
                "ብዝሒ ክፍሊታት" to "${list.size}",
                "ጠቕላላ ኣታዊ" to CurrencyFormatter.formatEtb(totalAmt)
            )
            BuiltReportData(
                title = type.tigrinyaTitle,
                subtitle = "ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
                summaryPairs = pairs,
                headers = headers,
                stringRows = rows,
                excelSheet = ExcelSheet(
                    name = type.name.take(28),
                    headers = headers,
                    rows = excelRows,
                    totalRow = listOf(
                        ExcelCell.Text("TOTAL"), ExcelCell.Text(""), ExcelCell.Text(""),
                        ExcelCell.Integer(list.size.toLong()),
                        ExcelCell.CurrencyEtb(totalAmt),
                        ExcelCell.Text(""), ExcelCell.Text("")
                    )
                ),
                pdfReport = PdfTableReport(
                    title = "ጎጀይ ዕቁብ - ${type.tigrinyaTitle}",
                    subtitle = "ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
                    summaryPairs = pairs,
                    headers = headers,
                    rows = rows,
                    footerTotalLine = "ጠቕላላ ኣታዊ: ${CurrencyFormatter.formatEtb(totalAmt)}"
                )
            )
        }

        ReportType.OUTSTANDING,
        ReportType.UNPAID_MEMBERS,
        ReportType.PAID_MEMBERS -> {
            val activeTickets = snapshot.tickets.filter { t ->
                t.isActive &&
                    (groupIdFilter == null || t.groupId == groupIdFilter) &&
                    (q.isEmpty() ||
                        (memberMap[t.memberId]?.fullName?.lowercase()?.contains(q) == true) ||
                        t.ticketNumber.lowercase().contains(q))
            }
            val rowsList = activeTickets.mapNotNull { t ->
                val g = groupMap[t.groupId] ?: return@mapNotNull null
                val m = memberMap[t.memberId] ?: return@mapNotNull null
                val targetRound = roundFilter ?: g.currentRound
                val paid = approvedPayments.any { it.ticketId == t.id && it.roundNumber == targetRound }
                val show = when (type) {
                    ReportType.PAID_MEMBERS -> paid
                    ReportType.UNPAID_MEMBERS, ReportType.OUTSTANDING -> !paid
                    else -> true
                }
                if (!show) return@mapNotNull null
                val amt = g.amountPerShareMinor * t.shareCount.coerceAtLeast(1)
                Triple(m, g to t, amt to targetRound)
            }
            val headers = listOf("ዓሚል", "ስልኪ", "ጉሩፕ", "ትኬት", "ዙር", "መጠን (ETB)")
            val rows = rowsList.map { (m, gt, ar) ->
                listOf(m.fullName, m.phoneNumber, gt.first.name, gt.second.ticketNumber, "ዙር ${ar.second}", CurrencyFormatter.formatEtb(ar.first))
            }
            val excelRows = rowsList.map { (m, gt, ar) ->
                listOf(
                    ExcelCell.Text(m.fullName),
                    ExcelCell.Text(m.phoneNumber),
                    ExcelCell.Text(gt.first.name),
                    ExcelCell.Text(gt.second.ticketNumber),
                    ExcelCell.Integer(ar.second.toLong()),
                    ExcelCell.CurrencyEtb(ar.first)
                )
            }
            val sumAmt = rowsList.sumOf { it.third.first }
            val pairs = listOf(
                "ብዝሒ ትኬታት" to "${rowsList.size}",
                "ጠቕላላ መጠን" to CurrencyFormatter.formatEtb(sumAmt)
            )
            BuiltReportData(
                title = type.tigrinyaTitle,
                subtitle = "ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
                summaryPairs = pairs,
                headers = headers,
                stringRows = rows,
                excelSheet = ExcelSheet(type.name.take(28), headers, excelRows),
                pdfReport = PdfTableReport("ጎጀይ ዕቁብ - ${type.tigrinyaTitle}", "", pairs, headers, rows)
            )
        }

        ReportType.WINNER_HISTORY -> {
            val winners = snapshot.winners.filter { w ->
                (groupIdFilter == null || w.groupId == groupIdFilter) &&
                    (roundFilter == null || w.roundNumber == roundFilter) &&
                    (q.isEmpty() ||
                        (memberMap[w.memberId]?.fullName?.lowercase()?.contains(q) == true) ||
                        (ticketMap[w.ticketId]?.ticketNumber?.lowercase()?.contains(q) == true))
            }.sortedByDescending { it.drawDate }
            val headers = listOf("ዕድለኛ", "ጉሩፕ", "ትኬት", "ዙር", "ሽልማት (ETB)", "ኩነታት", "ዕለት")
            val rows = winners.map { w ->
                listOf(
                    memberMap[w.memberId]?.fullName ?: "-",
                    groupMap[w.groupId]?.name ?: "-",
                    ticketMap[w.ticketId]?.ticketNumber ?: "-",
                    "ዙር ${w.roundNumber}",
                    CurrencyFormatter.formatEtb(w.prizeAmountMinor),
                    w.payoutStatus,
                    CurrencyFormatter.formatDate(w.drawDate)
                )
            }
            val excelRows = winners.map { w ->
                listOf(
                    ExcelCell.Text(memberMap[w.memberId]?.fullName ?: "-"),
                    ExcelCell.Text(groupMap[w.groupId]?.name ?: "-"),
                    ExcelCell.Text(ticketMap[w.ticketId]?.ticketNumber ?: "-"),
                    ExcelCell.Integer(w.roundNumber.toLong()),
                    ExcelCell.CurrencyEtb(w.prizeAmountMinor),
                    ExcelCell.Text(w.payoutStatus),
                    ExcelCell.DateMillis(w.drawDate)
                )
            }
            val totalPrize = winners.sumOf { it.prizeAmountMinor }
            val pairs = listOf(
                "ብዝሒ ዕድለኛታት" to "${winners.size}",
                "ጠቕላላ ሽልማት" to CurrencyFormatter.formatEtb(totalPrize)
            )
            BuiltReportData(
                title = type.tigrinyaTitle,
                subtitle = "ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
                summaryPairs = pairs,
                headers = headers,
                stringRows = rows,
                excelSheet = ExcelSheet("Winner History", headers, excelRows),
                pdfReport = PdfTableReport("ጎጀይ ዕቁብ - ${type.tigrinyaTitle}", "", pairs, headers, rows)
            )
        }
    }
}
