package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.BillingTotals
import com.example.model.Shop
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.util.BarcodeQrGenerator
import com.example.util.MediaStorageHelper
import com.example.util.buildUpiPaymentUri
import com.example.util.formatCurrency
import com.example.util.formatQty

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentScreen(
    shop: Shop?,
    totals: BillingTotals,
    isOnline: Boolean,
    isProcessing: Boolean,
    initialCustomerName: String,
    initialCustomerPhone: String,
    onCustomerChange: (String, String) -> Unit,
    onUploadPaymentQr: (String) -> Unit,
    onCompleteSale: (
        paymentMethod: String,
        cashReceived: Double,
        upiRef: String,
        upiVerified: Boolean
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val methods = shop?.enabledPaymentMethods?.ifEmpty { listOf("Cash", "UPI", "UPI QR") }
        ?: listOf("Cash", "UPI", "UPI QR")
    var selectedMethod by remember(methods) { mutableStateOf(methods.first()) }
    var cashReceivedText by remember(totals.finalTotal) { mutableStateOf(formatQty(totals.finalTotal)) }
    var upiRef by remember { mutableStateOf("") }
    var upiVerifiedChecked by remember { mutableStateOf(false) }
    var customerName by remember { mutableStateOf(initialCustomerName) }
    var customerPhone by remember { mutableStateOf(initialCustomerPhone) }
    var localUploadedQrUri by remember(shop?.upiQrImageUri) { mutableStateOf(shop?.upiQrImageUri.orEmpty()) }

    val qrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            MediaStorageHelper.persistPickedImage(context, uri, "upi_qr")?.let { savedUri ->
                localUploadedQrUri = savedUri
                onUploadPaymentQr(savedUri)
            }
        }
    }

    val cashReceived = cashReceivedText.toDoubleOrNull() ?: 0.0
    val changeDue = (cashReceived - totals.finalTotal).coerceAtLeast(0.0)
    val isCash = selectedMethod.equals("Cash", ignoreCase = true)
    val isUpi = selectedMethod.contains("UPI", ignoreCase = true)

    val upiUri = remember(shop?.upiId, shop?.upiPayeeName, totals.finalTotal) {
        buildUpiPaymentUri(
            upiId = shop?.upiId ?: "mknstore@upi",
            payeeName = shop?.upiPayeeName ?: (shop?.name ?: "MKN PROVISION STORE"),
            amount = totals.finalTotal,
            invoiceNumber = "BILL"
        )
    }
    val dynamicQrBitmap = remember(upiUri) { BarcodeQrGenerator.generateQrBitmap(upiUri, 520) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Cart")
                }
                Text(
                    text = "Collect Payment",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bill Amount Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldPrimary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "PAYABLE AMOUNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primaryContainer
                        )
                        Text(
                            text = formatCurrency(totals.finalTotal),
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${totals.itemCount} Item(s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Payment Method Selection
            Text("Select Payment Method", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                methods.forEach { method ->
                    FilterChip(
                        selected = selectedMethod == method,
                        onClick = {
                            selectedMethod = method
                            upiVerifiedChecked = false
                        },
                        label = { Text(method) },
                        leadingIcon = {
                            Icon(
                                imageVector = when {
                                    method.equals("Cash", true) -> Icons.Default.CurrencyRupee
                                    method.contains("QR", true) -> Icons.Default.QrCode2
                                    else -> Icons.Default.AccountBalanceWallet
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Cash Calculator Section
            if (isCash) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Cash Received", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = cashReceivedText,
                            onValueChange = { cashReceivedText = it },
                            label = { Text("Amount Tendered (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cash_received_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val quickAmounts = listOf(totals.finalTotal, 100.0, 200.0, 500.0, 2000.0).distinct()
                            quickAmounts.forEach { amt ->
                                OutlinedButton(onClick = { cashReceivedText = formatQty(amt) }) {
                                    Text(if (amt == totals.finalTotal) "Exact" else formatCurrency(amt))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = if (cashReceived >= totals.finalTotal - 0.01) SuccessContainer else MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (cashReceived >= totals.finalTotal - 0.01) "Balance / Change Due" else "Shortfall",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (cashReceived >= totals.finalTotal - 0.01) {
                                        formatCurrency(changeDue)
                                    } else {
                                        formatCurrency(totals.finalTotal - cashReceived)
                                    },
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (cashReceived >= totals.finalTotal - 0.01) SuccessGreen else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // UPI / UPI QR Section with Explicit Verification Rule
            if (isUpi) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Scan to Pay Exact Bill Amount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "UPI ID: ${shop?.upiId ?: "mknstore@upi"}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        if (localUploadedQrUri.isNotBlank()) {
                            AsyncImage(
                                model = localUploadedQrUri,
                                contentDescription = "Uploaded Payment QR Code",
                                modifier = Modifier
                                    .size(220.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(2.dp, GoldAccent, RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Your Uploaded Payment QR • Pay ${formatCurrency(totals.finalTotal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.testTag("upload_payment_qr_button")
                                ) {
                                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Change QR")
                                }
                                OutlinedButton(onClick = {
                                    localUploadedQrUri = ""
                                    onUploadPaymentQr("")
                                }) {
                                    Text("Remove QR")
                                }
                            }
                        } else {
                            if (dynamicQrBitmap != null) {
                                Image(
                                    bitmap = dynamicQrBitmap.asImageBitmap(),
                                    contentDescription = "UPI Payment QR for ${formatCurrency(totals.finalTotal)}",
                                    modifier = Modifier
                                        .size(200.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(2.dp, GoldAccent, RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .padding(8.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Auto UPI QR locked to ${formatCurrency(totals.finalTotal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("upload_payment_qr_button")
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload Your Payment QR Code")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (!isOnline) {
                            Surface(
                                color = WarningContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = WarningAmber)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Offline mode: UPI payments cannot be verified offline and will be saved as Pending Verification until internet returns.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = upiRef,
                                onValueChange = { upiRef = it },
                                label = { Text("UPI Transaction / UTR Ref (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = upiVerifiedChecked,
                                    onCheckedChange = { upiVerifiedChecked = it }
                                )
                                Text(
                                    text = "I confirm UPI payment of ${formatCurrency(totals.finalTotal)} is verified & credited.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Optional Customer Info
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Customer Details (Optional for Receipt)", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = {
                                customerName = it
                                onCustomerChange(it, customerPhone)
                            },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = {
                                customerPhone = it
                                onCustomerChange(customerName, it)
                            },
                            label = { Text("Phone / WhatsApp") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    onCompleteSale(
                        selectedMethod,
                        if (isCash) cashReceived else 0.0,
                        upiRef,
                        upiVerifiedChecked
                    )
                },
                enabled = !isProcessing && (!isCash || cashReceived >= totals.finalTotal - 0.01),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_payment_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isUpi && (!isOnline || !upiVerifiedChecked) -> "Save Pending UPI Bill"
                            else -> "Confirm & Generate Digital Receipt"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
