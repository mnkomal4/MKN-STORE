package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.Bill
import com.example.model.PaymentStatus
import com.example.model.Shop
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import androidx.compose.ui.platform.testTag
import com.example.util.FilesAppStorageHelper
import com.example.util.NeedsDocumentPickerException
import com.example.util.ReceiptPdfExporter
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.formatQty

@Composable
fun ReceiptScreen(
    shop: Shop,
    bill: Bill,
    isOnline: Boolean,
    onVerifyPendingPayment: (Boolean, String) -> Unit,
    onToast: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showVerifyDialog by remember { mutableStateOf(false) }
    var utrInput by remember { mutableStateOf(bill.upiTransactionRef) }
    var savedLocationBanner by remember { mutableStateOf<String?>(null) }

    val savePdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { pickedUri ->
        if (pickedUri != null) {
            FilesAppStorageHelper.writeToPickedDocumentUri(
                context = context,
                targetUri = pickedUri,
                displayLocation = "Selected Files folder / ${bill.invoiceNumber}.pdf"
            ) { out ->
                ReceiptPdfExporter.writeBillPdfToStream(shop, bill, out)
            }.onSuccess { saved ->
                savedLocationBanner = saved.displayLocation
                onToast("Invoice saved to Files app")
            }.onFailure { err ->
                onToast(err.message ?: "Failed to save PDF")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Digital Receipt",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Store Header with MKN Logo
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val logoModifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(2.dp, GoldAccent, CircleShape)
                        if (shop.logoUri.isNotBlank()) {
                            AsyncImage(
                                model = shop.logoUri,
                                contentDescription = "Store Logo",
                                modifier = logoModifier,
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_mkn_logo),
                                contentDescription = "MKN PROVISION STORE Logo",
                                modifier = logoModifier,
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = shop.name.ifBlank { "MKN PROVISION STORE" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (shop.address.isNotBlank()) {
                            Text(
                                text = shop.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (shop.gstNumber.isNotBlank()) {
                            Text(
                                text = "GSTIN: ${shop.gstNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    // Invoice Metadata
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Invoice #", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(bill.invoiceNumber, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Date & Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatDateTime(bill.createdAtMillis), style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cashier: ${bill.cashierName}", style = MaterialTheme.typography.bodySmall)
                        val isPaid = bill.paymentStatus == PaymentStatus.PAID.name
                        Surface(
                            color = if (isPaid) SuccessContainer else WarningContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${bill.paymentMethod} • ${PaymentStatus.fromRaw(bill.paymentStatus).label}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isPaid) SuccessGreen else WarningAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (bill.customerName.isNotBlank() || bill.customerPhone.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Customer: ${bill.customerName} ${bill.customerPhone}".trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    // Items Header
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Item", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1.8f))
                        Text("Qty", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                        Text("Rate", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                        Text("Total", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    bill.items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.8f))
                            Text(
                                "${formatQty(item.quantity)} ${item.unit}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(0.9f),
                                textAlign = TextAlign.End
                            )
                            Text(
                                formatCurrency(item.unitPrice),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(0.9f),
                                textAlign = TextAlign.End
                            )
                            Text(
                                formatCurrency(item.lineTotal),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.End
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    ReceiptSummaryRow("Subtotal", formatCurrency(bill.subtotal))
                    if (bill.taxAmount > 0) {
                        ReceiptSummaryRow("Applicable Tax (GST)", formatCurrency(bill.taxAmount))
                    }
                    if (bill.discountAmount > 0) {
                        ReceiptSummaryRow("Discount", "-${formatCurrency(bill.discountAmount)}")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("FINAL AMOUNT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            formatCurrency(bill.finalTotal),
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                    }

                    if (bill.paymentMethod.equals("Cash", ignoreCase = true) && bill.cashReceived > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        ReceiptSummaryRow("Cash Received", formatCurrency(bill.cashReceived))
                        ReceiptSummaryRow("Change Returned", formatCurrency(bill.changeDue))
                    }
                    if (bill.upiTransactionRef.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        ReceiptSummaryRow("UPI Ref", bill.upiTransactionRef)
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = shop.invoiceFooter.ifBlank { "Thank you for shopping at MKN PROVISION STORE!" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (bill.paymentStatus == PaymentStatus.PENDING_VERIFICATION.name) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { showVerifyDialog = true },
                    enabled = isOnline,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber)
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isOnline) "Verify Pending UPI Payment"
                        else "Go Online to Verify UPI Payment"
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Save to Files / Print / Share PDF / WhatsApp Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        ReceiptPdfExporter.saveBillPdfToFilesApp(context, shop, bill)
                            .onSuccess { saved ->
                                savedLocationBanner = saved.displayLocation
                                onToast("Saved to Files: ${saved.displayLocation}")
                            }
                            .onFailure { err ->
                                if (err is NeedsDocumentPickerException) {
                                    savePdfPicker.launch(err.suggestedFileName)
                                } else {
                                    onToast(err.message ?: "Failed to save PDF")
                                }
                            }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_receipt_files_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save to Files")
                }
                OutlinedButton(
                    onClick = { ReceiptPdfExporter.printBill(context, shop, bill) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Print")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { ReceiptPdfExporter.shareBillPdf(context, shop, bill) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF")
                }
                Button(
                    onClick = { ReceiptPdfExporter.shareViaWhatsApp(context, shop, bill) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }

            savedLocationBanner?.let { location ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = SuccessContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Saved in Files app: $location",
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start New Bill")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showVerifyDialog) {
        AlertDialog(
            onDismissRequest = { showVerifyDialog = false },
            title = { Text("Verify UPI Payment") },
            text = {
                Column {
                    Text("Confirm payment of ${formatCurrency(bill.finalTotal)} for ${bill.invoiceNumber}.")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = utrInput,
                        onValueChange = { utrInput = it },
                        label = { Text("UPI Transaction / UTR Reference") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onVerifyPendingPayment(true, utrInput)
                    showVerifyDialog = false
                }) {
                    Text("Mark Paid")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onVerifyPendingPayment(false, utrInput)
                    showVerifyDialog = false
                }) {
                    Text("Mark Failed", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@Composable
private fun ReceiptSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall)
    }
}
