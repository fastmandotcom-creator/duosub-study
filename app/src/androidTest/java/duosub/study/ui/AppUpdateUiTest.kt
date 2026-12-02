package duosub.study.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import duosub.study.data.AppUpdate
import duosub.study.data.UpdateChannel
import duosub.study.ui.theme.DuoSubTheme
import duosub.study.update.APP_AUTO_UPDATE_PREFERENCE
import duosub.study.update.AppUpdater
import duosub.study.update.UpdateState
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppUpdateUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("dual_sub_preferences", Context.MODE_PRIVATE)

    private val update =
        AppUpdate(
            versionName = "1.7.2",
            downloadUrl = "https://github.com/fastmandotcom-creator/duosub-study/releases/download/v1.7.2/DuoSub-Replay.apk",
            sha256 = null,
            checksumUrl = null,
            sizeBytes = 34_251_919,
            pageUrl = "https://github.com/fastmandotcom-creator/duosub-study/releases/tag/v1.7.2",
        )

    @After
    fun forget() {
        preferences.edit().remove(APP_AUTO_UPDATE_PREFERENCE).commit()
        AppUpdater.hideDialog()
    }

    @Test
    fun updateAutomaticallyIsOffUntilTurnedOn() {
        composeRule.setContent {
            DuoSubTheme {
                SubtitleSettingsDialog(
                    sourcePreference = "auto",
                    targetLanguage = "vi",
                    availableSourceLanguages = emptyList(),
                    fontScale = 1f,
                    landscapeSplitEnabled = true,
                    onSourceChange = {},
                    onTargetChange = {},
                    onFontScaleChange = {},
                    onLandscapeSplitChange = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("settings_advanced").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_section_updates").performScrollTo().performClick()
        composeRule.runOnIdle { assertFalse(preferences.getBoolean(APP_AUTO_UPDATE_PREFERENCE, false)) }
        composeRule
            .onNodeWithTag("auto_update_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.runOnIdle { assertTrue(preferences.getBoolean(APP_AUTO_UPDATE_PREFERENCE, false)) }
        saveUiEvidence("app-updates-settings")
    }

    @Test
    fun aNewerVersionOffersUpdateAndNotNow() {
        AppUpdater.showForTest(UpdateState.Available(update))
        composeRule.setContent { DuoSubTheme { AppUpdateDialogHost(channel = UpdateChannel.Official) } }
        composeRule.onNodeWithText("Version 1.7.2 is available.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("update_download").assertIsDisplayed()
        composeRule.onNodeWithTag("update_whats_new").assertIsDisplayed()
        saveUiEvidence("app-update-available")
        composeRule.onNodeWithTag("update_not_now").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag("update_message")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun aLocalBuildOnlyOpensGitHub() {
        AppUpdater.showForTest(UpdateState.Idle)
        composeRule.setContent { DuoSubTheme { AppUpdateDialogHost(channel = UpdateChannel.None) } }
        composeRule.onNodeWithTag("update_open_github").assertIsDisplayed()
        composeRule.onNodeWithTag(DIALOG_CLOSE_TAG).performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasTestTag("update_message")).fetchSemanticsNodes().isEmpty() }
    }
}
