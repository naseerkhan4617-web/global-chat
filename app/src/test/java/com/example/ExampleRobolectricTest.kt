package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.formatPhoneAuthErrorMessage
import com.example.data.AppLanguage
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.CountryCodes
import com.example.data.DisappearingDuration
import com.example.data.MessageDeliveryStatus
import com.example.data.MessageType
import com.example.data.PrivacyOption
import com.example.data.StatusPrivacyMode
import com.example.data.TRANSLATION_LANGUAGES
import com.example.data.stringsFor
import com.example.ui.components.formatCallDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches GlobalChat brand`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("GlobalChat", context.getString(R.string.app_name))
    }

    @Test
    fun `wire enum deserialization safely falls back on unknown values`() {
        assertEquals(MessageType.TEXT, MessageType.fromWire("unknown_future_type"))
        assertEquals(MessageType.IMAGE, MessageType.fromWire("image"))
        assertEquals(MessageType.POLL, MessageType.fromWire("poll"))
        assertEquals(MessageDeliveryStatus.SENT, MessageDeliveryStatus.fromWire("bogus"))
        assertEquals(MessageDeliveryStatus.READ, MessageDeliveryStatus.fromWire("read"))
        assertEquals(CallType.AUDIO, CallType.fromWire("unknown"))
        assertEquals(CallType.VIDEO, CallType.fromWire("video"))
    }

    @Test
    fun `global language catalog supports 12 UI languages and RTL scripts`() {
        assertEquals(12, AppLanguage.entries.size)
        assertTrue(AppLanguage.URDU.isRtl)
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromCode("ru"))
        assertEquals(AppLanguage.TURKISH, AppLanguage.fromCode("tr"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("xx"))
        assertEquals("GlobalChat", stringsFor(AppLanguage.ENGLISH).appName)
        assertTrue(TRANSLATION_LANGUAGES.size >= 30)
    }

    @Test
    fun `privacy and disappearing message enums parse safely`() {
        assertEquals(PrivacyOption.EVERYONE, PrivacyOption.fromWire("unknown"))
        assertEquals(PrivacyOption.CONTACTS, PrivacyOption.fromWire("contacts"))
        assertEquals(PrivacyOption.NOBODY, PrivacyOption.fromWire("nobody"))

        assertEquals(StatusPrivacyMode.EVERYONE, StatusPrivacyMode.fromWire("bogus"))
        assertEquals(StatusPrivacyMode.EXCEPT, StatusPrivacyMode.fromWire("except"))
        assertEquals(StatusPrivacyMode.ONLY, StatusPrivacyMode.fromWire("only"))

        assertEquals(DisappearingDuration.OFF, DisappearingDuration.fromWire("bad"))
        assertNull(DisappearingDuration.OFF.durationMs)
        assertEquals(24L * 60L * 60L * 1000L, DisappearingDuration.HOURS_24.durationMs)
        assertEquals(7L * 24L * 60L * 60L * 1000L, DisappearingDuration.DAYS_7.durationMs)
        assertEquals(90L * 24L * 60L * 60L * 1000L, DisappearingDuration.DAYS_90.durationMs)
    }

    @Test
    fun `call terminal states match security rules locking`() {
        assertFalse(CallStatus.RINGING.terminal)
        assertFalse(CallStatus.ACCEPTED.terminal)
        assertTrue(CallStatus.DECLINED.terminal)
        assertTrue(CallStatus.MISSED.terminal)
        assertTrue(CallStatus.ENDED.terminal)
    }

    @Test
    fun `country codes cover worldwide E164 catalog with flags and search`() {
        assertTrue("Expected 220+ country codes, got ${CountryCodes.all.size}", CountryCodes.all.size >= 220)
        val isoSet = CountryCodes.all.map { it.iso }.toSet()
        assertEquals(CountryCodes.all.size, isoSet.size)

        val pakistan = CountryCodes.all.first { it.iso == "PK" }
        val usa = CountryCodes.all.first { it.iso == "US" }
        val uk = CountryCodes.all.first { it.iso == "GB" }
        val italy = CountryCodes.all.first { it.iso == "IT" }
        val turkey = CountryCodes.all.first { it.iso == "TR" }

        assertEquals("+92", pakistan.dialCode)
        assertEquals("🇵🇰", pakistan.flag)
        assertEquals("+1", usa.dialCode)
        assertEquals("🇺🇸", usa.flag)
        assertEquals("+44", uk.dialCode)
        assertEquals("+90", turkey.dialCode)

        // All entries use valid +digits dial codes
        assertTrue(CountryCodes.all.all { it.dialCode.startsWith("+") && it.dialDigits.isNotEmpty() })

        // Search by name, ISO, and dial code (with or without +)
        assertTrue(CountryCodes.filter("pakistan").any { it.iso == "PK" })
        assertTrue(CountryCodes.filter("92").any { it.iso == "PK" })
        assertTrue(CountryCodes.filter("+966").any { it.iso == "SA" })
        assertTrue(CountryCodes.filter("tr").any { it.iso == "TR" })

        // E.164 normalization & validation
        assertEquals("+923012345678", CountryCodes.toE164(pakistan, "0301 234-5678"))
        assertEquals("+447400123456", CountryCodes.toE164(uk, "07400 123456"))
        assertEquals("+390612345678", CountryCodes.toE164(italy, "06 1234 5678"))
        assertEquals("+12015550123", CountryCodes.toE164(usa, "(201) 555-0123"))

        assertTrue(CountryCodes.isValidE164("+923012345678"))
        assertTrue(CountryCodes.isValidE164("+12015550123"))
        assertFalse(CountryCodes.isValidE164("923012345678"))
        assertFalse(CountryCodes.isValidE164("+123"))
        assertFalse(CountryCodes.isValidE164("+1234567890123456"))

        // Every UI language defines non-blank phone auth copy
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            assertTrue(s.signInWithPhone.isNotBlank())
            assertTrue(s.selectCountryTitle.isNotBlank())
            assertTrue(s.sendCodeButton.isNotBlank())
        }
    }

    @Test
    fun `phone auth error mapper distinguishes SMS region policy from disabled provider`() {
        val regionMsg = formatPhoneAuthErrorMessage(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "This operation is not allowed. [ SMS unable to be sent until this region enabled by the app developer. ]",
            countryName = "Pakistan"
        )
        assertTrue(regionMsg.contains("SMS region policy"))
        assertTrue(regionMsg.contains("Pakistan"))

        val billingMsg = formatPhoneAuthErrorMessage(
            errorCode = "ERROR_BILLING_NOT_ENABLED",
            rawMessage = "BILLING_NOT_ENABLED",
            countryName = "Pakistan"
        )
        assertTrue(billingMsg.contains("Blaze"))

        val disabledMsg = formatPhoneAuthErrorMessage(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "This operation is not allowed.",
            countryName = "United States"
        )
        assertTrue(disabledMsg.contains("Sign-in method"))
    }

    @Test
    fun `call duration formatter outputs MM SS`() {
        assertEquals("00:00", formatCallDuration(0))
        assertEquals("00:09", formatCallDuration(9))
        assertEquals("02:05", formatCallDuration(125))
    }
}

