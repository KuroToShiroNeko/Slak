package `in`.slak.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.BuildConfig
import `in`.slak.app.SlakStateHolder
import `in`.slak.app.SlakUiState
import `in`.slak.app.ui.components.SlakCard
import `in`.slak.app.ui.components.SlakIcons
import `in`.slak.app.ui.components.SlakScreenTitle
import `in`.slak.app.ui.components.slakTextFieldColors
import `in`.slak.app.ui.motion.SlakMotionTokens
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.theme.SlakColors

@Composable
fun PrivacyScreen(
    holder: SlakStateHolder,
    state: SlakUiState,
    isDarkTheme: Boolean = true,
    onToggleTheme: (Offset?) -> Unit = {},
    onReplayWelcome: () -> Unit = {},
    onEditBudget: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var switchCenter by remember { mutableStateOf<Offset?>(null) }
    var armedDelete by remember { mutableStateOf(false) }
    var showBackupExportDialog by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf("") }
    var backupError by remember { mutableStateOf<String?>(null) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) {
            backupPassphrase = ""
            return@rememberLauncherForActivityResult
        }
        val passChars = backupPassphrase.toCharArray()
        backupPassphrase = ""
        holder.exportEncryptedBackupBytes(passChars) { res ->
            res.onSuccess { bytes ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("open_failed")
                }.onSuccess {
                    holder.notify("Encrypted AES-256-GCM backup saved.")
                }.onFailure {
                    holder.notify("Could not write backup file to the selected location.")
                }
            }.onFailure {
                holder.notify("Backup encryption failed. Check passphrase length (min 8 chars).")
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val maxBytes = 10 * 1024 * 1024
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = stream.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) error("LIMIT_EXCEEDED")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: error("OPEN_FAILED")
        }.onSuccess { bytes ->
            pendingRestoreBytes = bytes
            backupPassphrase = ""
            backupError = null
            showBackupRestoreDialog = true
        }.onFailure { err ->
            val msg = if (err.message == "LIMIT_EXCEEDED") {
                "Backup exceeds 10 MB limit."
            } else {
                "Could not open the selected backup file."
            }
            holder.notify(msg)
        }
    }

    if (showBackupExportDialog) {
        AlertDialog(
            onDismissRequest = { showBackupExportDialog = false; backupPassphrase = ""; backupError = null },
            containerColor = SlakColors.Surface1,
            title = { Text("Encrypt backup (AES-256-GCM)", color = SlakColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Choose a passphrase (min 8 chars). Save directly to Google Drive or device storage — zero server keys.",
                        color = SlakColors.TextMuted,
                        fontSize = 12.sp,
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it; backupError = null },
                        label = { Text("Backup passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = slakTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupError?.let { Text(it, color = SlakColors.NegativeCoral, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (backupPassphrase.length < 8) {
                            backupError = "Passphrase must be at least 8 characters."
                            return@TextButton
                        }
                        showBackupExportDialog = false
                        backupError = null
                        exportBackupLauncher.launch("slak-backup.slakbak")
                    },
                ) { Text("Save .slakbak", color = SlakColors.AccentLime) }
            },
            dismissButton = {
                TextButton(onClick = { showBackupExportDialog = false; backupPassphrase = ""; backupError = null }) {
                    Text("Cancel", color = SlakColors.TextMuted)
                }
            },
        )
    }

    if (showBackupRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showBackupRestoreDialog = false; pendingRestoreBytes = null; backupPassphrase = ""; backupError = null },
            containerColor = SlakColors.Surface1,
            title = { Text("Restore encrypted backup", color = SlakColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the passphrase used when creating this .slakbak file. Current local data will be replaced atomically.",
                        color = SlakColors.TextMuted,
                        fontSize = 12.sp,
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it; backupError = null },
                        label = { Text("Backup passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = slakTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupError?.let { Text(it, color = SlakColors.NegativeCoral, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bytes = pendingRestoreBytes ?: return@TextButton
                        if (backupPassphrase.length < 8) {
                            backupError = "Passphrase must be at least 8 characters."
                            return@TextButton
                        }
                        val passChars = backupPassphrase.toCharArray()
                        backupPassphrase = ""
                        showBackupRestoreDialog = false
                        pendingRestoreBytes = null
                        holder.restoreEncryptedBackupBytes(bytes, passChars) { res ->
                            res.onFailure {
                                holder.notify("Restore failed: wrong passphrase or corrupted backup.")
                            }
                        }
                    },
                ) { Text("Decrypt & restore", color = SlakColors.AccentLime) }
            },
            dismissButton = {
                TextButton(onClick = { showBackupRestoreDialog = false; pendingRestoreBytes = null; backupPassphrase = ""; backupError = null }) {
                    Text("Cancel", color = SlakColors.TextMuted)
                }
            },
        )
    }

    val name = state.profile?.name ?: "Local User"
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "SL" }
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.1.0" }.getOrDefault("1.1.0")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SlakScreenTitle("Profile & privacy")
        SlakCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(48.dp).background(SlakColors.Surface3, CircleShape), contentAlignment = Alignment.Center) {
                        Text(initials, color = SlakColors.AccentLime, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text(name, color = SlakColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(state.profile?.upiHandle?.ifBlank { "No UPI handle" } ?: "No UPI handle", color = SlakColors.TextMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                TextButton(onClick = onEditBudget, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Edit", color = SlakColors.AccentLime)
                }
            }
        }

        SlakCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("APPEARANCE & PRIVACY", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isDarkTheme) SlakIcons.Moon(color = SlakColors.AccentLime, size = 18.dp)
                        else SlakIcons.Sun(color = SlakColors.AccentLime, size = 18.dp)
                        Column {
                            Text("Dark forest theme", color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(if (isDarkTheme) "Deep forest · High contrast lime" else "Light botanical · High contrast", color = SlakColors.TextDim, fontSize = 11.sp)
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleTheme(switchCenter) },
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            switchCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                        },
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("60s duplicate alert guard", color = SlakColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Blocks accidental double logging", color = SlakColors.TextDim, fontSize = 11.sp)
                    }
                    Switch(checked = state.profile?.dedupEnabled ?: true, onCheckedChange = { holder.toggleDedup(it) })
                }
                if (BuildConfig.HAS_UPI_LISTENER) {
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                                .onFailure { holder.notify("Open Android Settings → Notification access.") }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Manage opt-in UPI listener", color = SlakColors.TextPrimary)
                    }
                } else {
                    Text(
                        "Direct build (Play-Protect-safe): log in 1 tap via NLP bar or share sheet.",
                        color = SlakColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
                OutlinedButton(
                    onClick = onReplayWelcome,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Replay 3D welcome tour", color = SlakColors.AccentLime)
                }
                Text("Zero READ_SMS · Zero READ_CONTACTS · Zero INTERNET", color = SlakColors.PositiveEmerald, fontSize = 12.sp)
                Text("Slak Android v$versionName (${if (BuildConfig.HAS_UPI_LISTENER) "play" else "direct"})", color = SlakColors.TextDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }

        SlakCard(modifier = Modifier.animateContentSize(tween(SlakMotionTokens.UI_MS, easing = SlakMotionTokens.EaseOutQuint))) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ZERO-KNOWLEDGE BACKUP (DRIVE / FILES)", color = SlakColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                val exportInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = { backupPassphrase = ""; backupError = null; showBackupExportDialog = true },
                    interactionSource = exportInteraction,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).slakPressScale(exportInteraction),
                ) {
                    Text("Export encrypted backup (.slakbak)", color = SlakColors.AccentLime)
                }
                OutlinedButton(
                    onClick = { restoreBackupLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Restore encrypted backup", color = SlakColors.TextPrimary)
                }
                OutlinedButton(
                    onClick = {
                        val csv = holder.exportCsv()
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Export Slak CSV")) }
                            .onFailure {
                                clipboard.setText(AnnotatedString(csv))
                                holder.notify("CSV copied to clipboard.")
                            }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Export CSV", color = SlakColors.TextPrimary)
                }
                val wipeInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        if (!armedDelete) {
                            armedDelete = true
                        } else {
                            holder.wipeAllData()
                            armedDelete = false
                        }
                    },
                    interactionSource = wipeInteraction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlakColors.DangerSurface,
                        contentColor = SlakColors.NegativeCoral,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).slakPressScale(wipeInteraction),
                ) {
                    Text(
                        if (armedDelete) "Tap again to confirm permanent wipe" else "Delete local ledger",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
