package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.excel.EqubExcelManager
import com.example.data.excel.ExcelRestoreMode
import com.example.data.excel.XlsxEngine
import com.example.data.local.GojeyDatabase
import com.example.data.model.EqubSnapshot
import com.example.data.model.OperationResult
import com.example.data.pdf.PdfReportGenerator
import com.example.data.repository.EqubRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EqubDatabaseAndFinanceTest {

    private lateinit var context: Context
    private lateinit var db: GojeyDatabase
    private lateinit var repo: EqubRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GojeyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        GojeyDatabase.ensurePartialIndexes(db.openHelper.writableDatabase)
        repo = EqubRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun currentSnapshot(): EqubSnapshot = EqubSnapshot(
        groups = db.equbGroupDao().getAllGroupsSync(),
        members = db.memberDao().getAllMembersSync(),
        guarantors = db.memberDao().getAllGuarantorsSync(),
        tickets = db.ticketDao().getAllTicketsSync(),
        rounds = db.roundDao().getAllRoundsSync(),
        payments = db.paymentDao().getAllPaymentsSync(),
        winners = db.winnerHistoryDao().getAllWinnersSync(),
        auditLogs = db.auditLogDao().getAllLogsSync()
    )

    @Test
    fun `financial calculations, unique payments, and member reports are exact`() = runTest {
        // 1. Create group with 500 ETB (50,000 minor units) per share
        val gRes = repo.createGroup("ጎጀይ ዕቁብ 1", "ወርሓዊ", 50_000L, 30, 12) as OperationResult.Success
        val groupId = gRes.createdId

        // 2. Create 2 members (one with 3 shares, one with 1 share)
        val m1 = (repo.createMemberWithGuarantor("Alem Hadush", "+251985005583", "Mekelle", "", "", "Hagos", "+251911000000", "Brother") as OperationResult.Success).createdId
        val m2 = (repo.createMemberWithGuarantor("Selam Berhe", "+251922334455", "Mekelle", "", "", "", "", "") as OperationResult.Success).createdId

        assertTrue(repo.issueTickets(groupId, m1, 3, "EQ") is OperationResult.Success)
        assertTrue(repo.issueTickets(groupId, m2, 1, "EQ") is OperationResult.Success)

        val m1Tickets = db.ticketDao().getTicketsForMember(m1)
        assertEquals(3, m1Tickets.size)

        // 3. Pay all 3 tickets for Alem in round 1 (3 * 500 = 1500 ETB = 150,000 minor)
        for (t in m1Tickets) {
            assertTrue(repo.recordPayment(t.id, 1, "CASH") is OperationResult.Success)
        }

        // Duplicate payment for same ticket & round MUST be blocked
        val dupPay = repo.recordPayment(m1Tickets.first().id, 1, "BANK")
        assertTrue(dupPay is OperationResult.Error)

        // 4. Verify Group Financial Summary
        val snap = currentSnapshot()
        val group = snap.groups.first()
        val groupSummary = EqubRepository.computeGroupFinancialSummary(
            group = group,
            tickets = snap.tickets,
            payments = snap.payments,
            winners = snap.winners
        )
        assertEquals(2, groupSummary.totalMembers)
        assertEquals(4, groupSummary.totalShares)
        assertEquals(200_000L, groupSummary.totalExpectedMinor) // 2,000 ETB
        assertEquals(150_000L, groupSummary.totalCollectedMinor) // 1,500 ETB
        assertEquals(50_000L, groupSummary.totalOutstandingMinor) // 500 ETB
        assertEquals(3, groupSummary.paidShares)
        assertEquals(1, groupSummary.unpaidShares)

        // 5. Verify Individual Member Total Payment Report
        val memberReport = EqubRepository.computeMemberPaymentReport(snap.members.first { it.id == m1 }, snap)
        assertEquals(3, memberReport.totalShares)
        assertEquals(150_000L, memberReport.totalExpectedPerRoundMinor)
        assertEquals(150_000L, memberReport.totalPaidMinor)
        assertEquals(0L, memberReport.totalOutstandingMinor)
        assertEquals(3, memberReport.totalPaymentsCount)

        // 6. Verify PDF generation produces valid PDF header
        val pdfBytes = PdfReportGenerator.generatePdfBytes(PdfReportGenerator.buildMemberReportPdfModel(memberReport))
        assertTrue(pdfBytes.size > 500)
        assertTrue(String(pdfBytes.copyOfRange(0, 4), Charsets.US_ASCII) == "%PDF")
    }

    @Test
    fun `safe deletion prevents permanent delete when financial records exist and supports archive`() = runTest {
        val gId = (repo.createGroup("ጉሩፕ ፈተነ", "", 10_000L, 30, 6) as OperationResult.Success).createdId
        val mWithPay = (repo.createMemberWithGuarantor("ክፍሊት ዘለዎ", "0911111111", "", "", "", "", "", "") as OperationResult.Success).createdId
        val mEmpty = (repo.createMemberWithGuarantor("ክፍሊት ዘይብሉ", "0922222222", "", "", "", "", "", "") as OperationResult.Success).createdId

        repo.issueTickets(gId, mWithPay, 1, "EQ")
        val ticket = db.ticketDao().getTicketsForMember(mWithPay).first()
        repo.recordPayment(ticket.id, 1, "BANK")

        // Group with payments cannot be permanently deleted
        val groupCheck = repo.checkGroupDeletion(gId)!!
        assertTrue(groupCheck.hasFinancialHistory)
        assertFalse(groupCheck.canPermanentlyDelete)
        assertTrue(repo.permanentlyDeleteGroup(gId) is OperationResult.Error)

        // Member with payments cannot be permanently deleted, must archive & preserve payments
        val memberCheck = repo.checkMemberDeletion(mWithPay)!!
        assertFalse(memberCheck.canPermanentlyDelete)
        assertTrue(repo.permanentlyDeleteMember(mWithPay) is OperationResult.Error)
        assertTrue(repo.archiveMember(mWithPay) is OperationResult.Success)
        assertEquals(1, db.paymentDao().countPaymentsForMember(mWithPay))

        // Restore archived member
        assertTrue(repo.restoreMember(mWithPay) is OperationResult.Success)
        assertFalse(db.memberDao().getMemberById(mWithPay)!!.isArchived)

        // Member with NO financial history can be permanently deleted
        val emptyCheck = repo.checkMemberDeletion(mEmpty)!!
        assertTrue(emptyCheck.canPermanentlyDelete)
        assertTrue(repo.permanentlyDeleteMember(mEmpty) is OperationResult.Success)
    }

    @Test
    fun `excel export and validated transactional restore preserve all relationships`() = runTest {
        val gId = (repo.createGroup("Excel Group", "Test", 50_000L, 30, 10) as OperationResult.Success).createdId
        val mId = (repo.createMemberWithGuarantor("Berhe Kidane", "+251911223344", "Adigrat", "", "", "Tesfay", "+251900112233", "Uncle") as OperationResult.Success).createdId
        repo.issueTickets(gId, mId, 2, "EQ")
        val tickets = db.ticketDao().getTicketsForMember(mId)
        repo.recordPayment(tickets[0].id, 1, "TELEBIRR", "TX-99")
        repo.drawWinner(gId, 1, tickets[1].id, true, "Round 1")

        val excelManager = EqubExcelManager(context)
        val out = ByteArrayOutputStream()
        excelManager.exportFullBackupToStream(out, db)
        val xlsxBytes = out.toByteArray()
        assertTrue(xlsxBytes.isNotEmpty())

        // Verify workbook sheets & inspect preview
        val parsed = XlsxEngine.readWorkbook(ByteArrayInputStream(xlsxBytes))
        assertTrue(parsed.sheets.containsKey("Groups"))
        assertTrue(parsed.sheets.containsKey("Members"))
        assertTrue(parsed.sheets.containsKey("Guarantors"))
        assertTrue(parsed.sheets.containsKey("Tickets"))
        assertTrue(parsed.sheets.containsKey("Payments"))
        assertTrue(parsed.sheets.containsKey("Winners"))
        assertTrue(parsed.sheets.containsKey("Round History"))
        assertTrue(parsed.sheets.containsKey("Financial Summary"))
        assertTrue(parsed.sheets.containsKey("Member Summary"))

        val preview = excelManager.inspectExcelBackupStream(ByteArrayInputStream(xlsxBytes))
        assertTrue(preview.isValid)
        assertEquals(1, preview.groups.size)
        assertEquals(1, preview.members.size)
        assertEquals(1, preview.guarantors.size)
        assertEquals(2, preview.tickets.size)
        assertEquals(1, preview.payments.size)
        assertEquals(1, preview.winners.size)

        // Wipe and restore transactionally
        val restoreRes = excelManager.restoreFromPreview(preview, db, ExcelRestoreMode.REPLACE_ALL)
        assertNotNull(restoreRes)
        assertEquals(1, db.equbGroupDao().getAllGroupsSync().size)
        assertEquals(2, db.ticketDao().getAllTicketsSync().size)
        assertEquals(1, db.paymentDao().getAllPaymentsSync().size)
        assertEquals(1, db.winnerHistoryDao().getAllWinnersSync().size)

        // Reverse payment preserves record in audit log & removes from approved total
        val paymentId = db.paymentDao().getAllPaymentsSync().first().id
        assertTrue(repo.reversePayment(paymentId, "ጌጋ ምዝገባ") is OperationResult.Success)
        val reversed = db.paymentDao().getPaymentById(paymentId)!!
        assertEquals("REVERSED", reversed.status)
        assertTrue(db.auditLogDao().getAllLogsSync().any { it.actionType == "PAYMENT_REVERSAL" })
    }

    @Test
    fun `corrupt or duplicate excel sheets fail validation cleanly`() = runTest {
        val excelManager = EqubExcelManager(context)
        val badOut = ByteArrayOutputStream()
        XlsxEngine.writeWorkbook(
            listOf(
                com.example.data.excel.ExcelSheet(
                    name = "WrongSheet",
                    headers = listOf("Col1"),
                    rows = listOf(listOf(com.example.data.excel.ExcelCell.Text("abc")))
                )
            ),
            badOut
        )
        val badPreview = excelManager.inspectExcelBackupStream(ByteArrayInputStream(badOut.toByteArray()))
        assertFalse(badPreview.isValid)
        assertTrue(badPreview.missingRequiredSheets.contains("Groups"))
    }
}
