package com.app.oldageupi.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.databinding.ActivityHomeBinding
import com.app.oldageupi.util.BiometricHelper
import com.app.oldageupi.util.VoiceHelper
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class HomeActivity : BaseActivity() {

    private lateinit var binding: ActivityHomeBinding
    private val imageExecutor = Executors.newSingleThreadExecutor()
    private var voiceHelper: VoiceHelper? = null
    private var isBalanceVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        voiceHelper = VoiceHelper(this)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.topChipsScroll.setPadding(
                16 + bars.left,
                12 + bars.top,
                16 + bars.right,
                0
            )
            v.setPadding(0, 0, 0, bars.bottom)
            insets
        }

        attachPressScale(
            binding.homeSetupFaceCard,
            binding.btnToggleBalance,
            binding.scanPayButton,
            binding.payContactButton,
            binding.transactionsButton,
            binding.assistantButton,
            binding.voiceToggleButton,
            binding.languageToggleButton,
            binding.logoutButton
        )

        loadHeroImage()
        setupActions()
    }

    override fun onResume() {
        super.onResume()
        reloadUserAndRender()
    }

    override fun onStop() {
        super.onStop()
        // Hide balance again when leaving Home for privacy
        isBalanceVisible = false
    }

    private fun setupActions() {
        binding.voiceToggleButton.setOnClickListener {
            val next = !repo.isVoiceEnabled()
            repo.setVoiceEnabled(next)
            renderControls()
        }

        binding.languageToggleButton.setOnClickListener {
            val next = if (repo.getLang() == AppLang.EN) AppLang.HI else AppLang.EN
            repo.setLang(next)
            reloadUserAndRender()
        }

        binding.logoutButton.setOnClickListener {
            performLogout()
        }

        binding.btnToggleBalance.setOnClickListener {
            val user = repo.getCurrentUser() ?: return@setOnClickListener
            isBalanceVisible = !isBalanceVisible
            renderBalance(user.balanceRupees, repo.getLang())
            if (isBalanceVisible && repo.isVoiceEnabled()) {
                val balText = UpiValidator.formatRupeesTextForSpeech(user.balanceRupees, repo.getLang())
                voiceHelper?.speak(balText, repo.getLang(), true)
            }
        }

        binding.scanPayButton.setOnClickListener {
            startActivity(Intent(this, ScanActivity::class.java))
        }

        binding.payContactButton.setOnClickListener {
            startActivity(Intent(this, ContactsActivity::class.java))
        }

        binding.transactionsButton.setOnClickListener {
            startActivity(Intent(this, TransactionsActivity::class.java))
        }

        binding.assistantButton.setOnClickListener {
            startActivity(Intent(this, AssistantActivity::class.java))
        }

        binding.homeSetupFaceCard.setOnClickListener {
            startActivity(Intent(this, BiometricActivity::class.java))
        }
    }

    private fun reloadUserAndRender() {
        val user = repo.getCurrentUser()
        if (user == null) {
            performLogout()
            return
        }
        val lang = repo.getLang()
        val ready = repo.isBiometricReady(user.phone) && BiometricHelper.getSupport(this).ok
        binding.homeSetupFaceCard.visibility = if (ready) View.GONE else View.VISIBLE

        binding.homeUserName.text = user.name
        renderBalance(user.balanceRupees, lang)

        if (lang == AppLang.HI) {
            binding.tvHomeFaceTitle.text = getString(R.string.home_face_card_title_hi)
            binding.tvHomeFaceSub.text = getString(R.string.home_face_card_sub_hi)
            binding.tvHomeNamaste.text = getString(R.string.namaste_hi)
            binding.tvBankBalanceLabel.text = getString(R.string.balance_suffix_hi, user.bank)
            binding.tvScanPayTitle.text = getString(R.string.scan_pay_hi)
            binding.tvScanPaySub.text = getString(R.string.scan_pay_sub_hi)
            binding.tvPayContactTitle.text = getString(R.string.pay_contact_hi)
            binding.tvPayContactSub.text = getString(R.string.pay_contact_sub_hi)
            binding.tvTxnsTitle.text = getString(R.string.transactions_hi)
            binding.tvTxnsSub.text = getString(R.string.transactions_sub_hi)
            binding.tvAssistantTitle.text = getString(R.string.ask_help_hi)
            binding.tvAssistantSub.text = getString(R.string.ask_help_sub_hi)
            binding.logoutButton.text = getString(R.string.logout_hi)
            binding.languageToggleButton.text = "हिंदी"
        } else {
            binding.tvHomeFaceTitle.text = getString(R.string.home_face_card_title_en)
            binding.tvHomeFaceSub.text = getString(R.string.home_face_card_sub_en)
            binding.tvHomeNamaste.text = getString(R.string.namaste_en)
            binding.tvBankBalanceLabel.text = getString(R.string.balance_suffix_en, user.bank)
            binding.tvScanPayTitle.text = getString(R.string.scan_pay_en)
            binding.tvScanPaySub.text = getString(R.string.scan_pay_sub_en)
            binding.tvPayContactTitle.text = getString(R.string.pay_contact_en)
            binding.tvPayContactSub.text = getString(R.string.pay_contact_sub_en)
            binding.tvTxnsTitle.text = getString(R.string.transactions_en)
            binding.tvTxnsSub.text = getString(R.string.transactions_sub_en)
            binding.tvAssistantTitle.text = getString(R.string.ask_help_en)
            binding.tvAssistantSub.text = getString(R.string.ask_help_sub_en)
            binding.logoutButton.text = getString(R.string.logout_en)
            binding.languageToggleButton.text = "English"
        }

        renderControls()
    }

    private fun renderBalance(balanceRupees: Long, lang: AppLang) {
        if (isBalanceVisible) {
            binding.homeBalance.text = UpiValidator.formatIndianRupees(balanceRupees)
            binding.btnToggleBalance.text = getString(
                if (lang == AppLang.HI) R.string.hide_balance_hi else R.string.hide_balance_en
            )
            binding.btnToggleBalance.setIconResource(R.drawable.ic_visibility_off)
        } else {
            binding.homeBalance.text = getString(R.string.balance_hidden)
            binding.btnToggleBalance.text = getString(
                if (lang == AppLang.HI) R.string.view_balance_hi else R.string.view_balance_en
            )
            binding.btnToggleBalance.setIconResource(R.drawable.ic_visibility)
        }
    }

    private fun renderControls() {
        val voiceOn = repo.isVoiceEnabled()
        val lang = repo.getLang()
        if (voiceOn) {
            binding.voiceToggleButton.setIconResource(R.drawable.ic_volume_up)
            binding.voiceToggleButton.text = if (lang == AppLang.HI) "आवाज़ चालू" else "Voice ON"
        } else {
            binding.voiceToggleButton.setIconResource(R.drawable.ic_volume_off)
            binding.voiceToggleButton.text = if (lang == AppLang.HI) "आवाज़ बंद" else "Voice OFF"
        }
    }

    private fun performLogout() {
        isBalanceVisible = false
        repo.logout()
        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    private fun loadHeroImage() {
        val cacheFile = File(cacheDir, "seniorpay_hero.jpg")
        if (cacheFile.exists()) {
            BitmapFactory.decodeFile(cacheFile.absolutePath)?.let { bmp ->
                binding.ivHomeHero.setImageBitmap(bmp)
                return
            }
        }
        imageExecutor.execute {
            try {
                val conn = (URL(HERO_IMAGE_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 8000
                }
                conn.inputStream.use { input ->
                    val bmp = BitmapFactory.decodeStream(input)
                    if (bmp != null) {
                        FileOutputStream(cacheFile).use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                        }
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                binding.ivHomeHero.setImageBitmap(bmp)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Keep warm forest gradient fallback if offline
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        imageExecutor.shutdownNow()
        voiceHelper?.shutdown()
        voiceHelper = null
    }

    companion object {
        private const val HERO_IMAGE_URL =
            "https://images.pexels.com/photos/19811308/pexels-photo-19811308.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940"
    }
}
