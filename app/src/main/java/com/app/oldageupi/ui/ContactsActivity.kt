package com.app.oldageupi.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.databinding.ActivityContactsBinding
import com.app.oldageupi.databinding.ItemContactRowBinding

class ContactsActivity : BaseActivity() {

    private lateinit var binding: ActivityContactsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityContactsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        binding.btnBack.setOnClickListener { finish() }
        binding.tvContactsHeader.text = if (repo.getLang() == AppLang.HI) {
            getString(R.string.contacts_title_hi)
        } else {
            getString(R.string.contacts_title_en)
        }

        val inflater = LayoutInflater.from(this)
        binding.contactsContainer.removeAllViews()

        repo.getDummyContacts().forEach { contact ->
            val rowBinding = ItemContactRowBinding.inflate(inflater, binding.contactsContainer, false)
            val initials = contact.name.trim().take(1).uppercase()
            rowBinding.tvContactInitials.text = initials
            rowBinding.tvContactName.text = contact.name
            rowBinding.tvContactUpi.text = contact.upi
            attachPressScale(rowBinding.root)
            rowBinding.root.setOnClickListener {
                val intent = Intent(this, PayActivity::class.java).apply {
                    putExtra(PayActivity.EXTRA_PAYEE_NAME, contact.name)
                    putExtra(PayActivity.EXTRA_PAYEE_UPI, contact.upi)
                }
                startActivity(intent)
            }
            binding.contactsContainer.addView(rowBinding.root)
        }
    }
}
