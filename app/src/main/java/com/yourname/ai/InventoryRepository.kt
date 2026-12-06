package com.yourname.ai

import io.github.jan.supabase.SupabaseClient as SupabaseSdkClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class InventoryItemRecord(
    val id: Long,
    @SerialName("item_code") val itemCode: String,
    @SerialName("item_name") val itemName: String,
    val category: String,
    @SerialName("quantity_in_stock") val quantityInStock: Double,
    @SerialName("unit_purchase_price") val unitPurchasePrice: Double,
    @SerialName("unit_selling_price") val unitSellingPrice: Double
)

class InventoryRepository(
    private val client: SupabaseSdkClient = SupabaseClient.client
) {
    suspend fun getItems(): List<InventoryItemRecord> {
        val userId = requireUserId()
        return client.from("inventory_items").select {
            filter { eq("user_id", userId) }
        }.decodeList<InventoryItemRecord>().sortedBy { it.itemName.lowercase() }
    }

    suspend fun createItem(
        itemCode: String,
        itemName: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double
    ) {
        if (itemCode.isBlank() || itemName.isBlank()) throw IllegalArgumentException("اسم الصنف وكوده مطلوبان")
        if (!purchasePrice.isFinite() || !sellingPrice.isFinite() || purchasePrice < 0 || sellingPrice < 0) {
            throw IllegalArgumentException("الأسعار يجب أن تكون أرقاماً صحيحة غير سالبة")
        }
        val userId = requireUserId()
        client.from("inventory_items").insert(
            InventoryItemInsert(
                userId = userId,
                itemCode = itemCode.trim(),
                itemName = itemName.trim(),
                category = category.trim().ifBlank { "عام" },
                quantityInStock = 0.0,
                unitPurchasePrice = purchasePrice,
                unitSellingPrice = sellingPrice
            )
        )
    }

    suspend fun deleteItem(id: Long) {
        val userId = requireUserId()
        client.from("inventory_items").delete {
            filter {
                eq("id", id)
                eq("user_id", userId)
            }
        }
    }

    private fun requireUserId() = client.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("سجّل الدخول لإدارة المخزون")

    @Serializable
    private data class InventoryItemInsert(
        @SerialName("user_id") val userId: String,
        @SerialName("item_code") val itemCode: String,
        @SerialName("item_name") val itemName: String,
        val category: String,
        @SerialName("quantity_in_stock") val quantityInStock: Double,
        @SerialName("unit_purchase_price") val unitPurchasePrice: Double,
        @SerialName("unit_selling_price") val unitSellingPrice: Double
    )
}
