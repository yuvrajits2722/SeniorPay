package com.app.oldageupi.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.app.oldageupi.R
import com.app.oldageupi.databinding.ActivityKycBinding
import java.io.File

class KycActivity : BaseActivity() {

    private lateinit var binding: ActivityKycBinding
    private var selectedImageUri: Uri? = null
    private var pendingCameraUri: Uri? = null
    private var isVerified = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            binding.errorBannerKyc.errorBannerRoot.visibility = View.GONE
            binding.btnOpenSettingsKyc.visibility = View.GONE
            launchCamera()
        } else {
            showPermissionError()
        }
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            onImageChosen(pendingCameraUri!!)
        }
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImageChosen(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityKycBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        attachPressScale(
            binding.kycCameraButton,
            binding.kycGalleryButton,
            binding.kycUploadButton,
            binding.kycContinueButton,
            binding.btnOpenSettingsKyc
        )

        binding.kycCameraButton.setOnClickListener {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                launchCamera()
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        binding.kycGalleryButton.setOnClickListener {
            binding.errorBannerKyc.errorBannerRoot.visibility = View.GONE
            binding.btnOpenSettingsKyc.visibility = View.GONE
            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        binding.btnOpenSettingsKyc.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
            )
            startActivity(intent)
        }

        binding.kycUploadButton.setOnClickListener {
            val uri = selectedImageUri ?: return@setOnClickListener
            val phone = repo.getPhone()
            repo.uploadKyc(phone, uri.toString())
                .onSuccess {
                    isVerified = true
                    binding.kycUploadButton.visibility = View.GONE
                    binding.kycVerifiedBanner.visibility = View.VISIBLE
                    binding.kycContinueButton.visibility = View.VISIBLE
                }
                .onFailure { err ->
                    binding.errorBannerKyc.tvErrorBannerMessage.text = err.message
                    binding.errorBannerKyc.errorBannerRoot.visibility = View.VISIBLE
                }
        }

        binding.kycContinueButton.setOnClickListener {
            startActivity(Intent(this, NetworkActivity::class.java))
            finish()
        }
    }

    private fun launchCamera() {
        val file = File(cacheDir, "aadhaar_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    private fun onImageChosen(uri: Uri) {
        selectedImageUri = uri
        binding.kycPlaceholderGroup.visibility = View.GONE
        binding.ivKycPreview.visibility = View.VISIBLE
        binding.ivKycPreview.setImageURI(uri)
        binding.errorBannerKyc.errorBannerRoot.visibility = View.GONE
        binding.btnOpenSettingsKyc.visibility = View.GONE
        if (!isVerified) {
            binding.kycUploadButton.visibility = View.VISIBLE
        }
    }

    private fun showPermissionError() {
        binding.errorBannerKyc.tvErrorBannerMessage.text = getString(R.string.camera_permission_denied)
        binding.errorBannerKyc.errorBannerRoot.visibility = View.VISIBLE
        binding.btnOpenSettingsKyc.visibility = View.VISIBLE
    }
}
