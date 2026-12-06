package com.yourname.ai

import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Calls the authenticated Supabase Edge Function; provider secrets remain server-side. */
class AiAccountantRepository {
    suspend fun ask(question: String): String = withContext(Dispatchers.IO) {
        val clean = question.trim()
        require(clean.isNotEmpty()) { "اكتب سؤالك أولاً" }
        require(clean.length <= 2000) { "السؤال طويل جداً" }
        val token = SupabaseClient.client.auth.currentAccessTokenOrNull()
            ?: throw IllegalStateException("انتهت جلسة الدخول. سجّل الدخول مجدداً.")
        val connection = (URL("${SupabaseClient.SUPABASE_URL}/functions/v1/accounting-assistant").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("apikey", SupabaseClient.SUPABASE_KEY)
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            connection.outputStream.use { it.write(JSONObject().put("question", clean).toString().toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val payload = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = JSONObject(payload.ifBlank { "{}" })
            if (connection.responseCode !in 200..299) throw IllegalStateException(json.optString("error", "تعذر الاتصال بالمساعد"))
            json.optString("answer").takeIf { it.isNotBlank() } ?: "لم تصل إجابة من المساعد."
        } finally { connection.disconnect() }
    }
}
