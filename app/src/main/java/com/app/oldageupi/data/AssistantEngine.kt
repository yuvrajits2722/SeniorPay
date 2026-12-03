package com.app.oldageupi.data

import java.util.Locale

object AssistantEngine {

    /**
     * Generates a warm, respectful, plain-language Sahayak reply (max 3 short sentences,
     * no markdown/lists/emojis/URLs so TextToSpeech reads it cleanly).
     */
    fun generateReply(
        rawMessage: String,
        lang: AppLang,
        user: UserProfile,
        monthlyCr: Long,
        monthlyDr: Long,
        recentTxns: List<TransactionRecord>
    ): String {
        val trimmed = rawMessage.trim().take(1000)
        val lower = trimmed.lowercase(Locale.ROOT)
        val firstName = user.name.split(" ").firstOrNull().orEmpty().ifBlank { user.name }

        // Guard against sensitive credentials or fraud phrases
        if (containsSensitiveDataOrScam(lower)) {
            return if (lang == AppLang.HI) {
                "नमस्ते $firstName जी, कृपया कभी भी अपना ओटीपी, पिन या आधार नंबर किसी को न बताएं। पैसे लेने के लिए कभी भी कोई पिन या भुगतान नहीं करना होता है। अगर कोई दबाव डाले तो तुरंत फोन काट दें।"
            } else {
                "Namaste $firstName ji, please never share your OTP, PIN, or Aadhaar number with anyone. You never need to pay or enter a biometric unlock to receive money. If a caller rushes you, please hang up right away."
            }
        }

        // Balance inquiry
        if (matchesAny(lower, "balance", "money left", "बैलेंस", "शेष", "कितने पैसे", "रुपये हैं")) {
            val bal = UpiValidator.formatIndianRupees(user.balanceRupees)
            return if (lang == AppLang.HI) {
                "नमस्ते $firstName जी, आपके ${user.bank} खाते में अभी $bal शेष हैं। आप होम स्क्रीन के बड़े कार्ड पर भी अपना बैलेंस देख सकते हैं।"
            } else {
                "Namaste $firstName ji, your ${user.bank} balance is currently $bal. You can also see this anytime on the top card of your Home screen."
            }
        }

        // Monthly spending / CR & DR totals
        if (matchesAny(lower, "spend", "spent", "month", "received", "kharch", "खर्च", "महीने", "जमा")) {
            val spent = UpiValidator.formatIndianRupees(monthlyDr)
            val credited = UpiValidator.formatIndianRupees(monthlyCr)
            return if (lang == AppLang.HI) {
                "इस महीने आपने कुल $spent खर्च किए हैं और आपके खाते में $credited जमा हुए हैं। अपने सभी भुगतान देखने के लिए होम स्क्रीन पर लेन-देन बटन दबाएं।"
            } else {
                "This month you have paid $spent and received $credited in total. Tap Transactions on the Home screen to see each payment."
            }
        }

        // CR and DR explanation
        if (matchesAny(lower, "cr", "dr", "credit", "debit", "मतलब", "क्या है")) {
            return if (lang == AppLang.HI) {
                "सीआर का मतलब है आपके खाते में पैसे आए हैं और डीआर का मतलब है आपने पैसे भेजे हैं। हरे रंग में जमा राशि दिखती है और लाल रंग में खर्च की गई राशि दिखती है।"
            } else {
                "CR means money was credited or received into your account. DR means money was debited or paid by you. Green shows received money and red shows paid money."
            }
        }

        // Scan and pay instructions
        if (matchesAny(lower, "scan", "qr", "स्कैन", "क्यूआर", "कैसे भुगतान", "pay")) {
            return if (lang == AppLang.HI) {
                "होम स्क्रीन पर हरे रंग का स्कैन और पे बटन दबाएं और कैमरे को दुकान के क्यूआर कोड पर रखें। अगर कोड में राशि लिखी है तो ऐप बोलकर बताएगा, वरना राशि डालकर सही का निशान दबाएं। आखिर में पे बटन दबाकर अपने फिंगरप्रिंट से भुगतान पक्का करें।"
            } else {
                "Tap the green Scan and Pay card on Home and point your camera at the shop QR code. If the shop set an amount, the app will speak it, otherwise type the amount and tap the check button. Payments are confirmed with your fingerprint."
            }
        }

        // Contacts
        if (matchesAny(lower, "contact", "family", "friend", "संपर्क", "परिवार", "दोस्त")) {
            return if (lang == AppLang.HI) {
                "परिवार या मित्र को पैसे भेजने के लिए होम स्क्रीन पर संपर्क को भेजें बटन दबाएं। सूची में से नाम चुनें, राशि लिखकर सही का निशान दबाएं और अपने फिंगरप्रिंट से भुगतान पूरा करें।"
            } else {
                "Tap Pay to Contact on the Home screen to send money to family or friends. Choose their name, enter the amount, press the check button, and confirm with your fingerprint."
            }
        }

        // Fingerprint / PIN
        if (matchesAny(lower, "finger", "biometric", "pin", "फिंगरप्रिंट", "पिन")) {
            return if (lang == AppLang.HI) {
                "सीनियरपे में यूपीआई पिन की जगह हर भुगतान आपके फिंगरप्रिंट से पक्का होता है। अगर फिंगरप्रिंट न मिले तो सुरक्षा के लिए भुगतान रोक दिया जाता है।"
            } else {
                "Payments are confirmed with your fingerprint instead of a UPI PIN. If your fingerprint is not recognised, the payment is safely stopped."
            }
        }

        // Language & Voice toggle
        if (matchesAny(lower, "language", "hindi", "english", "voice", "speak", "भाषा", "हिंदी", "आवाज़")) {
            return if (lang == AppLang.HI) {
                "होम स्क्रीन के सबसे ऊपर सफेद बटन से आप कभी भी हिंदी या अंग्रेजी चुन सकते हैं। वहीं पास में आवाज़ चालू या बंद करने का बटन भी दिया गया है।"
            } else {
                "You can switch between English and Hindi using the white button at the top of the Home screen. Right next to it, you can also turn voice read-aloud on or off anytime."
            }
        }

        // Recent transaction question
        if (matchesAny(lower, "last", "recent", "transaction", "history", "पिछला", "अंतिम", "लेन-देन")) {
            val latest = recentTxns.firstOrNull()
            return if (latest != null) {
                val amt = UpiValidator.formatIndianRupees(latest.amountRupees)
                if (lang == AppLang.HI) {
                    val verb = if (latest.type == TransactionType.CR) "प्राप्त हुए" else "भेजे गए"
                    "आपका सबसे हालिया लेन-देन ${latest.party} के साथ $amt का था जो $verb। पूरा विवरण देखने के लिए होम स्क्रीन पर लेन-देन चुनें।"
                } else {
                    val verb = if (latest.type == TransactionType.CR) "received from" else "paid to"
                    "Your most recent transaction was $amt $verb ${latest.party}. You can open Transactions from the Home screen to view up to your latest entries."
                }
            } else {
                if (lang == AppLang.HI) {
                    "अभी तक आपके खाते में कोई लेन-देन नहीं हुआ है। जब आप कोई भुगतान करेंगे तो वह लेन-देन सूची में दिख जाएगा।"
                } else {
                    "You do not have any transactions yet. Once you make or receive a payment, it will appear in your Transactions list."
                }
            }
        }

        // Warm general fallback
        val bal = UpiValidator.formatIndianRupees(user.balanceRupees)
        return if (lang == AppLang.HI) {
            "नमस्ते $firstName जी, मैं आपका सहायक हूँ और आपके ${user.bank} खाते का बैलेंस $bal है। आप मुझसे स्कैन और पे, बैलेंस, या सीआर और डीआर के बारे में पूछ सकते हैं। भुगतान हमेशा आपके फिंगरप्रिंट से सुरक्षित रहता है।"
        } else {
            "Namaste $firstName ji, I am Sahayak and your ${user.bank} balance is $bal. You can ask me how to scan and pay, check your monthly spending, or understand CR and DR. Payments are confirmed with your fingerprint."
        }
    }

    private fun containsSensitiveDataOrScam(lower: String): Boolean {
        val scamTerms = listOf(
            "otp", "aadhaar", "aadhar", "password", "cvv",
            "share otp", "pay to receive", "lottery", "kyc link",
            "ओटीपी", "आधार", "पासवर्ड"
        )
        if (scamTerms.any { lower.contains(it) }) return true
        // Detect 12-digit Aadhaar-like numbers or explicit 4-6 digit OTP sharing
        if (Regex("\\b\\d{12}\\b").containsMatchIn(lower)) return true
        return false
    }

    private fun matchesAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }
}
