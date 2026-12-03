package com.app.oldageupi.data

object SeniorPaySpeech {

    fun scanned(amount: Long, name: String, lang: AppLang): String {
        return if (lang == AppLang.HI) {
            "$name को $amount रुपये भेजने हैं। भुगतान करने के लिए पे बटन दबाइए।"
        } else {
            "Amount $amount rupees to be paid to $name. Press the Pay button to continue."
        }
    }

    fun entered(amount: Long, lang: AppLang): String {
        return if (lang == AppLang.HI) {
            "आपने $amount रुपये डाले हैं।"
        } else {
            "You have entered $amount rupees."
        }
    }

    fun paid(amount: Long, name: String, lang: AppLang): String {
        return if (lang == AppLang.HI) {
            "$amount रुपये $name को भेज दिए गए हैं।"
        } else {
            "Amount $amount rupees has been paid to $name."
        }
    }

    fun enterAmount(name: String, lang: AppLang): String {
        return if (lang == AppLang.HI) {
            "$name को भुगतान। कृपया राशि डालिए।"
        } else {
            "Paying $name. Please enter the amount."
        }
    }
}
