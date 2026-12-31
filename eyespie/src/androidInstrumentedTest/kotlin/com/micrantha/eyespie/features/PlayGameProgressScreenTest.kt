package com.micrantha.eyespie.features

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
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
import com.micrantha.eyespie.clue.ClueAuthoringResult
import com.micrantha.eyespie.clue.ClueAuthority
import com.micrantha.eyespie.core.GameId
import com.micrantha.eyespie.core.MatchResult
import com.micrantha.eyespie.core.PlayerId
import com.micrantha.eyespie.core.ThingProgress
import com.micrantha.eyespie.core.ThingId
import com.micrantha.eyespie.features.play.PlayGameContent
import com.micrantha.eyespie.features.play.PlayGameIntent
import com.micrantha.eyespie.features.play.PlayGameScreen
import com.micrantha.eyespie.features.play.PlayGameState
import com.micrantha.eyespie.game.GuessOutcome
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
    fun mismatch_keeps_camera_and_resolved_clues_release_it_until_next_search() {
        val game = GameId("game-1")
        val first = ThingId("first")
        val next = ThingId("next")
        val content = PlayGameContent(
            gameName = "Trip", clueText = "Find it", matched = false, bestSimilarity = null,
            clueCount = 2, nextThingId = next,
        )
        val search = PlayGameState(gameId = game, thingId = first, content = content, loading = false)
        val clue = when (val result = ClueAuthority.manual("Find it", "it")) {
            is ClueAuthoringResult.Accepted -> result.authority.playable()
            is ClueAuthoringResult.Rejected -> error("Invalid test clue")
        }
        val miss = GuessOutcome(
            gameId = game, thingId = first, clue = clue,
            match = MatchResult(similarity = 0.2, matched = false),
            progress = ThingProgress(
                gameId = game, thingId = first, playerId = PlayerId("player-1"),
                matched = false, bestSimilarity = 0.2,
            ),
        )
        val state = mutableStateOf(search.copy(busy = true))
        val intents = mutableListOf<PlayGameIntent>()
        var starts = 0
        var stops = 0
        compose.setContent {
            EyespieTheme {
                CompositionLocalProvider(
                    LocalCameraCaptureSurfaceOverride provides { modifier, _, _, overlay ->
                        DisposableEffect(Unit) {
                            starts++
                            onDispose { stops++ }
                        }
                        Box(modifier) { overlay {} }
                    },
                ) {
                    PlayGameScreen(state.value, intents::add)
                }
            }
        }

        compose.runOnIdle { state.value = search.copy(latestOutcome = miss) }
        compose.onNodeWithText("Not quite. Try again.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Check this object").assertIsEnabled()
        compose.runOnIdle {
            assertEquals(1, starts)
            assertEquals(0, stops)
            state.value = search.copy(
                latestOutcome = miss.copy(
                    match = MatchResult(similarity = 0.95, matched = true),
                    progress = miss.progress.copy(matched = true, bestSimilarity = 0.95),
                ),
            )
        }
        compose.onNodeWithText("Clue found").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Next clue").performScrollTo().performClick()
        val second = content.copy(clueNumber = 2, matchedClueCount = 1, nextThingId = null)
        compose.runOnIdle {
            assertEquals(1, stops)
            state.value = search.copy(thingId = next, content = second)
        }
        compose.onNodeWithContentDescription("Check this object").assertIsEnabled()
        compose.runOnIdle {
            assertEquals(2, starts)
            state.value = search.copy(thingId = next, content = second.copy(matched = true, matchedClueCount = 2))
        }
        compose.onNodeWithText("Case complete").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Back to game").assertDoesNotExist()
        val backButtons = compose.onAllNodesWithContentDescription("Back to game")
        assertEquals(2, backButtons.fetchSemanticsNodes().size)
        backButtons[1].performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(2, stops)
            assertEquals(listOf<PlayGameIntent>(PlayGameIntent.NextClueSelected, PlayGameIntent.Back), intents)
        }
    }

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
