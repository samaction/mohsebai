package com.yourname.ai

import io.github.jan.supabase.SupabaseClient as SupabaseSdkClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class InvoiceRecord(
    val id: Long,
    @SerialName("invoice_number") val invoiceNumber: String,
    val type: String,
    @SerialName("customer_or_supplier") val customerOrSupplier: String,
    @SerialName("payment_method") val paymentMethod: String,
    @SerialName("total_amount") val totalAmount: Double,
    val date: Long
)

data class InvoiceLineDraft(
    val inventoryItemId: Long,
    val quantity: Double,
    val unitPrice: Double
)

class InvoiceRepository(
    private val client: SupabaseSdkClient = SupabaseClient.client
) {
    suspend fun getInvoices(): List<InvoiceRecord> {
        val userId = requireUserId()
        return client.from("invoices").select {
            filter { eq("user_id", userId) }
        }.decodeList<InvoiceRecord>().sortedByDescending { it.date }
    }

    suspend fun createInvoice(
        type: InvoiceType,
        contactId: Long,
        contactName: String,
        paymentMethod: PaymentMethod,
        lines: List<InvoiceLineDraft>,
        dateMillis: Long = System.currentTimeMillis()
    ): Long {
        if (contactId <= 0 || contactName.isBlank()) throw IllegalArgumentException("اختر عميلاً أو مورداً")
        if (lines.isEmpty()) throw IllegalArgumentException("أضف صنفاً واحداً على الأقل")
        lines.forEach { line ->
            if (line.inventoryItemId <= 0 || !line.quantity.isFinite() || line.quantity <= 0) {
                throw IllegalArgumentException("تحقق من الصنف والكمية")
            }
            if (!line.unitPrice.isFinite() || line.unitPrice < 0) throw IllegalArgumentException("سعر الوحدة غير صحيح")
        }
        val userId = requireUserId()
        AccountingRepository(client).getAccounts()
        return client.postgrest.rpc(
            "create_invoice_with_items",
            CreateInvoiceRequest(
                userId = userId,
                invoiceType = type.name,
                contactId = contactId,
                contactName = contactName.trim(),
                paymentMethod = paymentMethod.name,
                invoiceDate = dateMillis,
                items = lines.map { InvoiceItemRequest(it.inventoryItemId, it.quantity, it.unitPrice) }
            )
        ).decodeAs<Long>()
    }

    private fun requireUserId() = client.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("انتهت جلسة الدخول. سجّل الدخول مجدداً.")

    @Serializable
    private data class CreateInvoiceRequest(
        @SerialName("p_user_id") val userId: String,
        @SerialName("p_type") val invoiceType: String,
        @SerialName("p_contact_id") val contactId: Long,
        @SerialName("p_contact_name") val contactName: String,
        @SerialName("p_payment_method") val paymentMethod: String,
        @SerialName("p_invoice_date") val invoiceDate: Long,
        @SerialName("p_items") val items: List<InvoiceItemRequest>
    )

    @Serializable
    private data class InvoiceItemRequest(
        @SerialName("inventory_item_id") val inventoryItemId: Long,
        val quantity: Double,
        @SerialName("unit_price") val unitPrice: Double
    )
}
