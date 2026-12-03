package com.app.oldageupi.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.databinding.ActivityBankBinding
import com.app.oldageupi.databinding.ItemBankOptionBinding

class BankActivity : BaseActivity() {

    private lateinit var binding: ActivityBankBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityBankBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        val phone = repo.getPhone()
        val inflater = LayoutInflater.from(this)
        binding.bankListContainer.removeAllViews()

        repo.getBanks().forEach { bank ->
            val rowBinding = ItemBankOptionBinding.inflate(inflater, binding.bankListContainer, false)
            rowBinding.tvBankCode.text = bank.shortCode
            rowBinding.tvBankName.text = bank.name
            attachPressScale(rowBinding.root)
            rowBinding.root.setOnClickListener {
                repo.selectBank(phone, bank.name)
                val biometricIntent = Intent(this, BiometricActivity::class.java).apply {
                    putExtra(BiometricActivity.EXTRA_FROM_ONBOARDING, true)
                }
                startActivity(biometricIntent)
                finish()
            }
            binding.bankListContainer.addView(rowBinding.root)
        }
    }
}
