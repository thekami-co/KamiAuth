package com.auth.thekami.fileio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

@Composable
fun FileExportImportSection(
    viewModel: FileExportImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val textSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        writeExportToUri(context, uri, uiState.exportContent)
        viewModel.clearExportContent()
    }

    val jsonSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        writeExportToUri(context, uri, uiState.exportContent)
        viewModel.clearExportContent()
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val content = readUriContent(context, uri)
                if (content != null) {
                    val isJson = content.trim().startsWith("{")
                    viewModel.importFromFileContent(content, isJson)
                }
            }
        }
    }

    LaunchedEffect(uiState.exportContent, uiState.exportMimeType) {
        val content = uiState.exportContent ?: return@LaunchedEffect
        val suggestedName = if (uiState.exportMimeType == "application/json") {
            "kamiauth_export.json"
        } else {
            "kamiauth_export.txt"
        }
        if (uiState.exportMimeType == "application/json") {
            jsonSaveLauncher.launch(suggestedName)
        } else {
            textSaveLauncher.launch(suggestedName)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Export or import your accounts as a plain text or JSON file, " +
                "compatible with Ente Auth and similar apps.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = viewModel::prepareTextExport,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text("Export .txt")
            }
            Spacer(modifier = Modifier.padding(start = 8.dp))
            OutlinedButton(
                onClick = viewModel::prepareJsonExport,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text("Export .json")
            }
        }

        Spacer(modifier = Modifier.padding(top = 8.dp))

        OutlinedButton(
            onClick = { importLauncher.launch("*/*") },
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import from File (.txt / .json)")
        }

        uiState.message?.let { message ->
            Spacer(modifier = Modifier.padding(top = 8.dp))
            Text(
                text = message,
                color = if (uiState.isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun writeExportToUri(context: android.content.Context, uri: Uri?, content: String?) {
    if (uri == null || content == null) return
    try {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            OutputStreamWriter(stream).use { writer ->
                writer.write(content)
            }
        }
    } catch (e: Exception) {
        // Best-effort — a failed save leaves the user's accounts untouched either way.
    }
}

private fun readUriContent(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).use { reader ->
                reader.readText()
            }
        }
    } catch (e: Exception) {
        null
    }
}
