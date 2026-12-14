package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreDao {
    // Shops
    @Query("SELECT * FROM local_shops ORDER BY name ASC")
    fun observeShops(): Flow<List<LocalShopEntity>>

    @Query("SELECT * FROM local_shops")
    suspend fun getShopsSnapshot(): List<LocalShopEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShop(shop: LocalShopEntity)

    // Products
    @Query("SELECT * FROM local_products WHERE shopId = :shopId ORDER BY name ASC")
    fun observeProducts(shopId: String): Flow<List<LocalProductEntity>>

    @Query("SELECT * FROM local_products WHERE shopId = :shopId")
    suspend fun getProductsSnapshot(shopId: String): List<LocalProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<LocalProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: LocalProductEntity)

    @Query("DELETE FROM local_products WHERE id = :productId")
    suspend fun deleteProduct(productId: String)

    @Query("UPDATE local_products SET stockQty = MAX(0.0, stockQty - :delta), updatedAtMillis = :nowMillis WHERE id = :productId")
    suspend fun decrementStockLocally(productId: String, delta: Double, nowMillis: Long)

    // Bills
    @Query("SELECT * FROM local_bills WHERE shopId = :shopId ORDER BY createdAtMillis DESC")
    fun observeBills(shopId: String): Flow<List<LocalBillEntity>>

    @Query("SELECT * FROM local_bills WHERE shopId = :shopId ORDER BY createdAtMillis DESC")
    suspend fun getBillsSnapshot(shopId: String): List<LocalBillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBill(bill: LocalBillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBills(bills: List<LocalBillEntity>)

    // Stock Movements
    @Query("SELECT * FROM local_stock_movements WHERE shopId = :shopId ORDER BY createdAtMillis DESC")
    fun observeStockMovements(shopId: String): Flow<List<LocalStockMovementEntity>>

    @Query("SELECT * FROM local_stock_movements WHERE shopId = :shopId ORDER BY createdAtMillis DESC")
    suspend fun getStockMovementsSnapshot(shopId: String): List<LocalStockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovement(movement: LocalStockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovements(movements: List<LocalStockMovementEntity>)
}
