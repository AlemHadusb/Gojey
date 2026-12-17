package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DashboardSummary
import com.example.ui.components.CollectionProgressBar
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.GojeyCard
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.GojeyNavTab
import com.example.util.CurrencyFormatter

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    onNavigateTab: (GojeyNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(EmeraldDeep)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.gojey_hero_banner_1797472698844),
                    contentDescription = "ጎጀይ ዕቁብ",
                    contentScale = ContentScale.Crop,
                    alpha = 0.42f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    EmeraldDeep.copy(alpha = 0.90f),
                                    EmeraldPrimary.copy(alpha = 0.72f)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_gojey_official_logo),
                                contentDescription = "ጎጀይ ዕቁብ",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("dashboard_official_logo")
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ጎጀይ ዕቁብ",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ናይ ሕዚ ዙር: ${summary.currentRoundSummary}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GoldBright
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OfflinePin,
                                    contentDescription = "Offline",
                                    tint = GoldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "100% Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "ጠቕላላ ዝተኣከበ ገንዘብ",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = CurrencyFormatter.formatEtb(summary.totalCollectedMinor),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CollectionProgressBar(
                        collected = summary.totalCollectedMinor,
                        expected = summary.totalExpectedMinor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ዝፅበ: ${CurrencyFormatter.formatEtb(summary.totalExpectedMinor)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "ቀሪ ዕዳ: ${CurrencyFormatter.formatEtb(summary.totalOutstandingMinor)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldBright,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Button(
                        onClick = { onNavigateTab(GojeyNavTab.PAYMENTS) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ክፍሊት መዝግብ")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { onNavigateTab(GojeyNavTab.DRAW) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ዕጫ ኣውፅእ")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { onNavigateTab(GojeyNavTab.MEMBERS) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ዓሚል ወስኽ")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { onNavigateTab(GojeyNavTab.DATA_MANAGEMENT) },
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Excel ባካፕ")
                    }
                }
            }
        }

        // Metrics Grid (2 columns)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    title = "ጠቕላላ ጉሩፓት",
                    value = "${summary.activeGroups}",
                    subtitle = "ምስ Archived: ${summary.totalGroups}",
                    icon = Icons.Default.Groups,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "ጠቕላላ ዓማዊል",
                    value = "${summary.totalMembers}",
                    subtitle = "ነጥፍቲ ዓማዊል",
                    icon = Icons.Default.People,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    title = "ጠቕላላ ትኬታት",
                    value = "${summary.totalTickets}",
                    subtitle = "ነጥፍቲ ብፅሒታት",
                    icon = Icons.Default.ConfirmationNumber,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "ናይ ሕዚ ዙር",
                    value = summary.currentRoundSummary,
                    subtitle = "ንኹሎም ጉሩፓት",
                    icon = Icons.Default.Replay,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    title = "ዝተኣከበ (ዙር)",
                    value = CurrencyFormatter.formatEtb(summary.totalCollectedMinor),
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "ዘይተኣከበ (ዕዳ)",
                    value = CurrencyFormatter.formatEtb(summary.totalOutstandingMinor),
                    icon = Icons.Default.PendingActions,
                    accentColor = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Payments
        item {
            SectionHeader(
                title = "ናይ ቀረባ ክፍሊታት",
                actionLabel = "ኩሉ ርአ",
                onActionClick = { onNavigateTab(GojeyNavTab.PAYMENTS) }
            )
        }
        if (summary.recentPayments.isEmpty()) {
            item {
                EmptyStateBanner(
                    title = "ክሳብ ሕዚ ዝተመዝገበ ክፍሊት የለን",
                    description = "ካብ ገፅ 'ክፍሊት' ክፍሊታት ዓማዊል ይመዝግቡ።",
                    icon = Icons.Default.Payments
                )
            }
        } else {
            items(summary.recentPayments, key = { "pay_${it.payment.id}" }) { item ->
                GojeyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.memberName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${item.groupName} • ${item.ticketNumber} • ዙር ${item.payment.roundNumber}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${item.payment.paymentMethod} • ${CurrencyFormatter.formatDate(item.payment.paymentDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = CurrencyFormatter.formatEtb(item.payment.amountMinor),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Recent Winners
        item {
            SectionHeader(
                title = "ናይ ቀረባ ዕድለኛታት",
                actionLabel = "ታሪኽ ርአ",
                onActionClick = { onNavigateTab(GojeyNavTab.HISTORY) }
            )
        }
        if (summary.recentWinners.isEmpty()) {
            item {
                EmptyStateBanner(
                    title = "ክሳብ ሕዚ ዕድለኛ ኣይወፀን",
                    description = "ካብ ገፅ 'ዕጫ' ዕድለኛ ናይቲ ዙር ኣውፅኡ።",
                    icon = Icons.Default.EmojiEvents
                )
            }
        } else {
            items(summary.recentWinners, key = { "win_${it.winner.id}" }) { item ->
                GojeyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "ዕድለኛ",
                                tint = GoldBright,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = item.memberName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.groupName} • ${item.ticketNumber} • ዙር ${item.winner.roundNumber}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyFormatter.formatEtb(item.winner.prizeAmountMinor),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPill(
                                text = if (item.winner.payoutStatus == "PAID") "ተኸፊሉ" else "ዝፅበ",
                                containerColor = if (item.winner.payoutStatus == "PAID") {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (item.winner.payoutStatus == "PAID") {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
