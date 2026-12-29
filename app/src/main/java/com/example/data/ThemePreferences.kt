package com.example.data

import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "globalchat_prefs")

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val languageKey = stringPreferencesKey("app_language")
    private val autoTranslateKey = stringPreferencesKey("auto_translate_language")
    private val defaultStatusPrivacyKey = stringPreferencesKey("default_status_privacy")
    private val pinnedChatsKey = stringSetPreferencesKey("pinned_chat_ids")
    private val starredMessagesKey = stringSetPreferencesKey("starred_message_ids")

    val themeMode: Flow<ThemeMode> = context.applicationContext.settingsDataStore.data
        .map { prefs ->
            val raw = prefs[themeKey]
            ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
        }

    val appLanguage: Flow<AppLanguage> = context.applicationContext.settingsDataStore.data
        .map { prefs -> AppLanguage.fromCode(prefs[languageKey]) }

    val autoTranslateLanguage: Flow<String?> = context.applicationContext.settingsDataStore.data
        .map { prefs -> prefs[autoTranslateKey]?.takeIf { it.isNotBlank() } }

    val defaultStatusPrivacy: Flow<StatusPrivacyMode> = context.applicationContext.settingsDataStore.data
        .map { prefs -> StatusPrivacyMode.fromWire(prefs[defaultStatusPrivacyKey]) }

    val pinnedChatIds: Flow<Set<String>> = context.applicationContext.settingsDataStore.data
        .map { prefs -> prefs[pinnedChatsKey] ?: emptySet() }

    val starredMessageIds: Flow<Set<String>> = context.applicationContext.settingsDataStore.data
        .map { prefs -> prefs[starredMessagesKey] ?: emptySet() }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.settingsDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.applicationContext.settingsDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }

    suspend fun setAutoTranslateLanguage(language: String?) {
        context.applicationContext.settingsDataStore.edit { prefs ->
            if (language.isNullOrBlank()) {
                prefs.remove(autoTranslateKey)
            } else {
                prefs[autoTranslateKey] = language
            }
        }
    }

    suspend fun setDefaultStatusPrivacy(mode: StatusPrivacyMode) {
        context.applicationContext.settingsDataStore.edit { prefs ->
            prefs[defaultStatusPrivacyKey] = mode.wireValue
        }
    }

    suspend fun togglePinnedChat(chatId: String) {
        context.applicationContext.settingsDataStore.edit { prefs ->
            val current = prefs[pinnedChatsKey] ?: emptySet()
            prefs[pinnedChatsKey] = if (chatId in current) current - chatId else current + chatId
        }
    }

    suspend fun toggleStarredMessage(messageId: String) {
        context.applicationContext.settingsDataStore.edit { prefs ->
            val current = prefs[starredMessagesKey] ?: emptySet()
            prefs[starredMessagesKey] = if (messageId in current) current - messageId else current + messageId
        }
    }
}

fun shareGlobalChatInvite(
    context: Context,
    handle: String?,
    invitePrefix: String
) {
    val safeHandle = if (!handle.isNullOrBlank()) "@$handle" else "GlobalChat"
    val body = "$invitePrefix $safeHandle"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Join me on GlobalChat")
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, "Invite to GlobalChat"))
}

fun shareStatusText(
    context: Context,
    authorName: String,
    caption: String
) {
    val body = "\"$caption\"\n— $authorName on GlobalChat"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "$authorName's GlobalChat Status")
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, "Share Status"))
}
