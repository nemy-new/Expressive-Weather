package io.github.nemynew.expressiveweather.ui.screens

import io.github.nemynew.expressiveweather.data.AiCoreDeviceSupport
import io.github.nemynew.expressiveweather.data.AppLanguage
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAiCoreCopyTest {

    @Test
    fun unavailableSubtitle_distinguishesInstalledAiCoreWithoutThirdPartyApiInAllLanguages() {
        val model = "SM-S928Q"
        AppLanguage.entries.forEach { lang ->
            val withPkg = resolveAiCoreSettingsSubtitle(
                support = AiCoreDeviceSupport.UNAVAILABLE,
                hasAiCorePackage = true,
                deviceModel = model,
                language = lang
            )
            val withoutPkg = resolveAiCoreSettingsSubtitle(
                support = AiCoreDeviceSupport.UNAVAILABLE,
                hasAiCorePackage = false,
                deviceModel = model,
                language = lang
            )

            assertTrue("Expected device model in withPkg subtitle for $lang", withPkg.contains(model))
            assertTrue("Expected device model in withoutPkg subtitle for $lang", withoutPkg.contains(model))
            assertTrue("Expected GenAI (Gemini Nano) mention when AICore is installed for $lang", withPkg.contains("GenAI (Gemini Nano)"))
            assertNotEquals("Expected distinct subtitle when AICore package is installed for $lang", withPkg, withoutPkg)
        }
    }

    @Test
    fun unsupportedDialog_distinguishesInstalledAiCoreWithoutThirdPartyApiInAllLanguages() {
        val model = "SM-S928Q"
        AppLanguage.entries.forEach { lang ->
            val titleWithPkg = resolveAiCoreUnsupportedDialogTitle(hasAiCorePackage = true, language = lang)
            val titleWithoutPkg = resolveAiCoreUnsupportedDialogTitle(hasAiCorePackage = false, language = lang)
            assertNotEquals("Expected distinct dialog title for $lang", titleWithPkg, titleWithoutPkg)
            assertTrue("Expected GenAI (Gemini Nano) in titleWithPkg for $lang", titleWithPkg.contains("GenAI (Gemini Nano)"))

            val msgWithPkg = resolveAiCoreUnsupportedDialogMessage(
                hasAiCorePackage = true,
                deviceModel = model,
                language = lang
            )
            val msgWithoutPkg = resolveAiCoreUnsupportedDialogMessage(
                hasAiCorePackage = false,
                deviceModel = model,
                language = lang
            )
            assertNotEquals("Expected distinct dialog message for $lang", msgWithPkg, msgWithoutPkg)
            assertTrue("Expected device model in msgWithPkg for $lang", msgWithPkg.contains(model))
            assertTrue("Expected GenAI (Gemini Nano) in msgWithPkg for $lang", msgWithPkg.contains("GenAI (Gemini Nano)"))
        }
    }
}
