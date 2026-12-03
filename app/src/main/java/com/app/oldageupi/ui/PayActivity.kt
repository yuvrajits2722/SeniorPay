package com.app.oldageupi.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.data.BiometricSetupRequiredException
import com.app.oldageupi.data.SeniorPaySpeech
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.databinding.ActivityPayBinding
import com.app.oldageupi.util.BiometricHelper
import com.app.oldageupi.util.VoiceHelper

class PayActivity : BaseActivity() {

    private lateinit var binding: ActivityPayBinding
    private var voiceHelper: VoiceHelper? = null

    private lateinit var payeeName: String
    private lateinit var payeeUpi: String
    private var fixedAmount: Long? = null

    private var amountStr = ""
    private var amountConfirmed = false
    private var isSpeaking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityPayBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        voiceHelper = VoiceHelper(this)

        payeeName = intent.getStringExtra(EXTRA_PAYEE_NAME) ?: "Merchant"
        payeeUpi = intent.getStringExtra(EXTRA_PAYEE_UPI) ?: "merchant@upi"
        val rawFixed = intent.getLongExtra(EXTRA_FIXED_AMOUNT, -1L)
        fixedAmount = if (rawFixed > 0L) rawFixed else null

        binding.tvPayeeName.text = payeeName
        binding.tvPayeeUpi.text = payeeUpi
        binding.payNowButton.setIconResource(R.drawable.ic_fingerprint)
        binding.paySetupFaceButton.setIconResource(R.drawable.ic_fingerprint)

        binding.btnClosePay.setOnClickListener { finish() }
        attachPressScale(binding.payNowButton, binding.keypadConfirm, binding.paySetupFaceButton)

        binding.paySetupFaceButton.setOnClickListener {
            startActivity(Intent(this, BiometricActivity::class.java))
        }

        val lang = repo.getLang()
        val voiceEnabled = repo.isVoiceEnabled()

        if (fixedAmount != null) {
            val fixed = fixedAmount!!
            amountStr = fixed.toString()
            amountConfirmed = true
            binding.keypadGrid.visibility = View.GONE
            renderAmountAndButton()

            val sentence = SeniorPaySpeech.scanned(fixed, payeeName, lang)
            speakStatus(sentence, lang, voiceEnabled, getString(R.string.status_fixed_amount))
        } else {
            binding.keypadGrid.visibility = View.VISIBLE
            setupKeypad(lang, voiceEnabled)
            renderAmountAndButton()

            val sentence = SeniorPaySpeech.enterAmount(payeeName, lang)
            speakStatus(sentence, lang, voiceEnabled, getString(R.string.status_enter_amount))
        }

        binding.payNowButton.setOnClickListener {
            submitPayment()
        }
    }

    private fun speakStatus(
        sentence: String,
        lang: AppLang,
        voiceEnabled: Boolean,
        settledStatus: String
    ) {
        if (voiceEnabled) {
            isSpeaking = true
            binding.speakingIndicator.text = getString(R.string.status_speaking)
            renderAmountAndButton()
            voiceHelper?.speak(sentence, lang, true) {
                isSpeaking = false
                binding.speakingIndicator.text = settledStatus
                renderAmountAndButton()
            }
        } else {
            isSpeaking = false
            binding.speakingIndicator.text = settledStatus
            renderAmountAndButton()
        }
    }

    private fun setupKeypad(lang: AppLang, voiceEnabled: Boolean) {
        val digitButtons = listOf(
            binding.keypad0 to "0",
            binding.keypad1 to "1",
            binding.keypad2 to "2",
            binding.keypad3 to "3",
            binding.keypad4 to "4",
            binding.keypad5 to "5",
            binding.keypad6 to "6",
            binding.keypad7 to "7",
            binding.keypad8 to "8",
            binding.keypad9 to "9"
        )

        digitButtons.forEach { (btn, digit) ->
            btn.setOnClickListener {
                binding.errorBannerPay.errorBannerRoot.visibility = View.GONE
                if (amountStr.length >= 6) return@setOnClickListener
                if (amountStr.isEmpty() && digit == "0") return@setOnClickListener
                amountStr += digit
                amountConfirmed = false
                binding.speakingIndicator.text = getString(R.string.status_enter_amount)
                renderAmountAndButton()
            }
        }

        binding.keypadBackspace.setOnClickListener {
            binding.errorBannerPay.errorBannerRoot.visibility = View.GONE
            if (amountStr.isNotEmpty()) {
                amountStr = amountStr.dropLast(1)
            }
            amountConfirmed = false
            binding.speakingIndicator.text = getString(R.string.status_enter_amount)
            renderAmountAndButton()
        }

        binding.keypadConfirm.setOnClickListener {
            val amount = amountStr.toLongOrNull() ?: 0L
            if (amount <= 0L) return@setOnClickListener
            amountConfirmed = true
            val sentence = SeniorPaySpeech.entered(amount, lang)
            speakStatus(sentence, lang, voiceEnabled, getString(R.string.status_amount_confirmed))
        }
    }

    private fun renderAmountAndButton() {
        val amount = amountStr.toLongOrNull() ?: 0L
        binding.tvPayAmount.text = UpiValidator.formatIndianRupees(amount)
        binding.payNowButton.text = "Pay ${UpiValidator.formatIndianRupees(amount)}"

        val canPay = amount > 0L && amountConfirmed && !isSpeaking
        binding.payNowButton.isEnabled = canPay
        binding.payNowButton.alpha = if (canPay) 1.0f else 0.4f
    }

    override fun onResume() {
        super.onResume()
        val phone = repo.getPhone()
        val support = BiometricHelper.getSupport(this)
        if (repo.isBiometricReady(phone) && support.ok) {
            binding.paySetupFaceButton.visibility = View.GONE
            binding.errorBannerPay.errorBannerRoot.visibility = View.GONE
        }
    }

    private fun submitPayment() {
        val amount = amountStr.toLongOrNull() ?: 0L
        val phone = repo.getPhone()
        val support = BiometricHelper.getSupport(this)

        if (!support.ok) {
            if (support.reason == "not_enrolled") {
                showError("No fingerprint is registered on this phone. Please register your fingerprint first.")
                binding.paySetupFaceButton.visibility = View.VISIBLE
            } else {
                showError("Fingerprint unlock is not available on this phone. Payment stopped.")
                binding.paySetupFaceButton.visibility = View.GONE
            }
            return
        }

        if (!repo.isBiometricReady(phone)) {
            showError("Please set up fingerprint first. It is needed for every payment.")
            binding.paySetupFaceButton.visibility = View.VISIBLE
            return
        }

        val formattedAmt = UpiValidator.formatIndianRupees(amount)
        BiometricHelper.authenticate(
            activity = this,
            title = "Pay $formattedAmt",
            subtitle = "Confirm $formattedAmt to $payeeName using your fingerprint",
            onSuccess = {
                executePayment(phone, amount)
            },
            onFailure = { reason ->
                val msg = if (!reason.isNullOrBlank()) {
                    "Not recognised ($reason). Payment stopped."
                } else {
                    getString(R.string.pay_biometric_failed)
                }
                showError(msg)
            }
        )
    }

    private fun executePayment(phone: String, amount: Long) {
        repo.makePayment(phone, payeeName, payeeUpi, amount, biometricVerified = true)
            .onSuccess {
                val intent = Intent(this, SuccessActivity::class.java).apply {
                    putExtra(SuccessActivity.EXTRA_PAYEE_NAME, payeeName)
                    putExtra(SuccessActivity.EXTRA_AMOUNT_RUPEES, amount)
                }
                startActivity(intent)
                finish()
            }
            .onFailure { err ->
                showError(err.message ?: getString(R.string.not_enough_balance))
                if (err is BiometricSetupRequiredException) {
                    binding.paySetupFaceButton.visibility = View.VISIBLE
                }
            }
    }

    private fun showError(msg: String) {
        binding.errorBannerPay.tvErrorBannerMessage.text = msg
        binding.errorBannerPay.errorBannerRoot.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        voiceHelper?.shutdown()
        voiceHelper = null
    }

    companion object {
        const val EXTRA_PAYEE_NAME = "extra_payee_name"
        const val EXTRA_PAYEE_UPI = "extra_payee_upi"
        const val EXTRA_FIXED_AMOUNT = "extra_fixed_amount"
    }
}
