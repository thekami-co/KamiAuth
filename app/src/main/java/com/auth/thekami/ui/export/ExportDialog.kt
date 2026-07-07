package com.auth.thekami.ui.export

import androidx.compose.foundation.Image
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.auth.thekami.qr.QrCodeGenerator

@Composable
fun ExportDialog(
    qrBatches: List<String>,
    currentBatchIndex: Int,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit
) {
    val currentQr = qrBatches.getOrNull(currentBatchIndex)
    val bitmap = currentQr?.let { QrCodeGenerator.generate(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Accounts") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Export QR code",
                        modifier = Modifier.size(240.dp)
                    )
                } else {
                    Text("Failed to generate QR code")
                }

                if (qrBatches.size > 1) {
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
                    text = "Scan this with another authenticator app to import all your accounts. " +
                        "Keep it private — anyone who scans it gets full access to these accounts.",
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
