package com.yourname.ai

import io.github.jan.supabase.SupabaseClient as SupabaseSdkClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class TrialBalanceRow(val account: AccountingAccount, val debits: Double, val credits: Double, val balance: Double)
data class FinancialReport(val trialBalance: List<TrialBalanceRow>, val revenue: Double, val expense: Double, val assets: Double, val liabilities: Double, val equity: Double) { val netProfit get()=revenue-expense }
class AccountingReportsRepository(private val client: SupabaseSdkClient=SupabaseClient.client) {
    suspend fun load(): FinancialReport {
        val userId=client.auth.currentUserOrNull()?.id?:throw IllegalStateException("سجّل الدخول لعرض التقارير")
        val accounts=AccountingRepository(client).getAccounts()
        val lines=client.from("journal_entry_lines").select { filter { eq("user_id",userId) } }.decodeList<ReportLine>()
        val rows=accounts.map { account ->
            val related=lines.filter { it.accountId==account.id }
            val debit=related.sumOf { it.debitAmount }; val credit=related.sumOf { it.creditAmount }
            val balance=if(account.category in listOf(AccountCategory.ASSET,AccountCategory.EXPENSE)) debit-credit else credit-debit
            TrialBalanceRow(account,debit,credit,balance)
        }
        return FinancialReport(rows,rows.filter{it.account.category==AccountCategory.REVENUE}.sumOf{it.balance},rows.filter{it.account.category==AccountCategory.EXPENSE}.sumOf{it.balance},rows.filter{it.account.category==AccountCategory.ASSET}.sumOf{it.balance},rows.filter{it.account.category==AccountCategory.LIABILITY}.sumOf{it.balance},rows.filter{it.account.category==AccountCategory.EQUITY}.sumOf{it.balance})
    }
    @Serializable private data class ReportLine(val id:Long,@SerialName("account_id") val accountId:Long,@SerialName("debit_amount") val debitAmount:Double,@SerialName("credit_amount") val creditAmount:Double)
}
