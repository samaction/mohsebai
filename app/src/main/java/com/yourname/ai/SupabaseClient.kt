package com.yourname.ai

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest

/** ضع بيانات مشروع Supabase هنا قبل تشغيل التطبيق. */
object SupabaseClient {
    private const val SUPABASE_URL = "https://tqdthoysioddbyogisyw.supabase.co"
    private const val SUPABASE_KEY = "sb_publishable_GFb1L0Vz8i_4MFeTXh0O1g_dhADBTd_"

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = SUPABASE_KEY
    ) {
        install(Auth)
        install(Postgrest)
    }
}
