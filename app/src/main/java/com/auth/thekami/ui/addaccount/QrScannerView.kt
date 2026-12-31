package com.auth.thekami.ui.addaccount

import com.auth.thekami.R
import androidx.compose.ui.res.stringResource
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.material3.Button
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun QrScannerView(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onQrCodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onDetected by rememberUpdatedState(onQrCodeDetected)
    val analyzing by rememberUpdatedState(enabled)
    val previewView = remember(context) { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    var error by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var multiple by remember { mutableStateOf(false) }

    if (previewSize != IntSize.Zero) DisposableEffect(previewView, lifecycleOwner, previewSize, retry) {
        val cameraExecutor = Executors.newSingleThreadExecutor()
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        error = false
        multiple = false
        var failures = 0
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var disposed = false
        var lastValue: String? = null
        var lastTime = 0L
        var unbind: (() -> Unit)? = null

        cameraProviderFuture.addListener({
            if (disposed) return@addListener
            val cameraProvider = try { cameraProviderFuture.get() } catch (_: Exception) {
                error = true
                return@addListener
            }
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val imageAnalysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                try {
                    val image = imageProxy.image
                    if (!analyzing || image == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val rotation = imageProxy.imageInfo.rotationDegrees
                    val crop = imageProxy.cropRect
                    val input = InputImage.fromMediaImage(image, rotation)
                    val frame = ScanFrame(imageProxy.width, imageProxy.height, rotation,
                        crop.left, crop.top, crop.right, crop.bottom)
                    scanner.process(input).addOnSuccessListener { barcodes ->
                        if (disposed || !analyzing) return@addOnSuccessListener
                        failures = 0
                        error = false
                        // Both use cases share the centered viewport. ML Kit reports upright coordinates.
                        val inside = barcodes.mapNotNull { barcode ->
                            val bounds = barcode.boundingBox ?: return@mapNotNull null
                            if (frame.contains(bounds.exactCenterX(), bounds.exactCenterY())) barcode.rawValue else null
                        }.distinct()
                        multiple = inside.size > 1
                        val value = inside.singleOrNull()
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (!disposed && analyzing && value != null && (value != lastValue || now - lastTime > 1_500L)) {
                            lastValue = value
                            lastTime = now
                            onDetected(value)
                        }
                    }.addOnFailureListener {
                        if (!disposed && ++failures >= 3) error = true
                    }.addOnCompleteListener { imageProxy.close() }
                } catch (_: Exception) {
                    imageProxy.close()
                    previewView.post { if (!disposed) error = true }
                }
            }

            try {
                val group = UseCaseGroup.Builder().addUseCase(preview).addUseCase(imageAnalysis)
                    .setViewPort(checkNotNull(previewView.viewPort)).build()
                cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, group)
                unbind = { imageAnalysis.clearAnalyzer(); cameraProvider.unbind(preview, imageAnalysis) }
            } catch (_: Exception) {
                imageAnalysis.clearAnalyzer()
                error = true
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            unbind?.invoke()
            scanner.close()
            cameraExecutor.shutdown()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AndroidView(modifier = Modifier.fillMaxSize().onSizeChanged { previewSize = it }, factory = { previewView })

        ScanFrameOverlay()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
        ) {
            Text(
                text = stringResource(when {
                    error -> R.string.camera_error
                    multiple -> R.string.one_qr_at_time
                    else -> R.string.align_qr
                }),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small).padding(8.dp),
                style = MaterialTheme.typography.bodyLarge
            )
            if (error) Button({ retry++ }, enabled = enabled) { Text(stringResource(R.string.try_again_action)) }
        }
    }
}

@Composable
private fun ScanFrameOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val frameSize = size.minDimension * ScanFrame.Fraction
        val left = (size.width - frameSize) / 2f
        val top = (size.height - frameSize) / 2f

        drawRoundRect(
            color = Color.White,
            topLeft = androidx.compose.ui.geometry.Offset(left, top),
            size = androidx.compose.ui.geometry.Size(frameSize, frameSize),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
    }
}
