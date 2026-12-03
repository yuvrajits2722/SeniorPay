package com.app.oldageupi.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class BiometricSetupRequiredException(message: String) : SecurityException(message)

class UpiRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // --- Session & Settings Keys ---

    fun getPhone(): String = prefs.getString(KEY_PHONE, "").orEmpty()

    fun setPhone(phone: String) {
        prefs.edit().putString(KEY_PHONE, phone.trim()).apply()
    }

    fun getLang(): AppLang = AppLang.fromCode(prefs.getString(KEY_LANG, "en"))

    fun setLang(lang: AppLang) {
        prefs.edit().putString(KEY_LANG, lang.code).apply()
    }

    fun isVoiceEnabled(): Boolean = prefs.getBoolean(KEY_VOICE_ENABLED, true)

    fun setVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE_ENABLED, enabled).apply()
    }

    fun isOnboarded(): Boolean = prefs.getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(onboarded: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDED, onboarded).apply()
    }

    fun logout() {
        prefs.edit()
            .remove(KEY_PHONE)
            .putBoolean(KEY_ONBOARDED, false)
            .apply()
    }

    // --- Per-user Phone Biometric Flag ---

    fun getLocalBiometricFlag(phone: String): Boolean {
        if (phone.isBlank()) return false
        return prefs.getBoolean("$KEY_BIOMETRIC_PREFIX$phone", false)
    }

    fun isBiometricReady(phone: String): Boolean {
        if (phone.isBlank()) return false
        val localFlag = getLocalBiometricFlag(phone)
        val userFlag = getUser(phone)?.biometricEnabled == true
        return localFlag && userFlag
    }

    fun setBiometricEnabled(phone: String, enabled: Boolean): Result<UserProfile> {
        val users = loadUsersMap()
        val existing = users[phone]
            ?: return Result.failure(IllegalStateException("User not found."))
        val updated = existing.copy(biometricEnabled = enabled)
        users[phone] = updated
        saveUsersMap(users)
        prefs.edit().putBoolean("$KEY_BIOMETRIC_PREFIX$phone", enabled).apply()
        return Result.success(updated)
    }

    // --- Mock Backend API Operations ---

    fun sendOtp(phone: String): Result<String> {
        if (!UpiValidator.isValidPhone(phone)) {
            return Result.failure(IllegalArgumentException("Please enter a valid 10-digit mobile number."))
        }
        setPhone(phone)
        return Result.success("OTP sent (demo: any 4 digits work)")
    }

    fun verifyOtp(phone: String, otp: String, name: String, age: Int): Result<UserProfile> {
        if (!UpiValidator.isValidPhone(phone)) {
            return Result.failure(IllegalArgumentException("Invalid 10-digit mobile number."))
        }
        if (!UpiValidator.isValidOtp(otp)) {
            return Result.failure(IllegalArgumentException("Please enter a 4-digit OTP."))
        }
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter your name."))
        }
        if (!UpiValidator.isEligibleAge(age)) {
            return Result.failure(IllegalArgumentException("Only people aged 60 years or above can register."))
        }

        val users = loadUsersMap()
        val existing = users[phone]
        val updated = if (existing != null) {
            existing.copy(name = cleanName, age = age)
        } else {
            UserProfile(
                phone = phone,
                name = cleanName,
                age = age,
                kycStatus = "pending",
                kycPath = "",
                bank = "",
                balanceRupees = 0L,
                biometricEnabled = false,
                createdAtIso = nowIsoUtc()
            )
        }
        users[phone] = updated
        saveUsersMap(users)
        setPhone(phone)
        return Result.success(updated)
    }

    fun uploadKyc(phone: String, localFilePath: String): Result<UserProfile> {
        val users = loadUsersMap()
        val existing = users[phone]
            ?: return Result.failure(IllegalStateException("User not found."))
        if (localFilePath.isBlank()) {
            return Result.failure(IllegalArgumentException("Please select an Aadhaar card photo."))
        }
        val storagePath = "seniorpay/uploads/$phone/${UUID.randomUUID()}.jpg"
        val updated = existing.copy(
            kycStatus = "verified",
            kycPath = storagePath
        )
        users[phone] = updated
        saveUsersMap(users)
        return Result.success(updated)
    }

    fun selectBank(phone: String, bankName: String): Result<UserProfile> {
        val users = loadUsersMap()
        val existing = users[phone]
            ?: return Result.failure(IllegalStateException("User not found."))

        val isFirstBankSelection = existing.bank.isBlank()
        val updated = if (isFirstBankSelection) {
            val creditTxn = TransactionRecord(
                id = UUID.randomUUID().toString(),
                phone = phone,
                type = TransactionType.CR,
                amountRupees = 25_000L,
                party = "Pension Credit",
                upi = "pension@gov.in",
                createdAtMillis = System.currentTimeMillis()
            )
            val allTxns = loadAllTransactions().toMutableList().apply { add(0, creditTxn) }
            saveAllTransactions(allTxns)
            existing.copy(bank = bankName, balanceRupees = 25_000L)
        } else {
            existing.copy(bank = bankName)
        }

        users[phone] = updated
        saveUsersMap(users)
        return Result.success(updated)
    }

    fun getUser(phone: String): UserProfile? = loadUsersMap()[phone]

    fun getCurrentUser(): UserProfile? {
        val phone = getPhone()
        if (phone.isBlank()) return null
        return getUser(phone)
    }

    fun makePayment(
        phone: String,
        payeeName: String,
        payeeUpi: String,
        amountRupees: Long,
        biometricVerified: Boolean
    ): Result<TransactionRecord> {
        val users = loadUsersMap()
        val user = users[phone]
            ?: return Result.failure(IllegalStateException("User not found."))

        if (!user.biometricEnabled || !getLocalBiometricFlag(phone)) {
            return Result.failure(
                BiometricSetupRequiredException(
                    "Please set up fingerprint first. It is needed for every payment."
                )
            )
        }

        if (!biometricVerified) {
            return Result.failure(SecurityException("Fingerprint not verified. Payment stopped."))
        }

        if (amountRupees <= 0L) {
            return Result.failure(IllegalArgumentException("Amount must be greater than ₹0."))
        }
        if (amountRupees > user.balanceRupees) {
            return Result.failure(IllegalStateException("Not enough balance"))
        }

        val txn = TransactionRecord(
            id = UUID.randomUUID().toString(),
            phone = phone,
            type = TransactionType.DR,
            amountRupees = amountRupees,
            party = payeeName,
            upi = payeeUpi,
            createdAtMillis = System.currentTimeMillis()
        )
        val allTxns = loadAllTransactions().toMutableList().apply { add(0, txn) }
        saveAllTransactions(allTxns)

        users[phone] = user.copy(balanceRupees = user.balanceRupees - amountRupees)
        saveUsersMap(users)
        return Result.success(txn)
    }

    fun getTransactions(phone: String): List<TransactionRecord> {
        return loadAllTransactions()
            .filter { it.phone == phone }
            .sortedByDescending { it.createdAtMillis }
            .take(200)
    }

    fun getMonthlyTotals(phone: String, nowMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = calNow.get(Calendar.YEAR)
        val month = calNow.get(Calendar.MONTH)
        var crTotal = 0L
        var drTotal = 0L
        getTransactions(phone).forEach { txn ->
            val calTxn = Calendar.getInstance().apply { timeInMillis = txn.createdAtMillis }
            if (calTxn.get(Calendar.YEAR) == year && calTxn.get(Calendar.MONTH) == month) {
                if (txn.type == TransactionType.CR) crTotal += txn.amountRupees
                else drTotal += txn.amountRupees
            }
        }
        return crTotal to drTotal
    }

    // --- Assistant Chat History (Soft Delete via cleared=true) ---

    fun getAssistantHistory(phone: String): List<ChatMessage> {
        return loadAllChatMessages()
            .filter { it.phone == phone && !it.cleared }
            .sortedBy { it.createdAtMillis }
    }

    fun saveAssistantExchange(phone: String, userContent: String, assistantContent: String): Pair<ChatMessage, ChatMessage> {
        val now = System.currentTimeMillis()
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            phone = phone,
            role = ChatRole.USER,
            content = userContent,
            createdAtMillis = now,
            cleared = false
        )
        val botMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            phone = phone,
            role = ChatRole.ASSISTANT,
            content = assistantContent,
            createdAtMillis = now + 1L,
            cleared = false
        )
        val all = loadAllChatMessages().toMutableList().apply {
            add(userMsg)
            add(botMsg)
        }
        saveAllChatMessages(all)
        return userMsg to botMsg
    }

    fun clearAssistantHistory(phone: String) {
        val updated = loadAllChatMessages().map { msg ->
            if (msg.phone == phone && !msg.cleared) msg.copy(cleared = true) else msg
        }
        saveAllChatMessages(updated)
    }

    fun getBanks(): List<BankOption> = listOf(
        BankOption("sbi", "SBI", "State Bank of India"),
        BankOption("hdfc", "HDFC", "HDFC Bank"),
        BankOption("icici", "ICICI", "ICICI Bank"),
        BankOption("pnb", "PNB", "Punjab National Bank"),
        BankOption("bob", "BOB", "Bank of Baroda"),
        BankOption("axis", "AXIS", "Axis Bank"),
        BankOption("can", "CAN", "Canara Bank")
    )

    fun getDummyContacts(): List<DummyContact> = listOf(
        DummyContact("Rahul (Son)", "rahul@okhdfc", "rahul@okhdfc"),
        DummyContact("Priya (Daughter)", "priya@okicici", "priya@okicici"),
        DummyContact("Dr. Mehta", "drmehta@oksbi", "drmehta@oksbi"),
        DummyContact("Milkman Raju", "raju.milk@okaxis", "raju.milk@okaxis"),
        DummyContact("Sunita (Maid)", "sunita@ybl", "sunita@ybl")
    )

    private fun loadUsersMap(): MutableMap<String, UserProfile> {
        val raw = prefs.getString(KEY_USERS_JSON, "{}") ?: "{}"
        val obj = JSONObject(raw)
        val map = mutableMapOf<String, UserProfile>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val u = obj.getJSONObject(key)
            map[key] = UserProfile(
                phone = u.getString("phone"),
                name = u.getString("name"),
                age = u.getInt("age"),
                kycStatus = u.optString("kyc_status", "pending"),
                kycPath = u.optString("kyc_path", ""),
                bank = u.optString("bank", ""),
                balanceRupees = u.optLong("balance", 0L),
                biometricEnabled = u.optBoolean("biometric_enabled", false),
                createdAtIso = u.optString("created_at", "")
            )
        }
        return map
    }

    private fun saveUsersMap(users: Map<String, UserProfile>) {
        val obj = JSONObject()
        users.forEach { (phone, u) ->
            obj.put(
                phone,
                JSONObject().apply {
                    put("phone", u.phone)
                    put("name", u.name)
                    put("age", u.age)
                    put("kyc_status", u.kycStatus)
                    put("kyc_path", u.kycPath)
                    put("bank", u.bank)
                    put("balance", u.balanceRupees)
                    put("biometric_enabled", u.biometricEnabled)
                    put("created_at", u.createdAtIso)
                }
            )
        }
        prefs.edit().putString(KEY_USERS_JSON, obj.toString()).apply()
    }

    private fun loadAllTransactions(): List<TransactionRecord> {
        val raw = prefs.getString(KEY_TXNS_JSON, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val result = mutableListOf<TransactionRecord>()
        for (i in 0 until arr.length()) {
            val t = arr.getJSONObject(i)
            result.add(
                TransactionRecord(
                    id = t.getString("id"),
                    phone = t.getString("phone"),
                    type = TransactionType.valueOf(t.getString("type")),
                    amountRupees = t.getLong("amount"),
                    party = t.getString("party"),
                    upi = t.getString("upi"),
                    createdAtMillis = t.getLong("created_at")
                )
            )
        }
        return result
    }

    private fun saveAllTransactions(txns: List<TransactionRecord>) {
        val arr = JSONArray()
        txns.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("phone", t.phone)
                    put("type", t.type.name)
                    put("amount", t.amountRupees)
                    put("party", t.party)
                    put("upi", t.upi)
                    put("created_at", t.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_TXNS_JSON, arr.toString()).apply()
    }

    private fun loadAllChatMessages(): List<ChatMessage> {
        val raw = prefs.getString(KEY_CHAT_JSON, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val result = mutableListOf<ChatMessage>()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            result.add(
                ChatMessage(
                    id = m.getString("id"),
                    phone = m.getString("phone"),
                    role = ChatRole.valueOf(m.getString("role")),
                    content = m.getString("content"),
                    createdAtMillis = m.getLong("created_at"),
                    cleared = m.optBoolean("cleared", false)
                )
            )
        }
        return result
    }

    private fun saveAllChatMessages(messages: List<ChatMessage>) {
        val arr = JSONArray()
        messages.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("phone", m.phone)
                    put("role", m.role.name)
                    put("content", m.content)
                    put("created_at", m.createdAtMillis)
                    put("cleared", m.cleared)
                }
            )
        }
        prefs.edit().putString(KEY_CHAT_JSON, arr.toString()).apply()
    }

    private fun nowIsoUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date())
    }

    companion object {
        private const val PREFS_NAME = "seniorpay_store"
        private const val KEY_PHONE = "phone"
        private const val KEY_LANG = "lang"
        private const val KEY_VOICE_ENABLED = "voice_enabled"
        private const val KEY_ONBOARDED = "onboarded"
        private const val KEY_BIOMETRIC_PREFIX = "biometric_enabled_"
        private const val KEY_USERS_JSON = "users_json"
        private const val KEY_TXNS_JSON = "txns_json"
        private const val KEY_CHAT_JSON = "chat_json"

        @Volatile
        private var instance: UpiRepository? = null

        fun getInstance(context: Context): UpiRepository {
            return instance ?: synchronized(this) {
                instance ?: UpiRepository(context).also { instance = it }
            }
        }
    }
}
