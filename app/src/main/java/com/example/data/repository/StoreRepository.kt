package com.example.data.repository

import com.example.data.local.ConnectivityObserver
import com.example.data.local.LocalBillEntity
import com.example.data.local.LocalProductEntity
import com.example.data.local.LocalShopEntity
import com.example.data.local.LocalStockMovementEntity
import com.example.data.local.StoreDao
import com.example.model.Bill
import com.example.model.BillLineItem
import com.example.model.Product
import com.example.model.Shop
import com.example.model.StockMovement
import com.example.model.StockMovementType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class StoreRepository(
    private val dao: StoreDao,
    private val connectivity: ConnectivityObserver
) {
    val isOnline: StateFlow<Boolean> = connectivity.isOnline

    fun observeShops(): Flow<List<Shop>> =
        dao.observeShops().map { list -> list.map { it.toDomain() } }

    fun observeProducts(shopId: String): Flow<List<Product>> =
        dao.observeProducts(shopId).map { list -> list.map { it.toDomain() } }

    fun observeBills(shopId: String): Flow<List<Bill>> =
        dao.observeBills(shopId).map { list -> list.map { it.toDomain() } }

    fun observeStockMovements(shopId: String): Flow<List<StockMovement>> =
        dao.observeStockMovements(shopId).map { list -> list.map { it.toDomain() } }

    suspend fun bootstrapInitialStoreIfEmpty() {
        val existingShops = dao.getShopsSnapshot()
        if (existingShops.isNotEmpty()) return

        val shopId = "shop_mkn_provision"
        val defaultShop = Shop(
            id = shopId,
            name = "MKN PROVISION STORE",
            tagline = "Smart Grocery & Daily Provisions",
            address = "Main Bazaar Road, Provision Market",
            phone = "+91 98765 43210",
            upiId = "mknstore@upi",
            upiPayeeName = "MKN PROVISION STORE",
            gstPercent = 0.0,
            defaultDiscountPercent = 0.0,
            invoicePrefix = "MKN",
            invoiceFooter = "Thank you for shopping at MKN PROVISION STORE!",
            enabledPaymentMethods = listOf("Cash", "UPI", "UPI QR", "Card"),
            cashierName = "Store Counter",
            active = true
        )
        dao.upsertShop(LocalShopEntity.fromDomain(defaultShop))
        seedStarterProducts(defaultShop)
    }

    suspend fun seedStarterProducts(shop: Shop) {
        val currentLocal = dao.getProductsSnapshot(shop.id)
        if (currentLocal.isNotEmpty()) return

        val starter = listOf(
            Product(
                id = "prod_${shop.id}_rice",
                shopId = shop.id,
                name = "Sona Masoori Rice",
                primaryBarcode = "8901001000011",
                barcodes = listOf("8901001000011", "MKN-RICE-01"),
                category = "Grains & Rice",
                purchasePrice = 50.0,
                sellingPrice = 60.0,
                taxPercent = 0.0,
                stockQty = 120.0,
                minStockAlert = 15.0,
                unit = "kg",
                supplierName = "Sri Lakshmi Agro Mills",
                enabled = true
            ),
            Product(
                id = "prod_${shop.id}_sugar",
                shopId = shop.id,
                name = "Refined White Sugar",
                primaryBarcode = "8901001000028",
                barcodes = listOf("8901001000028", "MKN-SUGAR-02"),
                category = "Staples",
                purchasePrice = 38.0,
                sellingPrice = 45.0,
                taxPercent = 0.0,
                stockQty = 80.0,
                minStockAlert = 10.0,
                unit = "kg",
                supplierName = "Kaveri Sugar Traders",
                enabled = true
            ),
            Product(
                id = "prod_${shop.id}_biscuits",
                shopId = shop.id,
                name = "Butter Cream Biscuits",
                primaryBarcode = "8901001000035",
                barcodes = listOf("8901001000035"),
                category = "Snacks",
                purchasePrice = 22.0,
                sellingPrice = 30.0,
                taxPercent = 5.0,
                stockQty = 65.0,
                minStockAlert = 12.0,
                unit = "packets",
                supplierName = "National Bakery Distributors",
                enabled = true
            ),
            Product(
                id = "prod_${shop.id}_oil",
                shopId = shop.id,
                name = "Cold Pressed Groundnut Oil",
                primaryBarcode = "8901001000042",
                barcodes = listOf("8901001000042"),
                category = "Cooking Oils",
                purchasePrice = 165.0,
                sellingPrice = 195.0,
                taxPercent = 5.0,
                stockQty = 32.0,
                minStockAlert = 6.0,
                unit = "litres",
                supplierName = "Golden Harvest Oils",
                enabled = true
            ),
            Product(
                id = "prod_${shop.id}_toor",
                shopId = shop.id,
                name = "Premium Toor Dal",
                primaryBarcode = "8901001000059",
                barcodes = listOf("8901001000059"),
                category = "Pulses & Dal",
                purchasePrice = 132.0,
                sellingPrice = 158.0,
                taxPercent = 0.0,
                stockQty = 45.0,
                minStockAlert = 8.0,
                unit = "kg",
                supplierName = "Deccan Pulses Co.",
                enabled = true
            ),
            Product(
                id = "prod_${shop.id}_tea",
                shopId = shop.id,
                name = "Assam Gold Tea Powder",
                primaryBarcode = "8901001000066",
                barcodes = listOf("8901001000066"),
                category = "Beverages",
                purchasePrice = 95.0,
                sellingPrice = 120.0,
                taxPercent = 5.0,
                stockQty = 4.0,
                minStockAlert = 5.0,
                unit = "packets",
                supplierName = "Brahmaputra Tea House",
                enabled = true
            ),
            Product(
                id = "prod_${shop.id}_milk",
                shopId = shop.id,
                name = "Fresh Toned Milk",
                primaryBarcode = "8901001000073",
                barcodes = listOf("8901001000073"),
                category = "Dairy",
                purchasePrice = 24.0,
                sellingPrice = 28.0,
                taxPercent = 0.0,
                stockQty = 40.0,
                minStockAlert = 10.0,
                unit = "litres",
                supplierName = "Nandini Dairy Supply",
                enabled = true
            ),
            Product(
                id = "prod_${shop.id}_atta",
                shopId = shop.id,
                name = "Chakki Fresh Wheat Atta",
                primaryBarcode = "8901001000080",
                barcodes = listOf("8901001000080"),
                category = "Grains & Rice",
                purchasePrice = 42.0,
                sellingPrice = 52.0,
                taxPercent = 0.0,
                stockQty = 70.0,
                minStockAlert = 10.0,
                unit = "kg",
                supplierName = "Sri Lakshmi Agro Mills",
                enabled = true
            )
        )
        dao.upsertProducts(starter.map { LocalProductEntity.fromDomain(it) })
    }

    suspend fun saveProduct(shop: Shop, product: Product): Result<String> {
        val normalizedBarcodes = (listOf(product.primaryBarcode) + product.barcodes)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (normalizedBarcodes.isEmpty()) {
            return Result.failure(IllegalArgumentException("At least one barcode or SKU is required."))
        }
        val existingProducts = dao.getProductsSnapshot(shop.id).map { it.toDomain() }
        val conflicting = existingProducts.firstOrNull { other ->
            other.id != product.id &&
                (other.primaryBarcode in normalizedBarcodes || other.barcodes.any { it in normalizedBarcodes })
        }
        if (conflicting != null) {
            return Result.failure(
                IllegalArgumentException("Barcode already registered to \"${conflicting.name}\"")
            )
        }

        val finalId = product.id.ifBlank { "prod_${UUID.randomUUID().toString().take(10)}" }
        val prepared = product.copy(
            id = finalId,
            shopId = shop.id,
            primaryBarcode = normalizedBarcodes.first(),
            barcodes = normalizedBarcodes
        )
        dao.upsertProduct(LocalProductEntity.fromDomain(prepared))
        return Result.success(finalId)
    }

    suspend fun deleteProduct(product: Product): Result<Unit> {
        dao.deleteProduct(product.id)
        return Result.success(Unit)
    }

    suspend fun completeBill(shop: Shop, bill: Bill): Result<Bill> {
        val nowMillis = System.currentTimeMillis()
        val finalBill = bill.copy(
            id = bill.id.ifBlank { "bill_${nowMillis}_${UUID.randomUUID().toString().take(6)}" },
            shopId = shop.id,
            createdAtMillis = nowMillis,
            syncedFromOffline = false
        )

        dao.upsertBill(LocalBillEntity.fromDomain(finalBill))

        val currentProducts = dao.getProductsSnapshot(shop.id).associateBy { it.id }
        val movements = finalBill.items.map { line ->
            val currentQty = currentProducts[line.productId]?.stockQty ?: 0.0
            val nextQty = (currentQty - line.quantity).coerceAtLeast(0.0)
            dao.decrementStockLocally(line.productId, line.quantity, nowMillis)
            LocalStockMovementEntity.fromDomain(
                StockMovement(
                    id = "mv_${finalBill.id}_${line.productId}",
                    shopId = shop.id,
                    productId = line.productId,
                    productName = line.name,
                    movementType = StockMovementType.SALE.name,
                    deltaQty = -line.quantity,
                    previousQty = currentQty,
                    newQty = nextQty,
                    costPerUnit = line.purchasePrice,
                    note = "Bill ${finalBill.invoiceNumber}",
                    createdAtMillis = nowMillis
                )
            )
        }
        if (movements.isNotEmpty()) {
            dao.insertStockMovements(movements)
        }
        return Result.success(finalBill)
    }

    suspend fun verifyPendingBillPayment(
        bill: Bill,
        newStatus: String,
        upiRef: String
    ): Result<Unit> {
        val updated = bill.copy(paymentStatus = newStatus, upiTransactionRef = upiRef)
        dao.upsertBill(LocalBillEntity.fromDomain(updated))
        return Result.success(Unit)
    }

    suspend fun adjustStock(
        shop: Shop,
        product: Product,
        deltaQty: Double,
        movementType: StockMovementType,
        costPerUnit: Double,
        supplierName: String,
        note: String
    ): Result<Unit> {
        val nowMillis = System.currentTimeMillis()
        val prevQty = product.stockQty
        val nextQty = (prevQty + deltaQty).coerceAtLeast(0.0)
        dao.upsertProduct(
            LocalProductEntity.fromDomain(
                product.copy(
                    stockQty = nextQty,
                    supplierName = supplierName.ifBlank { product.supplierName }
                )
            )
        )
        dao.insertStockMovement(
            LocalStockMovementEntity.fromDomain(
                StockMovement(
                    id = "mv_${nowMillis}_${(100..999).random()}",
                    shopId = shop.id,
                    productId = product.id,
                    productName = product.name,
                    movementType = movementType.name,
                    deltaQty = deltaQty,
                    previousQty = prevQty,
                    newQty = nextQty,
                    costPerUnit = costPerUnit.coerceAtLeast(0.0),
                    supplierName = supplierName,
                    note = note,
                    createdAtMillis = nowMillis
                )
            )
        )
        return Result.success(Unit)
    }

    suspend fun updateShopSettings(shop: Shop): Result<Unit> {
        dao.upsertShop(LocalShopEntity.fromDomain(shop))
        return Result.success(Unit)
    }

    suspend fun importProductsFromCsv(shop: Shop, csvText: String): Result<Int> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("CSV content is empty."))
        var imported = 0
        lines.forEachIndexed { idx, line ->
            if (idx == 0 && line.lowercase().contains("barcode") && line.lowercase().contains("name")) {
                return@forEachIndexed
            }
            val cols = line.split(",").map { it.trim() }
            if (cols.size >= 4) {
                val name = cols[0]
                val barcode = cols[1]
                val category = cols.getOrNull(2)?.ifBlank { "Groceries" } ?: "Groceries"
                val selling = cols.getOrNull(3)?.toDoubleOrNull() ?: 0.0
                val purchase = cols.getOrNull(4)?.toDoubleOrNull() ?: (selling * 0.8)
                val stock = cols.getOrNull(5)?.toDoubleOrNull() ?: 10.0
                val unit = cols.getOrNull(6)?.ifBlank { "pcs" } ?: "pcs"
                if (name.isNotBlank() && barcode.isNotBlank()) {
                    val prod = Product(
                        name = name,
                        primaryBarcode = barcode,
                        barcodes = listOf(barcode),
                        category = category,
                        purchasePrice = purchase,
                        sellingPrice = selling,
                        stockQty = stock,
                        minStockAlert = 5.0,
                        unit = unit,
                        enabled = true
                    )
                    if (saveProduct(shop, prod).isSuccess) {
                        imported++
                    }
                }
            }
        }
        return if (imported > 0) Result.success(imported)
        else Result.failure(IllegalArgumentException("No new valid products imported. Check format: Name,Barcode,Category,SellingPrice,PurchasePrice,Stock,Unit"))
    }

    suspend fun exportStoreBackupJson(shop: Shop): Result<String> {
        return try {
            val products = dao.getProductsSnapshot(shop.id).map { it.toDomain() }
            val bills = dao.getBillsSnapshot(shop.id).map { it.toDomain() }
            val movements = dao.getStockMovementsSnapshot(shop.id).map { it.toDomain() }

            val root = JSONObject().apply {
                put("formatVersion", 1)
                put("exportedAtMillis", System.currentTimeMillis())
                put("shop", JSONObject().apply {
                    put("id", shop.id)
                    put("name", shop.name)
                    put("tagline", shop.tagline)
                    put("address", shop.address)
                    put("phone", shop.phone)
                    put("gstNumber", shop.gstNumber)
                    put("upiId", shop.upiId)
                    put("upiPayeeName", shop.upiPayeeName)
                    put("upiQrImageUri", shop.upiQrImageUri)
                    put("logoUri", shop.logoUri)
                    put("gstPercent", shop.gstPercent)
                    put("defaultDiscountPercent", shop.defaultDiscountPercent)
                    put("invoicePrefix", shop.invoicePrefix)
                    put("invoiceFooter", shop.invoiceFooter)
                    put("enabledPaymentMethods", JSONArray(shop.enabledPaymentMethods))
                    put("cashierName", shop.cashierName)
                    put("active", shop.active)
                })
                put("products", JSONArray().apply {
                    products.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("shopId", p.shopId)
                            put("name", p.name)
                            put("primaryBarcode", p.primaryBarcode)
                            put("barcodes", JSONArray(p.barcodes))
                            put("category", p.category)
                            put("purchasePrice", p.purchasePrice)
                            put("sellingPrice", p.sellingPrice)
                            put("taxPercent", p.taxPercent)
                            put("stockQty", p.stockQty)
                            put("minStockAlert", p.minStockAlert)
                            put("unit", p.unit)
                            put("supplierName", p.supplierName)
                            put("supplierPhone", p.supplierPhone)
                            put("expiryDateMillis", p.expiryDateMillis ?: JSONObject.NULL)
                            put("imageUri", p.imageUri)
                            put("enabled", p.enabled)
                        })
                    }
                })
                put("bills", JSONArray().apply {
                    bills.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("shopId", b.shopId)
                            put("cashierName", b.cashierName)
                            put("invoiceNumber", b.invoiceNumber)
                            put("itemsJson", LocalBillEntity.encodeItems(b.items))
                            put("subtotal", b.subtotal)
                            put("taxAmount", b.taxAmount)
                            put("discountAmount", b.discountAmount)
                            put("finalTotal", b.finalTotal)
                            put("estimatedProfit", b.estimatedProfit)
                            put("paymentMethod", b.paymentMethod)
                            put("paymentStatus", b.paymentStatus)
                            put("upiTransactionRef", b.upiTransactionRef)
                            put("cashReceived", b.cashReceived)
                            put("changeDue", b.changeDue)
                            put("customerName", b.customerName)
                            put("customerPhone", b.customerPhone)
                            put("createdAtMillis", b.createdAtMillis)
                        })
                    }
                })
                put("stockMovements", JSONArray().apply {
                    movements.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("shopId", m.shopId)
                            put("productId", m.productId)
                            put("productName", m.productName)
                            put("movementType", m.movementType)
                            put("deltaQty", m.deltaQty)
                            put("previousQty", m.previousQty)
                            put("newQty", m.newQty)
                            put("costPerUnit", m.costPerUnit)
                            put("supplierName", m.supplierName)
                            put("note", m.note)
                            put("createdAtMillis", m.createdAtMillis)
                        })
                    }
                })
            }
            Result.success(root.toString(2))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreStoreBackupJson(currentShop: Shop, jsonText: String): Result<String> {
        return try {
            val root = JSONObject(jsonText)
            val shopObj = root.optJSONObject("shop")
                ?: return Result.failure(IllegalArgumentException("Invalid backup file: missing shop data"))

            val targetShopId = currentShop.id.ifBlank { shopObj.optString("id", "shop_mkn_provision") }
            val methodsArr = shopObj.optJSONArray("enabledPaymentMethods")
            val methods = if (methodsArr != null && methodsArr.length() > 0) {
                (0 until methodsArr.length()).map { methodsArr.optString(it) }.filter { it.isNotBlank() }
            } else {
                currentShop.enabledPaymentMethods
            }

            val restoredShop = Shop(
                id = targetShopId,
                name = shopObj.optString("name", currentShop.name).ifBlank { "MKN PROVISION STORE" },
                tagline = shopObj.optString("tagline", currentShop.tagline),
                address = shopObj.optString("address", currentShop.address),
                phone = shopObj.optString("phone", currentShop.phone),
                gstNumber = shopObj.optString("gstNumber", currentShop.gstNumber),
                upiId = shopObj.optString("upiId", currentShop.upiId),
                upiPayeeName = shopObj.optString("upiPayeeName", currentShop.upiPayeeName),
                upiQrImageUri = shopObj.optString("upiQrImageUri", currentShop.upiQrImageUri),
                logoUri = shopObj.optString("logoUri", currentShop.logoUri),
                gstPercent = shopObj.optDouble("gstPercent", currentShop.gstPercent),
                defaultDiscountPercent = shopObj.optDouble("defaultDiscountPercent", currentShop.defaultDiscountPercent),
                invoicePrefix = shopObj.optString("invoicePrefix", currentShop.invoicePrefix).ifBlank { "MKN" },
                invoiceFooter = shopObj.optString("invoiceFooter", currentShop.invoiceFooter),
                enabledPaymentMethods = methods,
                cashierName = shopObj.optString("cashierName", currentShop.cashierName).ifBlank { "Store Counter" },
                active = shopObj.optBoolean("active", true)
            )
            dao.upsertShop(LocalShopEntity.fromDomain(restoredShop))

            val prodArr = root.optJSONArray("products") ?: JSONArray()
            val restoredProducts = mutableListOf<LocalProductEntity>()
            for (i in 0 until prodArr.length()) {
                val p = prodArr.getJSONObject(i)
                val barcodesArr = p.optJSONArray("barcodes")
                val barcodes = if (barcodesArr != null) {
                    (0 until barcodesArr.length()).map { barcodesArr.optString(it) }.filter { it.isNotBlank() }
                } else {
                    emptyList()
                }
                val primary = p.optString("primaryBarcode")
                val expiry = if (p.isNull("expiryDateMillis")) null else p.optLong("expiryDateMillis")
                restoredProducts.add(
                    LocalProductEntity.fromDomain(
                        Product(
                            id = p.optString("id").ifBlank { "prod_${UUID.randomUUID().toString().take(10)}" },
                            shopId = targetShopId,
                            name = p.optString("name"),
                            primaryBarcode = primary,
                            barcodes = if (barcodes.isNotEmpty()) barcodes else listOf(primary).filter { it.isNotBlank() },
                            category = p.optString("category", "Groceries"),
                            purchasePrice = p.optDouble("purchasePrice", 0.0),
                            sellingPrice = p.optDouble("sellingPrice", 0.0),
                            taxPercent = p.optDouble("taxPercent", 0.0),
                            stockQty = p.optDouble("stockQty", 0.0),
                            minStockAlert = p.optDouble("minStockAlert", 5.0),
                            unit = p.optString("unit", "pcs"),
                            supplierName = p.optString("supplierName", ""),
                            supplierPhone = p.optString("supplierPhone", ""),
                            expiryDateMillis = expiry,
                            imageUri = p.optString("imageUri", ""),
                            enabled = p.optBoolean("enabled", true)
                        )
                    )
                )
            }
            if (restoredProducts.isNotEmpty()) {
                dao.upsertProducts(restoredProducts)
            }

            val billsArr = root.optJSONArray("bills") ?: JSONArray()
            val restoredBills = mutableListOf<LocalBillEntity>()
            for (i in 0 until billsArr.length()) {
                val b = billsArr.getJSONObject(i)
                val itemsJson = b.optString("itemsJson", "[]")
                val tempEntity = LocalBillEntity(
                    id = b.optString("id").ifBlank { "bill_${UUID.randomUUID().toString().take(8)}" },
                    shopId = targetShopId,
                    cashierName = b.optString("cashierName", "Store Counter"),
                    invoiceNumber = b.optString("invoiceNumber"),
                    itemsJson = itemsJson,
                    subtotal = b.optDouble("subtotal", 0.0),
                    taxAmount = b.optDouble("taxAmount", 0.0),
                    discountAmount = b.optDouble("discountAmount", 0.0),
                    finalTotal = b.optDouble("finalTotal", 0.0),
                    estimatedProfit = b.optDouble("estimatedProfit", 0.0),
                    paymentMethod = b.optString("paymentMethod", "Cash"),
                    paymentStatus = b.optString("paymentStatus", "PAID"),
                    upiTransactionRef = b.optString("upiTransactionRef", ""),
                    cashReceived = b.optDouble("cashReceived", 0.0),
                    changeDue = b.optDouble("changeDue", 0.0),
                    customerName = b.optString("customerName", ""),
                    customerPhone = b.optString("customerPhone", ""),
                    createdAtMillis = b.optLong("createdAtMillis", System.currentTimeMillis())
                )
                restoredBills.add(tempEntity)
            }
            if (restoredBills.isNotEmpty()) {
                dao.upsertBills(restoredBills)
            }

            val mvArr = root.optJSONArray("stockMovements") ?: JSONArray()
            val restoredMovements = mutableListOf<LocalStockMovementEntity>()
            for (i in 0 until mvArr.length()) {
                val m = mvArr.getJSONObject(i)
                restoredMovements.add(
                    LocalStockMovementEntity(
                        id = m.optString("id").ifBlank { "mv_${UUID.randomUUID().toString().take(8)}" },
                        shopId = targetShopId,
                        productId = m.optString("productId"),
                        productName = m.optString("productName"),
                        movementType = m.optString("movementType", StockMovementType.ADJUSTMENT.name),
                        deltaQty = m.optDouble("deltaQty", 0.0),
                        previousQty = m.optDouble("previousQty", 0.0),
                        newQty = m.optDouble("newQty", 0.0),
                        costPerUnit = m.optDouble("costPerUnit", 0.0),
                        supplierName = m.optString("supplierName", ""),
                        note = m.optString("note", ""),
                        createdAtMillis = m.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }
            if (restoredMovements.isNotEmpty()) {
                dao.insertStockMovements(restoredMovements)
            }

            Result.success("Restored ${restoredProducts.size} item(s) and ${restoredBills.size} bill(s) from backup")
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Could not restore backup: ${e.message ?: "Invalid JSON"}"))
        }
    }
}
