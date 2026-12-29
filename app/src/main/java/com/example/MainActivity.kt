package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.ai.configureAppCheck
import com.example.data.AppLanguage
import com.example.data.LocalAppStrings
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.stringsFor
import com.example.ui.AuthenticatedApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.CipherChatTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val prefs = remember { ThemePreferences(applicationContext) }
            val scope = rememberCoroutineScope()
            val storedTheme by prefs.themeMode.collectAsState(initial = ThemeMode.DARK)
            val appLanguage by prefs.appLanguage.collectAsState(initial = AppLanguage.ENGLISH)

            var themeOverride by remember { mutableStateOf<ThemeMode?>(null) }
            val activeThemeMode = themeOverride ?: storedTheme
            val useDarkTheme = when (activeThemeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val layoutDirection = if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            val localizedStrings = remember(appLanguage) { stringsFor(appLanguage) }

            CompositionLocalProvider(
                LocalAppStrings provides localizedStrings,
                LocalLayoutDirection provides layoutDirection
            ) {
                CipherChatTheme(darkTheme = useDarkTheme) {
                    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                    DisposableEffect(Unit) {
                        val listener = FirebaseAuth.AuthStateListener { auth ->
                            currentUser = auth.currentUser
                        }
                        Firebase.auth.addAuthStateListener(listener)
                        onDispose { Firebase.auth.removeAuthStateListener(listener) }
                    }

                    val user = currentUser
                    if (user == null) {
                        AuthScreen(
                            selectedLanguage = appLanguage,
                            onSelectLanguage = { lang ->
                                scope.launch { prefs.setAppLanguage(lang) }
                            },
                            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                        )
                    } else {
                        key(user.uid) {
                            AuthenticatedApp(
                                currentUserId = user.uid,
                                displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "GlobalChat User",
                                email = user.email,
                                photoUrl = user.photoUrl?.toString(),
                                isDarkTheme = useDarkTheme,
                                onThemeChanged = { themeOverride = it }
                            )
                        }
                    }
                }
            }
        }
    }
}
