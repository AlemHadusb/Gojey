package com.example.data.excel

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.GojeyDatabase
import com.example.data.local.entity.AppSettingEntity
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.GuarantorEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.RoundEntity
import com.example.data.local.entity.TicketEntity
import com.example.data.local.entity.WinnerHistoryEntity
import com.example.data.model.EqubSnapshot
import com.example.data.model.MemberPaymentReport
import com.example.data.repository.EqubRepository
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Locale

enum class ExcelRestoreMode {
    REPLACE_ALL,
    SELECTED_SHEETS,
    IMPORT_NEW_ONLY
}

data class ExcelRestorePreview(
    val isValid: Boolean,
    val availableSheets: List<String>,
    val missingRequiredSheets: List<String>,
    val validationErrors: List<String>,
    val warnings: List<String>,
    val groups: List<EqubEntity>,
    val members: List<MemberEntity>,
    val guarantors: List<GuarantorEntity>,
    val tickets: List<TicketEntity>,
    val payments: List<PaymentEntity>,
    val winners: List<WinnerHistoryEntity>,
    val rounds: List<RoundEntity>,
    val settings: List<AppSettingEntity>
) {
    val totalRecordsToRestore: Int
        get() = groups.size + members.size + guarantors.size + tickets.size + payments.size + winners.size + rounds.size
}

sealed class ExcelOperationResult {
    data class Success(val messageTigrinya: String) : ExcelOperationResult()
    data class Error(val messageTigrinya: String) : ExcelOperationResult()
}

class EqubExcelManager(private val context: Context) {

    companion object {
        const val SHEET_GROUPS = "Groups"
        const val SHEET_MEMBERS = "Members"
        const val SHEET_GUARANTORS = "Guarantors"
        const val SHEET_TICKETS = "Tickets"
        const val SHEET_PAYMENTS = "Payments"
        const val SHEET_WINNERS = "Winners"
        const val SHEET_ROUNDS = "Round History"
        const val SHEET_FINANCIAL_SUMMARY = "Financial Summary"
        const val SHEET_MEMBER_SUMMARY = "Member Summary"
        const val SHEET_SETTINGS = "Settings"

        val DATA_RESTORE_SHEETS = listOf(
            SHEET_GROUPS,
            SHEET_MEMBERS,
            SHEET_GUARANTORS,
            SHEET_TICKETS,
            SHEET_PAYMENTS,
            SHEET_WINNERS,
            SHEET_ROUNDS,
            SHEET_SETTINGS
        )
    }

    suspend fun exportFullBackupToUri(
        uri: Uri,
        database: GojeyDatabase
    ): ExcelOperationResult = withContext(Dispatchers.IO) {
        try {
            val sheets = buildFullBackupSheets(database)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                XlsxEngine.writeWorkbook(sheets, out)
            } ?: return@withContext ExcelOperationResult.Error("ናብ ዝተመረፀ ፋይል ምፅሓፍ ኣይተኻእለን")

            database.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "EXCEL_EXPORT",
                    entityType = "EXCEL",
                    summary = "ምሉእ Excel ባካፕ (${sheets.size} ገፃት) ተላኢኹ",
                    timestamp = System.currentTimeMillis()
                )
            )
            ExcelOperationResult.Success("ምሉእ Excel ባካፕ ብዓወት ተቀሚጡ")
        } catch (e: Exception) {
            ExcelOperationResult.Error("Excel ምውፃእ ኣይተዓወተን: ${e.localizedMessage ?: ""}")
        }
    }

    suspend fun exportFullBackupToStream(outputStream: OutputStream, database: GojeyDatabase) {
        val sheets = buildFullBackupSheets(database)
        XlsxEngine.writeWorkbook(sheets, outputStream)
    }

    suspend fun buildFullBackupSheets(database: GojeyDatabase): List<ExcelSheet> {
        val groups = database.equbGroupDao().getAllGroupsSync()
        val members = database.memberDao().getAllMembersSync()
        val guarantors = database.memberDao().getAllGuarantorsSync()
        val tickets = database.ticketDao().getAllTicketsSync()
        val payments = database.paymentDao().getAllPaymentsSync()
        val winners = database.winnerHistoryDao().getAllWinnersSync()
        val rounds = database.roundDao().getAllRoundsSync()
        val logs = database.auditLogDao().getAllLogsSync()
        val settings = database.appSettingDao().getAllSettingsSync()

        val groupMap = groups.associateBy { it.id }
        val memberMap = members.associateBy { it.id }
        val ticketMap = tickets.associateBy { it.id }

        val snapshot = EqubSnapshot(
            groups = groups,
            members = members,
            guarantors = guarantors,
            tickets = tickets,
            rounds = rounds,
            payments = payments,
            winners = winners,
            auditLogs = logs
        )

        val groupsSheet = ExcelSheet(
            name = SHEET_GROUPS,
            headers = listOf(
                "GroupID", "Name", "Description", "AmountPerShare_ETB",
                "FrequencyDays", "TotalRounds", "CurrentRound", "Status", "IsArchived", "CreatedDate"
            ),
            rows = groups.map { g ->
                listOf(
                    ExcelCell.Integer(g.id),
                    ExcelCell.Text(g.name),
                    ExcelCell.Text(g.description),
                    ExcelCell.CurrencyEtb(g.amountPerShareMinor),
                    ExcelCell.Integer(g.frequencyDays.toLong()),
                    ExcelCell.Integer(g.totalRounds.toLong()),
                    ExcelCell.Integer(g.currentRound.toLong()),
                    ExcelCell.Text(g.status),
                    ExcelCell.Text(if (g.isArchived) "YES" else "NO"),
                    ExcelCell.DateMillis(g.createdAt)
                )
            }
        )

        val membersSheet = ExcelSheet(
            name = SHEET_MEMBERS,
            headers = listOf(
                "MemberID", "FullName", "PhoneNumber", "Address",
                "NationalID", "Notes", "IsArchived", "CreatedDate"
            ),
            rows = members.map { m ->
                listOf(
                    ExcelCell.Integer(m.id),
                    ExcelCell.Text(m.fullName),
                    ExcelCell.Text(m.phoneNumber),
                    ExcelCell.Text(m.address),
                    ExcelCell.Text(m.nationalId),
                    ExcelCell.Text(m.notes),
                    ExcelCell.Text(if (m.isArchived) "YES" else "NO"),
                    ExcelCell.DateMillis(m.createdAt)
                )
            }
        )

        val guarantorsSheet = ExcelSheet(
            name = SHEET_GUARANTORS,
            headers = listOf(
                "GuarantorID", "MemberID", "MemberName", "GuarantorName",
                "PhoneNumber", "Relationship", "Address", "IDNumber"
            ),
            rows = guarantors.map { g ->
                listOf(
                    ExcelCell.Integer(g.id),
                    ExcelCell.Integer(g.memberId),
                    ExcelCell.Text(memberMap[g.memberId]?.fullName ?: ""),
                    ExcelCell.Text(g.fullName),
                    ExcelCell.Text(g.phoneNumber),
                    ExcelCell.Text(g.relationship),
                    ExcelCell.Text(g.address),
                    ExcelCell.Text(g.idNumber)
                )
            }
        )

        val ticketsSheet = ExcelSheet(
            name = SHEET_TICKETS,
            headers = listOf(
                "TicketID", "GroupID", "GroupName", "MemberID", "MemberName",
                "TicketNumber", "ShareCount", "HasWon", "WonRound", "IsActive", "CreatedDate"
            ),
            rows = tickets.map { t ->
                listOf(
                    ExcelCell.Integer(t.id),
                    ExcelCell.Integer(t.groupId),
                    ExcelCell.Text(groupMap[t.groupId]?.name ?: ""),
                    ExcelCell.Integer(t.memberId),
                    ExcelCell.Text(memberMap[t.memberId]?.fullName ?: ""),
                    ExcelCell.Text(t.ticketNumber),
                    ExcelCell.Integer(t.shareCount.toLong()),
                    ExcelCell.Text(if (t.hasWon) "YES" else "NO"),
                    ExcelCell.Text(t.wonRound?.toString() ?: ""),
                    ExcelCell.Text(if (t.isActive) "YES" else "NO"),
                    ExcelCell.DateMillis(t.createdAt)
                )
            }
        )

        val approvedPayments = payments.filter { it.status == "APPROVED" }
        val paymentsSheet = ExcelSheet(
            name = SHEET_PAYMENTS,
            headers = listOf(
                "PaymentID", "GroupID", "GroupName", "MemberID", "MemberName",
                "TicketID", "TicketNumber", "RoundNumber", "Amount_ETB",
                "PaymentMethod", "ReferenceNumber", "PaymentDate", "Status", "Notes"
            ),
            rows = payments.map { p ->
                listOf(
                    ExcelCell.Integer(p.id),
                    ExcelCell.Integer(p.groupId),
                    ExcelCell.Text(groupMap[p.groupId]?.name ?: ""),
                    ExcelCell.Integer(p.memberId),
                    ExcelCell.Text(memberMap[p.memberId]?.fullName ?: ""),
                    ExcelCell.Integer(p.ticketId),
                    ExcelCell.Text(ticketMap[p.ticketId]?.ticketNumber ?: ""),
                    ExcelCell.Integer(p.roundNumber.toLong()),
                    ExcelCell.CurrencyEtb(p.amountMinor),
                    ExcelCell.Text(p.paymentMethod),
                    ExcelCell.Text(p.referenceNumber),
                    ExcelCell.DateMillis(p.paymentDate),
                    ExcelCell.Text(p.status),
                    ExcelCell.Text(p.notes)
                )
            },
            totalRow = listOf(
                ExcelCell.Text("TOTAL (APPROVED)"),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Integer(approvedPayments.size.toLong()),
                ExcelCell.CurrencyEtb(approvedPayments.sumOf { it.amountMinor }),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text("")
            )
        )

        val winnersSheet = ExcelSheet(
            name = SHEET_WINNERS,
            headers = listOf(
                "WinnerID", "GroupID", "GroupName", "MemberID", "MemberName",
                "TicketID", "TicketNumber", "RoundNumber", "PrizeAmount_ETB",
                "PayoutAmount_ETB", "PayoutStatus", "DrawDate", "PayoutDate", "Notes"
            ),
            rows = winners.map { w ->
                listOf(
                    ExcelCell.Integer(w.id),
                    ExcelCell.Integer(w.groupId),
                    ExcelCell.Text(groupMap[w.groupId]?.name ?: ""),
                    ExcelCell.Integer(w.memberId),
                    ExcelCell.Text(memberMap[w.memberId]?.fullName ?: ""),
                    ExcelCell.Integer(w.ticketId),
                    ExcelCell.Text(ticketMap[w.ticketId]?.ticketNumber ?: ""),
                    ExcelCell.Integer(w.roundNumber.toLong()),
                    ExcelCell.CurrencyEtb(w.prizeAmountMinor),
                    ExcelCell.CurrencyEtb(w.payoutAmountMinor),
                    ExcelCell.Text(w.payoutStatus),
                    ExcelCell.DateMillis(w.drawDate),
                    ExcelCell.DateMillis(w.payoutDate),
                    ExcelCell.Text(w.notes)
                )
            },
            totalRow = listOf(
                ExcelCell.Text("TOTAL"),
                ExcelCell.Text(""), ExcelCell.Text(""), ExcelCell.Text(""), ExcelCell.Text(""),
                ExcelCell.Text(""), ExcelCell.Text(""),
                ExcelCell.Integer(winners.size.toLong()),
                ExcelCell.CurrencyEtb(winners.sumOf { it.prizeAmountMinor }),
                ExcelCell.CurrencyEtb(winners.sumOf { it.payoutAmountMinor }),
                ExcelCell.Text(""), ExcelCell.Text(""), ExcelCell.Text(""), ExcelCell.Text("")
            )
        )

        val roundsSheet = ExcelSheet(
            name = SHEET_ROUNDS,
            headers = listOf(
                "RoundID", "GroupID", "GroupName", "RoundNumber",
                "StartDate", "DueDate", "ClosedDate", "Expected_ETB", "Collected_ETB", "Status"
            ),
            rows = rounds.map { r ->
                listOf(
                    ExcelCell.Integer(r.id),
                    ExcelCell.Integer(r.groupId),
                    ExcelCell.Text(groupMap[r.groupId]?.name ?: ""),
                    ExcelCell.Integer(r.roundNumber.toLong()),
                    ExcelCell.DateMillis(r.startDate),
                    ExcelCell.DateMillis(r.dueDate),
                    ExcelCell.DateMillis(r.closedDate),
                    ExcelCell.CurrencyEtb(r.expectedTotalMinor),
                    ExcelCell.CurrencyEtb(r.collectedTotalMinor),
                    ExcelCell.Text(r.status)
                )
            }
        )

        val groupSummaries = groups.map { g ->
            EqubRepository.computeGroupFinancialSummary(g, tickets, payments, winners, g.currentRound)
        }
        val financialSummarySheet = ExcelSheet(
            name = SHEET_FINANCIAL_SUMMARY,
            headers = listOf(
                "GroupName", "TotalMembers", "TotalShares", "AmountPerShare_ETB",
                "CurrentRound", "ExpectedCollection_ETB", "CollectedAmount_ETB",
                "OutstandingAmount_ETB", "PaidShares", "UnpaidShares",
                "TotalWinners", "TotalPrizePaid_ETB", "RemainingBalance_ETB"
            ),
            rows = groupSummaries.map { s ->
                listOf(
                    ExcelCell.Text(s.group.name),
                    ExcelCell.Integer(s.totalMembers.toLong()),
                    ExcelCell.Integer(s.totalShares.toLong()),
                    ExcelCell.CurrencyEtb(s.amountPerShareMinor),
                    ExcelCell.Integer(s.currentRound.toLong()),
                    ExcelCell.CurrencyEtb(s.totalExpectedMinor),
                    ExcelCell.CurrencyEtb(s.totalCollectedMinor),
                    ExcelCell.CurrencyEtb(s.totalOutstandingMinor),
                    ExcelCell.Integer(s.paidShares.toLong()),
                    ExcelCell.Integer(s.unpaidShares.toLong()),
                    ExcelCell.Integer(s.totalWinners.toLong()),
                    ExcelCell.CurrencyEtb(s.totalPrizePaymentsMinor),
                    ExcelCell.CurrencyEtb(s.remainingBalanceMinor)
                )
            },
            totalRow = listOf(
                ExcelCell.Text("TOTAL"),
                ExcelCell.Integer(groupSummaries.sumOf { it.totalMembers }.toLong()),
                ExcelCell.Integer(groupSummaries.sumOf { it.totalShares }.toLong()),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.CurrencyEtb(groupSummaries.sumOf { it.totalExpectedMinor }),
                ExcelCell.CurrencyEtb(groupSummaries.sumOf { it.totalCollectedMinor }),
                ExcelCell.CurrencyEtb(groupSummaries.sumOf { it.totalOutstandingMinor }),
                ExcelCell.Integer(groupSummaries.sumOf { it.paidShares }.toLong()),
                ExcelCell.Integer(groupSummaries.sumOf { it.unpaidShares }.toLong()),
                ExcelCell.Integer(groupSummaries.sumOf { it.totalWinners }.toLong()),
                ExcelCell.CurrencyEtb(groupSummaries.sumOf { it.totalPrizePaymentsMinor }),
                ExcelCell.CurrencyEtb(groupSummaries.sumOf { it.remainingBalanceMinor })
            )
        )

        val memberReports = members.map { m ->
            EqubRepository.computeMemberPaymentReport(m, snapshot)
        }
        val memberSummarySheet = ExcelSheet(
            name = SHEET_MEMBER_SUMMARY,
            headers = listOf(
                "MemberName", "PhoneNumber", "Groups", "TotalShares",
                "TicketNumbers", "ExpectedPerRound_ETB", "TotalPaid_ETB",
                "Outstanding_ETB", "PaymentsCount", "LastPaymentDate"
            ),
            rows = memberReports.map { r ->
                listOf(
                    ExcelCell.Text(r.member.fullName),
                    ExcelCell.Text(r.member.phoneNumber),
                    ExcelCell.Text(r.groupBreakdowns.joinToString(", ") { it.group.name }),
                    ExcelCell.Integer(r.totalShares.toLong()),
                    ExcelCell.Text(r.allTickets.joinToString(", ") { it.ticket.ticketNumber }),
                    ExcelCell.CurrencyEtb(r.totalExpectedPerRoundMinor),
                    ExcelCell.CurrencyEtb(r.totalPaidMinor),
                    ExcelCell.CurrencyEtb(r.totalOutstandingMinor),
                    ExcelCell.Integer(r.totalPaymentsCount.toLong()),
                    ExcelCell.DateMillis(r.lastPaymentDate)
                )
            },
            totalRow = listOf(
                ExcelCell.Text("TOTAL"),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Integer(memberReports.sumOf { it.totalShares }.toLong()),
                ExcelCell.Text(""),
                ExcelCell.CurrencyEtb(memberReports.sumOf { it.totalExpectedPerRoundMinor }),
                ExcelCell.CurrencyEtb(memberReports.sumOf { it.totalPaidMinor }),
                ExcelCell.CurrencyEtb(memberReports.sumOf { it.totalOutstandingMinor }),
                ExcelCell.Integer(memberReports.sumOf { it.totalPaymentsCount }.toLong()),
                ExcelCell.Text("")
            )
        )

        val settingsRows = if (settings.isEmpty()) {
            listOf(
                listOf(
                    ExcelCell.Text("app_name"),
                    ExcelCell.Text("ጎጀይ ዕቁብ"),
                    ExcelCell.DateMillis(System.currentTimeMillis())
                ),
                listOf(
                    ExcelCell.Text("currency"),
                    ExcelCell.Text("ETB"),
                    ExcelCell.DateMillis(System.currentTimeMillis())
                )
            )
        } else {
            settings.map { s ->
                listOf(
                    ExcelCell.Text(s.settingKey),
                    ExcelCell.Text(s.settingValue),
                    ExcelCell.DateMillis(s.updatedAt)
                )
            }
        }
        val settingsSheet = ExcelSheet(
            name = SHEET_SETTINGS,
            headers = listOf("SettingKey", "SettingValue", "UpdatedAt"),
            rows = settingsRows
        )

        return listOf(
            groupsSheet,
            membersSheet,
            guarantorsSheet,
            ticketsSheet,
            paymentsSheet,
            winnersSheet,
            roundsSheet,
            financialSummarySheet,
            memberSummarySheet,
            settingsSheet
        )
    }

    suspend fun inspectExcelBackupUri(uri: Uri): ExcelRestorePreview = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                inspectExcelBackupStream(stream)
            } ?: ExcelRestorePreview(
                isValid = false,
                availableSheets = emptyList(),
                missingRequiredSheets = DATA_RESTORE_SHEETS,
                validationErrors = listOf("ፋይል Excel ምንባብ ኣይተኻእለን"),
                warnings = emptyList(),
                groups = emptyList(),
                members = emptyList(),
                guarantors = emptyList(),
                tickets = emptyList(),
                payments = emptyList(),
                winners = emptyList(),
                rounds = emptyList(),
                settings = emptyList()
            )
        } catch (e: Exception) {
            ExcelRestorePreview(
                isValid = false,
                availableSheets = emptyList(),
                missingRequiredSheets = emptyList(),
                validationErrors = listOf("ቅርፂ Excel ትኽክል ኣይኮነን: ${e.localizedMessage ?: ""}"),
                warnings = emptyList(),
                groups = emptyList(),
                members = emptyList(),
                guarantors = emptyList(),
                tickets = emptyList(),
                payments = emptyList(),
                winners = emptyList(),
                rounds = emptyList(),
                settings = emptyList()
            )
        }
    }

    fun inspectExcelBackupStream(inputStream: InputStream): ExcelRestorePreview {
        val parsed = XlsxEngine.readWorkbook(inputStream)
        val availableSheets = parsed.sheets.keys.toList()
        val requiredCore = listOf(SHEET_GROUPS, SHEET_MEMBERS, SHEET_TICKETS, SHEET_PAYMENTS)
        val missingRequired = requiredCore.filter { it !in parsed.sheets }

        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        if (missingRequired.isNotEmpty()) {
            errors.add("ኣገደስቲ Excel ገፃት ጎዲሎም: ${missingRequired.joinToString(", ")}")
        }

        // Parse Groups
        val groups = mutableListOf<EqubEntity>()
        val seenGroupIds = mutableSetOf<Long>()
        parsed.sheets[SHEET_GROUPS]?.let { rows ->
            if (rows.isNotEmpty()) {
                val headers = rows.first()
                if (!headers.containsAll(listOf("GroupID", "Name", "AmountPerShare_ETB"))) {
                    errors.add("ዓምድታት Groups ገፅ ኣይተማልኡን")
                } else {
                    val idx = headers.withIndex().associate { it.value to it.index }
                    for ((rNum, row) in rows.drop(1).withIndex()) {
                        val id = row.getOrNull(idx["GroupID"] ?: -1)?.toLongOrNull()
                        val name = row.getOrNull(idx["Name"] ?: -1)?.trim().orEmpty()
                        val amountMinor = parseEtbCellToMinor(row.getOrNull(idx["AmountPerShare_ETB"] ?: -1))
                        if (id == null || id <= 0 || name.isEmpty() || amountMinor == null || amountMinor <= 0) {
                            errors.add("Groups መስመር ${rNum + 2}: ዘይትኽክል ሓበሬታ")
                            continue
                        }
                        if (!seenGroupIds.add(id)) {
                            errors.add("ድግግም GroupID ($id) ኣብ Groups ተረኺቡ")
                            continue
                        }
                        groups.add(
                            EqubEntity(
                                id = id,
                                name = name,
                                description = row.getOrNull(idx["Description"] ?: -1)?.trim().orEmpty(),
                                amountPerShareMinor = amountMinor,
                                frequencyDays = row.getOrNull(idx["FrequencyDays"] ?: -1)?.toIntOrNull() ?: 30,
                                totalRounds = row.getOrNull(idx["TotalRounds"] ?: -1)?.toIntOrNull() ?: 12,
                                currentRound = row.getOrNull(idx["CurrentRound"] ?: -1)?.toIntOrNull() ?: 1,
                                status = row.getOrNull(idx["Status"] ?: -1)?.trim()?.ifEmpty { "ACTIVE" } ?: "ACTIVE",
                                isArchived = row.getOrNull(idx["IsArchived"] ?: -1).equals("YES", ignoreCase = true),
                                createdAt = parseDateCellMillis(row.getOrNull(idx["CreatedDate"] ?: -1))
                            )
                        )
                    }
                }
            }
        }

        // Parse Members
        val members = mutableListOf<MemberEntity>()
        val seenMemberIds = mutableSetOf<Long>()
        parsed.sheets[SHEET_MEMBERS]?.let { rows ->
            if (rows.isNotEmpty()) {
                val headers = rows.first()
                if (!headers.containsAll(listOf("MemberID", "FullName", "PhoneNumber"))) {
                    errors.add("ዓምድታት Members ገፅ ኣይተማልኡን")
                } else {
                    val idx = headers.withIndex().associate { it.value to it.index }
                    for ((rNum, row) in rows.drop(1).withIndex()) {
                        val id = row.getOrNull(idx["MemberID"] ?: -1)?.toLongOrNull()
                        val fullName = row.getOrNull(idx["FullName"] ?: -1)?.trim().orEmpty()
                        val phone = row.getOrNull(idx["PhoneNumber"] ?: -1)?.trim().orEmpty()
                        if (id == null || id <= 0 || fullName.isEmpty()) {
                            errors.add("Members መስመር ${rNum + 2}: ስም ወይ ID ጎዲሉ")
                            continue
                        }
                        if (!seenMemberIds.add(id)) {
                            errors.add("ድግግም MemberID ($id) ኣብ Members ተረኺቡ")
                            continue
                        }
                        members.add(
                            MemberEntity(
                                id = id,
                                fullName = fullName,
                                phoneNumber = phone.ifEmpty { "-" },
                                address = row.getOrNull(idx["Address"] ?: -1)?.trim().orEmpty(),
                                nationalId = row.getOrNull(idx["NationalID"] ?: -1)?.trim().orEmpty(),
                                notes = row.getOrNull(idx["Notes"] ?: -1)?.trim().orEmpty(),
                                isArchived = row.getOrNull(idx["IsArchived"] ?: -1).equals("YES", ignoreCase = true),
                                createdAt = parseDateCellMillis(row.getOrNull(idx["CreatedDate"] ?: -1))
                            )
                        )
                    }
                }
            }
        }

        // Parse Guarantors
        val guarantors = mutableListOf<GuarantorEntity>()
        parsed.sheets[SHEET_GUARANTORS]?.let { rows ->
            if (rows.size > 1) {
                val headers = rows.first()
                val idx = headers.withIndex().associate { it.value to it.index }
                for (row in rows.drop(1)) {
                    val id = row.getOrNull(idx["GuarantorID"] ?: -1)?.toLongOrNull() ?: continue
                    val memberId = row.getOrNull(idx["MemberID"] ?: -1)?.toLongOrNull() ?: continue
                    val gName = row.getOrNull(idx["GuarantorName"] ?: -1)?.trim().orEmpty()
                    if (gName.isEmpty() || memberId !in seenMemberIds) continue
                    guarantors.add(
                        GuarantorEntity(
                            id = id,
                            memberId = memberId,
                            fullName = gName,
                            phoneNumber = row.getOrNull(idx["PhoneNumber"] ?: -1)?.trim().orEmpty(),
                            relationship = row.getOrNull(idx["Relationship"] ?: -1)?.trim().orEmpty(),
                            address = row.getOrNull(idx["Address"] ?: -1)?.trim().orEmpty(),
                            idNumber = row.getOrNull(idx["IDNumber"] ?: -1)?.trim().orEmpty()
                        )
                    )
                }
            }
        }

        // Parse Tickets & detect duplicates
        val tickets = mutableListOf<TicketEntity>()
        val seenTicketIds = mutableSetOf<Long>()
        val seenGroupTicketNums = mutableSetOf<Pair<Long, String>>()
        parsed.sheets[SHEET_TICKETS]?.let { rows ->
            if (rows.isNotEmpty()) {
                val headers = rows.first()
                if (!headers.containsAll(listOf("TicketID", "GroupID", "MemberID", "TicketNumber"))) {
                    errors.add("ዓምድታት Tickets ገፅ ኣይተማልኡን")
                } else {
                    val idx = headers.withIndex().associate { it.value to it.index }
                    for ((rNum, row) in rows.drop(1).withIndex()) {
                        val id = row.getOrNull(idx["TicketID"] ?: -1)?.toLongOrNull()
                        val groupId = row.getOrNull(idx["GroupID"] ?: -1)?.toLongOrNull()
                        val memberId = row.getOrNull(idx["MemberID"] ?: -1)?.toLongOrNull()
                        val tNum = row.getOrNull(idx["TicketNumber"] ?: -1)?.trim().orEmpty()
                        if (id == null || groupId == null || memberId == null || tNum.isEmpty()) {
                            errors.add("Tickets መስመር ${rNum + 2}: ጎዲሉ ሓበሬታ")
                            continue
                        }
                        if (!seenTicketIds.add(id)) {
                            errors.add("ድግግም TicketID ($id) ተረኺቡ")
                            continue
                        }
                        if (!seenGroupTicketNums.add(groupId to tNum.uppercase())) {
                            errors.add("ድግግም ቁፅሪ ትኬት '$tNum' ኣብ ሓደ ጉሩፕ ($groupId) ተረኺቡ")
                            continue
                        }
                        if (groupId !in seenGroupIds || memberId !in seenMemberIds) {
                            errors.add("ትኬት '$tNum' ምስ ዘይተረኽበ ጉሩፕ ወይ ዓሚል ተኣሳሲሩ")
                            continue
                        }
                        tickets.add(
                            TicketEntity(
                                id = id,
                                groupId = groupId,
                                memberId = memberId,
                                ticketNumber = tNum,
                                shareCount = row.getOrNull(idx["ShareCount"] ?: -1)?.toIntOrNull() ?: 1,
                                hasWon = row.getOrNull(idx["HasWon"] ?: -1).equals("YES", ignoreCase = true),
                                wonRound = row.getOrNull(idx["WonRound"] ?: -1)?.toIntOrNull(),
                                isActive = !row.getOrNull(idx["IsActive"] ?: -1).equals("NO", ignoreCase = true),
                                createdAt = parseDateCellMillis(row.getOrNull(idx["CreatedDate"] ?: -1))
                            )
                        )
                    }
                }
            }
        }

        // Parse Rounds
        val rounds = mutableListOf<RoundEntity>()
        parsed.sheets[SHEET_ROUNDS]?.let { rows ->
            if (rows.size > 1) {
                val headers = rows.first()
                val idx = headers.withIndex().associate { it.value to it.index }
                for (row in rows.drop(1)) {
                    val id = row.getOrNull(idx["RoundID"] ?: -1)?.toLongOrNull() ?: continue
                    val groupId = row.getOrNull(idx["GroupID"] ?: -1)?.toLongOrNull() ?: continue
                    val roundNum = row.getOrNull(idx["RoundNumber"] ?: -1)?.toIntOrNull() ?: continue
                    if (groupId !in seenGroupIds) continue
                    rounds.add(
                        RoundEntity(
                            id = id,
                            groupId = groupId,
                            roundNumber = roundNum,
                            startDate = parseDateCellMillis(row.getOrNull(idx["StartDate"] ?: -1)),
                            dueDate = parseDateCellMillis(row.getOrNull(idx["DueDate"] ?: -1)),
                            closedDate = row.getOrNull(idx["ClosedDate"] ?: -1)?.takeIf { it.isNotBlank() }?.let { parseDateCellMillis(it) },
                            expectedTotalMinor = parseEtbCellToMinor(row.getOrNull(idx["Expected_ETB"] ?: -1)) ?: 0L,
                            collectedTotalMinor = parseEtbCellToMinor(row.getOrNull(idx["Collected_ETB"] ?: -1)) ?: 0L,
                            status = row.getOrNull(idx["Status"] ?: -1)?.trim()?.ifEmpty { "OPEN" } ?: "OPEN"
                        )
                    )
                }
            }
        }

        // Parse Payments & validate
        val payments = mutableListOf<PaymentEntity>()
        val seenPaymentIds = mutableSetOf<Long>()
        val seenApprovedTicketRounds = mutableSetOf<Pair<Long, Int>>()
        parsed.sheets[SHEET_PAYMENTS]?.let { rows ->
            if (rows.isNotEmpty()) {
                val headers = rows.first()
                if (!headers.containsAll(listOf("PaymentID", "GroupID", "MemberID", "TicketID", "RoundNumber", "Amount_ETB"))) {
                    errors.add("ዓምድታት Payments ገፅ ኣይተማልኡን")
                } else {
                    val idx = headers.withIndex().associate { it.value to it.index }
                    for ((rNum, row) in rows.drop(1).withIndex()) {
                        val firstCell = row.getOrNull(0)?.trim().orEmpty()
                        if (firstCell.startsWith("TOTAL", ignoreCase = true)) continue
                        val id = row.getOrNull(idx["PaymentID"] ?: -1)?.toLongOrNull()
                        val groupId = row.getOrNull(idx["GroupID"] ?: -1)?.toLongOrNull()
                        val memberId = row.getOrNull(idx["MemberID"] ?: -1)?.toLongOrNull()
                        val ticketId = row.getOrNull(idx["TicketID"] ?: -1)?.toLongOrNull()
                        val roundNum = row.getOrNull(idx["RoundNumber"] ?: -1)?.toIntOrNull()
                        val amountMinor = parseEtbCellToMinor(row.getOrNull(idx["Amount_ETB"] ?: -1))
                        val status = row.getOrNull(idx["Status"] ?: -1)?.trim()?.ifEmpty { "APPROVED" } ?: "APPROVED"

                        if (id == null || groupId == null || memberId == null || ticketId == null ||
                            roundNum == null || roundNum <= 0 || amountMinor == null || amountMinor <= 0L
                        ) {
                            errors.add("Payments መስመር ${rNum + 2}: ዘይትኽክል ክፍሊት")
                            continue
                        }
                        if (!seenPaymentIds.add(id)) {
                            errors.add("ድግግም PaymentID ($id) ተረኺቡ")
                            continue
                        }
                        if (groupId !in seenGroupIds || memberId !in seenMemberIds || ticketId !in seenTicketIds) {
                            errors.add("ክፍሊት ID $id ምስ ዘይተረኽበ ጉሩፕ/ዓሚል/ትኬት ተኣሳሲሩ")
                            continue
                        }
                        if (status == "APPROVED" && !seenApprovedTicketRounds.add(ticketId to roundNum)) {
                            errors.add("ኣብ ትኬት ID $ticketId ዙር $roundNum ዝተደጋገመ ክፍሊት ተረኺቡ")
                            continue
                        }
                        payments.add(
                            PaymentEntity(
                                id = id,
                                groupId = groupId,
                                memberId = memberId,
                                ticketId = ticketId,
                                roundNumber = roundNum,
                                amountMinor = amountMinor,
                                paymentMethod = row.getOrNull(idx["PaymentMethod"] ?: -1)?.trim()?.ifEmpty { "CASH" } ?: "CASH",
                                referenceNumber = row.getOrNull(idx["ReferenceNumber"] ?: -1)?.trim().orEmpty(),
                                paymentDate = parseDateCellMillis(row.getOrNull(idx["PaymentDate"] ?: -1)),
                                notes = row.getOrNull(idx["Notes"] ?: -1)?.trim().orEmpty(),
                                status = status
                            )
                        )
                    }
                }
            }
        }

        // Parse Winners
        val winners = mutableListOf<WinnerHistoryEntity>()
        parsed.sheets[SHEET_WINNERS]?.let { rows ->
            if (rows.size > 1) {
                val headers = rows.first()
                val idx = headers.withIndex().associate { it.value to it.index }
                for (row in rows.drop(1)) {
                    val firstCell = row.getOrNull(0)?.trim().orEmpty()
                    if (firstCell.startsWith("TOTAL", ignoreCase = true)) continue
                    val id = row.getOrNull(idx["WinnerID"] ?: -1)?.toLongOrNull() ?: continue
                    val groupId = row.getOrNull(idx["GroupID"] ?: -1)?.toLongOrNull() ?: continue
                    val memberId = row.getOrNull(idx["MemberID"] ?: -1)?.toLongOrNull() ?: continue
                    val ticketId = row.getOrNull(idx["TicketID"] ?: -1)?.toLongOrNull() ?: continue
                    val roundNum = row.getOrNull(idx["RoundNumber"] ?: -1)?.toIntOrNull() ?: continue
                    val prizeMinor = parseEtbCellToMinor(row.getOrNull(idx["PrizeAmount_ETB"] ?: -1)) ?: 0L
                    val payoutMinor = parseEtbCellToMinor(row.getOrNull(idx["PayoutAmount_ETB"] ?: -1)) ?: 0L
                    if (groupId !in seenGroupIds || memberId !in seenMemberIds || ticketId !in seenTicketIds) {
                        warnings.add("ዕድለኛ ID $id ዝምልከቶ ጉሩፕ ወይ ትኬት ስለዘይተረኽበ ተሓሊፉ")
                        continue
                    }
                    winners.add(
                        WinnerHistoryEntity(
                            id = id,
                            groupId = groupId,
                            memberId = memberId,
                            ticketId = ticketId,
                            roundNumber = roundNum,
                            prizeAmountMinor = prizeMinor,
                            payoutAmountMinor = payoutMinor,
                            payoutStatus = row.getOrNull(idx["PayoutStatus"] ?: -1)?.trim()?.ifEmpty { "PAID" } ?: "PAID",
                            drawDate = parseDateCellMillis(row.getOrNull(idx["DrawDate"] ?: -1)),
                            payoutDate = row.getOrNull(idx["PayoutDate"] ?: -1)?.takeIf { it.isNotBlank() }?.let { parseDateCellMillis(it) },
                            notes = row.getOrNull(idx["Notes"] ?: -1)?.trim().orEmpty()
                        )
                    )
                }
            }
        }

        // Parse Settings
        val settings = mutableListOf<AppSettingEntity>()
        parsed.sheets[SHEET_SETTINGS]?.let { rows ->
            if (rows.size > 1) {
                for (row in rows.drop(1)) {
                    val key = row.getOrNull(0)?.trim().orEmpty()
                    val value = row.getOrNull(1)?.trim().orEmpty()
                    if (key.isNotEmpty()) {
                        settings.add(AppSettingEntity(settingKey = key, settingValue = value))
                    }
                }
            }
        }

        return ExcelRestorePreview(
            isValid = errors.isEmpty(),
            availableSheets = availableSheets,
            missingRequiredSheets = missingRequired,
            validationErrors = errors,
            warnings = warnings,
            groups = groups,
            members = members,
            guarantors = guarantors,
            tickets = tickets,
            payments = payments,
            winners = winners,
            rounds = rounds,
            settings = settings
        )
    }

    suspend fun restoreFromPreview(
        preview: ExcelRestorePreview,
        database: GojeyDatabase,
        mode: ExcelRestoreMode,
        selectedSheets: Set<String> = DATA_RESTORE_SHEETS.toSet()
    ): ExcelOperationResult = withContext(Dispatchers.IO) {
        if (!preview.isValid) {
            return@withContext ExcelOperationResult.Error(
                preview.validationErrors.firstOrNull() ?: "ቅርፂ Excel ትኽክል ኣይኮነን"
            )
        }

        // Create internal safety backup of SQLite file before touching data
        createInternalSafetyBackup(database)

        try {
            database.withTransaction {
                when (mode) {
                    ExcelRestoreMode.REPLACE_ALL -> {
                        database.paymentDao().deleteAll()
                        database.winnerHistoryDao().deleteAll()
                        database.roundDao().deleteAll()
                        database.ticketDao().deleteAll()
                        database.memberDao().deleteAllGuarantors()
                        database.memberDao().deleteAllMembers()
                        database.equbGroupDao().deleteAll()
                        database.appSettingDao().deleteAll()

                        preview.groups.forEach { database.equbGroupDao().upsertGroupWithId(it) }
                        preview.members.forEach { database.memberDao().upsertMemberWithId(it) }
                        preview.guarantors.forEach { database.memberDao().insertGuarantor(it) }
                        preview.tickets.forEach { database.ticketDao().upsertTicketWithId(it) }
                        preview.rounds.forEach { database.roundDao().upsertRoundWithId(it) }
                        preview.payments.forEach { database.paymentDao().upsertPaymentWithId(it) }
                        preview.winners.forEach { database.winnerHistoryDao().upsertWinnerWithId(it) }
                        preview.settings.forEach { database.appSettingDao().upsert(it) }
                    }
                    ExcelRestoreMode.SELECTED_SHEETS -> {
                        if (SHEET_GROUPS in selectedSheets) {
                            preview.groups.forEach { database.equbGroupDao().upsertGroupWithId(it) }
                        }
                        if (SHEET_MEMBERS in selectedSheets) {
                            preview.members.forEach { database.memberDao().upsertMemberWithId(it) }
                        }
                        if (SHEET_GUARANTORS in selectedSheets) {
                            preview.guarantors.forEach {
                                if (database.memberDao().getMemberById(it.memberId) != null) {
                                    database.memberDao().insertGuarantor(it)
                                }
                            }
                        }
                        if (SHEET_TICKETS in selectedSheets) {
                            preview.tickets.forEach {
                                if (database.equbGroupDao().getGroupById(it.groupId) != null &&
                                    database.memberDao().getMemberById(it.memberId) != null
                                ) {
                                    database.ticketDao().upsertTicketWithId(it)
                                }
                            }
                        }
                        if (SHEET_ROUNDS in selectedSheets) {
                            preview.rounds.forEach {
                                if (database.equbGroupDao().getGroupById(it.groupId) != null) {
                                    database.roundDao().upsertRoundWithId(it)
                                }
                            }
                        }
                        if (SHEET_PAYMENTS in selectedSheets) {
                            preview.payments.forEach {
                                if (database.ticketDao().getTicketById(it.ticketId) != null) {
                                    database.paymentDao().upsertPaymentWithId(it)
                                }
                            }
                        }
                        if (SHEET_WINNERS in selectedSheets) {
                            preview.winners.forEach {
                                if (database.ticketDao().getTicketById(it.ticketId) != null) {
                                    database.winnerHistoryDao().upsertWinnerWithId(it)
                                }
                            }
                        }
                        if (SHEET_SETTINGS in selectedSheets) {
                            preview.settings.forEach { database.appSettingDao().upsert(it) }
                        }
                    }
                    ExcelRestoreMode.IMPORT_NEW_ONLY -> {
                        // Remap IDs cleanly without deleting existing records
                        val groupIdMap = mutableMapOf<Long, Long>()
                        for (g in preview.groups) {
                            val existing = database.equbGroupDao().getGroupByName(g.name)
                            if (existing != null) {
                                groupIdMap[g.id] = existing.id
                            } else {
                                val newId = database.equbGroupDao().insertGroup(g.copy(id = 0L))
                                groupIdMap[g.id] = newId
                            }
                        }

                        val existingMembers = database.memberDao().getAllMembersSync()
                        val memberIdMap = mutableMapOf<Long, Long>()
                        for (m in preview.members) {
                            val existing = existingMembers.firstOrNull {
                                it.fullName.equals(m.fullName, ignoreCase = true) &&
                                    it.phoneNumber == m.phoneNumber
                            }
                            if (existing != null) {
                                memberIdMap[m.id] = existing.id
                            } else {
                                val newId = database.memberDao().insertMember(m.copy(id = 0L))
                                memberIdMap[m.id] = newId
                            }
                        }

                        val ticketIdMap = mutableMapOf<Long, Long>()
                        for (t in preview.tickets) {
                            val mappedGroupId = groupIdMap[t.groupId] ?: continue
                            val mappedMemberId = memberIdMap[t.memberId] ?: continue
                            val existingTicket = database.ticketDao().getTicketByNumber(mappedGroupId, t.ticketNumber)
                            if (existingTicket != null) {
                                ticketIdMap[t.id] = existingTicket.id
                            } else {
                                val newId = database.ticketDao().insertTicket(
                                    t.copy(id = 0L, groupId = mappedGroupId, memberId = mappedMemberId)
                                )
                                ticketIdMap[t.id] = newId
                            }
                        }

                        for (r in preview.rounds) {
                            val mappedGroupId = groupIdMap[r.groupId] ?: continue
                            if (database.roundDao().getRound(mappedGroupId, r.roundNumber) == null) {
                                database.roundDao().insertRound(r.copy(id = 0L, groupId = mappedGroupId))
                            }
                        }

                        for (p in preview.payments) {
                            val mappedGroupId = groupIdMap[p.groupId] ?: continue
                            val mappedMemberId = memberIdMap[p.memberId] ?: continue
                            val mappedTicketId = ticketIdMap[p.ticketId] ?: continue
                            if (p.status == "APPROVED" &&
                                database.paymentDao().countApprovedPaymentForTicketRound(mappedTicketId, p.roundNumber) > 0
                            ) {
                                continue
                            }
                            database.paymentDao().insertPayment(
                                p.copy(
                                    id = 0L,
                                    groupId = mappedGroupId,
                                    memberId = mappedMemberId,
                                    ticketId = mappedTicketId
                                )
                            )
                        }

                        for (w in preview.winners) {
                            val mappedGroupId = groupIdMap[w.groupId] ?: continue
                            val mappedMemberId = memberIdMap[w.memberId] ?: continue
                            val mappedTicketId = ticketIdMap[w.ticketId] ?: continue
                            if (database.winnerHistoryDao().getWinnerForGroupRound(mappedGroupId, w.roundNumber) == null) {
                                database.winnerHistoryDao().insertWinner(
                                    w.copy(
                                        id = 0L,
                                        groupId = mappedGroupId,
                                        memberId = mappedMemberId,
                                        ticketId = mappedTicketId
                                    )
                                )
                            }
                        }
                    }
                }
                database.auditLogDao().insertLog(
                    AuditLogEntity(
                        actionType = "EXCEL_RESTORE",
                        entityType = "EXCEL",
                        summary = "ካብ Excel (${mode.name}) ${preview.totalRecordsToRestore} መዝገባት ተመሊሶም",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
            ExcelOperationResult.Success("ዳታ ካብ Excel ብዓወት ተመሊሱ")
        } catch (e: Exception) {
            ExcelOperationResult.Error("ምምላስ ካብ Excel ኣይተዓወተን፤ ዳታኹም ከይተበላሸወ ተዓቂቡ እዩ")
        }
    }

    suspend fun exportMemberReportToUri(
        uri: Uri,
        report: MemberPaymentReport
    ): ExcelOperationResult = withContext(Dispatchers.IO) {
        try {
            val sheets = buildMemberReportSheets(report)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                XlsxEngine.writeWorkbook(sheets, out)
            } ?: return@withContext ExcelOperationResult.Error("ናብ Excel ፋይል ምፅሓፍ ኣይተኻእለን")
            ExcelOperationResult.Success("ሪፖርት ዓሚል ብExcel ተቀሚጡ")
        } catch (e: Exception) {
            ExcelOperationResult.Error("ምውፃእ Excel ኣይተዓወተን")
        }
    }

    suspend fun buildMemberReportExcelBytes(report: MemberPaymentReport): ByteArray =
        withContext(Dispatchers.IO) {
            val out = ByteArrayOutputStream()
            XlsxEngine.writeWorkbook(buildMemberReportSheets(report), out)
            out.toByteArray()
        }

    fun buildMemberReportSheets(report: MemberPaymentReport): List<ExcelSheet> {
        val summarySheet = ExcelSheet(
            name = "Member Summary",
            headers = listOf("Field", "Value"),
            rows = listOf(
                listOf(ExcelCell.Text("Full Name"), ExcelCell.Text(report.member.fullName)),
                listOf(ExcelCell.Text("Phone"), ExcelCell.Text(report.member.phoneNumber)),
                listOf(ExcelCell.Text("Groups"), ExcelCell.Text(report.groupBreakdowns.joinToString(", ") { it.group.name })),
                listOf(ExcelCell.Text("Total Shares"), ExcelCell.Integer(report.totalShares.toLong())),
                listOf(ExcelCell.Text("Ticket Numbers"), ExcelCell.Text(report.allTickets.joinToString(", ") { it.ticket.ticketNumber })),
                listOf(ExcelCell.Text("Expected Per Round"), ExcelCell.CurrencyEtb(report.totalExpectedPerRoundMinor)),
                listOf(ExcelCell.Text("Total Paid Until Today"), ExcelCell.CurrencyEtb(report.totalPaidMinor)),
                listOf(ExcelCell.Text("Outstanding Balance"), ExcelCell.CurrencyEtb(report.totalOutstandingMinor)),
                listOf(ExcelCell.Text("Total Payments"), ExcelCell.Integer(report.totalPaymentsCount.toLong())),
                listOf(ExcelCell.Text("Last Payment Date"), ExcelCell.DateMillis(report.lastPaymentDate)),
                listOf(ExcelCell.Text("Payment Methods"), ExcelCell.Text(report.paymentMethodsUsed.joinToString(", ")))
            )
        )

        val historySheet = ExcelSheet(
            name = "Payment History",
            headers = listOf("Round", "Group", "Ticket", "Amount_ETB", "Method", "Reference", "Date"),
            rows = report.paymentHistory.map { row ->
                listOf(
                    ExcelCell.Integer(row.roundNumber.toLong()),
                    ExcelCell.Text(row.groupName),
                    ExcelCell.Text(row.ticketNumber),
                    ExcelCell.CurrencyEtb(row.amountMinor),
                    ExcelCell.Text(row.paymentMethod),
                    ExcelCell.Text(row.referenceNumber),
                    ExcelCell.DateMillis(row.paymentDate)
                )
            },
            totalRow = listOf(
                ExcelCell.Text("TOTAL"),
                ExcelCell.Text(""),
                ExcelCell.Integer(report.paymentHistory.size.toLong()),
                ExcelCell.CurrencyEtb(report.totalPaidMinor),
                ExcelCell.Text(""),
                ExcelCell.Text(""),
                ExcelCell.Text("")
            )
        )

        return listOf(summarySheet, historySheet)
    }

    suspend fun exportGenericReportToUri(
        uri: Uri,
        sheet: ExcelSheet
    ): ExcelOperationResult = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                XlsxEngine.writeWorkbook(listOf(sheet), out)
            } ?: return@withContext ExcelOperationResult.Error("ናብ ፋይል ምፅሓፍ ኣይተኻእለን")
            ExcelOperationResult.Success("ሪፖርት ብExcel ተቀሚጡ")
        } catch (e: Exception) {
            ExcelOperationResult.Error("ምውፃእ Excel ኣይተዓወተን")
        }
    }

    private fun createInternalSafetyBackup(database: GojeyDatabase) {
        try {
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
                while (c.moveToNext()) {}
            }
            val dbFile = context.getDatabasePath(GojeyDatabase.DATABASE_NAME)
            if (dbFile.exists()) {
                val backupFile = File(context.filesDir, "gojey_excel_pre_restore_backup.db")
                FileInputStream(dbFile).use { input ->
                    FileOutputStream(backupFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun parseEtbCellToMinor(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
            .replace("ETB", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        val asDouble = cleaned.toDoubleOrNull() ?: return null
        return kotlin.math.round(asDouble * 100.0).toLong()
    }

    private fun parseDateCellMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return System.currentTimeMillis()
        val trimmed = raw.trim()
        trimmed.toLongOrNull()?.let { if (it > 1_000_000_000_000L) return it }
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.parse(trimmed)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }
}
