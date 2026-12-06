package com.yourname.ai

import io.github.jan.supabase.SupabaseClient as SupabaseSdkClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Validates and persists operational transactions to Supabase and the local cache. */
class TransactionRepository(
    private val localDao: TransactionDao? = null,
    private val client: SupabaseSdkClient = SupabaseClient.client
) {
    suspend fun save(transaction: TransactionEntity, accountId: Long? = null) {
        if (transaction.title.isBlank()) throw IllegalArgumentException("عنوان المعاملة مطلوب")
        if (!transaction.amount.isFinite() || transaction.amount <= 0) {
            throw IllegalArgumentException("مبلغ المعاملة يجب أن يكون أكبر من صفر")
        }
        if (transaction.category.isBlank()) throw IllegalArgumentException("فئة المعاملة مطلوبة")

        val userId = client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("يجب تسجيل الدخول لحفظ المعاملة")
        val userTransaction = transaction.copy(userId = userId)
        client.from("transactions").insert(userTransaction.toPayload(accountId))
        localDao?.insertTransaction(userTransaction)
    }

    suspend fun getTransactions(): List<TransactionEntity> {
        val userId = client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("يجب تسجيل الدخول لعرض المعاملات")
        return client.from("transactions").select {
            filter { eq("user_id", userId) }
        }.decodeList<TransactionRow>()
            .map(TransactionRow::toDomain)
            .sortedByDescending(TransactionEntity::date)
    }

    private fun TransactionEntity.toPayload(accountId: Long?) = TransactionPayload(
        userId = userId,
        title = title.trim(),
        amount = amount,
        type = type.name,
        category = category.trim(),
        date = date,
        note = note,
        accountId = accountId
    )

    @Serializable
    private data class TransactionPayload(
        @SerialName("user_id") val userId: String,
        val title: String,
        val amount: Double,
        val type: String,
        val category: String,
        val date: Long,
        val note: String,
        @SerialName("account_id") val accountId: Long?
    )

    @Serializable
    private data class TransactionRow(
        val id: Long,
        @SerialName("user_id") val userId: String,
        val title: String,
        val amount: Double,
        val type: String,
        val category: String,
        val date: Long,
        val note: String
    ) {
        fun toDomain() = TransactionEntity(
            id = id.toInt(),
            userId = userId,
            title = title,
            amount = amount,
            type = TransactionType.valueOf(type),
            category = category,
            date = date,
            note = note
        )
    }
}
