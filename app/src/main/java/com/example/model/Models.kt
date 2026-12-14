package com.example.model

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PENDING_VERIFICATION("Pending Verification"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PAID
    }
}

enum class StockMovementType(val label: String) {
    PURCHASE("Purchase"),
    SALE("Sale"),
    ADJUSTMENT("Adjustment"),
    RETURN("Return");

    companion object {
        fun fromRaw(raw: String?): StockMovementType =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
    }
}

data class Shop(
    val id: String = "shop_mkn_provision",
    val name: String = "MKN PROVISION STORE",
    val tagline: String = "Smart Grocery & Daily Provisions",
    val address: String = "Main Bazaar Road, Provision Market",
    val phone: String = "+91 98765 43210",
    val gstNumber: String = "",
    val upiId: String = "mknstore@upi",
    val upiPayeeName: String = "MKN PROVISION STORE",
    val upiQrImageUri: String = "",
    val logoUri: String = "",
    val gstPercent: Double = 0.0,
    val defaultDiscountPercent: Double = 0.0,
    val invoicePrefix: String = "MKN",
    val invoiceFooter: String = "Thank you for shopping at MKN PROVISION STORE!",
    val enabledPaymentMethods: List<String> = listOf("Cash", "UPI", "UPI QR", "Card"),
    val cashierName: String = "Store Counter",
    val active: Boolean = true
)

data class Product(
    val id: String = "",
    val shopId: String = "",
    val name: String = "",
    val primaryBarcode: String = "",
    val barcodes: List<String> = emptyList(),
    val category: String = "Groceries",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val taxPercent: Double = 0.0,
    val stockQty: Double = 0.0,
    val minStockAlert: Double = 5.0,
    val unit: String = "pcs",
    val supplierName: String = "",
    val supplierPhone: String = "",
    val expiryDateMillis: Long? = null,
    val imageUri: String = "",
    val enabled: Boolean = true
)

val Product.isLowStock: Boolean get() = stockQty > 0.0 && stockQty <= minStockAlert
val Product.isOutOfStock: Boolean get() = stockQty <= 0.0
val Product.supportsDecimalQty: Boolean
    get() = unit.lowercase() in setOf("kg", "grams", "g", "litres", "l", "ml")

data class BillLineItem(
    val productId: String = "",
    val name: String = "",
    val barcode: String = "",
    val unit: String = "pcs",
    val quantity: Double = 1.0,
    val purchasePrice: Double = 0.0,
    val unitPrice: Double = 0.0,
    val taxPercent: Double = 0.0,
    val lineTotal: Double = 0.0
)

data class CartItem(
    val product: Product,
    val quantity: Double = 1.0
) {
    val lineSubtotal: Double get() = product.sellingPrice * quantity
    val lineTax: Double get() = lineSubtotal * (product.taxPercent / 100.0)
    val lineProfit: Double get() = (product.sellingPrice - product.purchasePrice) * quantity
}

data class BillingTotals(
    val subtotal: Double = 0.0,
    val productTaxTotal: Double = 0.0,
    val shopGstTotal: Double = 0.0,
    val totalTax: Double = 0.0,
    val discountAmount: Double = 0.0,
    val finalTotal: Double = 0.0,
    val estimatedProfit: Double = 0.0,
    val itemCount: Int = 0
)

data class Bill(
    val id: String = "",
    val shopId: String = "",
    val cashierName: String = "Store Counter",
    val invoiceNumber: String = "",
    val items: List<BillLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val taxAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val finalTotal: Double = 0.0,
    val estimatedProfit: Double = 0.0,
    val paymentMethod: String = "Cash",
    val paymentStatus: String = PaymentStatus.PAID.name,
    val upiTransactionRef: String = "",
    val cashReceived: Double = 0.0,
    val changeDue: Double = 0.0,
    val customerName: String = "",
    val customerPhone: String = "",
    val syncedFromOffline: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class StockMovement(
    val id: String = "",
    val shopId: String = "",
    val productId: String = "",
    val productName: String = "",
    val movementType: String = StockMovementType.ADJUSTMENT.name,
    val deltaQty: Double = 0.0,
    val previousQty: Double = 0.0,
    val newQty: Double = 0.0,
    val costPerUnit: Double = 0.0,
    val supplierName: String = "",
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class ProductSalesStat(
    val productId: String,
    val productName: String,
    val totalQtySold: Double,
    val totalRevenue: Double
)

data class StoreAnalytics(
    val todaySales: Double = 0.0,
    val todayBills: Int = 0,
    val weeklySales: Double = 0.0,
    val monthlyRevenue: Double = 0.0,
    val totalRevenue: Double = 0.0,
    val totalBills: Int = 0,
    val averageBillValue: Double = 0.0,
    val cashSales: Double = 0.0,
    val upiSales: Double = 0.0,
    val otherSales: Double = 0.0,
    val estimatedGrossProfit: Double = 0.0,
    val pendingVerificationCount: Int = 0,
    val bestSellingProducts: List<ProductSalesStat> = emptyList(),
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
