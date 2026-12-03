package com.app.oldageupi.ui

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.databinding.ActivityLoginBinding
import com.app.oldageupi.databinding.DialogVoicePermissionBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class LoginActivity : BaseActivity() {

    private lateinit var binding: ActivityLoginBinding
    private var showPhoneStep = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main, includeIme = true)

        showPhoneStep = savedInstanceState?.getBoolean(STATE_PHONE_STEP, false) ?: false
        renderStep()

        attachPressScale(binding.loginWithMobileButton, binding.sendOtpButton)

        binding.loginWithMobileButton.setOnClickListener {
            showVoicePermissionDialog()
        }

        binding.phoneInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                binding.errorBannerLogin.errorBannerRoot.visibility = View.GONE
                val valid = UpiValidator.isValidPhone(s?.toString().orEmpty())
                binding.sendOtpButton.isEnabled = valid
                binding.sendOtpButton.alpha = if (valid) 1.0f else 0.4f
            }
        })

        binding.sendOtpButton.setOnClickListener {
            val phone = binding.phoneInput.text?.toString().orEmpty().trim()
            repo.sendOtp(phone)
                .onSuccess {
                    val intent = Intent(this, OtpActivity::class.java).apply {
                        putExtra(OtpActivity.EXTRA_PHONE, phone)
                    }
                    startActivity(intent)
                }
                .onFailure { err ->
                    binding.errorBannerLogin.tvErrorBannerMessage.text = err.message
                    binding.errorBannerLogin.errorBannerRoot.visibility = View.VISIBLE
                }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_PHONE_STEP, showPhoneStep)
    }

    private fun showVoicePermissionDialog() {
        val modalBinding = DialogVoicePermissionBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(this)
            .setView(modalBinding.root)
            .setCancelable(false)
            .create()

        modalBinding.permissionAllowButton.setOnClickListener {
            repo.setVoiceEnabled(true)
            dialog.dismiss()
            showPhoneStep = true
            renderStep()
        }

        modalBinding.permissionDenyButton.setOnClickListener {
            repo.setVoiceEnabled(false)
            dialog.dismiss()
            showPhoneStep = true
            renderStep()
        }

        dialog.show()
    }

    private fun renderStep() {
        binding.layoutWelcome.visibility = if (showPhoneStep) View.GONE else View.VISIBLE
        binding.layoutPhoneEntry.visibility = if (showPhoneStep) View.VISIBLE else View.GONE
        if (showPhoneStep) {
            binding.phoneInput.requestFocus()
        }
    }

    companion object {
        private const val STATE_PHONE_STEP = "state_phone_step"
    }
}
