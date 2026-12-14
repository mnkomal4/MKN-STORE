package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Product
import com.example.util.BarcodeQrGenerator
import com.example.util.MediaStorageHelper
import com.example.util.formatQty

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductEditorDialog(
    initial: Product,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial.name) }
    var primaryBarcode by remember { mutableStateOf(initial.primaryBarcode) }
    var extraBarcodes by remember {
        mutableStateOf(
            initial.barcodes.filter { it != initial.primaryBarcode }.joinToString(", ")
        )
    }
    var category by remember { mutableStateOf(initial.category) }
    var purchasePrice by remember { mutableStateOf(if (initial.purchasePrice > 0) formatQty(initial.purchasePrice) else "") }
    var sellingPrice by remember { mutableStateOf(if (initial.sellingPrice > 0) formatQty(initial.sellingPrice) else "") }
    var taxPercent by remember { mutableStateOf(formatQty(initial.taxPercent)) }
    var stockQty by remember { mutableStateOf(formatQty(initial.stockQty)) }
    var minAlert by remember { mutableStateOf(formatQty(initial.minStockAlert)) }
    var unit by remember { mutableStateOf(initial.unit) }
    var supplierName by remember { mutableStateOf(initial.supplierName) }
    var imageUri by remember { mutableStateOf(initial.imageUri) }
    var enabled by remember { mutableStateOf(initial.enabled) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            MediaStorageHelper.persistPickedImage(context, uri, "prod")?.let { imageUri = it }
        }
    }

    val previewBarcode = remember(primaryBarcode) {
        if (primaryBarcode.isNotBlank()) BarcodeQrGenerator.generateCode128Bitmap(primaryBarcode.trim(), 480, 120)
        else null
    }
    val previewQr = remember(primaryBarcode) {
        if (primaryBarcode.isNotBlank()) BarcodeQrGenerator.generateQrBitmap(primaryBarcode.trim(), 220)
        else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Product & Barcode" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = primaryBarcode,
                        onValueChange = {
                            primaryBarcode = it
                            validationError = null
                        },
                        label = { Text("Primary Barcode / QR *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_barcode_input")
                    )
                    OutlinedButton(onClick = {
                        primaryBarcode = "890MKN${(100000..999999).random()}"
                        validationError = null
                    }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Generate Barcode", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gen")
                    }
                }

                if (previewBarcode != null || previewQr != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        previewBarcode?.let {
                            Image(bitmap = it.asImageBitmap(), contentDescription = "Generated Code-128 Barcode", modifier = Modifier.height(50.dp).weight(1f))
                        }
                        previewQr?.let {
                            Image(bitmap = it.asImageBitmap(), contentDescription = "Generated Product QR", modifier = Modifier.size(56.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = extraBarcodes,
                    onValueChange = { extraBarcodes = it },
                    label = { Text("Additional Barcodes (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text("Purchase ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it },
                        label = { Text("Selling ₹ *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_price_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockQty,
                        onValueChange = { stockQty = it },
                        label = { Text("Stock Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minAlert,
                        onValueChange = { minAlert = it },
                        label = { Text("Min Alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxPercent,
                        onValueChange = { taxPercent = it },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Text("Unit of Measurement", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("pcs", "packets", "kg", "grams", "litres").forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                    }
                }

                OutlinedTextField(
                    value = supplierName,
                    onValueChange = { supplierName = it },
                    label = { Text("Supplier Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (imageUri.isBlank()) "Upload Product Image" else "Change Image")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Active", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }

                validationError?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val extras = extraBarcodes.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    val allCodes = (listOf(primaryBarcode.trim()) + extras).filter { it.isNotBlank() }.distinct()
                    if (name.isBlank()) {
                        validationError = "Please enter a product name."
                    } else if (allCodes.isEmpty()) {
                        validationError = "Please enter or generate a barcode."
                    } else {
                        onSave(
                            initial.copy(
                                name = name.trim(),
                                primaryBarcode = allCodes.first(),
                                barcodes = allCodes,
                                category = category.ifBlank { "Groceries" },
                                purchasePrice = purchasePrice.toDoubleOrNull() ?: 0.0,
                                sellingPrice = sellingPrice.toDoubleOrNull() ?: 0.0,
                                taxPercent = taxPercent.toDoubleOrNull() ?: 0.0,
                                stockQty = stockQty.toDoubleOrNull() ?: 0.0,
                                minStockAlert = minAlert.toDoubleOrNull() ?: 5.0,
                                unit = unit,
                                supplierName = supplierName.trim(),
                                imageUri = imageUri,
                                enabled = enabled
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text("Save Product")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
