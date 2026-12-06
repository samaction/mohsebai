package com.yourname.ai

import io.github.jan.supabase.SupabaseClient as SupabaseSdkClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal

/** The domain-facing account model used by accounting screens. */
data class AccountingAccount(
    val id: Long,
    val code: String,
    val name: String,
    val category: AccountCategory,
    val balance: Double
)

data class AccountingBalances(
    val assets: Double,
    val liabilities: Double,
    val netProfit: Double,
    val revenue: Double = 0.0,
    val expenses: Double = 0.0
)

class AccountingValidationException(message: String) : IllegalArgumentException(message)

/** Owns all reads and writes for the Supabase accounting ledger. */
class AccountingRepository(
    private val client: SupabaseSdkClient = SupabaseClient.client
) {
    suspend fun getAccounts(): List<AccountingAccount> {
        val userId = requireUserId()
        client.postgrest.rpc("ensure_default_chart", EnsureDefaultChartRequest(userId))
        return client.from("chart_of_accounts").select {
            filter { eq("user_id", userId) }
        }.decodeList<AccountRow>()
            .map(AccountRow::toDomain)
            .sortedBy(AccountingAccount::code)
    }

    suspend fun getBalances(): AccountingBalances {
        val accounts = getAccounts()
        return AccountingBalances(
            assets = accounts.filter { it.category == AccountCategory.ASSET }.sumOf { it.balance },
            liabilities = accounts.filter { it.category == AccountCategory.LIABILITY }.sumOf { it.balance },
            netProfit = accounts.filter { it.category == AccountCategory.REVENUE }.sumOf { it.balance } -
                accounts.filter { it.category == AccountCategory.EXPENSE }.sumOf { it.balance },
            revenue = accounts.filter { it.category == AccountCategory.REVENUE }.sumOf { it.balance },
            expenses = accounts.filter { it.category == AccountCategory.EXPENSE }.sumOf { it.balance }
        )
    }

    /**
     * Posts a two-line journal entry. The database RPC repeats validation and commits
     * the header, both lines, and balance changes as one PostgreSQL transaction.
     */
    suspend fun postDoubleEntry(
        debitAccountCode: String,
        creditAccountCode: String,
        debitAmount: Double,
        creditAmount: Double,
        statement: String,
        dateMillis: Long
    ): Long {
        if (debitAccountCode.isBlank() || creditAccountCode.isBlank()) {
            throw AccountingValidationException("اختر الحساب المدين والحساب الدائن")
        }
        if (debitAccountCode == creditAccountCode) {
            throw AccountingValidationException("يجب أن يختلف الحساب المدين عن الحساب الدائن")
        }
        if (!debitAmount.isFinite() || !creditAmount.isFinite() || debitAmount <= 0 || creditAmount <= 0) {
            throw AccountingValidationException("يجب أن يكون المبلغ أكبر من صفر")
        }
        if (BigDecimal.valueOf(debitAmount).compareTo(BigDecimal.valueOf(creditAmount)) != 0) {
            throw AccountingValidationException("القيد غير متوازن: إجمالي المدين لا يساوي إجمالي الدائن")
        }
        if (BigDecimal.valueOf(debitAmount).stripTrailingZeros().scale() > 2) {
            throw AccountingValidationException("المبلغ لا يقبل أكثر من منزلتين عشريتين")
        }
        if (statement.isBlank()) {
            throw AccountingValidationException("اكتب بيان القيد")
        }
        if (dateMillis <= 0) {
            throw AccountingValidationException("اختر تاريخاً صحيحاً للقيد")
        }

        return client.postgrest.rpc(
            "post_double_entry",
            PostDoubleEntryRequest(
                userId = requireUserId(),
                debitAccountCode = debitAccountCode,
                creditAccountCode = creditAccountCode,
                debitAmount = debitAmount,
                creditAmount = creditAmount,
                statement = statement.trim(),
                entryDate = dateMillis
            )
        ).decodeAs<Long>()
    }

    private fun requireUserId(): String = client.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("انتهت جلسة الدخول. سجّل الدخول مجدداً.")

    @Serializable
    private data class AccountRow(
        val id: Long,
        @SerialName("account_code") val accountCode: String,
        @SerialName("account_name") val accountName: String,
        val category: String,
        @SerialName("current_balance") val currentBalance: Double
    ) {
        fun toDomain() = AccountingAccount(
            id = id,
            code = accountCode,
            name = accountName,
            category = AccountCategory.valueOf(category),
            balance = currentBalance
        )
    }

    @Serializable
    private data class EnsureDefaultChartRequest(
        @SerialName("p_user_id") val userId: String
    )

    @Serializable
    private data class PostDoubleEntryRequest(
        @SerialName("p_user_id") val userId: String,
        @SerialName("p_debit_account_code") val debitAccountCode: String,
        @SerialName("p_credit_account_code") val creditAccountCode: String,
        @SerialName("p_debit_amount") val debitAmount: Double,
        @SerialName("p_credit_amount") val creditAmount: Double,
        @SerialName("p_statement") val statement: String,
        @SerialName("p_entry_date") val entryDate: Long
    )
}
