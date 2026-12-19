package com.example.strukpintar.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.strukpintar.R
import com.example.strukpintar.databinding.ActivityScanBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.io.File

/**
 * Mengambil gambar struk lewat implicit intent (kamera atau pemilih gambar),
 * menampilkan pratinjau, menjalankan OCR, lalu membuka ReviewActivity (explicit intent) dengan hasilnya.
 */
class ScanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanBinding
    private val viewModel: ScanViewModel by viewModels()
    private var scanAnimator: ObjectAnimator? = null

    // Implicit intent #1: ACTION_IMAGE_CAPTURE (kamera). Foto ditulis ke Uri milik FileProvider kita.
    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = viewModel.pendingCameraUri
        if (success && uri != null) {
            viewModel.process(uri)
        } else {
            Log.d(ScanViewModel.TAG, "Pengambilan foto dibatalkan")
        }
    }

    // Implicit intent #2: ACTION_GET_CONTENT (pemilih gambar / galeri).
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.process(uri) else Log.d(ScanViewModel.TAG, "Pemilihan gambar dibatalkan")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityScanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarPadding()
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle(R.string.title_scan)

        binding.btnCamera.setOnClickListener { launchCamera() }
        binding.btnGallery.setOnClickListener { pickImage.launch("image/*") }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it) } }
                launch {
                    viewModel.image.collect { bitmap ->
                        binding.ivPreview.setImageBitmap(bitmap)
                        binding.tvPlaceholder.visibility = if (bitmap == null) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.results.collect { result ->
                        val receipt = result.receipt
                        // Explicit intent + extras berisi hasil OCR.
                        startActivity(
                            ReviewActivity.intentForScan(
                                context = this@ScanActivity,
                                store = receipt.storeName,
                                total = receipt.total,
                                dateEpochDay = receipt.date?.toEpochDay(),
                                category = result.category,
                                items = receipt.items,
                                previewPath = result.previewPath
                            )
                        )
                    }
                }
            }
        }
    }

    private fun launchCamera() {
        try {
            val dir = File(cacheDir, "images").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() } // buang foto lama agar cache tidak menumpuk
            val file = File(dir, "struk_${System.currentTimeMillis()}.jpg")
            val uri: Uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            viewModel.pendingCameraUri = uri
            takePicture.launch(uri)
        } catch (e: ActivityNotFoundException) {
            Log.e(ScanViewModel.TAG, "Tidak ada aplikasi kamera", e)
            Snackbar.make(binding.root, R.string.error_no_camera, Snackbar.LENGTH_LONG).show()
        }
    }

    private fun render(state: ScanState) {
        val loading = state == ScanState.Loading
        binding.loadingOverlay.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnCamera.isEnabled = !loading
        binding.btnGallery.isEnabled = !loading
        if (loading) startScanAnimation() else stopScanAnimation()

        if (state is ScanState.Error) {
            Snackbar.make(binding.root, state.messageRes, Snackbar.LENGTH_LONG)
                .setAction(R.string.action_ok) { viewModel.clearError() }
                .addCallback(object : Snackbar.Callback() {
                    override fun onDismissed(transientBottomBar: Snackbar?, event: Int) = viewModel.clearError()
                })
                .show()
        }
    }

    /** Garis pemindai yang bergerak naik-turun di atas pratinjau selama OCR berjalan. */
    private fun startScanAnimation() {
        if (scanAnimator?.isRunning == true) return
        binding.previewContainer.post {
            val travel = (binding.previewContainer.height - binding.scanLine.height).toFloat()
            scanAnimator = ObjectAnimator.ofFloat(binding.scanLine, View.TRANSLATION_Y, 0f, travel).apply {
                duration = 1400
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = LinearInterpolator()
                start()
            }
        }
    }

    private fun stopScanAnimation() {
        scanAnimator?.cancel()
        scanAnimator = null
    }

    override fun onDestroy() {
        stopScanAnimation()
        super.onDestroy()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
