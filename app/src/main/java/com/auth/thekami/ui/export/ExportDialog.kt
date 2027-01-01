package com.auth.thekami.ui.export

import com.auth.thekami.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.auth.thekami.ui.components.LoadingHint
import androidx.compose.ui.unit.dp
import com.auth.thekami.qr.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class QrFrame(val index: Int, val bitmap: android.graphics.Bitmap?)

@Composable
fun ExportDialog(
    qrBatches: List<String>,
    currentBatchIndex: Int,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit,
    standard: Boolean = false
) {
    val currentQr = qrBatches.getOrNull(currentBatchIndex)
    var animated by remember(qrBatches, standard) { mutableStateOf(!standard) }
    // Keep the previous frame and its number together until the next frame is ready.
    // Individual setup QRs belong to different accounts and must never carry over.
    var frame by remember(qrBatches, standard) { mutableStateOf<QrFrame?>(null) }
    val shown = frame?.takeIf { !standard || it.index == currentBatchIndex }
    val ready = shown?.index == currentBatchIndex
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(qrBatches, currentBatchIndex, standard) {
        val bitmap = currentQr?.let { withContext(Dispatchers.Default) { QrCodeGenerator.generate(it) } }
        frame = QrFrame(currentBatchIndex, bitmap)
    }
    LaunchedEffect(animated, currentBatchIndex, shown, lifecycle) {
        if (animated && ready && qrBatches.size > 1 && shown?.bitmap != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(700)
                onNext()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qr_transfer)) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                val image = shown?.bitmap
                if (image != null) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = stringResource(R.string.export_qr_description),
                        modifier = Modifier.size(240.dp)
                    )
                } else {
                    Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                        if (ready) Text(stringResource(R.string.qr_frame_failed), textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.error)
                        else LoadingHint(R.string.qr_preparing)
                    }
                }

                if (qrBatches.size > 1) {
                    if (!standard) TextButton({ animated = !animated }, enabled = ready && image != null) {
                        Text(if (animated) stringResource(R.string.pause_qr) else stringResource(R.string.resume_qr))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { animated = false; onPrevious() }, modifier = Modifier.weight(1f), enabled = ready && currentBatchIndex > 0) {
                            Text(stringResource(R.string.previous_frame), textAlign = TextAlign.Center)
                        }
                        Text(
                            text = "${(shown?.index ?: currentBatchIndex) + 1} / ${qrBatches.size}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(
                            onClick = { animated = false; onNext() }, modifier = Modifier.weight(1f),
                            enabled = ready && currentBatchIndex < qrBatches.size - 1
                        ) {
                            Text(stringResource(R.string.next_otp_label))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(if (standard) R.string.standard_qr_help else R.string.transfer_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.done_action))
            }
        }
    )
}
