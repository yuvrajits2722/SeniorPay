package com.app.oldageupi.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.animation.OvershootInterpolator
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.data.SeniorPaySpeech
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.databinding.ActivitySuccessBinding
import com.app.oldageupi.util.VoiceHelper

class SuccessActivity : BaseActivity() {

    private lateinit var binding: ActivitySuccessBinding
    private var voiceHelper: VoiceHelper? = null
    private val autoReturnHandler = Handler(Looper.getMainLooper())
    private val autoReturnRunnable = Runnable { goHome() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivitySuccessBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        voiceHelper = VoiceHelper(this)
        attachPressScale(binding.backHomeButton)

        val payeeName = intent.getStringExtra(EXTRA_PAYEE_NAME) ?: "Payee"
        val amount = intent.getLongExtra(EXTRA_AMOUNT_RUPEES, 0L)
        val lang = repo.getLang()

        // ZoomIn animation on green check circle
        binding.successCheckCircle.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(420L)
            .setInterpolator(OvershootInterpolator(1.4f))
            .start()

        binding.tvSuccessAmount.text = UpiValidator.formatIndianRupees(amount)
        binding.tvSuccessPayee.text = payeeName

        if (lang == AppLang.HI) {
            binding.paymentSuccessTitle.text = getString(R.string.payment_successful_hi)
            binding.tvPaidToLabel.text = getString(R.string.paid_to_hi)
            binding.backHomeButton.text = getString(R.string.back_to_home_hi)
        } else {
            binding.paymentSuccessTitle.text = getString(R.string.payment_successful_en)
            binding.tvPaidToLabel.text = getString(R.string.paid_to_en)
            binding.backHomeButton.text = getString(R.string.back_to_home_en)
        }

        val sentence = SeniorPaySpeech.paid(amount, payeeName, lang)
        binding.successVoiceMessage.text = sentence

        binding.backHomeButton.setOnClickListener {
            goHome()
        }

        // Speak sentence, then wait 2.5s before returning to Home automatically
        voiceHelper?.speak(sentence, lang, repo.isVoiceEnabled()) {
            if (!isFinishing && !isDestroyed) {
                autoReturnHandler.postDelayed(autoReturnRunnable, 2500L)
            }
        }
    }

    private fun goHome() {
        autoReturnHandler.removeCallbacks(autoReturnRunnable)
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        autoReturnHandler.removeCallbacks(autoReturnRunnable)
        voiceHelper?.shutdown()
        voiceHelper = null
    }

    companion object {
        const val EXTRA_PAYEE_NAME = "extra_payee_name"
        const val EXTRA_AMOUNT_RUPEES = "extra_amount_rupees"
    }
}
