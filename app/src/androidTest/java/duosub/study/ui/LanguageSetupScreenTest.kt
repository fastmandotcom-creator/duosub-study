package duosub.study.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import duosub.study.ui.theme.DuoSubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LanguageSetupScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun continueReportsBothLanguages() {
        var completed: Pair<String, String>? = null
        composeRule.setContent {
            DuoSubTheme {
                LanguageSetupScreen(
                    onComplete = { native, learning -> completed = native to learning },
                    onSkip = {},
                )
            }
        }

        composeRule.onNodeWithTag("language_setup_screen").assertIsDisplayed()
        // Both lines are preselected (native Vietnamese, learning English) with no way to clear them.
        composeRule.onNodeWithTag("onboarding_continue").assertIsEnabled()

        composeRule.onNodeWithTag("native_language_picker").performClick()
        composeRule.onNodeWithTag("language_search").performTextInput("Viet")
        composeRule.onNodeWithTag("language_option_native_vi").performClick()
        composeRule.onNodeWithText("Vietnamese").assertIsDisplayed()

        composeRule.onNodeWithTag("learning_language_picker").performClick()
        composeRule.onNodeWithTag("language_search").performTextInput("Japanese")
        composeRule.onNodeWithTag("language_option_learning_ja").performClick()
        composeRule.onNodeWithText("Japanese").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_continue").assertIsEnabled().performClick()
        composeRule.runOnIdle { assertEquals("vi" to "ja", completed) }
    }

    @Test
    fun skipFinishesWithoutSelections() {
        var skipped = false
        var completed: Pair<String, String>? = null
        composeRule.setContent {
            DuoSubTheme {
                LanguageSetupScreen(
                    onComplete = { native, learning -> completed = native to learning },
                    onSkip = { skipped = true },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_skip").performClick()
        composeRule.runOnIdle {
            assertTrue(skipped)
            assertEquals(null, completed)
        }
    }

    @Test
    fun changingNativeLanguageUpdatesSelection() {
        composeRule.setContent {
            DuoSubTheme {
                LanguageSetupScreen(onComplete = { _, _ -> }, onSkip = {})
            }
        }

        composeRule.onNodeWithTag("native_language_picker").performClick()
        composeRule.onNodeWithTag("language_search").performTextInput("Engl")
        composeRule.onNodeWithTag("language_option_native_en").performClick()
        // Native line 1 is now English too; the learning line already defaults to English.
        composeRule.onAllNodesWithText("English").assertCountEquals(2)

        composeRule.onNodeWithTag("native_language_picker").performClick()
        composeRule.onNodeWithTag("language_search").performTextInput("Jap")
        composeRule.onNodeWithTag("language_option_native_ja").performClick()
        // Changing native language updates line 1 without touching the learning line.
        composeRule.onAllNodesWithText("Japanese").assertCountEquals(1)
        composeRule.onAllNodesWithText("English").assertCountEquals(1)
    }
}
