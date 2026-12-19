package com.example.strukpintar.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import android.net.Uri
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.graphics.scale
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.strukpintar.ocr.ImageEnhancer
import com.example.strukpintar.ocr.OcrEngine
import com.example.strukpintar.parser.CategoryGuesser
import com.example.strukpintar.parser.ParsedReceipt
import com.example.strukpintar.parser.Category
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

sealed interface ScanState {
    data object Idle : ScanState
    data object Loading : ScanState
    data class Error(val messageRes: Int) : ScanState
}

/** Event sekali jalan: OCR selesai, buka form dengan hasilnya. */
data class OcrResult(val receipt: ParsedReceipt, val category: Category, val previewPath: String?)

class ScanViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val _image = MutableStateFlow<Bitmap?>(null)
    val image: StateFlow<Bitmap?> = _image.asStateFlow()

    private val _results = Channel<OcrResult>(Channel.BUFFERED)
    val results = _results.receiveAsFlow()

    /** Uri file tujuan foto kamera; disimpan di sini agar selamat dari rotasi layar. */
    var pendingCameraUri: Uri? = null

    fun clearError() {
        if (_state.value is ScanState.Error) _state.value = ScanState.Idle
    }

    /** Alur utama: decode gambar -> OCR (ML Kit) -> parse -> tebak kategori -> kirim hasil. */
    fun process(uri: Uri) {
        if (_state.value == ScanState.Loading) return
        _state.value = ScanState.Loading
        Log.d(TAG, "Mulai memproses gambar: $uri")

        viewModelScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { decode(uri) }
                _image.value = bitmap
                Log.d(TAG, "Gambar didecode: ${bitmap.width}x${bitmap.height}")

                var best = read(bitmap, "asli")

                // Bacaan pertama lemah (total atau item kosong)? Coba sekali lagi dengan kontras diperkuat
                // (foto struk thermal yang memudar) dan pakai yang hasilnya lebih lengkap.
                if (best == null || best.receipt.worthSecondLook) {
                    val enhanced = withContext(Dispatchers.Default) { ImageEnhancer.enhance(bitmap) }
                    if (enhanced != null) {
                        val second = read(enhanced, "kontras diperkuat")
                        if (second != null && (best == null || second.receipt.quality > best.receipt.quality)) {
                            Log.i(TAG, "Bacaan kedua lebih baik (skor ${second.receipt.quality} vs ${best?.receipt?.quality}); dipakai")
                            best = second
                        }
                    }
                }

                if (best == null) {
                    // Tidak ada tulisan sama sekali: lebih berguna meminta foto ulang daripada membuka form kosong.
                    Log.w(TAG, "OCR tidak menemukan teks sama sekali")
                    _state.value = ScanState.Error(com.example.strukpintar.R.string.error_no_text)
                    return@launch
                }
                val receipt = best.receipt
                val category = CategoryGuesser.guess(receipt.storeName, best.text)
                Log.i(TAG, "Hasil akhir: $receipt kategori=$category")

                val previewPath = withContext(Dispatchers.IO) { savePreview(bitmap) }
                _state.value = ScanState.Idle
                _results.send(OcrResult(receipt, category, previewPath))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memproses struk", e)
                _state.value = ScanState.Error(com.example.strukpintar.R.string.error_scan_failed)
            }
        }
    }

    /** Hasil satu kali pembacaan: teks mentah + hasil parse. */
    private class Reading(val text: String, val receipt: ParsedReceipt)

    /** OCR + parse satu gambar. null bila OCR tidak menemukan teks sama sekali. */
    private suspend fun read(bitmap: Bitmap, label: String): Reading? {
        val startedAt = System.currentTimeMillis()
        val text = OcrEngine.recognize(bitmap)
        Log.d(TAG, "OCR ($label) selesai dalam ${System.currentTimeMillis() - startedAt} ms, ${text.length} karakter")
        Log.d(TAG, "Teks mentah OCR ($label):\n$text")
        if (text.isBlank()) return null
        val receipt = withContext(Dispatchers.Default) {
            com.example.strukpintar.parser.ReceiptParser.parse(text) { Log.d(TAG, it) }
        }
        return Reading(text, receipt)
    }

    /** Simpan salinan foto (sisi terpanjang <= 1600 px) agar form Review bisa menampilkannya. */
    private fun savePreview(bitmap: Bitmap): String? = try {
        val dir = File(getApplication<Application>().cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "preview_last.jpg")
        val longest = max(bitmap.width, bitmap.height)
        val scaled = if (longest > PREVIEW_SIDE) {
            val k = PREVIEW_SIDE.toFloat() / longest
            bitmap.scale((bitmap.width * k).toInt(), (bitmap.height * k).toInt())
        } else bitmap
        file.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        file.path
    } catch (e: Exception) {
        Log.w(TAG, "Pratinjau tidak dapat disimpan", e)
        null
    }

    /** Decode dengan batas sisi terpanjang agar tidak kehabisan memori, dan putar sesuai EXIF. */
    private fun decode(uri: Uri): Bitmap =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decodeWithImageDecoder(uri) else decodeLegacy(uri)

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(getApplication<Application>().contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // ImageDecoder otomatis memutar sesuai EXIF
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_SIDE) {
                val scale = MAX_SIDE.toFloat() / longest
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
            }
        }
    }

    /** Untuk Android 8.0-8.1 (API 26-27) yang belum punya ImageDecoder. */
    private fun decodeLegacy(uri: Uri): Bitmap {
        val resolver = getApplication<Application>().contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IllegalStateException("Gambar tidak dapat dibuka: $uri")

        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return decoded
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    }

    companion object {
        const val TAG = "StrukPintar/OCR"
        private const val MAX_SIDE = 3072
        private const val PREVIEW_SIDE = 1600
    }
}
