package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Bill
import com.example.model.PaymentStatus
import com.example.model.Shop
import com.example.model.StoreAnalytics
import com.example.ui.components.MetricPillCard
import com.example.ui.theme.GoldRich
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.testTag
import com.example.util.FilesAppStorageHelper
import com.example.util.NeedsDocumentPickerException
import com.example.util.ReceiptPdfExporter
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.formatQty
import java.util.Calendar

@Composable
fun AnalyticsScreen(
    shop: Shop?,
    bills: List<Bill>,
    analytics: StoreAnalytics,
    onOpenBillReceipt: (Bill) -> Unit,
    onToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var dateRange by remember { mutableStateOf("All Time") }

    val filteredBills = remember(bills, dateRange) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        val cutoff = when (dateRange) {
            "Today" -> todayStart
            "7 Days" -> todayStart - 6L * 24 * 60 * 60 * 1000
            "30 Days" -> todayStart - 29L * 24 * 60 * 60 * 1000
            else -> 0L
        }
        bills.filter { it.createdAtMillis >= cutoff }
    }

    val saveCsvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = ReceiptPdfExporter.buildSalesCsvText(filteredBills)
            FilesAppStorageHelper.writeToPickedDocumentUri(
                context = context,
                targetUri = uri,
                displayLocation = "Selected Files folder"
            ) { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
            }.onSuccess {
                onToast("Sales CSV saved to Files app")
            }.onFailure { err ->
                onToast(err.message ?: "Failed to save CSV")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Sales Overview") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Bills & Reprints (${filteredBills.size})") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Store Performance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (shop != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = {
                                        ReceiptPdfExporter.saveSalesCsvToFilesApp(context, shop, filteredBills)
                                            .onSuccess { saved -> onToast("Saved to Files: ${saved.displayLocation}") }
                                            .onFailure { err ->
                                                if (err is NeedsDocumentPickerException) {
                                                    saveCsvPicker.launch(err.suggestedFileName)
                                                } else {
                                                    onToast(err.message ?: "Export failed")
                                                }
                                            }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("export_sales_files_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save CSV")
                                }
                                IconButton(
                                    onClick = { ReceiptPdfExporter.shareSalesCsv(context, shop, filteredBills) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share Sales CSV")
                                }
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricPillCard(
                            title = "Today's Sales",
                            value = formatCurrency(analytics.todaySales),
                            subtitle = "${analytics.todayBills} bill(s)",
                            icon = Icons.Default.TrendingUp,
                            accentColor = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillCard(
                            title = "Monthly Revenue",
                            value = formatCurrency(analytics.monthlyRevenue),
                            subtitle = "Weekly: ${formatCurrency(analytics.weeklySales)}",
                            icon = Icons.Default.AttachMoney,
                            accentColor = GoldRich,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricPillCard(
                            title = "Total Bills",
                            value = analytics.totalBills.toString(),
                            subtitle = "Avg: ${formatCurrency(analytics.averageBillValue)}",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPillCard(
                            title = "Est. Gross Profit",
                            value = formatCurrency(analytics.estimatedGrossProfit),
                            subtitle = "${analytics.lowStockCount} low stock",
                            icon = Icons.Default.Leaderboard,
                            accentColor = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Payment Breakdown
                item {
                    val totalPay = (analytics.cashSales + analytics.upiSales + analytics.otherSales).coerceAtLeast(1.0)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Payment Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            PaymentProgressRow("Cash Sales", analytics.cashSales, (analytics.cashSales / totalPay).toFloat())
                            PaymentProgressRow("UPI / QR Sales", analytics.upiSales, (analytics.upiSales / totalPay).toFloat())
                            if (analytics.otherSales > 0.0) {
                                PaymentProgressRow("Card / Other", analytics.otherSales, (analytics.otherSales / totalPay).toFloat())
                            }
                            if (analytics.pendingVerificationCount > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "${analytics.pendingVerificationCount} UPI transaction(s) pending verification",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarningAmber
                                    )
                                }
                            }
                        }
                    }
                }

                // Best-Selling Products
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Best-Selling Products", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (analytics.bestSellingProducts.isEmpty()) {
                                Text(
                                    "Complete bills to see top-selling products.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                analytics.bestSellingProducts.forEachIndexed { idx, stat ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${idx + 1}. ${stat.productName}", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${formatQty(stat.totalQtySold)} sold • ${formatCurrency(stat.totalRevenue)}",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(listOf("All Time", "Today", "7 Days", "30 Days")) { range ->
                        FilterChip(
                            selected = dateRange == range,
                            onClick = { dateRange = range },
                            label = { Text(range) }
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredBills, key = { it.id }) { bill ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBillReceipt(bill) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bill.invoiceNumber, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${formatDateTime(bill.createdAtMillis)} • ${bill.cashierName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${bill.paymentMethod} • ${PaymentStatus.fromRaw(bill.paymentStatus).label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (bill.paymentStatus == PaymentStatus.PAID.name) SuccessGreen else WarningAmber
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCurrency(bill.finalTotal),
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text("Tap to Reprint", style = MaterialTheme.typography.labelSmall, color = GoldRich)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentProgressRow(label: String, amount: Double, progress: Float) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(formatCurrency(amount), fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )
    }
}
