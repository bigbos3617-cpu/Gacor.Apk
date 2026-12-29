package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChangeAction
import com.example.data.StagedChange
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

@Composable
fun CodeEditorPane(
    filePath: String?,
    branch: String,
    originalContent: String,
    currentContent: String,
    isBinary: Boolean,
    htmlUrl: String,
    stagedChange: StagedChange?,
    loading: Boolean,
    error: String?,
    showOpenExplorerButton: Boolean,
    onOpenExplorer: () -> Unit,
    onChangeContent: (String) -> Unit,
    onDiscardChange: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onRestoreDeleted: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val studio = LocalStudioColors.current
    var mode by remember(filePath) { mutableStateOf("edit") }
    var showFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var findNotice by remember { mutableStateOf<String?>(null) }

    val lineCount = remember(currentContent) {
        if (currentContent.isEmpty()) 1 else currentContent.count { it == '\n' } + 1
    }
    val matchCount = remember(currentContent, findQuery) {
        if (findQuery.isEmpty()) 0 else {
            var count = 0
            var idx = 0
            while (true) {
                val found = currentContent.indexOf(findQuery, idx)
                if (found == -1) break
                count++
                idx = found + findQuery.length
            }
            count
        }
    }

    if (filePath == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Pilih file untuk mulai mengedit",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Pilih file dari struktur repositori untuk melihat dan mengubah isinya, atau gunakan File Baru dan Ganti Massal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (showOpenExplorerButton) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOpenExplorer,
                        modifier = Modifier.height(48.dp).testTag("open_file_explorer_button")
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Daftar File")
                    }
                }
            }
        }
        return
    }

    if (loading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                Text(
                    text = "Memuat $filePath...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (error != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = studio.errorBg,
                border = BorderStroke(1.dp, studio.errorBorder)
            ) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = studio.errorText,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        return
    }

    val isDeleted = stagedChange?.action == ChangeAction.DELETE
    val isNew = stagedChange?.action == ChangeAction.CREATE
    val isModified = stagedChange?.action == ChangeAction.UPDATE

    val statusText = when {
        isDeleted -> "Ditandai hapus"
        isNew -> "File baru (belum di-push)"
        isModified -> "Diubah (belum di-push)"
        else -> "Tersinkron dengan GitHub"
    }
    val statusColor = when {
        isDeleted -> studio.statusDeleted
        isNew -> studio.statusCreated
        isModified -> studio.statusModified
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // File metadata header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = filePath,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (htmlUrl.isNotBlank()) {
                    IconButton(
                        onClick = { openSafeHttpsUrl(context, htmlUrl) },
                        modifier = Modifier.testTag("open_file_github_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Buka file di GitHub",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = branch,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(text = "·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
            }

            // Action toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isBinary && !isDeleted) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SegmentedChoiceButton(
                            text = "Editor",
                            selected = mode == "edit",
                            onClick = { mode = "edit" },
                            modifier = Modifier.testTag("editor_mode_edit")
                        )
                        SegmentedChoiceButton(
                            text = "Diff",
                            selected = mode == "diff",
                            onClick = { mode = "diff" },
                            modifier = Modifier.testTag("editor_mode_diff")
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            showFind = !showFind
                            findNotice = null
                        },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(48.dp).testTag("editor_find_button")
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cari")
                    }
                }

                if (stagedChange != null && !isDeleted) {
                    OutlinedButton(
                        onClick = { onDiscardChange(filePath) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(48.dp).testTag("editor_discard_button")
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Batalkan")
                    }
                }

                if (isDeleted) {
                    OutlinedButton(
                        onClick = { onRestoreDeleted(filePath) },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(48.dp).testTag("editor_restore_button")
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pulihkan File")
                    }
                } else {
                    OutlinedButton(
                        onClick = { onDeleteFile(filePath) },
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, studio.errorBorder),
                        modifier = Modifier.height(48.dp).testTag("editor_delete_button")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = studio.statusDeleted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus", color = studio.statusDeleted)
                    }
                }
            }
        }

        HorizontalDivider(color = studio.border)

        // Find & Replace bar
        AnimatedVisibility(visible = showFind && !isBinary && !isDeleted) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(studio.subtleSurface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = {
                            findQuery = it
                            findNotice = null
                        },
                        placeholder = { Text("Cari teks...") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.weight(1f).testTag("editor_find_input")
                    )
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = {
                            replaceQuery = it
                            findNotice = null
                        },
                        placeholder = { Text("Ganti dengan...") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.weight(1f).testTag("editor_replace_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            enabled = findQuery.isNotEmpty(),
                            shape = RoundedCornerShape(6.dp),
                            onClick = {
                                val parts = currentContent.split(findQuery)
                                val replaced = parts.size - 1
                                if (replaced == 0) {
                                    findNotice = "Teks tidak ditemukan."
                                } else {
                                    onChangeContent(parts.joinToString(replaceQuery))
                                    findNotice = "$replaced kemunculan diganti."
                                }
                            },
                            modifier = Modifier.height(48.dp).testTag("editor_replace_all_button")
                        ) {
                            Text("Ganti Semua")
                        }
                        Text(
                            text = findNotice ?: if (findQuery.isNotEmpty()) "$matchCount ditemukan" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showFind = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup pencarian")
                    }
                }
            }
            HorizontalDivider(color = studio.border)
        }

        // Body
        when {
            isBinary -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "File biner tidak dapat diedit sebagai teks",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Anda tetap dapat menghapus file ini atau membukanya langsung di GitHub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            isDeleted -> {
                DiffViewer(
                    original = originalContent,
                    modified = "",
                    label = "$filePath (akan dihapus)",
                    modifier = Modifier.weight(1f)
                )
            }
            mode == "diff" -> {
                DiffViewer(
                    original = originalContent,
                    modified = currentContent,
                    label = filePath,
                    modifier = Modifier.weight(1f)
                )
            }
            else -> {
                val vScroll = rememberScrollState()
                val hScroll = rememberScrollState()
                val lineNumbersText = remember(lineCount) {
                    (1..lineCount).joinToString("\n")
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(vScroll)
                ) {
                    // Synchronized line number gutter
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(48.dp)
                            .background(studio.subtleSurface)
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        Text(
                            text = lineNumbersText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(studio.border)
                    )
                    BasicTextField(
                        value = currentContent,
                        onValueChange = onChangeContent,
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(hScroll)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("code_editor_textfield")
                    )
                }
            }
        }
    }
}
