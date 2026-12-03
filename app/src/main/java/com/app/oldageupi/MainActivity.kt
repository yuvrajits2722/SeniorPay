package com.app.oldageupi

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import com.app.oldageupi.databinding.ActivityMainBinding
import com.app.oldageupi.ui.BaseActivity
import com.app.oldageupi.ui.HomeActivity
import com.app.oldageupi.ui.LoginActivity

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        val phone = repo.getPhone()
        val onboarded = repo.isOnboarded()
        val userExists = phone.isNotBlank() && repo.getUser(phone) != null

        val target = if (onboarded && userExists) {
            HomeActivity::class.java
        } else {
            LoginActivity::class.java
        }
        startActivity(Intent(this, target))
        finish()
    }
}
