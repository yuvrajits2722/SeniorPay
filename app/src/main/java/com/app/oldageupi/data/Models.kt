package com.app.oldageupi.data

enum class TransactionType {
    CR,
    DR
}

enum class ChatRole {
    USER,
    ASSISTANT
}

enum class AppLang(val code: String, val label: String) {
    EN("en", "English"),
    HI("hi", "हिंदी");

    companion object {
        fun fromCode(code: String?): AppLang = if (code == "hi") HI else EN
    }
}

data class UserProfile(
    val phone: String,
    val name: String,
    val age: Int,
    val kycStatus: String,
    val kycPath: String,
    val bank: String,
    val balanceRupees: Long,
    val biometricEnabled: Boolean = false,
    val createdAtIso: String
)

data class TransactionRecord(
    val id: String,
    val phone: String,
    val type: TransactionType,
    val amountRupees: Long,
    val party: String,
    val upi: String,
    val createdAtMillis: Long
)

data class ChatMessage(
    val id: String,
    val phone: String,
    val role: ChatRole,
    val content: String,
    val createdAtMillis: Long,
    val cleared: Boolean = false
)

data class BankOption(
    val id: String,
    val shortCode: String,
    val name: String
)

data class DummyContact(
    val name: String,
    val subtitle: String,
    val upi: String
)

data class ParsedUpiQr(
    val payeeName: String,
    val payeeUpi: String,
    val amountRupees: Long?
)
