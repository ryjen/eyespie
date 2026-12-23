package com.micrantha.eyespie.features

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.micrantha.eyespie.core.GameId
import com.micrantha.eyespie.core.ThingId
import com.micrantha.eyespie.features.play.PlayGameContent
import com.micrantha.eyespie.features.play.PlayGameScreen
import com.micrantha.eyespie.features.play.PlayGameState
import com.micrantha.eyespie.imaging.CapturedImage
import com.micrantha.eyespie.presentation.LocalCameraCaptureSurfaceOverride
import com.micrantha.eyespie.presentation.theme.EyespieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayGameProgressScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun play_shutter_disables_during_native_capture_and_recovers() {
        var captureCount = 0
        var finishCapture: ((CapturedImage) -> Unit)? = null

        compose.setContent {
            EyespieTheme {
                CompositionLocalProvider(
                    LocalCameraCaptureSurfaceOverride provides { modifier, onCaptured, _, captureOverlay ->
                        finishCapture = onCaptured
                        Box(modifier = modifier) {
                            captureOverlay { captureCount++ }
                        }
                    },
                ) {
                    PlayGameScreen(
                        state = PlayGameState(
                            gameId = GameId("game-1"),
                            thingId = ThingId("thing-1"),
                            content = PlayGameContent(
                                gameName = "Trip",
                                clueText = "Find the marker",
                                matched = false,
                                bestSimilarity = null,
                            ),
                            loading = false,
                            busy = false,
                        ),
                        dispatch = {},
                    )
                }
            }
        }

        val shutter = compose.onNodeWithContentDescription("Check this object")
        shutter.assertIsEnabled().performScrollTo().performClick()
        compose.onNodeWithText("Capturing…").assertIsDisplayed()
        shutter.assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(1, captureCount)
            finishCapture!!.invoke(CapturedImage.fromEncoded(byteArrayOf(1)))
        }
        compose.onNodeWithText("Capturing…").assertDoesNotExist()
        shutter.assertIsEnabled().performScrollTo().performClick()
        compose.runOnIdle { assertEquals(2, captureCount) }
    }

    @Test
    fun play_screen_shows_progress_and_disables_capture_while_matching() {
        compose.setContent {
            EyespieTheme {
                FakeCameraCaptureSurface {
                    PlayGameScreen(
                        state = PlayGameState(
                            gameId = GameId("game-1"),
                            thingId = ThingId("thing-1"),
                            content = PlayGameContent(
                                gameName = "Trip",
                                clueText = "Find the marker",
                                matched = false,
                                bestSimilarity = null,
                            ),
                            loading = false,
                            busy = true,
                        ),
                        dispatch = {},
                    )
                }
            }
        }

        assertTrue(compose.onAllNodesWithText("Checking clue…").fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodesWithContentDescription("Checking clue progress").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithContentDescription("Checking object").assertIsNotEnabled()
    }
}

@Composable
private fun FakeCameraCaptureSurface(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalCameraCaptureSurfaceOverride provides { modifier, onCaptured, _, captureOverlay ->
            Box(modifier = modifier) {
                captureOverlay {
                    onCaptured(CapturedImage.fromEncoded(byteArrayOf(1)))
                }
            }
        },
        content = content,
    )
}
