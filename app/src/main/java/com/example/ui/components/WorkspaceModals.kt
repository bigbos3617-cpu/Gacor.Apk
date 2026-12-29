package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BulkReplaceResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import kotlinx.coroutines.launch

@Composable
fun NewFileDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> String?
) {
    val studio = LocalStudioColors.current
    var path by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat File Baru", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Path file dalam repositori",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = path,
                    onValueChange = {
                        path = it
                        error = null
                    },
                    placeholder = { Text("src/components/Tombol.tsx") },
                    singleLine = true,
                    isError = error != null,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("new_file_path_input")
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = studio.statusDeleted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = onCreate(path)
                    if (err != null) {
                        error = err
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("confirm_new_file_button")
            ) {
                Text("Tambahkan File")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun NewBranchDialog(
    baseBranch: String,
    onDismiss: () -> Unit,
    onCreate: suspend (String) -> Result<Unit>
) {
    val studio = LocalStudioColors.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("Buat Branch Baru", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Branch baru akan dibuat dari $baseBranch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Nama branch") },
                    placeholder = { Text("feature/perubahan-baru") },
                    singleLine = true,
                    isError = error != null,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("new_branch_name_input")
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = studio.statusDeleted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !submitting,
                onClick = {
                    val cleaned = name.trim()
                    if (cleaned.isEmpty()) {
                        error = "Nama branch baru wajib diisi."
                        return@Button
                    }
                    submitting = true
                    error = null
                    scope.launch {
                        val res = onCreate(cleaned)
                        submitting = false
                        res.onSuccess { onDismiss() }
                            .onFailure { err ->
                                error = err.message ?: "Gagal membuat branch baru."
                            }
                    }
                },
                modifier = Modifier.testTag("confirm_new_branch_button")
            ) {
                if (submitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Buat Branch")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun BulkReplaceDialog(
    loadedFileCount: Int,
    onDismiss: () -> Unit,
    onReplace: (String, String) -> BulkReplaceResult
) {
    val studio = LocalStudioColors.current
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ganti Teks Massal", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mengganti teks secara serentak pada $loadedFileCount file yang sudah dimuat di editor dan langsung memasukkannya ke daftar perubahan tertunda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = findText,
                    onValueChange = {
                        findText = it
                        resultMsg = null
                    },
                    label = { Text("Teks yang dicari") },
                    placeholder = { Text("https://lama.example.com") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("bulk_find_input")
                )
                OutlinedTextField(
                    value = replaceText,
                    onValueChange = {
                        replaceText = it
                        resultMsg = null
                    },
                    label = { Text("Ganti dengan") },
                    placeholder = { Text("https://baru.example.com") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("bulk_replace_input")
                )
                if (resultMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, studio.border)
                    ) {
                        Text(
                            text = resultMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.fillMaxWidth().padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = findText.isNotEmpty() && loadedFileCount > 0,
                onClick = {
                    val res = onReplace(findText, replaceText)
                    resultMsg = if (res.totalMatches == 0) {
                        "Tidak ditemukan kecocokan pada file yang sudah dibuka."
                    } else {
                        "Berhasil mengganti ${res.totalMatches} kemunculan di ${res.filesChanged} file. Tinjau hasilnya di tab Perubahan."
                    }
                },
                modifier = Modifier.testTag("confirm_bulk_replace_button")
            ) {
                Text("Jalankan Penggantian")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
