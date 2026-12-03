package com.app.oldageupi.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.app.oldageupi.R
import com.app.oldageupi.data.AppLang
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.databinding.ActivityScanBinding
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ScanActivity : BaseActivity() {

    private lateinit var binding: ActivityScanBinding
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val handledQr = AtomicBoolean(false)
    private var askedPermissionOnce = false

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            renderCameraState()
        } else {
            askedPermissionOnce = true
            renderCameraState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityScanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySafeInsets(binding.main)

        attachPressScale(
            binding.btnAllowCamera,
            binding.demoQrAmountButton,
            binding.demoQrPlainButton
        )

        binding.btnBack.setOnClickListener { finish() }

        val isHindi = repo.getLang() == AppLang.HI
        binding.tvScanHeader.text = getString(if (isHindi) R.string.scan_title_hi else R.string.scan_title_en)
        binding.tvScanHint.text = getString(if (isHindi) R.string.scan_hint_hi else R.string.scan_hint_en)
        binding.tvCameraPermMessage.text = getString(
            if (isHindi) R.string.scan_perm_box_hi else R.string.scan_perm_box_en
        )

        binding.btnAllowCamera.setOnClickListener {
            val permanentlyDenied = askedPermissionOnce &&
                !ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)
            if (permanentlyDenied) {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null)
                )
                startActivity(intent)
            } else {
                requestCameraPermission.launch(Manifest.permission.CAMERA)
            }
        }

        binding.demoQrAmountButton.setOnClickListener {
            handleScannedString("upi://pay?pa=ramesh.kirana@okaxis&pn=Ramesh%20Kirana%20Store&am=250")
        }

        binding.demoQrPlainButton.setOnClickListener {
            handleScannedString("upi://pay?pa=sharma.medicals@oksbi&pn=Sharma%20Medicals")
        }

        renderCameraState()
    }

    override fun onResume() {
        super.onResume()
        renderCameraState()
    }

    private fun renderCameraState() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            binding.cameraPermissionBox.visibility = View.GONE
            binding.cameraPreview.visibility = View.VISIBLE
            startCameraScanner()
        } else {
            binding.cameraPreview.visibility = View.GONE
            binding.cameraPermissionBox.visibility = View.VISIBLE
            val permanentlyDenied = askedPermissionOnce &&
                !ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)
            binding.btnAllowCamera.text = getString(
                if (permanentlyDenied) R.string.open_settings else R.string.allow_camera
            )
        }
    }

    @OptIn(ExperimentalGetImage::class)
    private fun startCameraScanner() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = binding.cameraPreview.surfaceProvider
                }

                val options = BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .build()
                val scanner = BarcodeScanning.getClient(options)

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null && !handledQr.get()) {
                        val image = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )
                        scanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstOrNull()?.rawValue
                                if (!raw.isNullOrBlank() && handledQr.compareAndSet(false, true)) {
                                    runOnUiThread {
                                        handleScannedString(raw)
                                    }
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (_: Exception) {
                // Keep demo QR fallback accessible even if device/emulator has no back camera
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun handleScannedString(rawQr: String) {
        val parsed = UpiValidator.parseUpiQr(rawQr)
        if (parsed == null) {
            handledQr.set(false)
            binding.errorBannerScan.tvErrorBannerMessage.text = getString(R.string.invalid_qr_error)
            binding.errorBannerScan.errorBannerRoot.visibility = View.VISIBLE
            return
        }

        binding.errorBannerScan.errorBannerRoot.visibility = View.GONE
        val intent = Intent(this, PayActivity::class.java).apply {
            putExtra(PayActivity.EXTRA_PAYEE_NAME, parsed.payeeName)
            putExtra(PayActivity.EXTRA_PAYEE_UPI, parsed.payeeUpi)
            if (parsed.amountRupees != null) {
                putExtra(PayActivity.EXTRA_FIXED_AMOUNT, parsed.amountRupees)
            }
        }
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
