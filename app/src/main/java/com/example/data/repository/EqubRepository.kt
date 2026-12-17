package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.GojeyDatabase
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.GuarantorEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.RoundEntity
import com.example.data.local.entity.TicketEntity
import com.example.data.local.entity.WinnerHistoryEntity
import com.example.data.model.DashboardSummary
import com.example.data.model.EqubSnapshot
import com.example.data.model.GroupDeletionCheck
import com.example.data.model.GroupFinancialSummary
import com.example.data.model.MemberDeletionCheck
import com.example.data.model.MemberGroupBreakdown
import com.example.data.model.MemberPaymentHistoryRow
import com.example.data.model.MemberPaymentReport
import com.example.data.model.MemberTicketDisplay
import com.example.data.model.OperationResult
import com.example.data.model.PaymentDisplayItem
import com.example.data.model.WinnerDisplayItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.security.SecureRandom

class EqubRepository(initialDatabase: GojeyDatabase) {

    private val databaseFlow = MutableStateFlow(initialDatabase)

    @OptIn(ExperimentalCoroutinesApi::class)
    val snapshotFlow: Flow<EqubSnapshot> = databaseFlow.flatMapLatest { db ->
        combine(
            db.equbGroupDao().observeAllGroups(),
            db.memberDao().observeAllMembers(),
            db.memberDao().observeAllGuarantors(),
            db.ticketDao().observeAllTickets(),
            db.roundDao().observeAllRounds(),
            db.paymentDao().observeAllPayments(),
            db.winnerHistoryDao().observeAllWinners(),
            db.auditLogDao().observeAllLogs()
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            EqubSnapshot(
                groups = arr[0] as List<EqubEntity>,
                members = arr[1] as List<MemberEntity>,
                guarantors = arr[2] as List<GuarantorEntity>,
                tickets = arr[3] as List<TicketEntity>,
                rounds = arr[4] as List<RoundEntity>,
                payments = arr[5] as List<PaymentEntity>,
                winners = arr[6] as List<WinnerHistoryEntity>,
                auditLogs = arr[7] as List<AuditLogEntity>
            )
        }
    }

    fun getDatabase(): GojeyDatabase = databaseFlow.value

    fun rebindDatabase(newDatabase: GojeyDatabase) {
        databaseFlow.value = newDatabase
    }

    suspend fun logAuditEvent(
        actionType: String,
        entityType: String,
        entityId: Long?,
        summary: String
    ) {
        getDatabase().auditLogDao().insertLog(
            AuditLogEntity(
                actionType = actionType,
                entityType = entityType,
                entityId = entityId,
                summary = summary,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun createGroup(
        name: String,
        description: String,
        amountPerShareMinor: Long,
        frequencyDays: Int,
        totalRounds: Int
    ): OperationResult {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || amountPerShareMinor <= 0L || totalRounds <= 0 || frequencyDays <= 0) {
            return OperationResult.Error("ስም ጉሩፕ፣ መጠን ገንዘብን ብዝሒ ዙራትን ብትኽክል የእትዉ")
        }
        val db = getDatabase()
        if (db.equbGroupDao().getGroupByName(cleanName) != null) {
            return OperationResult.Error("በዚ ስም ዝተፈጠረ ጉሩፕ ኣሎ")
        }
        var createdId = 0L
        val now = System.currentTimeMillis()
        db.withTransaction {
            createdId = db.equbGroupDao().insertGroup(
                EqubEntity(
                    name = cleanName,
                    description = description.trim(),
                    amountPerShareMinor = amountPerShareMinor,
                    frequencyDays = frequencyDays,
                    totalRounds = totalRounds,
                    currentRound = 1,
                    status = "ACTIVE",
                    isArchived = false,
                    createdAt = now
                )
            )
            db.roundDao().insertRound(
                RoundEntity(
                    groupId = createdId,
                    roundNumber = 1,
                    startDate = now,
                    dueDate = now + frequencyDays.toLong() * 86_400_000L,
                    status = "OPEN"
                )
            )
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "GROUP_CREATE",
                    entityType = "GROUP",
                    entityId = createdId,
                    summary = "ሓዱሽ ጉሩፕ '$cleanName' ተፈጢሩ",
                    timestamp = now
                )
            )
        }
        return OperationResult.Success("ጉሩፕ '$cleanName' ብዓወት ተፈጢሩ", createdId)
    }

    suspend fun checkGroupDeletion(groupId: Long): GroupDeletionCheck? {
        val db = getDatabase()
        val group = db.equbGroupDao().getGroupById(groupId) ?: return null
        val tickets = db.ticketDao().getTicketsForGroup(groupId)
        val memberCount = tickets.map { it.memberId }.distinct().size
        val paymentCount = db.paymentDao().countPaymentsForGroup(groupId)
        val winnerCount = db.winnerHistoryDao().countWinnersForGroup(groupId)
        val hasHistory = paymentCount > 0 || winnerCount > 0
        return GroupDeletionCheck(
            group = group,
            memberCount = memberCount,
            ticketCount = tickets.size,
            paymentCount = paymentCount,
            winnerCount = winnerCount,
            hasFinancialHistory = hasHistory,
            canPermanentlyDelete = !hasHistory
        )
    }

    suspend fun archiveGroup(groupId: Long): OperationResult {
        val db = getDatabase()
        val group = db.equbGroupDao().getGroupById(groupId)
            ?: return OperationResult.Error("ጉሩፕ ኣይተረኽበን")
        db.withTransaction {
            db.equbGroupDao().updateGroup(group.copy(isArchived = true))
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "GROUP_ARCHIVE",
                    entityType = "GROUP",
                    entityId = groupId,
                    summary = "ጉሩፕ '${group.name}' ናብ Archive ተቀሚጡ",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ጉሩፕ '${group.name}' ናብ Archive ተቀሚጡ")
    }

    suspend fun restoreGroup(groupId: Long): OperationResult {
        val db = getDatabase()
        val group = db.equbGroupDao().getGroupById(groupId)
            ?: return OperationResult.Error("ጉሩፕ ኣይተረኽበን")
        db.withTransaction {
            db.equbGroupDao().updateGroup(group.copy(isArchived = false))
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "GROUP_RESTORE",
                    entityType = "GROUP",
                    entityId = groupId,
                    summary = "ጉሩፕ '${group.name}' ካብ Archive ተመሊሱ",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ጉሩፕ '${group.name}' ካብ Archive ተመሊሱ")
    }

    suspend fun permanentlyDeleteGroup(groupId: Long): OperationResult {
        val check = checkGroupDeletion(groupId)
            ?: return OperationResult.Error("ጉሩፕ ኣይተረኽበን")
        if (!check.canPermanentlyDelete) {
            return OperationResult.Error("ታሪኽ ክፍሊት ወይ ዕድለኛ ዘለዎ ጉሩፕ ብዘላቂነት ምስራዝ ኣይፍቀድን፤ Archive ግበሩ")
        }
        val db = getDatabase()
        db.withTransaction {
            db.ticketDao().deleteTicketsForGroup(groupId)
            db.equbGroupDao().deleteGroupById(groupId)
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "GROUP_DELETE",
                    entityType = "GROUP",
                    entityId = groupId,
                    summary = "ጉሩፕ '${check.group.name}' ብዘላቂነት ተሰሪዙ",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ጉሩፕ '${check.group.name}' ብዘላቂነት ተሰሪዙ")
    }

    suspend fun createMemberWithGuarantor(
        fullName: String,
        phone: String,
        address: String,
        nationalId: String,
        notes: String,
        guarantorName: String,
        guarantorPhone: String,
        guarantorRelation: String
    ): OperationResult {
        val cleanName = fullName.trim()
        val cleanPhone = phone.trim()
        if (cleanName.isEmpty() || cleanPhone.isEmpty()) {
            return OperationResult.Error("ሙሉእ ስምን ቁፅሪ ስልክን ዓሚል የእትዉ")
        }
        val db = getDatabase()
        var createdId = 0L
        val now = System.currentTimeMillis()
        db.withTransaction {
            createdId = db.memberDao().insertMember(
                MemberEntity(
                    fullName = cleanName,
                    phoneNumber = cleanPhone,
                    address = address.trim(),
                    nationalId = nationalId.trim(),
                    notes = notes.trim(),
                    isArchived = false,
                    createdAt = now
                )
            )
            if (guarantorName.isNotBlank()) {
                db.memberDao().insertGuarantor(
                    GuarantorEntity(
                        memberId = createdId,
                        fullName = guarantorName.trim(),
                        phoneNumber = guarantorPhone.trim(),
                        relationship = guarantorRelation.trim()
                    )
                )
            }
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "MEMBER_CREATE",
                    entityType = "MEMBER",
                    entityId = createdId,
                    summary = "ሓዱሽ ዓሚል '$cleanName' ተመዝጊቡ",
                    timestamp = now
                )
            )
        }
        return OperationResult.Success("ዓሚል '$cleanName' ብዓወት ተመዝጊቡ", createdId)
    }

    suspend fun updateMember(
        member: MemberEntity,
        guarantorName: String,
        guarantorPhone: String,
        guarantorRelation: String
    ): OperationResult {
        if (member.fullName.isBlank() || member.phoneNumber.isBlank()) {
            return OperationResult.Error("ስምን ስልክን ዓሚል ባዶ ክኸውን ኣይክእልን")
        }
        val db = getDatabase()
        db.withTransaction {
            db.memberDao().updateMember(member)
            val existingG = db.memberDao().getGuarantorForMember(member.id)
            if (guarantorName.isNotBlank()) {
                val gEntity = (existingG ?: GuarantorEntity(memberId = member.id, fullName = guarantorName.trim()))
                    .copy(
                        fullName = guarantorName.trim(),
                        phoneNumber = guarantorPhone.trim(),
                        relationship = guarantorRelation.trim()
                    )
                db.memberDao().insertGuarantor(gEntity)
            } else if (existingG != null) {
                db.memberDao().deleteGuarantorsForMember(member.id)
            }
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "MEMBER_UPDATE",
                    entityType = "MEMBER",
                    entityId = member.id,
                    summary = "ሓበሬታ ዓሚል '${member.fullName}' ተመሓይሹ",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ሓበሬታ ዓሚል ተመሓይሹ")
    }

    suspend fun checkMemberDeletion(memberId: Long): MemberDeletionCheck? {
        val db = getDatabase()
        val member = db.memberDao().getMemberById(memberId) ?: return null
        val tickets = db.ticketDao().getTicketsForMember(memberId)
        val paymentCount = db.paymentDao().countPaymentsForMember(memberId)
        val winnerCount = db.winnerHistoryDao().countWinnersForMember(memberId)
        val hasHistory = paymentCount > 0 || winnerCount > 0
        return MemberDeletionCheck(
            member = member,
            ticketNumbers = tickets.map { it.ticketNumber },
            paymentCount = paymentCount,
            winnerCount = winnerCount,
            hasFinancialHistory = hasHistory,
            canPermanentlyDelete = !hasHistory
        )
    }

    suspend fun archiveMember(memberId: Long): OperationResult {
        val db = getDatabase()
        val member = db.memberDao().getMemberById(memberId)
            ?: return OperationResult.Error("ዓሚል ኣይተረኽበን")
        db.withTransaction {
            db.memberDao().updateMember(member.copy(isArchived = true))
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "MEMBER_ARCHIVE",
                    entityType = "MEMBER",
                    entityId = memberId,
                    summary = "ዓሚል '${member.fullName}' ናብ Archive ተቀሚጡ",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ዓሚል '${member.fullName}' ናብ Archive ተቀሚጡ")
    }

    suspend fun restoreMember(memberId: Long): OperationResult {
        val db = getDatabase()
        val member = db.memberDao().getMemberById(memberId)
            ?: return OperationResult.Error("ዓሚል ኣይተረኽበን")
        db.withTransaction {
            db.memberDao().updateMember(member.copy(isArchived = false))
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "MEMBER_RESTORE",
                    entityType = "MEMBER",
                    entityId = memberId,
                    summary = "ዓሚል '${member.fullName}' ካብ Archive ተመሊሱ",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ዓሚል '${member.fullName}' ካብ Archive ተመሊሱ")
    }

    suspend fun permanentlyDeleteMember(memberId: Long): OperationResult {
        val check = checkMemberDeletion(memberId)
            ?: return OperationResult.Error("ዓሚል ኣይተረኽበን")
        if (!check.canPermanentlyDelete) {
            return OperationResult.Error("ታሪኽ ክፍሊት ወይ ዕድለኛ ዘለዎ ዓሚል ብዘላቂነት ምስራዝ ኣይፍቀድን፤ Archive ግበሩ")
        }
        val db = getDatabase()
        db.withTransaction {
            db.ticketDao().deleteTicketsForMember(memberId)
            db.memberDao().deleteGuarantorsForMember(memberId)
            db.memberDao().deleteMemberById(memberId)
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "MEMBER_DELETE",
                    entityType = "MEMBER",
                    entityId = memberId,
                    summary = "ዓሚል '${check.member.fullName}' ብዘላቂነት ተሰሪዙ",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ዓሚል '${check.member.fullName}' ብዘላቂነት ተሰሪዙ")
    }

    suspend fun issueTickets(
        groupId: Long,
        memberId: Long,
        shareCount: Int,
        prefix: String
    ): OperationResult {
        val count = shareCount.coerceIn(1, 50)
        val cleanPrefix = prefix.trim().uppercase().ifEmpty { "EQ" }
        val db = getDatabase()
        val group = db.equbGroupDao().getGroupById(groupId)
            ?: return OperationResult.Error("ጉሩፕ ኣይተረኽበን")
        val member = db.memberDao().getMemberById(memberId)
            ?: return OperationResult.Error("ዓሚል ኣይተረኽበን")

        val existingNumbers = db.ticketDao().getTicketsForGroup(groupId)
            .map { it.ticketNumber.uppercase() }
            .toMutableSet()

        val createdNumbers = mutableListOf<String>()
        var seq = 1
        val now = System.currentTimeMillis()
        db.withTransaction {
            repeat(count) {
                var candidate: String
                do {
                    candidate = String.format("%s-%03d", cleanPrefix, seq)
                    seq++
                } while (candidate.uppercase() in existingNumbers)
                existingNumbers.add(candidate.uppercase())
                createdNumbers.add(candidate)

                db.ticketDao().insertTicket(
                    TicketEntity(
                        groupId = groupId,
                        memberId = memberId,
                        ticketNumber = candidate,
                        shareCount = 1,
                        hasWon = false,
                        wonRound = null,
                        isActive = true,
                        createdAt = now
                    )
                )
            }
            refreshRoundExpected(db, group, group.currentRound)
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "TICKET_ISSUE",
                    entityType = "TICKET",
                    entityId = memberId,
                    summary = "ንዓሚል '${member.fullName}' ኣብ '${group.name}' ${createdNumbers.size} ትኬት (${createdNumbers.first()}..${createdNumbers.last()}) ተዋሂቡ",
                    timestamp = now
                )
            )
        }
        return OperationResult.Success("ንዓሚል '${member.fullName}' $count ትኬታት ተዋሂቡ")
    }

    suspend fun recordPayment(
        ticketId: Long,
        roundNumber: Int,
        method: String,
        refNumber: String = "",
        notes: String = ""
    ): OperationResult {
        val db = getDatabase()
        val ticket = db.ticketDao().getTicketById(ticketId)
            ?: return OperationResult.Error("ትኬት ኣይተረኽበን")
        if (!ticket.isActive) {
            return OperationResult.Error("እዚ ትኬት ነጥፊ ኣይኮነን")
        }
        val group = db.equbGroupDao().getGroupById(ticket.groupId)
            ?: return OperationResult.Error("ጉሩፕ ኣይተረኽበን")
        if (roundNumber !in 1..group.totalRounds) {
            return OperationResult.Error("ዘይትኽክል ቁፅሪ ዙር ($roundNumber)")
        }
        if (db.paymentDao().countApprovedPaymentForTicketRound(ticketId, roundNumber) > 0) {
            return OperationResult.Error("ነዚ ትኬት ኣብ ዙር $roundNumber ድሮ ክፍሊት ተመዝጊቡ እዩ")
        }

        val amountMinor = group.amountPerShareMinor * ticket.shareCount.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        var paymentId = 0L
        db.withTransaction {
            paymentId = db.paymentDao().insertPayment(
                PaymentEntity(
                    groupId = group.id,
                    memberId = ticket.memberId,
                    ticketId = ticket.id,
                    roundNumber = roundNumber,
                    amountMinor = amountMinor,
                    paymentMethod = method.ifBlank { "CASH" },
                    referenceNumber = refNumber.trim(),
                    paymentDate = now,
                    notes = notes.trim(),
                    status = "APPROVED"
                )
            )
            refreshRoundExpected(db, group, roundNumber)
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "PAYMENT_RECORD",
                    entityType = "PAYMENT",
                    entityId = paymentId,
                    summary = "ትኬት ${ticket.ticketNumber} (ዙር $roundNumber) ክፍሊት ተመዝጊቡ",
                    timestamp = now
                )
            )
        }
        return OperationResult.Success("ክፍሊት ትኬት ${ticket.ticketNumber} ብዓወት ተመዝጊቡ", paymentId)
    }

    suspend fun reversePayment(paymentId: Long, reason: String): OperationResult {
        val db = getDatabase()
        val payment = db.paymentDao().getPaymentById(paymentId)
            ?: return OperationResult.Error("ክፍሊት ኣይተረኽበን")
        if (payment.status == "REVERSED") {
            return OperationResult.Error("እዚ ክፍሊት ድሮ ተመሊሱ እዩ")
        }
        val group = db.equbGroupDao().getGroupById(payment.groupId)
        val cleanReason = reason.trim().ifEmpty { "ብኣድሚን ተመሊሱ" }
        db.withTransaction {
            db.paymentDao().updatePayment(
                payment.copy(
                    status = "REVERSED",
                    notes = listOf(payment.notes, "Reversal: $cleanReason").filter { it.isNotBlank() }.joinToString(" | ")
                )
            )
            if (group != null) {
                refreshRoundExpected(db, group, payment.roundNumber)
            }
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "PAYMENT_REVERSAL",
                    entityType = "PAYMENT",
                    entityId = paymentId,
                    summary = "ክፍሊት ID $paymentId (ዙር ${payment.roundNumber}) ተመሊሱ: $cleanReason",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return OperationResult.Success("ክፍሊት ብትኽክል ተመሊሱን ኣብ Audit Log ተሰኒዱን")
    }

    suspend fun drawWinner(
        groupId: Long,
        roundNumber: Int,
        manualTicketId: Long?,
        markPaid: Boolean,
        notes: String
    ): OperationResult {
        val db = getDatabase()
        val group = db.equbGroupDao().getGroupById(groupId)
            ?: return OperationResult.Error("ጉሩፕ ኣይተረኽበን")
        if (db.winnerHistoryDao().getWinnerForGroupRound(groupId, roundNumber) != null) {
            return OperationResult.Error("ንዙር $roundNumber ድሮ ዕድለኛ ወፂኡ እዩ")
        }
        val allGroupTickets = db.ticketDao().getTicketsForGroup(groupId).filter { it.isActive }
        val eligible = allGroupTickets.filter { !it.hasWon }
        if (eligible.isEmpty()) {
            return OperationResult.Error("ንዕጫ ዝበቅዕ ዘይተዓወተ ትኬት የለን")
        }
        val chosenTicket = if (manualTicketId != null) {
            eligible.firstOrNull { it.id == manualTicketId }
                ?: return OperationResult.Error("ዝተመረፀ ትኬት ንዕጫ ኣይበቅዕን")
        } else {
            eligible[SecureRandom().nextInt(eligible.size)]
        }

        val totalShares = allGroupTickets.sumOf { it.shareCount.coerceAtLeast(1) }
        val prizeMinor = totalShares.toLong() * group.amountPerShareMinor
        val now = System.currentTimeMillis()
        val member = db.memberDao().getMemberById(chosenTicket.memberId)

        var winnerId = 0L
        db.withTransaction {
            winnerId = db.winnerHistoryDao().insertWinner(
                WinnerHistoryEntity(
                    groupId = groupId,
                    memberId = chosenTicket.memberId,
                    ticketId = chosenTicket.id,
                    roundNumber = roundNumber,
                    prizeAmountMinor = prizeMinor,
                    payoutAmountMinor = if (markPaid) prizeMinor else 0L,
                    payoutStatus = if (markPaid) "PAID" else "PENDING",
                    drawDate = now,
                    payoutDate = if (markPaid) now else null,
                    notes = notes.trim()
                )
            )
            db.ticketDao().updateTicket(chosenTicket.copy(hasWon = true, wonRound = roundNumber))

            val existingRound = db.roundDao().getRound(groupId, roundNumber)
            if (existingRound != null) {
                db.roundDao().updateRound(existingRound.copy(status = "CLOSED", closedDate = now))
            }

            if (roundNumber < group.totalRounds) {
                val nextRound = roundNumber + 1
                db.equbGroupDao().updateGroup(group.copy(currentRound = nextRound))
                if (db.roundDao().getRound(groupId, nextRound) == null) {
                    db.roundDao().insertRound(
                        RoundEntity(
                            groupId = groupId,
                            roundNumber = nextRound,
                            startDate = now,
                            dueDate = now + group.frequencyDays.toLong() * 86_400_000L,
                            expectedTotalMinor = prizeMinor,
                            collectedTotalMinor = 0L,
                            status = "OPEN"
                        )
                    )
                }
            } else {
                db.equbGroupDao().updateGroup(group.copy(status = "COMPLETED"))
            }

            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "DRAW_WINNER",
                    entityType = "WINNER",
                    entityId = winnerId,
                    summary = "ኣብ '${group.name}' ዙር $roundNumber ዕድለኛ ${member?.fullName ?: "-"} (${chosenTicket.ticketNumber}) ወፂኡ",
                    timestamp = now
                )
            )
        }
        return OperationResult.Success("ዕድለኛ ዙር $roundNumber: ${member?.fullName ?: ""} (${chosenTicket.ticketNumber})", winnerId)
    }

    suspend fun approveWinnerPayout(winnerId: Long): OperationResult {
        val db = getDatabase()
        val winner = db.winnerHistoryDao().getWinnerById(winnerId)
            ?: return OperationResult.Error("መዝገብ ዕድለኛ ኣይተረኽበን")
        if (winner.payoutStatus == "PAID") {
            return OperationResult.Error("ሽልማት ድሮ ተኸፊሉ እዩ")
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.winnerHistoryDao().updateWinner(
                winner.copy(
                    payoutStatus = "PAID",
                    payoutAmountMinor = winner.prizeAmountMinor,
                    payoutDate = now
                )
            )
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    actionType = "PAYOUT_APPROVE",
                    entityType = "WINNER",
                    entityId = winnerId,
                    summary = "ሽልማት ዕድለኛ ID $winnerId (ዙር ${winner.roundNumber}) ፀዲቑ ተኸፊሉ",
                    timestamp = now
                )
            )
        }
        return OperationResult.Success("ክፍሊት ሽልማት ብዓወት ፀዲቑ")
    }

    private suspend fun refreshRoundExpected(db: GojeyDatabase, group: EqubEntity, roundNumber: Int) {
        val activeTickets = db.ticketDao().getTicketsForGroup(group.id).filter { it.isActive }
        val expected = activeTickets.sumOf { it.shareCount.coerceAtLeast(1) }.toLong() * group.amountPerShareMinor
        val collected = db.paymentDao().getAllPaymentsSync()
            .filter { it.groupId == group.id && it.roundNumber == roundNumber && it.status == "APPROVED" }
            .sumOf { it.amountMinor }

        val existing = db.roundDao().getRound(group.id, roundNumber)
        if (existing != null) {
            db.roundDao().updateRound(
                existing.copy(expectedTotalMinor = expected, collectedTotalMinor = collected)
            )
        } else {
            val now = System.currentTimeMillis()
            db.roundDao().insertRound(
                RoundEntity(
                    groupId = group.id,
                    roundNumber = roundNumber,
                    startDate = now,
                    dueDate = now + group.frequencyDays.toLong() * 86_400_000L,
                    expectedTotalMinor = expected,
                    collectedTotalMinor = collected,
                    status = "OPEN"
                )
            )
        }
    }

    companion object {
        fun computeGroupFinancialSummary(
            group: EqubEntity,
            tickets: List<TicketEntity>,
            payments: List<PaymentEntity>,
            winners: List<WinnerHistoryEntity>,
            roundFilter: Int = group.currentRound
        ): GroupFinancialSummary {
            val activeTickets = tickets.filter { it.groupId == group.id && it.isActive }
            val totalMembers = activeTickets.map { it.memberId }.distinct().size
            val totalShares = activeTickets.sumOf { it.shareCount.coerceAtLeast(1) }
            val totalExpectedMinor = totalShares.toLong() * group.amountPerShareMinor

            val approvedRoundPayments = payments.filter {
                it.groupId == group.id && it.roundNumber == roundFilter && it.status == "APPROVED"
            }
            val totalCollectedMinor = approvedRoundPayments.sumOf { it.amountMinor }
            val totalOutstandingMinor = (totalExpectedMinor - totalCollectedMinor).coerceAtLeast(0L)

            val paidTicketIds = approvedRoundPayments.map { it.ticketId }.toSet()
            val paidShares = activeTickets.filter { it.id in paidTicketIds }
                .sumOf { it.shareCount.coerceAtLeast(1) }
            val unpaidShares = (totalShares - paidShares).coerceAtLeast(0)

            val groupWinners = winners.filter { it.groupId == group.id }
            val totalWinners = groupWinners.size
            val totalPrizePaymentsMinor = groupWinners
                .filter { it.payoutStatus == "PAID" }
                .sumOf { it.payoutAmountMinor }

            val allTimeCollected = payments
                .filter { it.groupId == group.id && it.status == "APPROVED" }
                .sumOf { it.amountMinor }
            val remainingBalanceMinor = allTimeCollected - totalPrizePaymentsMinor

            return GroupFinancialSummary(
                group = group,
                totalMembers = totalMembers,
                totalShares = totalShares,
                amountPerShareMinor = group.amountPerShareMinor,
                currentRound = roundFilter,
                totalExpectedMinor = totalExpectedMinor,
                totalCollectedMinor = totalCollectedMinor,
                totalOutstandingMinor = totalOutstandingMinor,
                paidShares = paidShares,
                unpaidShares = unpaidShares,
                totalWinners = totalWinners,
                totalPrizePaymentsMinor = totalPrizePaymentsMinor,
                remainingBalanceMinor = remainingBalanceMinor
            )
        }

        fun computeMemberPaymentReport(
            member: MemberEntity,
            snapshot: EqubSnapshot
        ): MemberPaymentReport {
            val groupMap = snapshot.groups.associateBy { it.id }
            val ticketMap = snapshot.tickets.associateBy { it.id }
            val guarantors = snapshot.guarantors.filter { it.memberId == member.id }
            val memberTickets = snapshot.tickets.filter { it.memberId == member.id && it.isActive }
            val approvedPayments = snapshot.payments.filter { it.memberId == member.id && it.status == "APPROVED" }

            val ticketsByGroup = memberTickets.groupBy { it.groupId }
            val breakdowns = ticketsByGroup.mapNotNull { (groupId, gTickets) ->
                val group = groupMap[groupId] ?: return@mapNotNull null
                val shareCount = gTickets.sumOf { it.shareCount.coerceAtLeast(1) }
                val expectedPerRound = shareCount.toLong() * group.amountPerShareMinor
                val paidInGroup = approvedPayments
                    .filter { it.groupId == groupId }
                    .sumOf { it.amountMinor }
                val paidInCurrentRound = approvedPayments
                    .filter { it.groupId == groupId && it.roundNumber == group.currentRound }
                    .sumOf { it.amountMinor }
                val outstanding = (expectedPerRound - paidInCurrentRound).coerceAtLeast(0L)
                MemberGroupBreakdown(
                    group = group,
                    tickets = gTickets,
                    shareCount = shareCount,
                    expectedPerRoundMinor = expectedPerRound,
                    paidMinor = paidInGroup,
                    outstandingMinor = outstanding
                )
            }

            val allTicketsDisplay = memberTickets.map { t ->
                MemberTicketDisplay(
                    ticket = t,
                    groupName = groupMap[t.groupId]?.name ?: "-"
                )
            }

            val historyRows = approvedPayments
                .sortedByDescending { it.paymentDate }
                .map { p ->
                    MemberPaymentHistoryRow(
                        roundNumber = p.roundNumber,
                        groupName = groupMap[p.groupId]?.name ?: "-",
                        ticketNumber = ticketMap[p.ticketId]?.ticketNumber ?: "-",
                        amountMinor = p.amountMinor,
                        paymentMethod = p.paymentMethod,
                        referenceNumber = p.referenceNumber,
                        paymentDate = p.paymentDate
                    )
                }

            return MemberPaymentReport(
                member = member,
                guarantors = guarantors,
                groupBreakdowns = breakdowns,
                allTickets = allTicketsDisplay,
                totalShares = memberTickets.sumOf { it.shareCount.coerceAtLeast(1) },
                totalExpectedPerRoundMinor = breakdowns.sumOf { it.expectedPerRoundMinor },
                totalPaidMinor = approvedPayments.sumOf { it.amountMinor },
                totalOutstandingMinor = breakdowns.sumOf { it.outstandingMinor },
                totalPaymentsCount = approvedPayments.size,
                lastPaymentDate = approvedPayments.maxOfOrNull { it.paymentDate },
                paymentMethodsUsed = approvedPayments.map { it.paymentMethod }.distinct(),
                paymentHistory = historyRows
            )
        }

        fun computeDashboardSummary(snapshot: EqubSnapshot): DashboardSummary {
            val activeGroupsList = snapshot.groups.filter { !it.isArchived }
            val activeGroupIds = activeGroupsList.map { it.id }.toSet()
            val activeMembersCount = snapshot.members.count { !it.isArchived }
            val activeTickets = snapshot.tickets.filter { it.isActive && it.groupId in activeGroupIds }

            val groupSummaries = activeGroupsList.map { g ->
                computeGroupFinancialSummary(
                    group = g,
                    tickets = snapshot.tickets,
                    payments = snapshot.payments,
                    winners = snapshot.winners,
                    roundFilter = g.currentRound
                )
            }

            val roundSummary = when {
                activeGroupsList.isEmpty() -> "-"
                activeGroupsList.size == 1 -> "ዙር ${activeGroupsList.first().currentRound}/${activeGroupsList.first().totalRounds}"
                else -> "${activeGroupsList.size} ጉሩፓት"
            }

            val groupMap = snapshot.groups.associateBy { it.id }
            val memberMap = snapshot.members.associateBy { it.id }
            val ticketMap = snapshot.tickets.associateBy { it.id }

            val recentPayments = snapshot.payments
                .filter { it.status == "APPROVED" }
                .sortedByDescending { it.paymentDate }
                .take(5)
                .map { p ->
                    PaymentDisplayItem(
                        payment = p,
                        memberName = memberMap[p.memberId]?.fullName ?: "-",
                        groupName = groupMap[p.groupId]?.name ?: "-",
                        ticketNumber = ticketMap[p.ticketId]?.ticketNumber ?: "-"
                    )
                }

            val recentWinners = snapshot.winners
                .sortedByDescending { it.drawDate }
                .take(5)
                .map { w ->
                    WinnerDisplayItem(
                        winner = w,
                        memberName = memberMap[w.memberId]?.fullName ?: "-",
                        groupName = groupMap[w.groupId]?.name ?: "-",
                        ticketNumber = ticketMap[w.ticketId]?.ticketNumber ?: "-"
                    )
                }

            return DashboardSummary(
                totalGroups = snapshot.groups.size,
                activeGroups = activeGroupsList.size,
                totalMembers = activeMembersCount,
                totalTickets = activeTickets.size,
                currentRoundSummary = roundSummary,
                totalExpectedMinor = groupSummaries.sumOf { it.totalExpectedMinor },
                totalCollectedMinor = groupSummaries.sumOf { it.totalCollectedMinor },
                totalOutstandingMinor = groupSummaries.sumOf { it.totalOutstandingMinor },
                recentPayments = recentPayments,
                recentWinners = recentWinners
            )
        }
    }
}
