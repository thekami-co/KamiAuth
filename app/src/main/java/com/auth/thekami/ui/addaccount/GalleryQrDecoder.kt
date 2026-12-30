package com.auth.thekami.ui.addaccount

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Decodes a QR code from a still image picked from the user's gallery. */
object GalleryQrDecoder {

    suspend fun decode(context: Context, imageUri: Uri): List<String>? = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            try {
                val inputImage = InputImage.fromFilePath(context, imageUri)
                val options = BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .build()
                val scanner = BarcodeScanning.getClient(options)

                try {
                    scanner.process(inputImage).addOnCompleteListener { task ->
                        try {
                            val value = if (task.isSuccessful) task.result
                                .sortedWith(compareBy({ it.boundingBox?.top }, { it.boundingBox?.left }))
                                .mapNotNull { it.rawValue }.distinct().takeIf { it.isNotEmpty() } else null
                            if (continuation.isActive) continuation.resume(value)
                        } finally { scanner.close() }
                    }
                } catch (e: Exception) {
                    scanner.close()
                    throw e
                }
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }
}
