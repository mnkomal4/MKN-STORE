package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.Bill
import com.example.model.BillLineItem
import com.example.model.Product
import com.example.model.Shop
import com.example.model.StockMovement
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "local_shops")
data class LocalShopEntity(
    @PrimaryKey val id: String,
    val name: String,
    val tagline: String,
    val address: String,
    val phone: String,
    val gstNumber: String,
    val upiId: String,
    val upiPayeeName: String,
    val upiQrImageUri: String,
    val logoUri: String,
    val gstPercent: Double,
    val defaultDiscountPercent: Double,
    val invoicePrefix: String,
    val invoiceFooter: String,
    val enabledPaymentMethodsCsv: String,
    val cashierName: String,
    val active: Boolean,
    val updatedAtMillis: Long
) {
    fun toDomain(): Shop = Shop(
        id = id,
        name = name,
        tagline = tagline,
        address = address,
        phone = phone,
        gstNumber = gstNumber,
        upiId = upiId,
        upiPayeeName = upiPayeeName,
        upiQrImageUri = upiQrImageUri,
        logoUri = logoUri,
        gstPercent = gstPercent,
        defaultDiscountPercent = defaultDiscountPercent,
        invoicePrefix = invoicePrefix,
        invoiceFooter = invoiceFooter,
        enabledPaymentMethods = enabledPaymentMethodsCsv.split("|").filter { it.isNotBlank() },
        cashierName = cashierName,
        active = active
    )

    companion object {
        fun fromDomain(shop: Shop): LocalShopEntity = LocalShopEntity(
            id = shop.id,
            name = shop.name,
            tagline = shop.tagline,
            address = shop.address,
            phone = shop.phone,
            gstNumber = shop.gstNumber,
            upiId = shop.upiId,
            upiPayeeName = shop.upiPayeeName,
            upiQrImageUri = shop.upiQrImageUri,
            logoUri = shop.logoUri,
            gstPercent = shop.gstPercent,
            defaultDiscountPercent = shop.defaultDiscountPercent,
            invoicePrefix = shop.invoicePrefix,
            invoiceFooter = shop.invoiceFooter,
            enabledPaymentMethodsCsv = shop.enabledPaymentMethods.joinToString("|"),
            cashierName = shop.cashierName,
            active = shop.active,
            updatedAtMillis = System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "local_products")
data class LocalProductEntity(
    @PrimaryKey val id: String,
    val shopId: String,
    val name: String,
    val primaryBarcode: String,
    val barcodesCsv: String,
    val category: String,
    val purchasePrice: Double,
    val sellingPrice: Double,
    val taxPercent: Double,
    val stockQty: Double,
    val minStockAlert: Double,
    val unit: String,
    val supplierName: String,
    val supplierPhone: String,
    val expiryDateMillis: Long?,
    val imageUri: String,
    val enabled: Boolean,
    val updatedAtMillis: Long
) {
    fun toDomain(): Product = Product(
        id = id,
        shopId = shopId,
        name = name,
        primaryBarcode = primaryBarcode,
        barcodes = barcodesCsv.split("|").filter { it.isNotBlank() },
        category = category,
        purchasePrice = purchasePrice,
        sellingPrice = sellingPrice,
        taxPercent = taxPercent,
        stockQty = stockQty,
        minStockAlert = minStockAlert,
        unit = unit,
        supplierName = supplierName,
        supplierPhone = supplierPhone,
        expiryDateMillis = expiryDateMillis,
        imageUri = imageUri,
        enabled = enabled
    )

    companion object {
        fun fromDomain(product: Product): LocalProductEntity = LocalProductEntity(
            id = product.id,
            shopId = product.shopId,
            name = product.name,
            primaryBarcode = product.primaryBarcode,
            barcodesCsv = product.barcodes.joinToString("|"),
            category = product.category,
            purchasePrice = product.purchasePrice,
            sellingPrice = product.sellingPrice,
            taxPercent = product.taxPercent,
            stockQty = product.stockQty,
            minStockAlert = product.minStockAlert,
            unit = product.unit,
            supplierName = product.supplierName,
            supplierPhone = product.supplierPhone,
            expiryDateMillis = product.expiryDateMillis,
            imageUri = product.imageUri,
            enabled = product.enabled,
            updatedAtMillis = System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "local_bills")
data class LocalBillEntity(
    @PrimaryKey val id: String,
    val shopId: String,
    val cashierName: String,
    val invoiceNumber: String,
    val itemsJson: String,
    val subtotal: Double,
    val taxAmount: Double,
    val discountAmount: Double,
    val finalTotal: Double,
    val estimatedProfit: Double,
    val paymentMethod: String,
    val paymentStatus: String,
    val upiTransactionRef: String,
    val cashReceived: Double,
    val changeDue: Double,
    val customerName: String,
    val customerPhone: String,
    val createdAtMillis: Long
) {
    fun toDomain(): Bill {
        val parsedItems = mutableListOf<BillLineItem>()
        try {
            val arr = JSONArray(itemsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                parsedItems.add(
                    BillLineItem(
                        productId = obj.optString("productId"),
                        name = obj.optString("name"),
                        barcode = obj.optString("barcode"),
                        unit = obj.optString("unit", "pcs"),
                        quantity = obj.optDouble("quantity", 1.0),
                        purchasePrice = obj.optDouble("purchasePrice", 0.0),
                        unitPrice = obj.optDouble("unitPrice", 0.0),
                        taxPercent = obj.optDouble("taxPercent", 0.0),
                        lineTotal = obj.optDouble("lineTotal", 0.0)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return Bill(
            id = id,
            shopId = shopId,
            cashierName = cashierName,
            invoiceNumber = invoiceNumber,
            items = parsedItems,
            subtotal = subtotal,
            taxAmount = taxAmount,
            discountAmount = discountAmount,
            finalTotal = finalTotal,
            estimatedProfit = estimatedProfit,
            paymentMethod = paymentMethod,
            paymentStatus = paymentStatus,
            upiTransactionRef = upiTransactionRef,
            cashReceived = cashReceived,
            changeDue = changeDue,
            customerName = customerName,
            customerPhone = customerPhone,
            syncedFromOffline = false,
            createdAtMillis = createdAtMillis
        )
    }

    companion object {
        fun encodeItems(items: List<BillLineItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("productId", item.productId)
                        put("name", item.name)
                        put("barcode", item.barcode)
                        put("unit", item.unit)
                        put("quantity", item.quantity)
                        put("purchasePrice", item.purchasePrice)
                        put("unitPrice", item.unitPrice)
                        put("taxPercent", item.taxPercent)
                        put("lineTotal", item.lineTotal)
                    }
                )
            }
            return arr.toString()
        }

        fun fromDomain(bill: Bill): LocalBillEntity {
            return LocalBillEntity(
                id = bill.id,
                shopId = bill.shopId,
                cashierName = bill.cashierName,
                invoiceNumber = bill.invoiceNumber,
                itemsJson = encodeItems(bill.items),
                subtotal = bill.subtotal,
                taxAmount = bill.taxAmount,
                discountAmount = bill.discountAmount,
                finalTotal = bill.finalTotal,
                estimatedProfit = bill.estimatedProfit,
                paymentMethod = bill.paymentMethod,
                paymentStatus = bill.paymentStatus,
                upiTransactionRef = bill.upiTransactionRef,
                cashReceived = bill.cashReceived,
                changeDue = bill.changeDue,
                customerName = bill.customerName,
                customerPhone = bill.customerPhone,
                createdAtMillis = bill.createdAtMillis
            )
        }
    }
}

@Entity(tableName = "local_stock_movements")
data class LocalStockMovementEntity(
    @PrimaryKey val id: String,
    val shopId: String,
    val productId: String,
    val productName: String,
    val movementType: String,
    val deltaQty: Double,
    val previousQty: Double,
    val newQty: Double,
    val costPerUnit: Double,
    val supplierName: String,
    val note: String,
    val createdAtMillis: Long
) {
    fun toDomain(): StockMovement = StockMovement(
        id = id,
        shopId = shopId,
        productId = productId,
        productName = productName,
        movementType = movementType,
        deltaQty = deltaQty,
        previousQty = previousQty,
        newQty = newQty,
        costPerUnit = costPerUnit,
        supplierName = supplierName,
        note = note,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(mv: StockMovement): LocalStockMovementEntity = LocalStockMovementEntity(
            id = mv.id,
            shopId = mv.shopId,
            productId = mv.productId,
            productName = mv.productName,
            movementType = mv.movementType,
            deltaQty = mv.deltaQty,
            previousQty = mv.previousQty,
            newQty = mv.newQty,
            costPerUnit = mv.costPerUnit,
            supplierName = mv.supplierName,
            note = mv.note,
            createdAtMillis = mv.createdAtMillis
        )
    }
}
