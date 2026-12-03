package com.app.oldageupi.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.app.oldageupi.R
import com.app.oldageupi.databinding.ActivityNetworkBinding

class NetworkActivity : BaseActivity() {

    private lateinit var binding: ActivityNetworkBinding
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityNetworkBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        attachPressScale(binding.switchToDataButton, binding.networkContinueButton)

        binding.switchToDataButton.setOnClickListener {
            binding.switchToDataButton.isEnabled = false
            binding.switchToDataButton.alpha = 0.4f
            binding.networkSpinner.visibility = View.VISIBLE

            handler.postDelayed({
                binding.networkSpinner.visibility = View.GONE
                binding.switchToDataButton.visibility = View.GONE
                binding.networkStatusCircle.setBackgroundResource(R.drawable.bg_circle_green)
                binding.ivNetworkIcon.setImageResource(R.drawable.ic_cellular)
                binding.ivNetworkIcon.setColorFilter(ContextCompat.getColor(this, R.color.onSuccess))
                binding.tvNetworkTitle.text = getString(R.string.mobile_data_on)
                binding.tvNetworkBody.visibility = View.GONE
                binding.networkContinueButton.visibility = View.VISIBLE
            }, 1200L)
        }

        binding.networkContinueButton.setOnClickListener {
            startActivity(Intent(this, BankActivity::class.java))
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}
