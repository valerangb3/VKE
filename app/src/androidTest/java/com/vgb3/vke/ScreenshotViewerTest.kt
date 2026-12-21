package com.vgb3.vke

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vgb3.vke.domain.model.AppDetails
import com.vgb3.vke.presentation.details.DetailsScreen
import com.vgb3.vke.presentation.details.DetailsUiState
import com.vgb3.vke.ui.theme.VKETheme
import java.io.File
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotViewerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var screenshots: List<String>
    private var cardBackClicks = 0

    @Before
    fun prepareLocalImages() {
        screenshots = listOf(
            createImage("portrait", 480, 960, Color.RED),
            createImage("square", 600, 600, Color.GREEN),
            createImage("landscape", 960, 480, Color.BLUE),
        )
    }

    @Test
    fun selectedThumbnailOpensExactImageAndNavigationStopsAtEnds() {
        showCard(screenshots)
        openThumbnail(2)
        assertCounter(2, 3)
        assertImage(2, 3, Color.GREEN, 600, 600)
        previous().assertIsEnabled()
        next().assertIsEnabled()
        saveScreenshot("multiple-middle")

        previous().performClick()
        assertCounter(1, 3)
        assertImage(1, 3, Color.RED, 480, 960)
        previous().assertIsNotEnabled()
        saveScreenshot("portrait-first")

        next().performClick()
        next().performClick()
        assertCounter(3, 3)
        assertImage(3, 3, Color.BLUE, 960, 480)
        next().assertIsNotEnabled()
        previous().assertIsEnabled()
        saveScreenshot("landscape-last")
    }

    @Test
    fun singleScreenshotDisablesBothDirectionsAndCloseKeepsCard() {
        showCard(screenshots.take(1))
        openThumbnail(1)
        assertCounter(1, 1)
        assertImage(1, 1, Color.RED, 480, 960)
        previous().assertIsNotEnabled()
        next().assertIsNotEnabled()
        saveScreenshot("single")

        close().performClick()
        assertViewerClosed()
        composeRule.onNodeWithText("Тестовая карточка").assertIsDisplayed()
        assertEquals(0, cardBackClicks)
    }

    @Test
    fun systemBackClosesOnlyViewer() {
        showCard(screenshots)
        openThumbnail(2)
        assertCounter(2, 3)

        pressBack()

        assertViewerClosed()
        assertEquals(0, cardBackClicks)
        // Миниатюра осталась на том же месте прокрученной карточки и доступна снова.
        composeRule.onNodeWithContentDescription(context.getString(R.string.screenshot_open, 2))
            .assertIsDisplayed().performClick()
        assertCounter(2, 3)
    }

    @Test
    fun emptyScreenshotsHideGallery() {
        showCard(emptyList())
        composeRule.onNodeWithText(context.getString(R.string.app_details_screenshots))
            .assertDoesNotExist()
        composeRule.onNodeWithContentDescription(context.getString(R.string.screenshot_open, 1))
            .assertDoesNotExist()
        assertViewerClosed()
        saveScreenshot("no-screenshots")
    }

    @Test
    fun errorAllowsNavigationToWorkingImageAndClose() {
        val missing = File(context.cacheDir, "screenshot-viewer-missing.png")
        missing.delete()
        showCard(listOf(missing.absolutePath, screenshots[1]))
        openThumbnail(1)
        waitForError()
        assertCounter(1, 2)
        previous().assertIsNotEnabled()
        next().assertIsEnabled()
        close().assertIsEnabled()
        saveScreenshot("load-error")

        next().performClick()
        assertCounter(2, 2)
        assertImage(2, 2, Color.GREEN, 600, 600)
        composeRule.onNodeWithText(context.getString(R.string.screenshot_load_error))
            .assertDoesNotExist()

        previous().performClick()
        waitForError()
        close().performClick()
        assertViewerClosed()
        assertEquals(0, cardBackClicks)
    }

    @Test
    fun selectedIndexSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            VKETheme {
                DetailsScreen(
                    state = DetailsUiState.Content(details(screenshots), emptyList()),
                    onBackClick = { cardBackClicks++ },
                )
            }
        }
        openThumbnail(2)
        next().performClick()
        assertCounter(3, 3)

        restoration.emulateSavedInstanceStateRestore()

        assertCounter(3, 3)
        assertImage(3, 3, Color.BLUE, 960, 480)
        next().assertIsNotEnabled()
        close().performClick()
        assertViewerClosed()
    }

    @Test
    fun duplicateUrlsKeepClickedIndex() {
        showCard(List(3) { screenshots[0] })
        openThumbnail(2)
        assertCounter(2, 3)
        previous().assertIsEnabled()
        next().assertIsEnabled()
        assertImage(2, 3, Color.RED, 480, 960)
    }

    @Test
    fun changingScreenshotsOrCardClosesOldSelection() {
        var card by mutableStateOf(details(screenshots))
        composeRule.setContent {
            VKETheme {
                DetailsScreen(
                    state = DetailsUiState.Content(card, emptyList()),
                    onBackClick = {},
                )
            }
        }
        openThumbnail(2)
        composeRule.runOnIdle { card = card.copy(screenshotItems = screenshots.take(1)) }
        assertViewerClosed()
        openThumbnail(1)
        assertCounter(1, 1)

        composeRule.runOnIdle { card = card.copy(id = "other-app", name = "Другая карточка") }
        assertViewerClosed()
        composeRule.onNodeWithText("Другая карточка").assertIsDisplayed()
    }

    private fun showCard(urls: List<String>) {
        composeRule.setContent {
            VKETheme {
                DetailsScreen(
                    state = DetailsUiState.Content(details(urls), emptyList()),
                    onBackClick = { cardBackClicks++ },
                )
            }
        }
    }

    private fun openThumbnail(number: Int) {
        composeRule.onNodeWithContentDescription(context.getString(R.string.screenshot_open, number))
            .performScrollTo().performClick()
    }

    private fun assertCounter(number: Int, count: Int) {
        composeRule.onNodeWithText(context.getString(R.string.screenshot_counter, number, count))
            .assertIsDisplayed()
    }

    private fun assertViewerClosed() {
        composeRule.onNodeWithText(context.getString(R.string.screenshot_close)).assertDoesNotExist()
    }

    private fun previous() = composeRule.onNodeWithText(context.getString(R.string.screenshot_previous))
    private fun next() = composeRule.onNodeWithText(context.getString(R.string.screenshot_next))
    private fun close() = composeRule.onNodeWithText(context.getString(R.string.screenshot_close))

    private fun waitForError() {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText(context.getString(R.string.screenshot_load_error))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(context.getString(R.string.screenshot_load_error)).assertIsDisplayed()
    }

    private fun assertImage(number: Int, count: Int, color: Int, width: Int, height: Int) {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithContentDescription(context.getString(R.string.screenshot_loading))
                .fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText(context.getString(R.string.screenshot_load_error)).assertDoesNotExist()
        val image = composeRule.onNodeWithContentDescription(
            context.getString(R.string.screenshot_image, number, count)
        ).assertIsDisplayed().captureToImage()
        val pixels = image.toPixelMap()
        val scale = min(image.width.toFloat() / width, image.height.toFloat() / height)
        val renderedWidth = width * scale
        val renderedHeight = height * scale
        val top = (image.height - renderedHeight) / 2
        assertEquals(color, pixels[image.width / 2, image.height / 2].toArgb())
        // Цветные полосы у краёв PNG доказывают, что Fit сохранил весь снимок.
        assertEquals(Color.YELLOW, pixels[image.width / 2, (top + renderedHeight * 0.05f).toInt()].toArgb())
        assertEquals(Color.CYAN, pixels[image.width / 2, (top + renderedHeight * 0.95f).toInt()].toArgb())
        if (renderedWidth < image.width - 4) {
            assertEquals(Color.BLACK, pixels[0, image.height / 2].toArgb())
        }
        if (renderedHeight < image.height - 4) {
            assertEquals(Color.BLACK, pixels[image.width / 2, 0].toArgb())
        }
    }

    private fun createImage(name: String, width: Int, height: Int, color: Int): String {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(color)
        val paint = Paint().apply { this.color = Color.YELLOW }
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.1f, paint)
        paint.color = Color.CYAN
        canvas.drawRect(0f, height * 0.9f, width.toFloat(), height.toFloat(), paint)
        val file = File(context.cacheDir, "screenshot-viewer-$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file.absolutePath
    }

    private fun saveScreenshot(name: String) {
        composeRule.waitForIdle()
        val bitmap = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        val directory = File(context.getExternalFilesDir(null), "screenshot-viewer").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    private fun details(urls: List<String>) = AppDetails(
        id = "screenshot-viewer-test",
        name = "Тестовая карточка",
        developer = "VK Education",
        category = "Образование",
        age = 3,
        appSize = 8.2,
        screenshotItems = urls,
        description = "Карточка для проверки просмотра снимков без сети.",
        iconApp = "",
    )
}
