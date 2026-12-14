package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Discount
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.Bill
import com.example.model.BillingTotals
import com.example.model.CartItem
import com.example.model.Product
import com.example.model.StoreAnalytics
import com.example.model.isLowStock
import com.example.model.isOutOfStock
import com.example.ui.components.CartLineItemCard
import com.example.ui.components.MetricPillCard
import com.example.ui.components.RemoveCartItemConfirmationDialog
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldRich
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.formatQty
import com.example.viewmodel.DiscountType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingDashboardScreen(
    products: List<Product>,
    cartItems: List<CartItem>,
    totals: BillingTotals,
    analytics: StoreAnalytics,
    recentBills: List<Bill>,
    discountType: DiscountType,
    discountInput: Double,
    pendingRemovalProduct: Product?,
    onOpenScanner: () -> Unit,
    onAddProductToCart: (Product) -> Unit,
    onIncrementQty: (String) -> Unit,
    onDecrementQty: (String) -> Unit,
    onSetDirectQty: (String, Double) -> Unit,
    onRemoveCartItem: (String) -> Unit,
    onConfirmPendingRemoval: () -> Unit,
    onDismissPendingRemoval: () -> Unit,
    onClearCart: () -> Unit,
    onUpdateDiscount: (DiscountType, Double) -> Unit,
    onOpenManualAddProduct: () -> Unit,
    onProceedToPayment: () -> Unit,
    onOpenReceipt: (Bill) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showRecentBillsSheet by remember { mutableStateOf(false) }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            p.enabled &&
                (selectedCategory == "All" || p.category == selectedCategory) &&
                (searchQuery.isBlank() ||
                    p.name.contains(searchQuery, ignoreCase = true) ||
                    p.primaryBarcode.contains(searchQuery, ignoreCase = true) ||
                    p.barcodes.any { it.contains(searchQuery, ignoreCase = true) })
        }
    }

    pendingRemovalProduct?.let { product ->
        RemoveCartItemConfirmationDialog(
            productName = product.name,
            onConfirmRemove = onConfirmPendingRemoval,
            onDismiss = onDismissPendingRemoval
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 820.dp

        if (isWideScreen) {
            // Responsive Tablet / Desktop Split Counter Layout
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Pane: Scan, Search, Daily Sales & Product Grid
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                ) {
                    BillingTopActionRow(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onOpenScanner = onOpenScanner,
                        onOpenManualAdd = onOpenManualAddProduct,
                        onOpenRecentBills = { showRecentBillsSheet = true }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DailySummaryStrip(analytics = analytics, recentCount = recentBills.size) {
                        showRecentBillsSheet = true
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    CategoryFilterRow(categories, selectedCategory) { selectedCategory = it }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { product ->
                            ProductCatalogPickCard(
                                product = product,
                                inCartQty = cartItems.firstOrNull { it.product.id == product.id }?.quantity ?: 0.0,
                                onAdd = { onAddProductToCart(product) }
                            )
                        }
                    }
                }

                // Right Pane: Current Bill Cart, Quantity Controls & Checkout
                Surface(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    ) {
                        CurrentBillHeader(
                            itemCount = totals.itemCount,
                            onClearCart = onClearCart,
                            onOpenDiscount = { showDiscountDialog = true }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (cartItems.isEmpty()) {
                            EmptyCartPlaceholder(
                                modifier = Modifier.weight(1f),
                                onOpenScanner = onOpenScanner
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(cartItems, key = { it.product.id }) { item ->
                                    CartLineItemCard(
                                        item = item,
                                        onIncrement = { onIncrementQty(item.product.id) },
                                        onDecrement = { onDecrementQty(item.product.id) },
                                        onDirectQuantityChange = { qty -> onSetDirectQty(item.product.id, qty) },
                                        onRemove = { onRemoveCartItem(item.product.id) }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        BillTotalsCheckoutCard(
                            totals = totals,
                            hasItems = cartItems.isNotEmpty(),
                            onOpenDiscount = { showDiscountDialog = true },
                            onProceedToPayment = onProceedToPayment
                        )
                    }
                }
            }
        } else {
            // Mobile-First Vertical POS Layout
            Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        BillingTopActionRow(
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            onOpenScanner = onOpenScanner,
                            onOpenManualAdd = onOpenManualAddProduct,
                            onOpenRecentBills = { showRecentBillsSheet = true }
                        )
                    }

                    item {
                        DailySummaryStrip(analytics = analytics, recentCount = recentBills.size) {
                            showRecentBillsSheet = true
                        }
                    }

                    // Active Cart Section (Always prominent with + / - controls whenever items are selected)
                    if (cartItems.isNotEmpty()) {
                        item {
                            CurrentBillHeader(
                                itemCount = totals.itemCount,
                                onClearCart = onClearCart,
                                onOpenDiscount = { showDiscountDialog = true }
                            )
                        }
                        items(cartItems, key = { "cart_${it.product.id}" }) { item ->
                            CartLineItemCard(
                                item = item,
                                onIncrement = { onIncrementQty(item.product.id) },
                                onDecrement = { onDecrementQty(item.product.id) },
                                onDirectQuantityChange = { qty -> onSetDirectQty(item.product.id, qty) },
                                onRemove = { onRemoveCartItem(item.product.id) }
                            )
                        }
                    }

                    item {
                        Column {
                            Text(
                                text = "Quick Product Catalog",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            CategoryFilterRow(categories, selectedCategory) { selectedCategory = it }
                        }
                    }

                    if (filteredProducts.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No matching products found",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(onClick = onOpenManualAddProduct) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Product Manually")
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredProducts, key = { "prod_${it.id}" }) { product ->
                            ProductCatalogPickCard(
                                product = product,
                                inCartQty = cartItems.firstOrNull { it.product.id == product.id }?.quantity ?: 0.0,
                                onAdd = { onAddProductToCart(product) }
                            )
                        }
                    }
                }

                // Sticky Bottom Checkout Bar
                AnimatedVisibility(visible = cartItems.isNotEmpty()) {
                    BillTotalsCheckoutCard(
                        totals = totals,
                        hasItems = true,
                        onOpenDiscount = { showDiscountDialog = true },
                        onProceedToPayment = onProceedToPayment,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (showDiscountDialog) {
        var selectedType by remember(discountType) { mutableStateOf(discountType) }
        var valueText by remember(discountInput) {
            mutableStateOf(if (discountInput > 0) formatQty(discountInput) else "")
        }
        AlertDialog(
            onDismissRequest = { showDiscountDialog = false },
            title = { Text("Apply Bill Discount") },
            text = {
                Column {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedType == DiscountType.FLAT,
                            onClick = { selectedType = DiscountType.FLAT },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Flat (₹)") }
                        SegmentedButton(
                            selected = selectedType == DiscountType.PERCENT,
                            onClick = { selectedType = DiscountType.PERCENT },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("Percent (%)") }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = {
                            Text(if (selectedType == DiscountType.FLAT) "Discount Amount (₹)" else "Discount Percentage (%)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateDiscount(selectedType, valueText.toDoubleOrNull() ?: 0.0)
                    showDiscountDialog = false
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onUpdateDiscount(DiscountType.FLAT, 0.0)
                    showDiscountDialog = false
                }) {
                    Text("Clear")
                }
            }
        )
    }

    if (showRecentBillsSheet) {
        ModalBottomSheet(onDismissRequest = { showRecentBillsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Recent Transactions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (recentBills.isEmpty()) {
                    Text(
                        text = "No completed bills yet. Scan or add products to create your first bill!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(recentBills.take(25), key = { it.id }) { bill ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showRecentBillsSheet = false
                                        onOpenReceipt(bill)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bill.invoiceNumber,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${formatDateTime(bill.createdAtMillis)} • ${bill.paymentMethod} (${bill.paymentStatus})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatCurrency(bill.finalTotal),
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun BillingTopActionRow(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenManualAdd: () -> Unit,
    onOpenRecentBills: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search product name or barcode…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("product_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenScanner,
                modifier = Modifier
                    .weight(1.3f)
                    .height(50.dp)
                    .testTag("scan_product_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan Product", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onOpenManualAdd,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("manual_add_product_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Item", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = onOpenRecentBills,
                modifier = Modifier.height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = "Recent Bills")
            }
        }
    }
}

@Composable
private fun DailySummaryStrip(
    analytics: StoreAnalytics,
    recentCount: Int,
    onRecentClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetricPillCard(
            title = "Today's Sales",
            value = formatCurrency(analytics.todaySales),
            subtitle = "${analytics.todayBills} bill(s) today",
            icon = Icons.Default.TrendingUp,
            accentColor = SuccessGreen,
            modifier = Modifier.weight(1f)
        )
        MetricPillCard(
            title = "Total Bills",
            value = recentCount.toString(),
            subtitle = if (analytics.lowStockCount > 0) "${analytics.lowStockCount} low stock" else "Tap for history",
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            accentColor = if (analytics.lowStockCount > 0) WarningAmber else GoldRich,
            modifier = Modifier
                .weight(1f)
                .clickable { onRecentClick() }
        )
    }
}

@Composable
private fun CategoryFilterRow(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(categories) { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(category) }
            )
        }
    }
}

@Composable
private fun CurrentBillHeader(
    itemCount: Int,
    onClearCart: () -> Unit,
    onOpenDiscount: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Current Bill ($itemCount)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onOpenDiscount) {
                Icon(Icons.Default.Discount, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Discount")
            }
            if (itemCount > 0) {
                TextButton(onClick = onClearCart) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ProductCatalogPickCard(
    product: Product,
    inCartQty: Double,
    onAdd: () -> Unit
) {
    Surface(
        onClick = onAdd,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("catalog_product_${product.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (product.imageUri.isNotBlank()) {
                AsyncImage(
                    model = product.imageUri,
                    contentDescription = product.name,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ShoppingBag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.category} • ${product.primaryBarcode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${formatCurrency(product.sellingPrice)} / ${product.unit}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            product.isOutOfStock -> "OUT OF STOCK"
                            product.isLowStock -> "Low: ${formatQty(product.stockQty)}"
                            else -> "Stock: ${formatQty(product.stockQty)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            product.isOutOfStock -> MaterialTheme.colorScheme.error
                            product.isLowStock -> WarningAmber
                            else -> SuccessGreen
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                color = if (product.isOutOfStock) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (inCartQty > 0.0) {
                        Text(
                            text = formatQty(inCartQty),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AddShoppingCart,
                            contentDescription = "Add ${product.name}",
                            tint = if (product.isOutOfStock) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BillTotalsCheckoutCard(
    totals: BillingTotals,
    hasItems: Boolean,
    onOpenDiscount: () -> Unit,
    onProceedToPayment: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primaryContainer)
                Text(
                    formatCurrency(totals.subtotal),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            if (totals.totalTax > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tax / GST", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primaryContainer)
                    Text(
                        formatCurrency(totals.totalTax),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDiscount() },
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (totals.discountAmount > 0) "Discount (Tap to edit)" else "Discount (Tap to add)",
                    style = MaterialTheme.typography.bodySmall,
                    color = GoldAccent
                )
                Text(
                    "-${formatCurrency(totals.discountAmount)}",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = GoldAccent
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "FINAL TOTAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primaryContainer
                    )
                    Text(
                        text = formatCurrency(totals.finalTotal),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldAccent
                    )
                }

                Button(
                    onClick = onProceedToPayment,
                    enabled = hasItems,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldAccent,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("proceed_to_payment_button")
                ) {
                    Icon(Icons.Default.Payment, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Pay Now", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EmptyCartPlaceholder(
    modifier: Modifier = Modifier,
    onOpenScanner: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.QrCodeScanner,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            modifier = Modifier.size(54.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Ready for Billing",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Scan a barcode or tap any product to start building the customer's bill.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(onClick = onOpenScanner) {
            Text("Open Smart Scanner")
        }
    }
}
