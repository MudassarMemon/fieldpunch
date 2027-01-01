package com.fieldpunch.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.data.AppSettings
import com.fieldpunch.app.ui.screens.BUNDLED_FONT_LICENSES
import com.fieldpunch.app.ui.screens.SettingsScreen
import com.fieldpunch.app.ui.screens.loadAssetText
import com.fieldpunch.app.ui.screens.loadPrivacyPolicyText
import com.fieldpunch.app.ui.theme.FieldPunchTheme
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class PrivacyPolicyAndLicensesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `PRIVACY_md and all three bundled OFL font licenses load cleanly from assets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val privacyText = loadPrivacyPolicyText(context)
        assertTrue("Policy should mention FieldPunch", privacyText.contains("FieldPunch"))
        assertTrue("Policy should mention developer Mudassar Memon", privacyText.contains("Mudassar Memon"))
        assertTrue("Policy should state no data collection", privacyText.contains("No data collection"))
        assertTrue("Policy should state no internet permission", privacyText.contains("No internet permission"))

        assertEqualsCount(3, BUNDLED_FONT_LICENSES.size)
        for (license in BUNDLED_FONT_LICENSES) {
            val content = loadAssetText(context, license.assetPath)
            assertNotNull("Missing bundled license asset ${license.assetPath}", content)
            assertTrue(
                "License ${license.assetPath} should contain SIL OPEN FONT LICENSE Version 1.1",
                content!!.contains("SIL OPEN FONT LICENSE Version 1.1"),
            )
        }
    }

    @Test
    fun `SettingsScreen displays uninstall warning, offline privacy policy viewer with Open online button, and font licenses`() {
        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                SettingsScreen(
                    settings = AppSettings(),
                    onBack = {},
                    onImportLogo = { null },
                    onSaveSettings = { _, _, _, _ -> },
                )
            }
        }

        // Scroll to Data & Privacy section and verify uninstall warning
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("uninstall_warning_card"))
        composeRule.onNodeWithText("Uninstalling deletes all your data").assertIsDisplayed()

        // Open Privacy Policy viewer
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("privacy_policy_button"))
        composeRule.onNodeWithTag("privacy_policy_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("privacy_policy_text").assertIsDisplayed()
        composeRule.onNodeWithTag("privacy_open_online_button").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        // Open Open-source licenses dialog
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("open_source_licenses_button"))
        composeRule.onNodeWithTag("open_source_licenses_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Patrick Hand").assertIsDisplayed()
        composeRule.onNodeWithText("Plus Jakarta Sans").assertIsDisplayed()
        composeRule.onNodeWithText("JetBrains Mono").assertIsDisplayed()

        // Open Plus Jakarta Sans license text offline
        composeRule.onNodeWithTag("license_row_plus_jakarta_sans").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("license_detail_text").assertIsDisplayed()
    }

    private fun assertEqualsCount(expected: Int, actual: Int) {
        org.junit.Assert.assertEquals(expected, actual)
    }
}
