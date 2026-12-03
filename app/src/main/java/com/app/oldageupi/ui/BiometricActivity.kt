package com.app.oldageupi.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.R
import com.app.oldageupi.databinding.ActivityBiometricBinding
import com.app.oldageupi.util.BiometricHelper

class BiometricActivity : BaseActivity() {

    private lateinit var binding: ActivityBiometricBinding
    private var fromOnboarding = false
    private var setupCompleted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityBiometricBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        fromOnboarding = intent.getBooleanExtra(EXTRA_FROM_ONBOARDING, false)

        binding.ivBiometricIcon.setImageResource(R.drawable.ic_fingerprint)
        binding.biometricTitle.text = getString(R.string.biometric_title_fp)
        binding.biometricSetupButton.text = getString(R.string.biometric_setup_cta)
        binding.tvBiometricBody.text =
            "Use your fingerprint instead of a UPI PIN. You will be asked for your fingerprint on every payment."

        binding.tvBiometricStep.text = getString(
            if (fromOnboarding) R.string.biometric_step_onboarding else R.string.biometric_step_security
        )
        binding.biometricLaterButton.visibility = if (fromOnboarding) View.VISIBLE else View.GONE

        attachPressScale(
            binding.biometricSetupButton,
            binding.biometricLaterButton,
            binding.biometricContinueButton,
            binding.biometricOpenSettingsButton
        )

        binding.biometricSetupButton.setOnClickListener {
            startFingerprintSetup()
        }

        binding.biometricOpenSettingsButton.setOnClickListener {
            openDeviceSecuritySettings()
        }

        binding.biometricLaterButton.setOnClickListener {
            repo.setOnboarded(true)
            goToNextStep()
        }

        binding.biometricContinueButton.setOnClickListener {
            if (fromOnboarding) {
                repo.setOnboarded(true)
            }
            goToNextStep()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!setupCompleted && BiometricHelper.getSupport(this).ok) {
            binding.biometricError.errorBannerRoot.visibility = View.GONE
            binding.biometricOpenSettingsButton.visibility = View.GONE
        }
    }

    private fun startFingerprintSetup() {
        binding.biometricError.errorBannerRoot.visibility = View.GONE
        binding.biometricOpenSettingsButton.visibility = View.GONE

        val support = BiometricHelper.getSupport(this)
        if (!support.ok) {
            if (support.reason == "no_hardware") {
                showError("This phone does not have a fingerprint sensor. Payments need fingerprint unlock.", showSettings = false)
            } else {
                showError(
                    "No fingerprint is registered on this phone. Please add a fingerprint in Phone Settings, then try again.",
                    showSettings = true
                )
            }
            return
        }

        BiometricHelper.authenticate(
            activity = this,
            title = "Set up SeniorPay payments",
            subtitle = "Confirm with your fingerprint",
            onSuccess = {
                val phone = repo.getPhone()
                repo.setBiometricEnabled(phone, true)
                    .onSuccess {
                        showSuccessState()
                    }
                    .onFailure { err ->
                        showError(err.message ?: getString(R.string.biometric_not_recognised), showSettings = false)
                    }
            },
            onFailure = { reason ->
                val msg = if (!reason.isNullOrBlank()) {
                    "Not recognised ($reason). Please try again."
                } else {
                    getString(R.string.biometric_not_recognised)
                }
                showError(msg, showSettings = false)
            }
        )
    }

    private fun showSuccessState() {
        setupCompleted = true
        binding.biometricError.errorBannerRoot.visibility = View.GONE
        binding.biometricOpenSettingsButton.visibility = View.GONE
        binding.biometricSetupButton.visibility = View.GONE
        binding.biometricLaterButton.visibility = View.GONE

        binding.ivBiometricIcon.setImageResource(R.drawable.ic_check)
        binding.biometricTitle.text = getString(R.string.biometric_ready_title)
        binding.tvBiometricBody.text =
            "From now on, every payment is confirmed with your fingerprint. No UPI PIN to remember."
        binding.biometricContinueButton.text = getString(
            if (fromOnboarding) R.string.biometric_go_home else R.string.continue_cta
        )
        binding.biometricContinueButton.visibility = View.VISIBLE
    }

    private fun showError(message: String, showSettings: Boolean) {
        binding.biometricError.tvErrorBannerMessage.text = message
        binding.biometricError.errorBannerRoot.visibility = View.VISIBLE
        binding.biometricOpenSettingsButton.visibility = if (showSettings) View.VISIBLE else View.GONE
    }

    private fun openDeviceSecuritySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BiometricHelper.ALLOWED_AUTHENTICATORS
                )
            }
            if (enrollIntent.resolveActivity(packageManager) != null) {
                startActivity(enrollIntent)
                return
            }
        }
        val secIntent = Intent(Settings.ACTION_SECURITY_SETTINGS)
        if (secIntent.resolveActivity(packageManager) != null) {
            startActivity(secIntent)
        } else {
            val appIntent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
            startActivity(appIntent)
        }
    }

    private fun goToNextStep() {
        if (fromOnboarding) {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
        } else {
            finish()
        }
    }

    companion object {
        const val EXTRA_FROM_ONBOARDING = "extra_from_onboarding"
    }
}
