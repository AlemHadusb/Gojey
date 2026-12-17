package com.example.data.model

import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.GuarantorEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.RoundEntity
import com.example.data.local.entity.TicketEntity
import com.example.data.local.entity.WinnerHistoryEntity

data class EqubSnapshot(
    val groups: List<EqubEntity> = emptyList(),
    val members: List<MemberEntity> = emptyList(),
    val guarantors: List<GuarantorEntity> = emptyList(),
    val tickets: List<TicketEntity> = emptyList(),
    val rounds: List<RoundEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val winners: List<WinnerHistoryEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList()
)

data class PaymentDisplayItem(
    val payment: PaymentEntity,
    val memberName: String,
    val groupName: String,
    val ticketNumber: String
)

data class WinnerDisplayItem(
    val winner: WinnerHistoryEntity,
    val memberName: String,
    val groupName: String,
    val ticketNumber: String
)

data class DashboardSummary(
    val totalGroups: Int = 0,
    val activeGroups: Int = 0,
    val totalMembers: Int = 0,
    val totalTickets: Int = 0,
    val currentRoundSummary: String = "-",
    val totalExpectedMinor: Long = 0L,
    val totalCollectedMinor: Long = 0L,
    val totalOutstandingMinor: Long = 0L,
    val recentPayments: List<PaymentDisplayItem> = emptyList(),
    val recentWinners: List<WinnerDisplayItem> = emptyList()
)

data class GroupFinancialSummary(
    val group: EqubEntity,
    val totalMembers: Int,
    val totalShares: Int,
    val amountPerShareMinor: Long,
    val currentRound: Int,
    val totalExpectedMinor: Long,
    val totalCollectedMinor: Long,
    val totalOutstandingMinor: Long,
    val paidShares: Int,
    val unpaidShares: Int,
    val totalWinners: Int,
    val totalPrizePaymentsMinor: Long,
    val remainingBalanceMinor: Long
)

data class MemberGroupBreakdown(
    val group: EqubEntity,
    val tickets: List<TicketEntity>,
    val shareCount: Int,
    val expectedPerRoundMinor: Long,
    val paidMinor: Long,
    val outstandingMinor: Long
)

data class MemberTicketDisplay(
    val ticket: TicketEntity,
    val groupName: String
)

data class MemberPaymentHistoryRow(
    val roundNumber: Int,
    val groupName: String,
    val ticketNumber: String,
    val amountMinor: Long,
    val paymentMethod: String,
    val referenceNumber: String,
    val paymentDate: Long
)

data class MemberPaymentReport(
    val member: MemberEntity,
    val guarantors: List<GuarantorEntity>,
    val groupBreakdowns: List<MemberGroupBreakdown>,
    val allTickets: List<MemberTicketDisplay>,
    val totalShares: Int,
    val totalExpectedPerRoundMinor: Long,
    val totalPaidMinor: Long,
    val totalOutstandingMinor: Long,
    val totalPaymentsCount: Int,
    val lastPaymentDate: Long?,
    val paymentMethodsUsed: List<String>,
    val paymentHistory: List<MemberPaymentHistoryRow>
)

data class GroupDeletionCheck(
    val group: EqubEntity,
    val memberCount: Int,
    val ticketCount: Int,
    val paymentCount: Int,
    val winnerCount: Int,
    val hasFinancialHistory: Boolean,
    val canPermanentlyDelete: Boolean
)

data class MemberDeletionCheck(
    val member: MemberEntity,
    val ticketNumbers: List<String>,
    val paymentCount: Int,
    val winnerCount: Int,
    val hasFinancialHistory: Boolean,
    val canPermanentlyDelete: Boolean
)

sealed class OperationResult {
    data class Success(val messageTigrinya: String, val createdId: Long = 0L) : OperationResult()
    data class Error(val messageTigrinya: String) : OperationResult()
}
