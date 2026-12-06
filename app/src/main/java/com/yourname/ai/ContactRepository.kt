package com.yourname.ai

import io.github.jan.supabase.SupabaseClient as SupabaseSdkClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ContactRecord(
    val id: Long,
    val name: String,
    val phone: String,
    val type: String,
    @SerialName("total_balance") val totalBalance: Double
)

class ContactRepository(
    private val client: SupabaseSdkClient = SupabaseClient.client
) {
    suspend fun getContacts(type: ContactType? = null): List<ContactRecord> {
        val userId = requireUserId()
        return client.from("contacts").select {
            filter {
                eq("user_id", userId)
                if (type != null) eq("type", type.name)
            }
        }.decodeList<ContactRecord>().sortedBy { it.name.lowercase() }
    }

    suspend fun createContact(name: String, phone: String, type: ContactType) {
        if (name.isBlank()) throw IllegalArgumentException("اسم جهة التعامل مطلوب")
        client.from("contacts").insert(
            ContactInsert(
                userId = requireUserId(),
                name = name.trim(),
                phone = phone.trim(),
                type = type.name
            )
        )
    }

    suspend fun deleteContact(id: Long) {
        val userId = requireUserId()
        client.from("contacts").delete {
            filter {
                eq("id", id)
                eq("user_id", userId)
            }
        }
    }

    private fun requireUserId() = client.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("سجّل الدخول لإدارة العملاء والموردين")

    @Serializable
    private data class ContactInsert(
        @SerialName("user_id") val userId: String,
        val name: String,
        val phone: String,
        val type: String
    )
}
