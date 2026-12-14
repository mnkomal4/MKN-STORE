package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.Product
import com.example.model.Shop
import com.example.model.StockMovement
import com.example.model.StockMovementType
import com.example.model.isLowStock
import com.example.model.isOutOfStock
import com.example.ui.components.ProductEditorDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.util.FilesAppStorageHelper
import com.example.util.NeedsDocumentPickerException
import com.example.util.ReceiptPdfExporter
import com.example.util.formatCurrency
import com.example.util.formatDateOnly
import com.example.util.formatDateTime
import com.example.util.formatQty

@Composable
fun InventoryScreen(
    shop: Shop?,
    products: List<Product>,
    movements: List<StockMovement>,
    prefillNewBarcode: String?,
    onConsumePrefillBarcode: () -> Unit,
    onSaveProduct: (Product, Boolean) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onImportCsv: (String) -> Unit,
    onToast: (String) -> Unit = {},
    onAdjustStock: (
        product: Product,
        deltaQty: Double,
        type: StockMovementType,
        costPerUnit: Double,
        supplierName: String,
        note: String
    ) -> Unit
) {
    val context = LocalContext.current
    val saveCatalogCsvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = ReceiptPdfExporter.buildProductsCsvText(products)
            FilesAppStorageHelper.writeToPickedDocumentUri(
                context = context,
                targetUri = uri,
                displayLocation = "Selected Files folder"
            ) { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
            }.onSuccess {
                onToast("Catalog CSV saved to Files app")
            }.onFailure { err ->
                onToast(err.message ?: "Failed to save CSV")
            }
        }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf("All") }
    var selectedProductForStock by remember { mutableStateOf<Product?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var pendingDeleteProduct by remember { mutableStateOf<Product?>(null) }
    var showCsvDialog by remember { mutableStateOf(false) }

    LaunchedEffect(prefillNewBarcode) {
        if (!prefillNewBarcode.isNullOrBlank()) {
            selectedTab = 0
            editingProduct = Product(
                primaryBarcode = prefillNewBarcode,
                barcodes = listOf(prefillNewBarcode),
                enabled = true
            )
            isCreatingNew = true
            onConsumePrefillBarcode()
        }
    }

    val lowCount = products.count { it.isLowStock }
    val outCount = products.count { it.isOutOfStock }

    val filteredProducts = remember(products, search, stockFilter) {
        val now = System.currentTimeMillis()
        val thirtyDays = 30L * 24 * 60 * 60 * 1000
        products.filter { p ->
            val matchesSearch = search.isBlank() ||
                p.name.contains(search, true) ||
                p.primaryBarcode.contains(search, true) ||
                p.barcodes.any { it.contains(search, true) } ||
                p.category.contains(search, true) ||
                p.supplierName.contains(search, true)
            val matchesFilter = when (stockFilter) {
                "Low Stock" -> p.isLowStock
                "Out of Stock" -> p.isOutOfStock
                "Expiring Soon" -> p.expiryDateMillis != null && p.expiryDateMillis <= now + thirtyDays
                else -> true
            }
            matchesSearch && matchesFilter
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Items & Stock (${products.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Movements (${movements.size})") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (lowCount > 0 || outCount > 0) {
                    item {
                        Surface(
                            color = WarningContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Inventory Alert: $outCount out-of-stock and $lowCount low-stock product(s) need restocking.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search item, barcode, category or supplier…") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    isCreatingNew = true
                                    editingProduct = Product(enabled = true, unit = "pcs", category = "Groceries")
                                },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("inventory_add_product_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Item")
                            }
                            OutlinedButton(
                                onClick = { showCsvDialog = true },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV")
                            }
                            if (shop != null) {
                                OutlinedButton(
                                    onClick = {
                                        ReceiptPdfExporter.saveProductsCsvToFilesApp(context, shop, products)
                                            .onSuccess { saved -> onToast("Saved to Files: ${saved.displayLocation}") }
                                            .onFailure { err ->
                                                if (err is NeedsDocumentPickerException) {
                                                    saveCatalogCsvPicker.launch(err.suggestedFileName)
                                                } else {
                                                    onToast(err.message ?: "Export failed")
                                                }
                                            }
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.FileDownload, contentDescription = "Save Catalog CSV to Files", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("All", "Low Stock", "Out of Stock", "Expiring Soon")) { filter ->
                            FilterChip(
                                selected = stockFilter == filter,
                                onClick = { stockFilter = filter },
                                label = { Text(filter) }
                            )
                        }
                    }
                }

                items(filteredProducts, key = { it.id }) { product ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (product.imageUri.isNotBlank()) {
                                    AsyncImage(
                                        model = product.imageUri,
                                        contentDescription = product.name,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Inventory,
                                                contentDescription = null,
                                                tint = when {
                                                    product.isOutOfStock -> MaterialTheme.colorScheme.error
                                                    product.isLowStock -> WarningAmber
                                                    else -> SuccessGreen
                                                },
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name + if (!product.enabled) " (Disabled)" else "",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Barcode: ${product.primaryBarcode} • ${formatCurrency(product.sellingPrice)} / ${product.unit}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Stock: ${formatQty(product.stockQty)} ${product.unit} (Min: ${formatQty(product.minStockAlert)})",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            product.isOutOfStock -> MaterialTheme.colorScheme.error
                                            product.isLowStock -> WarningAmber
                                            else -> SuccessGreen
                                        }
                                    )
                                    if (product.supplierName.isNotBlank()) {
                                        Text(
                                            text = "Supplier: ${product.supplierName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    product.expiryDateMillis?.let { exp ->
                                        Text(
                                            text = "Expiry: ${formatDateOnly(exp)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { selectedProductForStock = product },
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stock")
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        isCreatingNew = false
                                        editingProduct = product
                                    },
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ${product.name}", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                IconButton(
                                    onClick = { pendingDeleteProduct = product },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete ${product.name}", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (movements.isEmpty()) {
                    item {
                        Text(
                            text = "No stock movement history recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    items(movements, key = { it.id }) { mv ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mv.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${mv.movementType} • ${mv.note.ifBlank { mv.supplierName }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatDateTime(mv.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val sign = if (mv.deltaQty >= 0) "+" else ""
                                    Text(
                                        text = "$sign${formatQty(mv.deltaQty)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mv.deltaQty >= 0) SuccessGreen else MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "Bal: ${formatQty(mv.newQty)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingProduct?.let { product ->
        ProductEditorDialog(
            initial = product,
            isNew = isCreatingNew,
            onDismiss = { editingProduct = null },
            onSave = { updated ->
                onSaveProduct(updated, isCreatingNew)
                editingProduct = null
            }
        )
    }

    pendingDeleteProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProduct = null },
            title = { Text("Delete Item?") },
            text = { Text("Remove \"${prod.name}\" from your store catalog?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(prod)
                        pendingDeleteProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProduct = null }) { Text("Cancel") }
            }
        )
    }

    if (showCsvDialog) {
        var csvInput by remember {
            mutableStateOf("Organic Honey,8901001000991,Staples,240,180,20,pcs\nTurmeric Powder,8901001000992,Spices,65,45,35,packets")
        }
        AlertDialog(
            onDismissRequest = { showCsvDialog = false },
            title = { Text("Bulk Import Items (CSV)") },
            text = {
                Column {
                    Text(
                        "Format: Name,Barcode,Category,SellingPrice,PurchasePrice,Stock,Unit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = csvInput,
                        onValueChange = { csvInput = it },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onImportCsv(csvInput)
                    showCsvDialog = false
                }) { Text("Import All") }
            },
            dismissButton = {
                TextButton(onClick = { showCsvDialog = false }) { Text("Cancel") }
            }
        )
    }

    selectedProductForStock?.let { product ->
        var movementType by remember { mutableStateOf(StockMovementType.PURCHASE) }
        var qtyText by remember { mutableStateOf("10") }
        var costText by remember { mutableStateOf(formatQty(product.purchasePrice)) }
        var supplierText by remember { mutableStateOf(product.supplierName) }
        var noteText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { selectedProductForStock = null },
            title = { Text("Update Stock — ${product.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = movementType == StockMovementType.PURCHASE,
                            onClick = { movementType = StockMovementType.PURCHASE },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Purchase (+)") }
                        SegmentedButton(
                            selected = movementType == StockMovementType.ADJUSTMENT,
                            onClick = { movementType = StockMovementType.ADJUSTMENT },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("Reduce (−)") }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Quantity (${product.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (movementType == StockMovementType.PURCHASE) {
                        OutlinedTextField(
                            value = costText,
                            onValueChange = { costText = it },
                            label = { Text("Purchase Cost / ${product.unit} (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = supplierText,
                            onValueChange = { supplierText = it },
                            label = { Text("Supplier Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Note / Invoice Ref") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val rawQty = qtyText.toDoubleOrNull() ?: 0.0
                    if (rawQty > 0.0) {
                        val delta = if (movementType == StockMovementType.PURCHASE) rawQty else -rawQty
                        onAdjustStock(
                            product,
                            delta,
                            movementType,
                            costText.toDoubleOrNull() ?: product.purchasePrice,
                            supplierText,
                            noteText.ifBlank { movementType.label }
                        )
                    }
                    selectedProductForStock = null
                }) {
                    Text("Save Stock")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedProductForStock = null }) { Text("Cancel") }
            }
        )
    }
}
