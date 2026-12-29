package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.LocalAppStrings
import com.example.data.PrivacyOption
import com.example.data.StatusPrivacyMode
import com.example.data.TRANSLATION_LANGUAGES
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserPrivateProfile
import com.example.data.shareGlobalChatInvite
import com.example.ui.components.ContactAvatar
import com.example.ui.components.GlassCard
import com.example.ui.theme.CallCoral
import com.example.ui.theme.Cyan400
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.Mint400
import com.example.ui.theme.SecurityGold

@Composable
fun SettingsTabScreen(
    myProfileState: UiState<UserPrivateProfile?>,
    myHandle: String?,
    fallbackName: String,
    fallbackEmail: String?,
    myFingerprint: String,
    themeMode: ThemeMode,
    appLanguage: AppLanguage,
    autoTranslateLanguage: String?,
    defaultStatusPrivacy: StatusPrivacyMode,
    onSaveProfile: (displayName: String, about: String, discoverable: Boolean) -> Unit,
    onUpdatePrivacy: (PrivacyOption, Boolean) -> Unit,
    onDefaultStatusPrivacyChange: (StatusPrivacyMode) -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onAutoTranslateChange: (String?) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val profile = (myProfileState as? UiState.Success)?.data
    val displayName = profile?.displayName ?: fallbackName
    val about = profile?.about ?: "Available on GlobalChat"
    val lastSeenPrivacy = PrivacyOption.fromWire(profile?.lastSeenPrivacy)
    val readReceipts = profile?.readReceiptsEnabled ?: true

    var showEditDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAutoTranslateDialog by remember { mutableStateOf(false) }
    var showLastSeenDialog by remember { mutableStateOf(false) }
    var showStatusPrivacyDialog by remember { mutableStateOf(false) }
    var discoverable by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.settingsTitle,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 6.dp)
        )

        // Profile Card
        GlassCard(shape = RoundedCornerShape(26.dp), elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ContactAvatar(
                    name = displayName,
                    photoUrl = profile?.photoUrl,
                    online = true,
                    size = 62.dp
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!myHandle.isNullOrBlank()) {
                        Text("@$myHandle", style = MaterialTheme.typography.labelSmall, color = Cyan400)
                    } else if (!fallbackEmail.isNullOrBlank()) {
                        Text(fallbackEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier.testTag("edit_profile_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.editButton)
                }
            }
        }

        // Global Invite Card
        GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = Mint400)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.globalInviteTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(strings.globalInviteSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { shareGlobalChatInvite(context, myHandle, strings.shareInviteText) },
                        modifier = Modifier.weight(1f).testTag("settings_share_invite")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.inviteFriends)
                    }
                    if (!myHandle.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("GlobalChat Handle", "@$myHandle"))
                                Toast.makeText(context, strings.copiedHandleToast, Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.copyHandle)
                        }
                    }
                }
            }
        }

        // Language & AI Auto-Translate Card
        GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLanguageDialog = true }
                        .padding(16.dp)
                        .testTag("language_picker_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Language, contentDescription = null, tint = Cyan400)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.languageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${appLanguage.nativeLabel} (${appLanguage.englishName})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("Change", style = MaterialTheme.typography.labelMedium, color = Cyan400)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAutoTranslateDialog = true }
                        .padding(16.dp)
                        .testTag("auto_translate_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Translate, contentDescription = null, tint = Mint400)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.autoTranslateLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            autoTranslateLanguage ?: "Off (tap any message to translate)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(if (autoTranslateLanguage != null) "Edit" else "Set", style = MaterialTheme.typography.labelMedium, color = Cyan400)
                }
            }
        }

        // WhatsApp-Grade Privacy Center
        GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = SecurityGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.privacyTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLastSeenDialog = true }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("last_seen_privacy_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = Cyan400)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.lastSeenLabel, style = MaterialTheme.typography.titleSmall)
                        Text(lastSeenPrivacy.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Edit", style = MaterialTheme.typography.labelMedium, color = Cyan400)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showStatusPrivacyDialog = true }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("status_privacy_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DonutLarge, contentDescription = null, tint = Mint400)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default Status Privacy", style = MaterialTheme.typography.titleSmall)
                        Text(defaultStatusPrivacy.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Edit", style = MaterialTheme.typography.labelMedium, color = Cyan400)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DoneAll, contentDescription = null, tint = Cyan400)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.readReceiptsLabel, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Send blue ticks when you read messages",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = readReceipts,
                        onCheckedChange = { enabled -> onUpdatePrivacy(lastSeenPrivacy, enabled) },
                        modifier = Modifier.testTag("read_receipts_switch")
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = Mint400)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.discoverableTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Let anyone find your @handle (email stays private)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = discoverable,
                        onCheckedChange = {
                            discoverable = it
                            onSaveProfile(displayName, about, it)
                        },
                        modifier = Modifier.testTag("discoverable_switch")
                    )
                }
            }
        }

        // Theme Picker
        GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DarkMode, contentDescription = null, tint = Cyan400)
                    Spacer(Modifier.width(10.dp))
                    Text(strings.appearanceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                            selected = mode == themeMode,
                            onClick = { onThemeModeChange(mode) },
                            label = {
                                Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        )
                    }
                }
            }
        }

        // Identity Key Fingerprint
        GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = SecurityGold)
                    Spacer(Modifier.width(10.dp))
                    Text("Identity Key Fingerprint", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                GlassCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = myFingerprint,
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        Button(
            onClick = onSignOut,
            colors = ButtonDefaults.buttonColors(
                containerColor = CallCoral.copy(alpha = 0.22f),
                contentColor = CallCoral
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(92.dp))
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(strings.languageTitle) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(AppLanguage.entries) { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAppLanguageChange(lang)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = lang == appLanguage,
                                onClick = {
                                    onAppLanguageChange(lang)
                                    showLanguageDialog = false
                                }
                            )
                            Column {
                                Text(lang.nativeLabel, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    "${lang.englishName} • ${lang.regionHint}${if (lang.isRtl) " • RTL" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showAutoTranslateDialog) {
        AlertDialog(
            onDismissRequest = { showAutoTranslateDialog = false },
            title = { Text(strings.autoTranslateLabel) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAutoTranslateChange(null)
                                    showAutoTranslateDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = autoTranslateLanguage == null, onClick = {
                                onAutoTranslateChange(null)
                                showAutoTranslateDialog = false
                            })
                            Text("Off (translate on demand)")
                        }
                    }
                    items(TRANSLATION_LANGUAGES) { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAutoTranslateChange(lang)
                                    showAutoTranslateDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = autoTranslateLanguage == lang, onClick = {
                                onAutoTranslateChange(lang)
                                showAutoTranslateDialog = false
                            })
                            Text(lang, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAutoTranslateDialog = false }) { Text("Close") } }
        )
    }

    if (showLastSeenDialog) {
        AlertDialog(
            onDismissRequest = { showLastSeenDialog = false },
            title = { Text(strings.lastSeenLabel) },
            text = {
                Column {
                    PrivacyOption.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdatePrivacy(option, readReceipts)
                                    showLastSeenDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = option == lastSeenPrivacy, onClick = {
                                onUpdatePrivacy(option, readReceipts)
                                showLastSeenDialog = false
                            })
                            Column {
                                Text(option.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(option.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLastSeenDialog = false }) { Text("Close") } }
        )
    }

    if (showStatusPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showStatusPrivacyDialog = false },
            title = { Text("Default Status Privacy") },
            text = {
                Column {
                    StatusPrivacyMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDefaultStatusPrivacyChange(mode)
                                    showStatusPrivacyDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = mode == defaultStatusPrivacy, onClick = {
                                onDefaultStatusPrivacyChange(mode)
                                showStatusPrivacyDialog = false
                            })
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(mode.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStatusPrivacyDialog = false }) { Text("Close") } }
        )
    }

    if (showEditDialog) {
        var nameInput by remember { mutableStateOf(displayName) }
        var aboutInput by remember { mutableStateOf(about) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(80) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = aboutInput,
                        onValueChange = { aboutInput = it.take(200) },
                        label = { Text("About") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveProfile(nameInput, aboutInput, discoverable)
                        showEditDialog = false
                    },
                    enabled = nameInput.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}
