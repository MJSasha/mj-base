package dev.mjbase.sample

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertNotEquals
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
    fun screenTracksFingerAndReturnsWhenGestureIsCancelled() {
        val title = ui.onNodeWithText(text(R.string.components))
        val initialLeft = title.getUnclippedBoundsInRoot().left
        ui.onRoot().performTouchInput {
            down(Offset(width * .8f, height * .35f))
            moveTo(Offset(width * .55f, height * .35f))
        }
        check(title.getUnclippedBoundsInRoot().left < initialLeft)
        ui.onNodeWithContentDescription(text(R.string.components)).assertIsSelected()
        ui.onRoot().performTouchInput { cancel() }
        check(title.getUnclippedBoundsInRoot().left == initialLeft)
        ui.onNodeWithContentDescription(text(R.string.components)).assertIsSelected()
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

    fun changesSwitchStateImmediatelyAndAnimatesTheTrackColor() {
        ui.onNodeWithContentDescription(text(R.string.appearance)).performClick()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_updates)).performScrollTo().performClick()
        val automatic = ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_automatic))
        automatic.performScrollTo().assertIsOff()
        fun trackColor() = automatic.captureToImage().toPixelMap().let { pixels ->
            val x = with(ui.density) { 42.dp.roundToPx() }
            val y = with(ui.density) { 13.dp.roundToPx() }
            pixels[pixels.width - x, pixels.height / 2 - y]
        }
        val unchecked = trackColor()
        ui.mainClock.autoAdvance = false
        try {
            automatic.performClick()
            ui.mainClock.advanceTimeBy(64)
            automatic.assertIsOn()
            val inMotion = trackColor()
            ui.mainClock.advanceTimeBy(200)
            val checked = trackColor()
            assertNotEquals(unchecked, inMotion)
            assertNotEquals(checked, inMotion)
        } finally {
            ui.mainClock.autoAdvance = true
        }
    }

    @Test
    fun updateScreenDownloadsCancelsAndOffersInstallationInline() {
        ui.onNodeWithContentDescription(text(R.string.appearance)).performClick()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_updates)).performScrollTo().performClick()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_check)).performScrollTo().performClick()
        val download = hasText(updateText(dev.mjbase.ui.R.string.mj_update_action))
        ui.waitUntil(5_000) { ui.onAllNodes(download).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(download).performScrollTo().performClick()
        val progress = ui.onNodeWithTag("update-download-progress")
        progress.performScrollTo().assertIsDisplayed()
        ui.onAllNodes(isDialog()).assertCountEquals(0)
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_cancel)).performScrollTo().performClick()
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_update_cancelled)).assertExists()
        ui.onNode(download).performScrollTo().performClick()
        progress.assertExists()
        ui.onNodeWithText(text(R.string.back_to_settings)).performScrollTo().performClick()
        progress.assertDoesNotExist()
        ui.onAllNodes(isDialog()).assertCountEquals(0)
        ui.onNodeWithText(updateText(dev.mjbase.ui.R.string.mj_updates)).performScrollTo().performClick()
        val ready = hasText(updateText(dev.mjbase.ui.R.string.mj_update_install))
        ui.waitUntil(15_000) { ui.onAllNodes(ready).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(ready).performScrollTo().assertIsDisplayed()
        progress.assertDoesNotExist()
        ui.onAllNodes(isDialog()).assertCountEquals(0)
    }

    private fun updateText(id: Int) = ui.activity.getString(id)

}
