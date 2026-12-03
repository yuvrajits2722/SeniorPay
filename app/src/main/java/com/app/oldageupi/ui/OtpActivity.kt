package com.app.oldageupi.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.R
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.databinding.ActivityOtpBinding

class OtpActivity : BaseActivity() {

    private lateinit var binding: ActivityOtpBinding
    private lateinit var phone: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOtpBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main, includeIme = true)

        phone = intent.getStringExtra(EXTRA_PHONE) ?: repo.getPhone()
        binding.tvOtpSent.text = getString(R.string.otp_sent_format, phone)

        attachPressScale(binding.verifyOtpButton)
        binding.btnBack.setOnClickListener { finish() }

        binding.otpBoxesContainer.setOnClickListener {
            binding.otpInput.requestFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(binding.otpInput, 0)
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                renderOtpBoxes()
                validateForm()
            }
        }
        binding.otpInput.addTextChangedListener(watcher)
        binding.nameInput.addTextChangedListener(watcher)
        binding.ageInput.addTextChangedListener(watcher)

        binding.verifyOtpButton.setOnClickListener {
            val otp = binding.otpInput.text?.toString().orEmpty().trim()
            val name = binding.nameInput.text?.toString().orEmpty().trim()
            val age = binding.ageInput.text?.toString().orEmpty().trim().toIntOrNull() ?: 0

            repo.verifyOtp(phone, otp, name, age)
                .onSuccess {
                    startActivity(Intent(this, KycActivity::class.java))
                    finish()
                }
                .onFailure { err ->
                    binding.ageError.tvErrorBannerMessage.text = err.message
                    binding.ageError.errorBannerRoot.visibility = View.VISIBLE
                }
        }

        renderOtpBoxes()
        validateForm()
    }

    private fun renderOtpBoxes() {
        val otp = binding.otpInput.text?.toString().orEmpty()
        val boxes = listOf(binding.otpBox1, binding.otpBox2, binding.otpBox3, binding.otpBox4)
        boxes.forEachIndexed { idx, box ->
            box.text = otp.getOrNull(idx)?.toString().orEmpty()
            box.setBackgroundResource(
                if (idx == otp.length.coerceAtMost(3)) R.drawable.bg_otp_box_active else R.drawable.bg_otp_box
            )
        }
    }

    private fun validateForm() {
        val otp = binding.otpInput.text?.toString().orEmpty().trim()
        val name = binding.nameInput.text?.toString().orEmpty().trim()
        val ageStr = binding.ageInput.text?.toString().orEmpty().trim()
        val age = ageStr.toIntOrNull()

        if (ageStr.length >= 2 && age != null && age < 60) {
            binding.ageError.tvErrorBannerMessage.text = getString(R.string.age_error_under_60)
            binding.ageError.errorBannerRoot.visibility = View.VISIBLE
        } else {
            binding.ageError.errorBannerRoot.visibility = View.GONE
        }

        val ready = UpiValidator.isValidOtp(otp) && name.isNotBlank() && age != null && UpiValidator.isEligibleAge(age)
        binding.verifyOtpButton.isEnabled = ready
        binding.verifyOtpButton.alpha = if (ready) 1.0f else 0.4f
    }

    companion object {
        const val EXTRA_PHONE = "extra_phone"
    }
}
