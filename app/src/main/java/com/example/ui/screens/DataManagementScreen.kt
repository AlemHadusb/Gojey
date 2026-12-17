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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.excel.EqubExcelManager
import com.example.data.excel.ExcelRestoreMode
import com.example.data.excel.ExcelRestorePreview
import com.example.data.local.DatabaseBackupPreview
import com.example.data.model.EqubSnapshot
import com.example.ui.components.GojeyCard
import com.example.ui.components.KeyValueRow

@Composable
fun DataManagementScreen(
    snapshot: EqubSnapshot,
    excelPreview: ExcelRestorePreview?,
    dbBackupPreview: DatabaseBackupPreview?,
    onExcelBackupClick: () -> Unit,
    onExcelRestoreSelectClick: () -> Unit,
    onConfirmExcelRestore: (ExcelRestoreMode, Set<String>) -> Unit,
    onDismissExcelPreview: () -> Unit,
    onDbBackupClick: () -> Unit,
    onDbRestoreSelectClick: () -> Unit,
    onConfirmDbRestore: () -> Unit,
    onDismissDbPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("data_management_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "ሓበሬታ - ምሕደራ ዳታን ባካፕን",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "ምሉእ ብምሉእ ካብ ኢንተርኔት ወፃኢ (Offline) Excel (.xlsx) ከምኡ'ውን SQLite ዳታቤዝ ባካፕን ምምላስን",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Current Local Data Summary
        item {
            GojeyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("ህልው ኣብ መሳርሒ ዝርከብ ዳታ", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("ጉሩፓት (Groups)", "${snapshot.groups.size}")
                KeyValueRow("ዓማዊል (Members)", "${snapshot.members.size}")
                KeyValueRow("ዋሓሳት (Guarantors)", "${snapshot.guarantors.size}")
                KeyValueRow("ትኬታት (Tickets)", "${snapshot.tickets.size}")
                KeyValueRow("ክፍሊታት (Payments)", "${snapshot.payments.size}")
                KeyValueRow("ዕድለኛታት (Winners)", "${snapshot.winners.size}")
            }
        }

        // Section A & B & C & D: Excel Backup & Restore & Export/Import
        item {
            GojeyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("ስርዓት Excel (.xlsx) ባካፕን ምምላስን", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Groups, Members, Guarantors, Tickets, Payments, Winners, Round History, Financial Summary, Member Summary, Settings ዝሓዘ Excel የዳሉ።",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onExcelBackupClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("excel_backup_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("A. Excel Backup & Export (.xlsx)")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onExcelRestoreSelectClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("excel_restore_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("B. Excel Restore & Import (.xlsx)")
                }
            }
        }

        // Section E & F: Full SQLite Database Backup & Restore
        item {
            GojeyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("ምሉእ SQLite ዳታቤዝ ባካፕን ምምላስን", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ኩሎም ሰንጠረዣት፣ Primary/Foreign Keys፣ ታሪኽ ክፍሊት፣ ታሪኽ ትኬትን ቅንብራትን ከይተሸራረፉ ብሙሉኦም የቀምጥን ይመልስን።",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onDbBackupClick,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("db_backup_button")
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("E. Full Database Backup (.db)")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onDbRestoreSelectClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("db_restore_button")
                ) {
                    Icon(Icons.Default.RestorePage, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("F. Full Database Restore (.db)")
                }
            }
        }
    }

    if (excelPreview != null) {
        ExcelRestorePreviewDialog(
            preview = excelPreview,
            onDismiss = onDismissExcelPreview,
            onConfirm = onConfirmExcelRestore
        )
    }

    if (dbBackupPreview != null) {
        DatabaseRestoreConfirmDialog(
            preview = dbBackupPreview,
            onDismiss = onDismissDbPreview,
            onConfirm = onConfirmDbRestore
        )
    }
}

@Composable
private fun ExcelRestorePreviewDialog(
    preview: ExcelRestorePreview,
    onDismiss: () -> Unit,
    onConfirm: (ExcelRestoreMode, Set<String>) -> Unit
) {
    var mode by remember { mutableStateOf(ExcelRestoreMode.IMPORT_NEW_ONLY) }
    var selectedSheets by remember {
        mutableStateOf(
            EqubExcelManager.DATA_RESTORE_SHEETS
                .filter { it in preview.availableSheets }
                .toSet()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ቅድመ-ምርኣይ Excel Restore", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!preview.isValid) {
                    Text(
                        text = "ኣብቲ Excel ፋይል ጌጋታት ተረኺቦም:",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                    preview.validationErrors.take(6).forEach { err ->
                        Text("• $err", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    Text("ዝተረጋገፀ Gojey Equb Excel ፋይል እዩ!", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    KeyValueRow("ጠቕላላ ዝምለሱ መዝገባት", "${preview.totalRecordsToRestore}")
                    KeyValueRow("Groups / Members", "${preview.groups.size} / ${preview.members.size}")
                    KeyValueRow("Tickets / Payments", "${preview.tickets.size} / ${preview.payments.size}")
                    KeyValueRow("Winners / Rounds", "${preview.winners.size} / ${preview.rounds.size}")
                    if (preview.warnings.isNotEmpty()) {
                        preview.warnings.take(3).forEach { w ->
                            Text("መዘኻኸሪ: $w", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("ኣገባብ ምምላስ ምረፅ:", fontWeight = FontWeight.Bold)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = mode == ExcelRestoreMode.IMPORT_NEW_ONLY,
                            onClick = { mode = ExcelRestoreMode.IMPORT_NEW_ONLY }
                        )
                        Text("ሓዱሽ ዳታ ጥራይ ኣእቱ (ዘሎ ከይተሰረዘ)")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = mode == ExcelRestoreMode.SELECTED_SHEETS,
                            onClick = { mode = ExcelRestoreMode.SELECTED_SHEETS }
                        )
                        Text("ዝተመረፁ ገፃት (Worksheets) ምለስ")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = mode == ExcelRestoreMode.REPLACE_ALL,
                            onClick = { mode = ExcelRestoreMode.REPLACE_ALL }
                        )
                        Text("ኩሉ ዳታ ብሙሉኡ ተክእ (Safety Backup ይፍጠር)")
                    }

                    if (mode == ExcelRestoreMode.SELECTED_SHEETS) {
                        EqubExcelManager.DATA_RESTORE_SHEETS.forEach { sheet ->
                            val available = sheet in preview.availableSheets
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    enabled = available,
                                    checked = sheet in selectedSheets,
                                    onCheckedChange = { checked ->
                                        selectedSheets = if (checked) selectedSheets + sheet else selectedSheets - sheet
                                    }
                                )
                                Text(sheet)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (preview.isValid) {
                Button(
                    onClick = { onConfirm(mode, selectedSheets) },
                    modifier = Modifier.testTag("confirm_excel_restore_button")
                ) {
                    Text("ኣረጋግፅ እሞ ምለስ")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}

@Composable
private fun DatabaseRestoreConfirmDialog(
    preview: DatabaseBackupPreview,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ምርግጋፅ ምሉእ ዳታቤዝ Restore", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!preview.isValid) {
                    Text(
                        text = preview.errorMessageTigrinya ?: "ዘይትኽክል ባካፕ ፋይል",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text("ጥዕና SQLite ባካፕ ተረጋጊፁ እዩ። ቅድሚ ምምላስ ህልው ዳታኹም ብውሽጣዊ Safety Backup ይዕቀብ እዩ።")
                    KeyValueRow("Groups / Members", "${preview.groupCount} / ${preview.memberCount}")
                    KeyValueRow("Tickets / Payments", "${preview.ticketCount} / ${preview.paymentCount}")
                    KeyValueRow("Winners / Rounds", "${preview.winnerCount} / ${preview.roundCount}")
                }
            }
        },
        confirmButton = {
            if (preview.isValid) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("ዳታቤዝ ምለስ")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ይትረፍ") }
        }
    )
}
