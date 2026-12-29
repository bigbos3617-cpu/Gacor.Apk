package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChangeAction
import com.example.data.PushSuccessInfo
import com.example.data.RepoSummary
import com.example.data.StagedChange
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import kotlinx.coroutines.launch

@Composable
fun ChangesPanel(
    repo: RepoSummary,
    branch: String,
    changes: List<StagedChange>,
    lastPushSuccess: PushSuccessInfo?,
    isWide: Boolean,
    onDiscardChange: (String) -> Unit,
    onDiscardAll: () -> Unit,
    onCommitAndPush: suspend (
        message: String,
        newBranch: String?,
        openPr: Boolean,
        prTitle: String,
        prBody: String
    ) -> Result<PushSuccessInfo>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val studio = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    var selectedPath by remember(changes) { mutableStateOf(changes.firstOrNull()?.path) }
    var message by remember { mutableStateOf("") }
    var targetMode by remember { mutableStateOf("direct") }
    var newBranch by remember { mutableStateOf("") }
    var openPr by remember { mutableStateOf(true) }
    var prTitle by remember { mutableStateOf("") }
    var prBody by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val activeChange = changes.find { it.path == selectedPath } ?: changes.firstOrNull()

    if (changes.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (lastPushSuccess != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = studio.successBg,
                    border = BorderStroke(1.dp, studio.successBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Berhasil",
                                tint = studio.successText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Perubahan berhasil dikirim ke GitHub",
                                style = MaterialTheme.typography.titleSmall,
                                color = studio.successText
                            )
                        }
                        Text(
                            text = "Branch tujuan: ${lastPushSuccess.branch}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = studio.successText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (lastPushSuccess.commitUrl.isNotBlank()) {
                                TextButton(
                                    onClick = { openSafeHttpsUrl(context, lastPushSuccess.commitUrl) }
                                ) {
                                    Text("Lihat Commit", color = studio.successText)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = studio.successText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            if (!lastPushSuccess.prUrl.isNullOrBlank()) {
                                TextButton(
                                    onClick = { openSafeHttpsUrl(context, lastPushSuccess.prUrl) }
                                ) {
                                    Text(
                                        "Buka Pull Request #${lastPushSuccess.prNumber}",
                                        color = studio.successText
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = studio.successText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Belum ada perubahan yang tertunda",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Ubah, tambah, atau hapus file di tab Editor. Seluruh perubahan akan terkumpul di sini agar Anda bisa meninjau diff lalu mendorongnya dalam satu commit ke GitHub.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    val formAndList: @Composable (Modifier) -> Unit = { colModifier ->
        Column(
            modifier = colModifier
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Perubahan Tertunda (${changes.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onDiscardAll,
                    modifier = Modifier.testTag("discard_all_button")
                ) {
                    Text("Batalkan Semua", color = studio.statusDeleted)
                }
            }
            HorizontalDivider(color = studio.border)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
            ) {
                items(changes, key = { it.path }) { change ->
                    val isSelected = activeChange?.path == change.path
                    val actionColor = when (change.action) {
                        ChangeAction.CREATE -> studio.statusCreated
                        ChangeAction.UPDATE -> studio.statusModified
                        ChangeAction.DELETE -> studio.statusDeleted
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                                else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .clickable { selectedPath = change.path }
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = change.action.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = actionColor,
                            modifier = Modifier.width(56.dp)
                        )
                        Text(
                            text = change.path,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDiscardChange(change.path) }) {
                            Icon(
                                imageVector = Icons.Outlined.Restore,
                                contentDescription = "Batalkan perubahan ${change.path}",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = studio.border.copy(alpha = 0.5f))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = isWide)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it
                        error = null
                    },
                    label = { Text("Pesan commit") },
                    placeholder = { Text("Contoh: Perbarui konfigurasi dan rapikan kode komponen") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("commit_message_input")
                )

                Text(
                    text = "Tujuan push",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SegmentedChoiceButton(
                        text = "Branch $branch",
                        selected = targetMode == "direct",
                        onClick = { targetMode = "direct" },
                        modifier = Modifier.weight(1f).testTag("target_branch_direct")
                    )
                    SegmentedChoiceButton(
                        text = "Branch Baru",
                        selected = targetMode == "new-branch",
                        onClick = { targetMode = "new-branch" },
                        modifier = Modifier.weight(1f).testTag("target_branch_new")
                    )
                }

                if (targetMode == "new-branch") {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = studio.subtleSurface,
                        border = BorderStroke(1.dp, studio.border)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newBranch,
                                onValueChange = {
                                    newBranch = it
                                    error = null
                                },
                                label = { Text("Nama branch baru") },
                                placeholder = { Text("refactor/pembaruan-kode") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.fillMaxWidth().testTag("commit_new_branch_input")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { openPr = !openPr },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = openPr,
                                    onCheckedChange = { openPr = it }
                                )
                                Text(
                                    text = "Buat Pull Request otomatis ke branch $branch",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (openPr) {
                                OutlinedTextField(
                                    value = prTitle,
                                    onValueChange = { prTitle = it },
                                    label = { Text("Judul Pull Request (opsional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = prBody,
                                    onValueChange = { prBody = it },
                                    label = { Text("Deskripsi Pull Request (opsional)") },
                                    minLines = 2,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (error != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = studio.errorBg,
                        border = BorderStroke(1.dp, studio.errorBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = "Kesalahan",
                                tint = studio.errorText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = studio.errorText
                            )
                        }
                    }
                }

                Button(
                    enabled = !submitting,
                    shape = RoundedCornerShape(8.dp),
                    onClick = {
                        if (message.trim().isEmpty()) {
                            error = "Masukkan pesan commit terlebih dahulu."
                            return@Button
                        }
                        if (targetMode == "new-branch" && newBranch.trim().isEmpty()) {
                            error = "Masukkan nama branch baru."
                            return@Button
                        }
                        submitting = true
                        error = null
                        scope.launch {
                            val res = onCommitAndPush(
                                message.trim(),
                                if (targetMode == "new-branch") newBranch.trim() else null,
                                targetMode == "new-branch" && openPr,
                                prTitle.trim().ifEmpty { message.trim() },
                                prBody.trim()
                            )
                            submitting = false
                            res.onSuccess {
                                message = ""
                                newBranch = ""
                                prTitle = ""
                                prBody = ""
                            }.onFailure { err ->
                                error = err.message ?: "Gagal mengirim perubahan ke GitHub."
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("commit_push_button")
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mengirim commit ke GitHub...")
                    } else {
                        Text("Commit & Push ${changes.size} file ke ${repo.name}")
                    }
                }
            }
        }
    }

    val diffPreview: @Composable (Modifier) -> Unit = { diffModifier ->
        if (activeChange != null) {
            DiffViewer(
                original = if (activeChange.action == ChangeAction.CREATE) "" else activeChange.originalContent,
                modified = if (activeChange.action == ChangeAction.DELETE) "" else activeChange.content,
                label = "${activeChange.path} (${activeChange.action.label})",
                modifier = diffModifier
            )
        } else {
            Box(modifier = diffModifier, contentAlignment = Alignment.Center) {
                Text(
                    text = "Pilih file untuk meninjau perubahan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (isWide) {
        Row(modifier = modifier.fillMaxSize()) {
            formAndList(Modifier.weight(0.45f).fillMaxSize())
            Box(modifier = Modifier.width(1.dp).fillMaxSize().background(studio.border))
            diffPreview(Modifier.weight(0.55f).fillMaxSize())
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            formAndList(Modifier.fillMaxWidth().weight(0.58f))
            HorizontalDivider(color = studio.border)
            diffPreview(Modifier.fillMaxWidth().weight(0.42f))
        }
    }
}
