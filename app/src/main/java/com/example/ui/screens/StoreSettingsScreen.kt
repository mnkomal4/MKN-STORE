package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.Shop
import com.example.ui.theme.GoldAccent
import com.example.util.BarcodeQrGenerator
import com.example.util.FilesAppStorageHelper
import com.example.util.MediaStorageHelper
import com.example.util.NeedsDocumentPickerException
import com.example.util.buildUpiPaymentUri
import com.example.util.formatQty
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoreSettingsScreen(
    shop: Shop,
    onSaveSettings: (Shop) -> Unit,
    onExportBackupJson: ((Result<String>) -> Unit) -> Unit = {},
    onRestoreBackupJson: (String) -> Unit = {},
    onToast: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var name by remember(shop.id) { mutableStateOf(shop.name) }
    var tagline by remember(shop.id) { mutableStateOf(shop.tagline) }
    var address by remember(shop.id) { mutableStateOf(shop.address) }
    var phone by remember(shop.id) { mutableStateOf(shop.phone) }
    var gstNumber by remember(shop.id) { mutableStateOf(shop.gstNumber) }
    var cashierName by remember(shop.id) { mutableStateOf(shop.cashierName) }
    var upiId by remember(shop.id) { mutableStateOf(shop.upiId) }
    var upiPayeeName by remember(shop.id) { mutableStateOf(shop.upiPayeeName) }
    var upiQrImageUri by remember(shop.id) { mutableStateOf(shop.upiQrImageUri) }
    var logoUri by remember(shop.id) { mutableStateOf(shop.logoUri) }
    var gstPercent by remember(shop.id) { mutableStateOf(formatQty(shop.gstPercent)) }
    var defaultDiscount by remember(shop.id) { mutableStateOf(formatQty(shop.defaultDiscountPercent)) }
    var invoicePrefix by remember(shop.id) { mutableStateOf(shop.invoicePrefix) }
    var invoiceFooter by remember(shop.id) { mutableStateOf(shop.invoiceFooter) }
    var enabledMethods by remember(shop.id) { mutableStateOf(shop.enabledPaymentMethods) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            MediaStorageHelper.persistPickedImage(context, uri, "logo")?.let { logoUri = it }
        }
    }
    val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            MediaStorageHelper.persistPickedImage(context, uri, "upi_qr")?.let { saved ->
                upiQrImageUri = saved
            }
        }
    }

    var activeFolderLabel by remember { mutableStateOf(FilesAppStorageHelper.getActiveStorageDescription(context)) }
    var hasCustomFolder by remember { mutableStateOf(FilesAppStorageHelper.hasAuthorizedFolder(context)) }
    var lastSavedBackupPath by remember { mutableStateOf<String?>(null) }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }

    val folderTreePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            val label = FilesAppStorageHelper.saveAuthorizedFolder(context, treeUri)
            activeFolderLabel = label
            hasCustomFolder = true
            onToast("Files app folder authorized: $label")
        }
    }

    val backupCreatePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { docUri ->
        val json = pendingBackupJson
        pendingBackupJson = null
        if (docUri != null && json != null) {
            FilesAppStorageHelper.writeToPickedDocumentUri(
                context = context,
                targetUri = docUri,
                displayLocation = "Selected Files folder"
            ) { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }.onSuccess { saved ->
                lastSavedBackupPath = saved.displayLocation
                onToast("Backup saved to Files app")
            }.onFailure { err ->
                onToast(err.message ?: "Failed to save backup")
            }
        }
    }

    val backupRestorePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { docUri ->
        if (docUri != null) {
            try {
                val text = context.contentResolver.openInputStream(docUri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    onRestoreBackupJson(text)
                } else {
                    onToast("Selected backup file is empty")
                }
            } catch (e: Exception) {
                onToast("Could not read backup file: ${e.message}")
            }
        }
    }

    val generatedPreviewQr = remember(upiId, upiPayeeName) {
        BarcodeQrGenerator.generateQrBitmap(
            buildUpiPaymentUri(upiId, upiPayeeName, 100.0, "SAMPLE"),
            260
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Store Settings & Payment QR", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }

            // Store Branding & Logo
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Store Identity & Logo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (logoUri.isNotBlank()) {
                            AsyncImage(
                                model = logoUri,
                                contentDescription = "Store Logo",
                                modifier = Modifier.size(64.dp).clip(CircleShape).border(2.dp, GoldAccent, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                        OutlinedButton(
                            onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload Store Logo")
                        }
                        if (logoUri.isNotBlank()) {
                            TextButton(onClick = { logoUri = "" }) { Text("Reset") }
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Shop Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = gstNumber, onValueChange = { gstNumber = it }, label = { Text("GSTIN") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = cashierName, onValueChange = { cashierName = it }, label = { Text("Cashier / Counter Name") }, modifier = Modifier.fillMaxWidth())
                }
            }

            // UPI ID & User Payment QR Upload
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("UPI & Payment QR Upload", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("Store UPI ID") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = upiPayeeName, onValueChange = { upiPayeeName = it }, label = { Text("UPI Payee Name") }, modifier = Modifier.fillMaxWidth())

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (upiQrImageUri.isNotBlank()) {
                            AsyncImage(
                                model = upiQrImageUri,
                                contentDescription = "Uploaded Payment QR Code",
                                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, GoldAccent, RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit
                            )
                        } else if (generatedPreviewQr != null) {
                            Image(
                                bitmap = generatedPreviewQr.asImageBitmap(),
                                contentDescription = "Generated UPI QR Preview",
                                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp))
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.testTag("settings_upload_qr_button")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (upiQrImageUri.isBlank()) "Upload Payment QR" else "Change Payment QR")
                            }
                            if (upiQrImageUri.isNotBlank()) {
                                TextButton(onClick = { upiQrImageUri = "" }) { Text("Use Auto UPI QR") }
                            }
                        }
                    }
                }
            }

            // Tax, Discounts, Invoice & Payment Methods
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tax, Discounts & Invoice Format", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = gstPercent,
                            onValueChange = { gstPercent = it },
                            label = { Text("Store GST %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = defaultDiscount,
                            onValueChange = { defaultDiscount = it },
                            label = { Text("Default Disc %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = invoicePrefix, onValueChange = { invoicePrefix = it }, label = { Text("Invoice Prefix") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = invoiceFooter, onValueChange = { invoiceFooter = it }, label = { Text("Receipt Footer Note") }, modifier = Modifier.fillMaxWidth())

                    Text("Enabled Payment Methods", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Cash", "UPI", "UPI QR", "Card", "Khata / Credit").forEach { method ->
                            val selected = method in enabledMethods
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) enabledMethods - method else enabledMethods + method
                                    if (updated.isNotEmpty()) enabledMethods = updated
                                },
                                label = { Text(method) }
                            )
                        }
                    }
                }
            }

            // Data Storage & Files App Backup
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Data Storage & Files App Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Live inventory, bills and uploaded QR images are stored securely in Android app storage (no broad Files permission popup needed at install).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Files App Save Folder",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeFolderLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Saved PDF receipts, CSV reports & JSON backups appear here in your phone's Files app.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { folderTreePicker.launch(null) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("choose_files_folder_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasCustomFolder) "Change Files Folder" else "Allow Folder in Files")
                        }
                        if (hasCustomFolder) {
                            TextButton(onClick = {
                                FilesAppStorageHelper.clearAuthorizedFolder(context)
                                hasCustomFolder = false
                                activeFolderLabel = FilesAppStorageHelper.getActiveStorageDescription(context)
                                onToast("Switched back to $activeFolderLabel")
                            }) {
                                Text("Default")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onExportBackupJson { res ->
                                    res.onSuccess { json ->
                                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                        val fileName = "${shop.invoicePrefix.ifBlank { "MKN" }}_Backup_$stamp.json"
                                        FilesAppStorageHelper.saveFileToVisibleStorage(
                                            context = context,
                                            fileName = fileName,
                                            mimeType = "application/json"
                                        ) { out ->
                                            out.write(json.toByteArray(Charsets.UTF_8))
                                        }.onSuccess { saved ->
                                            lastSavedBackupPath = saved.displayLocation
                                            onToast("Backup saved: ${saved.displayLocation}")
                                        }.onFailure { err ->
                                            if (err is NeedsDocumentPickerException) {
                                                pendingBackupJson = json
                                                backupCreatePicker.launch(err.suggestedFileName)
                                            } else {
                                                onToast(err.message ?: "Backup failed")
                                            }
                                        }
                                    }.onFailure { err ->
                                        onToast(err.message ?: "Backup failed")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_backup_files_button")
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Backup")
                        }

                        OutlinedButton(
                            onClick = { backupRestorePicker.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restore_backup_files_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }

                    lastSavedBackupPath?.let { path ->
                        Text(
                            text = "Last backup saved to: $path",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onSaveSettings(
                        shop.copy(
                            name = name.trim().ifBlank { "MKN PROVISION STORE" },
                            tagline = tagline.trim(),
                            address = address.trim(),
                            phone = phone.trim(),
                            gstNumber = gstNumber.trim(),
                            cashierName = cashierName.trim().ifBlank { "Store Counter" },
                            upiId = upiId.trim(),
                            upiPayeeName = upiPayeeName.trim(),
                            upiQrImageUri = upiQrImageUri,
                            logoUri = logoUri,
                            gstPercent = gstPercent.toDoubleOrNull() ?: 0.0,
                            defaultDiscountPercent = defaultDiscount.toDoubleOrNull() ?: 0.0,
                            invoicePrefix = invoicePrefix.trim().ifBlank { "MKN" },
                            invoiceFooter = invoiceFooter.trim(),
                            enabledPaymentMethods = enabledMethods
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_settings_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save Store Settings", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
