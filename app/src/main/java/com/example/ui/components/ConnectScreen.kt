package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Commit
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DeviceCodeResponse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

@Composable
fun ConnectScreen(
    oauthClientConfigured: Boolean,
    connecting: Boolean,
    error: String?,
    deviceCode: DeviceCodeResponse?,
    isWide: Boolean,
    onConnectToken: (String) -> Unit,
    onStartOAuthDevice: () -> Unit,
    onCancelOAuthDevice: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1080.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ConnectHeroSection(
                        modifier = Modifier.weight(1.3f),
                        onOpenOAuthSettings = {
                            openSafeHttpsUrl(context, "https://github.com/settings/developers")
                        }
                    )
                    ConnectPanelCard(
                        oauthClientConfigured = oauthClientConfigured,
                        connecting = connecting,
                        error = error,
                        deviceCode = deviceCode,
                        onConnectToken = onConnectToken,
                        onStartOAuthDevice = onStartOAuthDevice,
                        onCancelOAuthDevice = onCancelOAuthDevice,
                        onClearError = onClearError,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                ConnectHeroSection(
                    modifier = Modifier.fillMaxWidth(),
                    onOpenOAuthSettings = {
                        openSafeHttpsUrl(context, "https://github.com/settings/developers")
                    }
                )
                Spacer(modifier = Modifier.height(24.dp))
                ConnectPanelCard(
                    oauthClientConfigured = oauthClientConfigured,
                    connecting = connecting,
                    error = error,
                    deviceCode = deviceCode,
                    onConnectToken = onConnectToken,
                    onStartOAuthDevice = onStartOAuthDevice,
                    onCancelOAuthDevice = onCancelOAuthDevice,
                    onClearError = onClearError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ConnectHeroSection(
    onOpenOAuthSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    Column(modifier = modifier) {
        Text(
            text = "Ruang kerja repositori GitHub",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Kendalikan seluruh kode proyek Anda langsung dari GitHub",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Telusuri struktur file, ubah banyak file sekaligus, tinjau perbedaan baris demi baris, lalu kirim seluruh perubahan dalam satu commit atomik atau Pull Request langsung ke repositori GitHub Anda.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        TextButton(
            onClick = onOpenOAuthSettings,
            modifier = Modifier.testTag("open_oauth_settings_link")
        ) {
            Text(
                text = "Buka Pengaturan Developer GitHub",
                textDecoration = TextDecoration.Underline,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Buka tautan eksternal",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        HorizontalDivider(color = studio.border)
        Spacer(modifier = Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FeatureItem(
                icon = Icons.Outlined.FolderCopy,
                title = "Manajemen File",
                description = "Baca, buat, perbarui, hapus, dan lakukan ganti teks massal di seluruh cabang."
            )
            FeatureItem(
                icon = Icons.Outlined.Commit,
                title = "Commit Atomik",
                description = "Tinjau diff setiap file dan dorong semua perubahan dalam satu commit rapi."
            )
            FeatureItem(
                icon = Icons.Outlined.AccountTree,
                title = "Branch & PR",
                description = "Buat branch baru untuk perubahan besar dan buka Pull Request langsung."
            )
        }
    }
}

@Composable
private fun FeatureItem(
    icon: ImageVector,
    title: String,
    description: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp).size(18.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConnectPanelCard(
    oauthClientConfigured: Boolean,
    connecting: Boolean,
    error: String?,
    deviceCode: DeviceCodeResponse?,
    onConnectToken: (String) -> Unit,
    onStartOAuthDevice: () -> Unit,
    onCancelOAuthDevice: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val studio = LocalStudioColors.current
    var mode by remember { mutableStateOf(if (oauthClientConfigured) "oauth" else "token") }
    var tokenInput by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var copiedCode by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, studio.border)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hubungkan Akun GitHub",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (oauthClientConfigured) "OAuth siap" else "Token siap",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = studio.border)
            Spacer(modifier = Modifier.height(14.dp))

            // Method toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SegmentedChoiceButton(
                    text = "Token Akses (PAT)",
                    selected = mode == "token",
                    onClick = {
                        mode = "token"
                        onClearError()
                    },
                    modifier = Modifier.weight(1f).testTag("auth_mode_token")
                )
                SegmentedChoiceButton(
                    text = "OAuth Device",
                    selected = mode == "oauth",
                    onClick = {
                        mode = "oauth"
                        onClearError()
                    },
                    modifier = Modifier.weight(1f).testTag("auth_mode_oauth")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (mode == "token") {
                Text(
                    text = "1. Buat Personal Access Token di GitHub dengan izin repo dan read:user.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        openSafeHttpsUrl(
                            context,
                            "https://github.com/settings/tokens/new?scopes=repo,read:user&description=KendaliRepo+Android"
                        )
                    },
                    modifier = Modifier.testTag("create_github_token_link")
                ) {
                    Text(
                        text = "Buat Token GitHub",
                        color = studio.linkBlue,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Buka halaman token GitHub",
                        tint = studio.linkBlue,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "2. Tempel token Anda. Token dienkripsi menggunakan Android Keystore di perangkat ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = {
                        tokenInput = it
                        if (error != null) onClearError()
                    },
                    label = { Text("GitHub Access Token") },
                    placeholder = { Text("ghp_... atau github_pat_...") },
                    singleLine = true,
                    visualTransformation = if (showToken) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (showToken) "Sembunyikan token" else "Tampilkan token"
                            )
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_token_input")
                )

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { onConnectToken(tokenInput) },
                    enabled = !connecting && tokenInput.isNotBlank(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("connect_github_button")
                ) {
                    if (connecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menghubungkan ke GitHub...")
                    } else {
                        Text("Hubungkan Akun GitHub")
                    }
                }
            } else {
                Text(
                    text = "Gunakan GitHub OAuth Device Flow tanpa perlu menyimpan Client Secret di aplikasi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (oauthClientConfigured) {
                        "GITHUB_CLIENT_ID telah terdeteksi. Tekan tombol di bawah untuk mendapatkan kode verifikasi."
                    } else {
                        "Untuk mengaktifkan OAuth Device Flow, tambahkan GITHUB_CLIENT_ID di panel Secrets AI Studio dan aktifkan Device Flow pada OAuth App GitHub Anda."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (deviceCode != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, studio.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Masukkan kode berikut di GitHub:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = deviceCode.userCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("GitHub Code", deviceCode.userCode))
                                        copiedCode = true
                                        Toast.makeText(context, "Kode disalin", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (copiedCode) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = "Salin kode verifikasi",
                                        tint = if (copiedCode) studio.statusCreated else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { openSafeHttpsUrl(context, deviceCode.verificationUri) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Buka Verifikasi GitHub")
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(onClick = onCancelOAuthDevice) {
                                Text("Batalkan")
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onStartOAuthDevice,
                        enabled = !connecting && oauthClientConfigured,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_oauth_device_button")
                    ) {
                        if (connecting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memulai OAuth...")
                        } else {
                            Text("Masuk dengan Kode OAuth")
                        }
                    }
                }
            }

            if (!error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = studio.errorBg,
                    border = BorderStroke(1.dp, studio.errorBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = "Kesalahan",
                            tint = studio.errorText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = studio.errorText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SegmentedChoiceButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
        tonalElevation = if (selected) 1.dp else 0.dp,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier.height(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
