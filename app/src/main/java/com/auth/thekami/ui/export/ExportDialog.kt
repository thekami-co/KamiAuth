package com.auth.thekami.ui.export

import com.auth.thekami.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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

@OptIn(ExperimentalLayoutApi::class)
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
    var animated by remember { mutableStateOf(!standard) }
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
        title = { Text(stringResource(R.string.qr_transfer)) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                val image = bitmap
                if (image != null) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = stringResource(R.string.export_qr_description),
                        modifier = Modifier.size(240.dp)
                    )
                } else {
                    Text(if (failed) stringResource(R.string.qr_frame_failed) else stringResource(R.string.qr_preparing),
                        modifier = Modifier.size(240.dp))
                }

                if (qrBatches.size > 1) {
                    if (!standard) TextButton({ animated = !animated }) { Text(if (animated) stringResource(R.string.pause_qr) else stringResource(R.string.resume_qr)) }
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = onPrevious, enabled = currentBatchIndex > 0) {
                            Text(stringResource(R.string.previous_frame))
                        }
                        Text(
                            text = "${currentBatchIndex + 1} / ${qrBatches.size}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(
                            onClick = onNext,
                            enabled = currentBatchIndex < qrBatches.size - 1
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
