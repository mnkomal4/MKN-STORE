package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.StoreRepository
import com.example.model.Bill
import com.example.model.BillLineItem
import com.example.model.BillingTotals
import com.example.model.CartItem
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.ProductSalesStat
import com.example.model.Shop
import com.example.model.StockMovement
import com.example.model.StockMovementType
import com.example.model.StoreAnalytics
import com.example.model.UiState
import com.example.model.isLowStock
import com.example.model.isOutOfStock
import com.example.util.formatCurrency
import com.example.util.formatQty
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class DiscountType { FLAT, PERCENT }

sealed interface ScanOutcome {
    data class Added(val product: Product, val newCartQty: Double) : ScanOutcome
    data class OutOfStock(val product: Product, val message: String) : ScanOutcome
    data class Unregistered(val barcode: String) : ScanOutcome
}

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModel(
    private val repository: StoreRepository
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = repository.isOnline

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _discountType = MutableStateFlow(DiscountType.FLAT)
    val discountType: StateFlow<DiscountType> = _discountType.asStateFlow()

    private val _discountInput = MutableStateFlow(0.0)
    val discountInput: StateFlow<Double> = _discountInput.asStateFlow()

    private val _customerName = MutableStateFlow("")
    val customerName: StateFlow<String> = _customerName.asStateFlow()

    private val _customerPhone = MutableStateFlow("")
    val customerPhone: StateFlow<String> = _customerPhone.asStateFlow()

    private val _pendingRemovalProduct = MutableStateFlow<Product?>(null)
    val pendingRemovalProduct: StateFlow<Product?> = _pendingRemovalProduct.asStateFlow()

    private val _activeReceiptBill = MutableStateFlow<Bill?>(null)
    val activeReceiptBill: StateFlow<Bill?> = _activeReceiptBill.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private var lastScannedBarcode: String = ""
    private var lastScanTimestamp: Long = 0L

    val shopsState: StateFlow<UiState<List<Shop>>> = repository.observeShops()
        .map<List<Shop>, UiState<List<Shop>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeShop: StateFlow<Shop?> = shopsState
        .map { state -> (state as? UiState.Success)?.data?.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val products: StateFlow<List<Product>> = activeShop
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { shopId ->
            if (shopId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProducts(shopId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bills: StateFlow<List<Bill>> = activeShop
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { shopId ->
            if (shopId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeBills(shopId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val stockMovements: StateFlow<List<StockMovement>> = activeShop
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { shopId ->
            if (shopId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeStockMovements(shopId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val billingTotals: StateFlow<BillingTotals> = combine(
        _cartItems,
        _discountType,
        _discountInput,
        activeShop
    ) { items, discType, discVal, shop ->
        val subtotal = items.sumOf { it.lineSubtotal }
        val productTax = items.sumOf { it.lineTax }
        val shopGstPercent = shop?.gstPercent ?: 0.0
        val shopGst = if (shopGstPercent > 0.0) subtotal * (shopGstPercent / 100.0) else 0.0
        val totalTax = productTax + shopGst
        val rawDiscount = when (discType) {
            DiscountType.FLAT -> discVal
            DiscountType.PERCENT -> (subtotal * (discVal.coerceIn(0.0, 100.0) / 100.0))
        }
        val effectiveDiscount = rawDiscount.coerceIn(0.0, subtotal + totalTax)
        val finalTotal = (subtotal + totalTax - effectiveDiscount).coerceAtLeast(0.0)
        val grossProfit = items.sumOf { it.lineProfit } - effectiveDiscount
        BillingTotals(
            subtotal = subtotal,
            productTaxTotal = productTax,
            shopGstTotal = shopGst,
            totalTax = totalTax,
            discountAmount = effectiveDiscount,
            finalTotal = finalTotal,
            estimatedProfit = grossProfit,
            itemCount = items.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BillingTotals())

    val analytics: StateFlow<StoreAnalytics> = combine(bills, products) { allBills, allProducts ->
        computeAnalytics(allBills, allProducts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StoreAnalytics())

    init {
        viewModelScope.launch {
            repository.bootstrapInitialStoreIfEmpty()
        }
        viewModelScope.launch {
            products.collect { latestProducts ->
                val map = latestProducts.associateBy { it.id }
                _cartItems.value = _cartItems.value.mapNotNull { cartItem ->
                    val fresh = map[cartItem.product.id] ?: return@mapNotNull cartItem
                    if (!fresh.enabled) null else cartItem.copy(product = fresh)
                }
            }
        }
    }

    // --- SMART BARCODE SCANNING ---
    fun handleScannedBarcode(rawBarcode: String, enforceDebounce: Boolean = true): ScanOutcome {
        val code = rawBarcode.trim()
        val now = System.currentTimeMillis()
        if (enforceDebounce && code == lastScannedBarcode && (now - lastScanTimestamp) < 1600L) {
            val existingProduct = findProductByBarcode(code)
            if (existingProduct != null) {
                val qty = _cartItems.value.firstOrNull { it.product.id == existingProduct.id }?.quantity ?: 1.0
                return ScanOutcome.Added(existingProduct, qty)
            }
        }
        lastScannedBarcode = code
        lastScanTimestamp = now

        val matched = findProductByBarcode(code)
        if (matched == null) {
            emitToast("Unregistered barcode: $code")
            return ScanOutcome.Unregistered(code)
        }
        if (!matched.enabled) {
            emitToast("${matched.name} is currently disabled")
            return ScanOutcome.OutOfStock(matched, "Product currently disabled")
        }
        if (matched.isOutOfStock) {
            emitToast("${matched.name} is out of stock!")
            return ScanOutcome.OutOfStock(matched, "Out of stock (0 ${matched.unit} left)")
        }

        val currentInCart = _cartItems.value.firstOrNull { it.product.id == matched.id }?.quantity ?: 0.0
        val step = if (currentInCart == 0.0 && matched.stockQty < 1.0) matched.stockQty else 1.0
        val targetQty = currentInCart + step
        if (targetQty > matched.stockQty + 0.0001) {
            val msg = "Insufficient stock for ${matched.name}: only ${formatQty(matched.stockQty)} ${matched.unit} available"
            emitToast(msg)
            return ScanOutcome.OutOfStock(matched, msg)
        }
        addOrUpdateCartQty(matched, targetQty)
        return ScanOutcome.Added(matched, targetQty)
    }

    fun findProductByBarcode(code: String): Product? {
        val clean = code.trim()
        return products.value.firstOrNull { p ->
            p.primaryBarcode.equals(clean, ignoreCase = true) ||
                p.barcodes.any { it.equals(clean, ignoreCase = true) }
        }
    }

    // --- PRODUCT QUANTITY INCREASE & DECREASE SYSTEM ---
    fun addProductToCart(product: Product) {
        if (!product.enabled) {
            emitToast("${product.name} is currently disabled")
            return
        }
        if (product.isOutOfStock) {
            emitToast("${product.name} is out of stock")
            return
        }
        val existing = _cartItems.value.firstOrNull { it.product.id == product.id }
        val targetQty = if (existing == null) {
            if (product.stockQty < 1.0) product.stockQty else 1.0
        } else {
            existing.quantity + 1.0
        }
        if (targetQty > product.stockQty + 0.0001) {
            emitToast("Insufficient stock: only ${formatQty(product.stockQty)} ${product.unit} available")
            return
        }
        addOrUpdateCartQty(product, targetQty)
    }

    fun incrementCartQuantity(productId: String) {
        val item = _cartItems.value.firstOrNull { it.product.id == productId } ?: return
        val nextQty = item.quantity + 1.0
        if (nextQty > item.product.stockQty + 0.0001) {
            emitToast("Insufficient stock: max ${formatQty(item.product.stockQty)} ${item.product.unit} available")
            return
        }
        addOrUpdateCartQty(item.product, nextQty)
    }

    fun decrementCartQuantity(productId: String) {
        val item = _cartItems.value.firstOrNull { it.product.id == productId } ?: return
        if (item.quantity <= 1.0) {
            _pendingRemovalProduct.value = item.product
        } else {
            val nextQty = (item.quantity - 1.0).coerceAtLeast(0.0)
            if (nextQty <= 0.0) {
                _pendingRemovalProduct.value = item.product
            } else {
                addOrUpdateCartQty(item.product, nextQty)
            }
        }
    }

    fun setDirectCartQuantity(productId: String, requestedQty: Double) {
        val item = _cartItems.value.firstOrNull { it.product.id == productId } ?: return
        if (requestedQty <= 0.0) {
            _pendingRemovalProduct.value = item.product
            return
        }
        if (requestedQty > item.product.stockQty + 0.0001) {
            emitToast("Only ${formatQty(item.product.stockQty)} ${item.product.unit} in stock")
            return
        }
        addOrUpdateCartQty(item.product, requestedQty)
    }

    fun confirmRemovePendingProduct() {
        val target = _pendingRemovalProduct.value ?: return
        removeCartItem(target.id)
        _pendingRemovalProduct.value = null
    }

    fun dismissRemoveConfirmation() {
        _pendingRemovalProduct.value = null
    }

    fun removeCartItem(productId: String) {
        _cartItems.value = _cartItems.value.filterNot { it.product.id == productId }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _discountInput.value = 0.0
        _customerName.value = ""
        _customerPhone.value = ""
    }

    private fun addOrUpdateCartQty(product: Product, newQty: Double) {
        val rounded = kotlin.math.round(newQty * 100.0) / 100.0
        val current = _cartItems.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            current[idx] = current[idx].copy(product = product, quantity = rounded)
        } else {
            current.add(0, CartItem(product = product, quantity = rounded))
        }
        _cartItems.value = current
    }

    fun updateDiscount(type: DiscountType, amount: Double) {
        _discountType.value = type
        _discountInput.value = amount.coerceAtLeast(0.0)
    }

    fun updateCustomerDetails(name: String, phone: String) {
        _customerName.value = name
        _customerPhone.value = phone
    }

    // --- CHECKOUT & PAYMENT ---
    fun completeSale(
        paymentMethod: String,
        cashReceived: Double,
        upiTransactionRef: String,
        upiManuallyVerified: Boolean,
        onBillCreated: (Bill) -> Unit
    ) {
        val shop = activeShop.value ?: run {
            emitToast("Store not ready yet")
            return
        }
        val items = _cartItems.value
        if (items.isEmpty()) {
            emitToast("Cart is empty")
            return
        }
        val totals = billingTotals.value
        val isUpi = paymentMethod.contains("UPI", ignoreCase = true)

        if (paymentMethod.equals("Cash", ignoreCase = true) && cashReceived < totals.finalTotal - 0.01) {
            emitToast("Cash received (${formatCurrency(cashReceived)}) is less than bill total (${formatCurrency(totals.finalTotal)})")
            return
        }

        val status = when {
            isUpi && (!isOnline.value || !upiManuallyVerified) -> PaymentStatus.PENDING_VERIFICATION.name
            else -> PaymentStatus.PAID.name
        }

        val changeDue = if (paymentMethod.equals("Cash", ignoreCase = true)) {
            (cashReceived - totals.finalTotal).coerceAtLeast(0.0)
        } else 0.0

        val invoiceNumber = generateInvoiceNumber(shop.invoicePrefix, bills.value.size + 1)
        val bill = Bill(
            shopId = shop.id,
            cashierName = shop.cashierName.ifBlank { "Store Counter" },
            invoiceNumber = invoiceNumber,
            items = items.map { cartItem ->
                BillLineItem(
                    productId = cartItem.product.id,
                    name = cartItem.product.name,
                    barcode = cartItem.product.primaryBarcode,
                    unit = cartItem.product.unit,
                    quantity = cartItem.quantity,
                    purchasePrice = cartItem.product.purchasePrice,
                    unitPrice = cartItem.product.sellingPrice,
                    taxPercent = cartItem.product.taxPercent,
                    lineTotal = cartItem.lineSubtotal
                )
            },
            subtotal = totals.subtotal,
            taxAmount = totals.totalTax,
            discountAmount = totals.discountAmount,
            finalTotal = totals.finalTotal,
            estimatedProfit = totals.estimatedProfit,
            paymentMethod = paymentMethod,
            paymentStatus = status,
            upiTransactionRef = upiTransactionRef.trim(),
            cashReceived = cashReceived,
            changeDue = changeDue,
            customerName = _customerName.value.trim(),
            customerPhone = _customerPhone.value.trim()
        )

        viewModelScope.launch {
            _isProcessing.value = true
            val res = repository.completeBill(shop, bill)
            _isProcessing.value = false
            res.onSuccess { savedBill ->
                _activeReceiptBill.value = savedBill
                clearCart()
                if (status == PaymentStatus.PENDING_VERIFICATION.name) {
                    emitToast("Bill saved with Pending Verification (UPI requires online confirmation)")
                } else {
                    emitToast("Invoice ${savedBill.invoiceNumber} completed!")
                }
                onBillCreated(savedBill)
            }.onFailure { err ->
                emitToast(err.message ?: "Failed to save bill")
            }
        }
    }

    fun openReceipt(bill: Bill) {
        _activeReceiptBill.value = bill
    }

    fun verifyUpiPayment(bill: Bill, confirmed: Boolean, ref: String) {
        if (confirmed && !isOnline.value) {
            emitToast("Internet connection required to verify UPI payment")
            return
        }
        viewModelScope.launch {
            val newStatus = if (confirmed) PaymentStatus.PAID.name else PaymentStatus.FAILED.name
            val res = repository.verifyPendingBillPayment(bill, newStatus, ref)
            res.onSuccess {
                _activeReceiptBill.value = bill.copy(paymentStatus = newStatus, upiTransactionRef = ref)
                emitToast(if (confirmed) "UPI Payment Verified!" else "Payment marked as Failed")
            }.onFailure { err ->
                emitToast(err.message ?: "Could not update payment status")
            }
        }
    }

    // --- ITEM, BARCODE & INVENTORY OPERATIONS ---
    fun saveProduct(product: Product, isNew: Boolean, onDone: () -> Unit = {}) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            _isProcessing.value = true
            val res = repository.saveProduct(shop, product)
            _isProcessing.value = false
            res.onSuccess {
                emitToast(if (isNew) "Added ${product.name}" else "Updated ${product.name}")
                onDone()
            }.onFailure { err ->
                emitToast(err.message ?: "Failed to save product")
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
                .onSuccess { emitToast("Deleted ${product.name}") }
                .onFailure { emitToast(it.message ?: "Failed to delete product") }
        }
    }

    fun adjustInventory(
        product: Product,
        deltaQty: Double,
        movementType: StockMovementType,
        costPerUnit: Double,
        supplierName: String,
        note: String
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.adjustStock(shop, product, deltaQty, movementType, costPerUnit, supplierName, note)
                .onSuccess { emitToast("Updated stock for ${product.name}") }
                .onFailure { emitToast(it.message ?: "Failed to update stock") }
        }
    }

    fun importCsvCatalog(csvText: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            _isProcessing.value = true
            val res = repository.importProductsFromCsv(shop, csvText)
            _isProcessing.value = false
            res.onSuccess { count -> emitToast("Imported $count product(s) to catalog") }
                .onFailure { err -> emitToast(err.message ?: "CSV import failed") }
        }
    }

    // --- STORE SETTINGS & PAYMENT QR ---
    fun updateShopSettings(updatedShop: Shop) {
        viewModelScope.launch {
            _isProcessing.value = true
            val res = repository.updateShopSettings(updatedShop)
            _isProcessing.value = false
            res.onSuccess { emitToast("Store settings saved") }
                .onFailure { emitToast(it.message ?: "Failed to update store settings") }
        }
    }

    fun updateShopPaymentQr(qrUri: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            _isProcessing.value = true
            val res = repository.updateShopSettings(shop.copy(upiQrImageUri = qrUri))
            _isProcessing.value = false
            res.onSuccess {
                emitToast(if (qrUri.isBlank()) "Switched to Dynamic UPI QR" else "Payment QR code uploaded!")
            }.onFailure { err ->
                emitToast(err.message ?: "Failed to save payment QR")
            }
        }
    }

    fun exportStoreBackupJson(onResult: (Result<String>) -> Unit) {
        val shop = activeShop.value ?: run {
            onResult(Result.failure(IllegalStateException("Store not ready yet")))
            return
        }
        viewModelScope.launch {
            _isProcessing.value = true
            val res = repository.exportStoreBackupJson(shop)
            _isProcessing.value = false
            onResult(res)
        }
    }

    fun restoreStoreBackupJson(jsonText: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            _isProcessing.value = true
            val res = repository.restoreStoreBackupJson(shop, jsonText)
            _isProcessing.value = false
            res.onSuccess { msg -> emitToast(msg) }
                .onFailure { err -> emitToast(err.message ?: "Failed to restore backup") }
        }
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    private fun generateInvoiceNumber(prefix: String, sequence: Int): String {
        val dateCode = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
        return "${prefix.ifBlank { "MKN" }}-$dateCode-${sequence.toString().padStart(4, '0')}"
    }

    private fun computeAnalytics(allBills: List<Bill>, allProducts: List<Product>): StoreAnalytics {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis
        val weekStart = todayStart - 6L * 24 * 60 * 60 * 1000
        val monthStart = todayStart - 29L * 24 * 60 * 60 * 1000

        val validBills = allBills.filter { it.paymentStatus != PaymentStatus.FAILED.name }
        val todayBillsList = validBills.filter { it.createdAtMillis >= todayStart }
        val weekBillsList = validBills.filter { it.createdAtMillis >= weekStart }
        val monthBillsList = validBills.filter { it.createdAtMillis >= monthStart }

        val cashSales = validBills.filter { it.paymentMethod.equals("Cash", ignoreCase = true) }.sumOf { it.finalTotal }
        val upiSales = validBills.filter { it.paymentMethod.contains("UPI", ignoreCase = true) }.sumOf { it.finalTotal }
        val otherSales = validBills.filter {
            !it.paymentMethod.equals("Cash", ignoreCase = true) && !it.paymentMethod.contains("UPI", ignoreCase = true)
        }.sumOf { it.finalTotal }

        val itemTotals = mutableMapOf<String, ProductSalesStat>()
        validBills.forEach { bill ->
            bill.items.forEach { line ->
                val cur = itemTotals[line.productId]
                itemTotals[line.productId] = if (cur == null) {
                    ProductSalesStat(line.productId, line.name, line.quantity, line.lineTotal)
                } else {
                    cur.copy(
                        totalQtySold = cur.totalQtySold + line.quantity,
                        totalRevenue = cur.totalRevenue + line.lineTotal
                    )
                }
            }
        }
        val totalRev = validBills.sumOf { it.finalTotal }
        return StoreAnalytics(
            todaySales = todayBillsList.sumOf { it.finalTotal },
            todayBills = todayBillsList.size,
            weeklySales = weekBillsList.sumOf { it.finalTotal },
            monthlyRevenue = monthBillsList.sumOf { it.finalTotal },
            totalRevenue = totalRev,
            totalBills = validBills.size,
            averageBillValue = if (validBills.isNotEmpty()) totalRev / validBills.size else 0.0,
            cashSales = cashSales,
            upiSales = upiSales,
            otherSales = otherSales,
            estimatedGrossProfit = validBills.sumOf { it.estimatedProfit },
            pendingVerificationCount = allBills.count { it.paymentStatus == PaymentStatus.PENDING_VERIFICATION.name },
            bestSellingProducts = itemTotals.values.sortedByDescending { it.totalRevenue }.take(6),
            lowStockCount = allProducts.count { it.isLowStock },
            outOfStockCount = allProducts.count { it.isOutOfStock }
        )
    }
}
