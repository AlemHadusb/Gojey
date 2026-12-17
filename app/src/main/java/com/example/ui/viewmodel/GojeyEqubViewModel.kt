package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.GojeyEqubApp
import com.example.data.excel.EqubExcelManager
import com.example.data.excel.ExcelOperationResult
import com.example.data.excel.ExcelRestoreMode
import com.example.data.excel.ExcelRestorePreview
import com.example.data.excel.ExcelSheet
import com.example.data.local.BackupOperationResult
import com.example.data.local.DatabaseBackupPreview
import com.example.data.local.GojeyDatabase
import com.example.data.local.entity.MemberEntity
import com.example.data.model.DashboardSummary
import com.example.data.model.EqubSnapshot
import com.example.data.model.GroupDeletionCheck
import com.example.data.model.MemberDeletionCheck
import com.example.data.model.MemberPaymentReport
import com.example.data.model.OperationResult
import com.example.data.pdf.PdfReportGenerator
import com.example.data.pdf.PdfTableReport
import com.example.data.repository.EqubRepository
import com.example.security.AuthStage
import com.example.security.SecurityResult
import com.example.security.SecurityUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class GojeyNavTab(val tigrinyaTitle: String) {
    DASHBOARD("ቀንዲ ገፅ"),
    GROUPS("ጉሩፓት"),
    MEMBERS("ዓማዊል"),
    PAYMENTS("ክፍሊት"),
    DRAW("ዕጫ"),
    HISTORY("ታሪኽ"),
    REPORTS("ሪፖርት"),
    DATA_MANAGEMENT("ሓበሬታ"),
    SETTINGS("ቅንብራት")
}

class GojeyEqubViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GojeyEqubApp
    val securityManager = app.securityManager
    val repository = app.repository
    val excelManager = app.excelManager
    val backupManager = app.backupManager

    val securityState: StateFlow<SecurityUiState> = securityManager.securityState
        .stateIn(viewModelScope, SharingStarted.Eagerly, SecurityUiState())

    val snapshot: StateFlow<EqubSnapshot> = repository.snapshotFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EqubSnapshot())

    val dashboardSummary: StateFlow<DashboardSummary> = snapshot
        .map { EqubRepository.computeDashboardSummary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    private val _selectedTab = MutableStateFlow(GojeyNavTab.DASHBOARD)
    val selectedTab: StateFlow<GojeyNavTab> = _selectedTab.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _excelPreview = MutableStateFlow<ExcelRestorePreview?>(null)
    val excelPreview: StateFlow<ExcelRestorePreview?> = _excelPreview.asStateFlow()

    private val _dbBackupPreview = MutableStateFlow<Pair<DatabaseBackupPreview, File?>?>(null)
    val dbBackupPreview: StateFlow<Pair<DatabaseBackupPreview, File?>?> = _dbBackupPreview.asStateFlow()

    init {
        viewModelScope.launch {
            securityManager.ensureInitialized()
        }
    }

    fun selectTab(tab: GojeyNavTab) {
        _selectedTab.value = tab
        securityManager.recordUserActivity()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun completeFirstPinSetup(newPin: String, confirmPin: String) {
        viewModelScope.launch {
            _authError.value = null
            when (val res = securityManager.completeFirstPinSetup(newPin, confirmPin)) {
                is SecurityResult.Success -> {
                    repository.logAuditEvent(
                        "SETUP_PIN",
                        "SECURITY",
                        null,
                        "ናይ መጀመርታ 4-ቁፅሪ PIN ተፈጢሩ"
                    )
                    _statusMessage.value = "4-ቁፅሪ PIN ብዓወት ተቀሚጡ"
                }
                is SecurityResult.Error -> _authError.value = res.messageTigrinya
            }
        }
    }

    fun loginWithPin(pin: String) {
        viewModelScope.launch {
            _authError.value = null
            when (val res = securityManager.loginWithPin(pin)) {
                is SecurityResult.Success -> {
                    repository.logAuditEvent("LOGIN_SUCCESS", "SECURITY", null, "ኣድሚን ብ4-ቁፅሪ PIN ኣትዩ")
                }
                is SecurityResult.Error -> {
                    _authError.value = res.messageTigrinya
                    repository.logAuditEvent("LOGIN_FAILED", "SECURITY", null, "ዘይተዓወተ ፈተነ መእተዊ PIN")
                }
            }
        }
    }

    fun onBiometricAuthenticated() {
        securityManager.onBiometricUnlockSucceeded()
        viewModelScope.launch {
            repository.logAuditEvent("LOGIN_SUCCESS", "SECURITY", null, "ኣድሚን ብኣሻራ ኣፃብዕቲ ኣትዩ")
        }
    }

    fun openPinResetScreen() {
        _authError.value = null
        securityManager.openPinResetScreen()
    }

    fun cancelPinReset() {
        _authError.value = null
        securityManager.cancelPinReset()
    }

    fun onBiometricAuthorizedForPinReset() {
        _authError.value = null
        securityManager.onBiometricAuthorizedForPinReset()
    }

    fun resetPinAfterBiometric(newPin: String, confirmPin: String) {
        viewModelScope.launch {
            _authError.value = null
            when (val res = securityManager.resetPinAfterBiometric(newPin, confirmPin)) {
                is SecurityResult.Success -> {
                    repository.logAuditEvent("PIN_RESET", "SECURITY", null, "PIN ብመረጋገፂ ኣሻራ ዳግም ተሰሪዑ")
                    _statusMessage.value = "ሓዱሽ 4-ቁፅሪ PIN ብዓወት ተሰሪዑ"
                }
                is SecurityResult.Error -> _authError.value = res.messageTigrinya
            }
        }
    }

    fun resetPinWithCurrentPin(currentPin: String, newPin: String, confirmPin: String) {
        viewModelScope.launch {
            _authError.value = null
            when (val res = securityManager.resetPinWithCurrentPin(currentPin, newPin, confirmPin)) {
                is SecurityResult.Success -> {
                    repository.logAuditEvent("PIN_RESET", "SECURITY", null, "PIN ብመረጋገፂ ናይ ሕዚ PIN ዳግም ተሰሪዑ")
                    _statusMessage.value = "ሓዱሽ 4-ቁፅሪ PIN ብዓወት ተሰሪዑ"
                }
                is SecurityResult.Error -> _authError.value = res.messageTigrinya
            }
        }
    }

    fun changeAdminPin(currentPin: String, newPin: String, confirmPin: String) {
        viewModelScope.launch {
            when (val res = securityManager.changePin(currentPin, newPin, confirmPin)) {
                is SecurityResult.Success -> {
                    repository.logAuditEvent("CHANGE_PIN", "SECURITY", null, "4-ቁፅሪ PIN ኣድሚን ተቀይሩ")
                    _statusMessage.value = "4-ቁፅሪ PIN ብዓወት ተቀይሩ"
                }
                is SecurityResult.Error -> _statusMessage.value = res.messageTigrinya
            }
        }
    }

    fun toggleBiometric(enabled: Boolean, currentPin: String) {
        viewModelScope.launch {
            when (val res = securityManager.setBiometricEnabled(enabled, currentPin)) {
                is SecurityResult.Success -> {
                    repository.logAuditEvent(
                        "BIOMETRIC_TOGGLE",
                        "SECURITY",
                        null,
                        if (enabled) "ብኣሻራ ኣፃብዕቲ ምእታው ተኸፊቱ" else "ብኣሻራ ኣፃብዕቲ ምእታው ተዓፅዩ"
                    )
                    _statusMessage.value = if (enabled) "ኣሻራ ኣፃብዕቲ ተኸፊቱ" else "ኣሻራ ኣፃብዕቲ ተዓፅዩ"
                }
                is SecurityResult.Error -> _statusMessage.value = res.messageTigrinya
            }
        }
    }

    fun updateAutoLockTimeout(seconds: Long, currentPin: String) {
        viewModelScope.launch {
            when (val res = securityManager.setAutoLockTimeoutSeconds(seconds, currentPin)) {
                is SecurityResult.Success -> _statusMessage.value = "ግዜ ራስ-ሰር መዕፀዊ ተመሓይሹ"
                is SecurityResult.Error -> _statusMessage.value = res.messageTigrinya
            }
        }
    }

    fun logout() {
        securityManager.lockSession()
    }

    fun checkAutoLockOnResume() {
        viewModelScope.launch {
            if (securityState.value.authStage == AuthStage.AUTHENTICATED) {
                securityManager.checkAutoLockIfExpired()
            }
        }
    }

    // Group Operations
    fun createGroup(name: String, description: String, amountMinor: Long, freqDays: Int, totalRounds: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createGroup(name, description, amountMinor, freqDays, totalRounds)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    suspend fun inspectGroupDeletion(groupId: Long): GroupDeletionCheck? =
        repository.checkGroupDeletion(groupId)

    fun archiveGroup(groupId: Long) {
        viewModelScope.launch {
            val res = repository.archiveGroup(groupId)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun restoreGroup(groupId: Long) {
        viewModelScope.launch {
            val res = repository.restoreGroup(groupId)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun permanentlyDeleteGroup(groupId: Long) {
        viewModelScope.launch {
            val res = repository.permanentlyDeleteGroup(groupId)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    // Member & Guarantor Operations
    fun createMember(
        fullName: String,
        phone: String,
        address: String,
        nationalId: String,
        notes: String,
        guarantorName: String,
        guarantorPhone: String,
        guarantorRelation: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createMemberWithGuarantor(
                fullName, phone, address, nationalId, notes,
                guarantorName, guarantorPhone, guarantorRelation
            )
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    fun updateMember(
        member: MemberEntity,
        guarantorName: String,
        guarantorPhone: String,
        guarantorRelation: String
    ) {
        viewModelScope.launch {
            val res = repository.updateMember(member, guarantorName, guarantorPhone, guarantorRelation)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    suspend fun inspectMemberDeletion(memberId: Long): MemberDeletionCheck? =
        repository.checkMemberDeletion(memberId)

    fun archiveMember(memberId: Long) {
        viewModelScope.launch {
            val res = repository.archiveMember(memberId)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun restoreMember(memberId: Long) {
        viewModelScope.launch {
            val res = repository.restoreMember(memberId)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun permanentlyDeleteMember(memberId: Long) {
        viewModelScope.launch {
            val res = repository.permanentlyDeleteMember(memberId)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    // Ticket, Payment, and Draw Operations
    fun issueTickets(groupId: Long, memberId: Long, shareCount: Int, prefix: String) {
        viewModelScope.launch {
            val res = repository.issueTickets(groupId, memberId, shareCount, prefix)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun recordPayment(ticketId: Long, roundNumber: Int, method: String, refNumber: String, notes: String) {
        viewModelScope.launch {
            val res = repository.recordPayment(ticketId, roundNumber, method, refNumber, notes)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun reversePayment(paymentId: Long, reason: String) {
        viewModelScope.launch {
            val res = repository.reversePayment(paymentId, reason)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun drawWinner(groupId: Long, roundNumber: Int, manualTicketId: Long?, markPaid: Boolean, notes: String) {
        viewModelScope.launch {
            val res = repository.drawWinner(groupId, roundNumber, manualTicketId, markPaid, notes)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    fun approveWinnerPayout(winnerId: Long) {
        viewModelScope.launch {
            val res = repository.approveWinnerPayout(winnerId)
            _statusMessage.value = when (res) {
                is OperationResult.Success -> res.messageTigrinya
                is OperationResult.Error -> res.messageTigrinya
            }
        }
    }

    // Excel Backup & Restore
    fun exportFullExcelBackup(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = excelManager.exportFullBackupToUri(uri, repository.getDatabase())
            _statusMessage.value = when (res) {
                is ExcelOperationResult.Success -> res.messageTigrinya
                is ExcelOperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    fun inspectExcelRestore(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            _excelPreview.value = excelManager.inspectExcelBackupUri(uri)
            _isBusy.value = false
        }
    }

    fun clearExcelPreview() {
        _excelPreview.value = null
    }

    fun executeExcelRestore(mode: ExcelRestoreMode, selectedSheets: Set<String>) {
        val preview = _excelPreview.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = excelManager.restoreFromPreview(
                preview = preview,
                database = repository.getDatabase(),
                mode = mode,
                selectedSheets = selectedSheets
            )
            _excelPreview.value = null
            _statusMessage.value = when (res) {
                is ExcelOperationResult.Success -> res.messageTigrinya
                is ExcelOperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    // Full SQLite DB Backup & Restore
    fun exportFullDatabaseBackup(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = backupManager.exportFullDatabase(uri, repository.getDatabase())
            if (res is BackupOperationResult.Success) {
                repository.logAuditEvent("DB_BACKUP", "DATABASE", null, "ምሉእ SQLite ባካፕ ተወፂኡ")
            }
            _statusMessage.value = when (res) {
                is BackupOperationResult.Success -> res.messageTigrinya
                is BackupOperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    fun inspectDatabaseRestore(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            _dbBackupPreview.value = backupManager.inspectDatabaseBackup(uri)
            _isBusy.value = false
        }
    }

    fun clearDbBackupPreview() {
        _dbBackupPreview.value?.second?.delete()
        _dbBackupPreview.value = null
    }

    fun executeDatabaseRestore() {
        val stagedFile = _dbBackupPreview.value?.second ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = backupManager.restoreFullDatabase(stagedFile, repository.getDatabase())
            val reopened = GojeyDatabase.getInstance(app)
            repository.rebindDatabase(reopened)
            if (res is BackupOperationResult.Success) {
                repository.logAuditEvent("DB_RESTORE", "DATABASE", null, "ምሉእ SQLite ዳታቤዝ ካብ ባካፕ ተመሊሱ")
            }
            _dbBackupPreview.value = null
            _statusMessage.value = when (res) {
                is BackupOperationResult.Success -> res.messageTigrinya
                is BackupOperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    // Report Export / PDF / Share
    fun exportMemberReportExcel(uri: Uri, report: MemberPaymentReport) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = excelManager.exportMemberReportToUri(uri, report)
            _statusMessage.value = when (res) {
                is ExcelOperationResult.Success -> res.messageTigrinya
                is ExcelOperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    fun exportGenericExcel(uri: Uri, sheet: ExcelSheet) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = excelManager.exportGenericReportToUri(uri, sheet)
            _statusMessage.value = when (res) {
                is ExcelOperationResult.Success -> res.messageTigrinya
                is ExcelOperationResult.Error -> res.messageTigrinya
            }
            _isBusy.value = false
        }
    }

    fun exportPdfReport(uri: Uri, report: PdfTableReport) {
        viewModelScope.launch {
            _isBusy.value = true
            val ok = PdfReportGenerator.savePdfToUri(app, uri, report)
            _statusMessage.value = if (ok) "PDF ሪፖርት ብዓወት ተቀሚጡ" else "ምውፃእ PDF ኣይተዓወተን"
            _isBusy.value = false
        }
    }

    fun sharePdfReport(fileName: String, report: PdfTableReport) {
        viewModelScope.launch {
            val bytes = PdfReportGenerator.generatePdfBytes(report)
            PdfReportGenerator.shareBytesOffline(
                context = app,
                fileName = fileName,
                mimeType = "application/pdf",
                bytes = bytes,
                chooserTitle = "ሪፖርት PDF ኣካፍል"
            )
        }
    }

    fun shareMemberExcelReport(fileName: String, report: MemberPaymentReport) {
        viewModelScope.launch {
            val bytes = excelManager.buildMemberReportExcelBytes(report)
            PdfReportGenerator.shareBytesOffline(
                context = app,
                fileName = fileName,
                mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                bytes = bytes,
                chooserTitle = "ሪፖርት Excel ኣካፍል"
            )
        }
    }
}
