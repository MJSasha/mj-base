package dev.mjbase.sample

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class GalleryTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = ui.activity.getString(id)

    @Test
    fun validatesInputAndShowsAnAccessibleDialog() {
        ui.onNodeWithText(text(R.string.secondary_action)).performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.dialog_title)).assertIsDisplayed()
        ui.onNodeWithText(text(R.string.close)).performClick()
        ui.onNodeWithText(text(R.string.dialog_title)).assertDoesNotExist()
        ui.onNodeWithText(text(R.string.validate)).performScrollTo().performClick()
        ui.onNodeWithText(text(R.string.name_error)).assertExists()
        ui.onNode(hasSetTextAction()).performScrollTo().performTextInput("MJ")
        ui.onNodeWithText(text(R.string.name_error)).assertDoesNotExist()
    }

    @Test
    fun switchesSectionsAndRetainsTheSelectedCard() {
        ui.onNodeWithContentDescription(text(R.string.layout)).performClick()
        ui.onNodeWithText(text(R.string.select_card)).performClick()
        ui.onNodeWithText(text(R.string.card_selected)).assertIsDisplayed()
        ui.onNodeWithContentDescription(text(R.string.appearance)).performClick()
        ui.onNodeWithText(text(R.string.dark)).performClick()
        ui.onNode(hasText(text(R.string.dark)) and isSelected()).assertExists()
        ui.onNodeWithContentDescription(text(R.string.layout)).performClick()
        ui.onNodeWithText(text(R.string.card_selected)).assertIsDisplayed()
    }
    @Test
    fun swipeUsesTheSameDestinationAsTheAnimatedBar() {
        ui.onRoot().performTouchInput { swipeLeft(startX = width * .8f, endX = width * .2f) }
        ui.onNodeWithContentDescription(text(R.string.layout)).assertIsSelected()
        ui.onNodeWithText(text(R.string.task_pane)).assertIsDisplayed()
    }

    @Test
    fun loadingExampleAnnouncesProgressAndReplacesItWithContent() {
        ui.onNodeWithContentDescription(text(R.string.layout)).performClick()
        val progress = ui.onNodeWithContentDescription(text(R.string.loading_documents))
        progress.assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo,
            ProgressBarRangeInfo.Indeterminate,
        ))
        ui.onNodeWithText(text(R.string.show_content)).performScrollTo().performClick()
        progress.assertDoesNotExist()
        ui.onNodeWithText(text(R.string.documents_ready)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun updateScreenDownloadsCancelsAndOffersInstallation() {
        ui.onNodeWithContentDescription(text(R.string.appearance)).performClick()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_updates)).performScrollTo().performClick()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_check)).performScrollTo().performClick()
        val download = hasText(updateText(dev.mjbase.ui.R.string.mj_update_action))
        ui.waitUntil(5_000) { ui.onAllNodes(download).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(download).performScrollTo().performClick()
        ui.onNode(hasTestTag("update-download-progress") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_cancel)).performClick()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_cancelled)).assertExists()
        ui.onNode(download).performClick()
        val ready = hasText(updateText(dev.mjbase.ui.R.string.mj_update_ready))
        ui.waitUntil(8_000) { ui.onAllNodes(ready).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_later)).performClick()
        ui.onNode(ready).assertDoesNotExist()
        ui.onNode(download).assertExists()
    }

    private fun updateText(id: Int) = ui.activity.getString(id)

}
