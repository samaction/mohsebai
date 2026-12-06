package com.yourname.ai

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** حفظ واسترجاع ذاكرة الوكيل في جدول Supabase user_memories. */
class SupabaseMemoryManager {
    @Serializable
    private data class MemoryRow(
        @SerialName("user_id") val userId: String,
        val key: String,
        val content: String,
        @SerialName("updated_at") val updatedAt: Long
    )

    private val client get() = SupabaseClient.client

    suspend fun saveMemorySnippet(key: String, content: String) {
        val userId = client.auth.currentUserOrNull()?.id ?: throw IllegalStateException("سجّل الدخول لحفظ الذاكرة")
        client.from("user_memories").upsert(
            MemoryRow(userId, key, content, System.currentTimeMillis())
        ) {
            onConflict = "user_id,key"
        }
    }

    suspend fun loadAllMemory(): Map<String, String> = try {
        val userId = client.auth.currentUserOrNull()?.id ?: throw IllegalStateException("سجّل الدخول لحفظ الذاكرة")
        client.from("user_memories").select {
            filter { eq("user_id", userId) }
        }.decodeList<MemoryRow>().associate { it.key to it.content }
    } catch (_: Exception) {
        emptyMap()
    }
}
