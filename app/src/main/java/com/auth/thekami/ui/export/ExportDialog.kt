package com.auth.thekami.ui.export

import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.auth.thekami.qr.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun ExportDialog(
    qrBatches: List<String>,
    currentBatchIndex: Int,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit
) {
    val currentQr = qrBatches.getOrNull(currentBatchIndex)
    var animated by remember { mutableStateOf(true) }
    var bitmap by remember(currentQr) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(currentQr) {
        failed = false
        bitmap = currentQr?.let { withContext(Dispatchers.Default) { QrCodeGenerator.generate(it) } }
        failed = bitmap == null
    }
    LaunchedEffect(animated, currentBatchIndex, bitmap) {
        if (animated && qrBatches.size > 1 && bitmap != null) {
            delay(700)
            onNext()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transfer by QR") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                val image = bitmap
                if (image != null) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = "Export QR code",
                        modifier = Modifier.size(240.dp)
                    )
                } else {
                    Text(if (failed) "Could not generate this frame. Try an encrypted backup." else "Preparing QR…",
                        modifier = Modifier.size(240.dp))
                }

                if (qrBatches.size > 1) {
                    TextButton({ animated = !animated }) { Text(if (animated) "Pause" else "Resume") }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = onPrevious, enabled = currentBatchIndex > 0) {
                            Text("Previous")
                        }
                        Text(
                            text = "${currentBatchIndex + 1} / ${qrBatches.size}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(
                            onClick = onNext,
                            enabled = currentBatchIndex < qrBatches.size - 1
                        ) {
                            Text("Next")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Scan every frame with KamiAuth. This QR sequence contains unencrypted OTP seeds. Keep it private.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
