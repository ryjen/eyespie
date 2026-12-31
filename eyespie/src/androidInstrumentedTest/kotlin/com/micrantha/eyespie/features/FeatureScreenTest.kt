package com.micrantha.eyespie.features

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.micrantha.eyespie.core.GameId
import com.micrantha.eyespie.core.ThingId
import com.micrantha.eyespie.features.clueauthoring.ClueAuthoringIntent
import com.micrantha.eyespie.features.clueauthoring.ClueAuthoringReducer
import com.micrantha.eyespie.features.clueauthoring.ClueAuthoringScreen
import com.micrantha.eyespie.features.clueauthoring.ClueAuthoringState
import com.micrantha.eyespie.features.create.CreateGameIntent
import com.micrantha.eyespie.features.create.CreateGameScreen
import com.micrantha.eyespie.features.create.CreateGameState
import com.micrantha.eyespie.features.gamedetail.GameDetailContent
import com.micrantha.eyespie.features.gamedetail.GameDetailIntent
import com.micrantha.eyespie.features.gamedetail.GameDetailScreen
import com.micrantha.eyespie.features.gamedetail.GameDetailState
import com.micrantha.eyespie.features.gamedetail.GameDetailThing
import com.micrantha.eyespie.features.home.HomeContent
import com.micrantha.eyespie.features.home.HomeGame
import com.micrantha.eyespie.features.home.HomeImportPreview
import com.micrantha.eyespie.features.home.HomeThing
import com.micrantha.eyespie.features.home.HomeIntent
import com.micrantha.eyespie.features.home.HomeScreen
import com.micrantha.eyespie.features.home.HomeState
import com.micrantha.eyespie.features.onboarding.OnboardingIntent
import com.micrantha.eyespie.features.onboarding.OnboardingReducer
import com.micrantha.eyespie.features.onboarding.OnboardingScreen
import com.micrantha.eyespie.features.onboarding.OnboardingState
import com.micrantha.eyespie.features.play.PlayGameContent
import com.micrantha.eyespie.features.play.PlayGameIntent
import com.micrantha.eyespie.features.play.PlayGameScreen
import com.micrantha.eyespie.features.play.PlayGameState
import com.micrantha.eyespie.features.utility.UtilityContent
import com.micrantha.eyespie.features.utility.UtilityIntent
import com.micrantha.eyespie.features.utility.UtilityScreen
import com.micrantha.eyespie.features.utility.UtilityState
import com.micrantha.eyespie.imaging.CapturedImage
import com.micrantha.eyespie.presentation.LocalCameraCaptureSurfaceOverride
import com.micrantha.eyespie.presentation.theme.EyespieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeatureScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun home_screen_dispatches_create_intent() {
        val intents = mutableListOf<HomeIntent>()
        compose.setContent {
            EyespieTheme {
                HomeScreen(
                    state = HomeState(
                        content = HomeContent("Agent", "player-1", emptyList()),
                        loading = false,
                    ),
                    dispatch = intents::add,
                )
            }
        }

        compose.onNodeWithText("Create game").performClick()

        assertEquals(listOf(HomeIntent.CreateSelected), intents)
    }

    @Test
    fun long_library_offers_one_create_and_resumes_only_partial_progress() {
        val intents = mutableListOf<HomeIntent>()
        val found = HomeThing(ThingId("first"), "Bridge", true, null)
        val missing = HomeThing(ThingId("second"), "Pier", false, null)
        val games = listOf(
            HomeGame(GameId("empty"), "Empty", emptyList()),
            HomeGame(GameId("new"), "New", listOf(missing)),
            HomeGame(GameId("done"), "Done", listOf(found)),
            HomeGame(GameId("trip"), "Trip", listOf(found, missing)),
        ) + List(40) { HomeGame(GameId("case-$it"), "Case $it", listOf(found, missing)) }
        compose.setContent {
            EyespieTheme {
                HomeScreen(HomeState(HomeContent("Agent", "player-1", games), loading = false), intents::add)
            }
        }

        compose.onNodeWithContentDescription("Create game").assertDoesNotExist()
        compose.onNodeWithContentDescription("Profile, settings & help").assertIsDisplayed().performClick()
        compose.onNodeWithText("Continue · Trip").assertIsDisplayed().performClick()
        compose.onNodeWithText("Create game").assertIsDisplayed().performClick()
        compose.onNodeWithText("Join from file").assertIsDisplayed().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Case 39"))
        compose.onNodeWithText("Case 39").performClick()
        assertEquals(
            listOf(
                HomeIntent.UtilitySelected,
                HomeIntent.GameSelected(GameId("trip")),
                HomeIntent.CreateSelected,
                HomeIntent.ImportSelected,
                HomeIntent.GameSelected(GameId("case-39")),
            ),
            intents,
        )
    }

    @Test
    fun shared_case_plays_first_missing_clue_and_keeps_found_clue_accessible() {
        val intents = mutableListOf<GameDetailIntent>()
        val first = GameDetailThing(ThingId("first"), "Bridge", true, null)
        val second = GameDetailThing(ThingId("second"), "Pier", false, null)
        compose.setContent {
            EyespieTheme {
                GameDetailScreen(
                    GameDetailState(
                        content = GameDetailContent("Trip", listOf(first, second)),
                        loading = false,
                        separateSaveAction = true,
                    ),
                    intents::add,
                )
            }
        }
        compose.onNodeWithText("Back to field desk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back to field desk").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Add clue").assertDoesNotExist()
        compose.onNodeWithText("Share game").assertDoesNotExist()
        compose.onNodeWithText("Save game file").assertDoesNotExist()
        compose.onNodeWithText("Play clue 2").performClick()
        compose.onNodeWithText("Bridge").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back to field desk").performScrollTo().performClick()
        assertEquals(listOf(GameDetailIntent.PlaySelected(second.id), GameDetailIntent.PlaySelected(first.id), GameDetailIntent.Back), intents)
    }

    @Test
    fun completed_creator_case_keeps_transfer_tools_without_a_next_clue() {
        val intents = mutableListOf<GameDetailIntent>()
        val found = GameDetailThing(ThingId("first"), "Bridge", true, null)
        compose.setContent {
            EyespieTheme {
                GameDetailScreen(
                    GameDetailState(
                        content = GameDetailContent("Trip", listOf(found), localCreator = true),
                        loading = false,
                        separateSaveAction = true,
                    ),
                    intents::add,
                )
            }
        }
        compose.onNodeWithText("Play clue", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Share game").performScrollTo().performClick()
        compose.onNodeWithText("Save game file").performScrollTo().performClick()
        compose.onNodeWithText("CASE COMPLETE").performScrollTo().assertIsDisplayed()
        assertEquals(listOf(GameDetailIntent.ShareSelected, GameDetailIntent.SaveSelected), intents)
    }

    @Test
    fun home_import_preview_dispatches_confirm_intent() {
        val intents = mutableListOf<HomeIntent>()
        compose.setContent {
            EyespieTheme {
                HomeScreen(
                    state = HomeState(
                        content = HomeContent("Agent", "player-1", emptyList()),
                        loading = false,
                        importPreview = HomeImportPreview(
                            gameName = "Road Trip",
                            clueCount = 3,
                            creatorIdSuffix = "creator12345",
                            gameIdSuffix = "game12345678",
                        ),
                    ),
                    dispatch = intents::add,
                )
            }
        }

        compose.onNodeWithText("Add game").performScrollTo().performClick()

        assertEquals(listOf(HomeIntent.ImportConfirmed), intents)
    }

    @Test
    fun home_import_preview_dispatches_cancel_intent() {
        val intents = mutableListOf<HomeIntent>()
        compose.setContent {
            EyespieTheme {
                HomeScreen(
                    state = HomeState(
                        content = HomeContent("Agent", "player-1", emptyList()),
                        loading = false,
                        importPreview = HomeImportPreview(
                            gameName = "Road Trip",
                            clueCount = 1,
                            creatorIdSuffix = "creator12345",
                            gameIdSuffix = "game12345678",
                        ),
                    ),
                    dispatch = intents::add,
                )
            }
        }

        compose.onNodeWithText("Cancel").performScrollTo().performClick()

        assertEquals(listOf(HomeIntent.ImportPreviewCancelled), intents)
    }

    @Test
    fun onboarding_allows_camera_deferral_back_and_completion_retry() {
        val state = mutableStateOf(OnboardingState())
        val intents = mutableListOf<OnboardingIntent>()
        compose.setContent {
            EyespieTheme {
                OnboardingScreen(state.value) { intent ->
                    intents.add(intent)
                    state.value = OnboardingReducer.reduce(state.value, intent)
                }
            }
        }

        compose.onNodeWithText("Play locally").assertIsDisplayed()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Hide a clue").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Enable camera").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Optional. You can continue without camera access and enable it later.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Next").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Back").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed().assertIsEnabled().performClick()
        compose.onNodeWithText("Play locally").assertIsDisplayed()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Send your case").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Follow the clues").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Start playing").assertIsDisplayed().performClick()
        compose.onNodeWithText("Back").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(OnboardingIntent.Done, intents.last())
            state.value = OnboardingReducer.reduce(state.value, OnboardingIntent.CompletionFailed)
        }
        compose.onNodeWithText("Your choice wasn’t saved. Try again.").assertIsDisplayed()
        compose.onNodeWithText("Start playing").performClick()
        compose.runOnIdle { assertEquals(2, intents.count { it == OnboardingIntent.Done }) }
    }

    @Test
    fun onboarding_screen_dispatches_next_intent() {
        val intents = mutableListOf<OnboardingIntent>()
        compose.setContent {
            EyespieTheme {
                OnboardingScreen(
                    state = OnboardingState(),
                    dispatch = intents::add,
                )
            }
        }

        compose.onNodeWithText("Next").performClick()

        assertEquals(listOf(OnboardingIntent.Next), intents)
    }

    @Test
    fun create_screen_dispatches_back_intent_without_resolving_dependencies() {
        val intents = mutableListOf<CreateGameIntent>()
        compose.setContent {
            EyespieTheme {
                FakeCameraCaptureSurface {
                    CreateGameScreen(
                        state = CreateGameState(),
                        dispatch = intents::add,
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("Back to field desk").performClick()

        assertEquals(listOf(CreateGameIntent.Back), intents)
    }

    @Test
    fun create_screen_disables_back_navigation_while_busy() {
        compose.setContent {
            EyespieTheme {
                FakeCameraCaptureSurface {
                    CreateGameScreen(
                        state = CreateGameState(busy = true),
                        dispatch = {},
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("Back to field desk").assertIsNotEnabled()
    }

    @Test
    fun create_screen_disables_shutter_while_capture_is_pending() {
        val intents = mutableListOf<CreateGameIntent>()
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
                    CreateGameScreen(
                        state = CreateGameState(),
                        dispatch = intents::add,
                    )
                }
            }
        }

        val shutter = compose.onNodeWithContentDescription("Capture target")
        shutter.performScrollTo().performClick()
        compose.onNodeWithText("Capturing…").assertIsDisplayed()
        shutter.assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(1, captureCount)
            assertTrue(intents.isEmpty())
            finishCapture!!.invoke(CapturedImage.fromEncoded(byteArrayOf(1)))
        }
        compose.onNodeWithText("Retake target").performScrollTo().performClick()
        compose.onNodeWithText("Capturing…").assertDoesNotExist()
        compose.onNodeWithContentDescription("Capture target").assertIsEnabled().performScrollTo().performClick()
        compose.runOnIdle { assertEquals(2, captureCount) }
    }

    @Test
    fun create_screen_hides_form_until_capture_and_commits_reviewed_image() {
        val intents = mutableListOf<CreateGameIntent>()
        compose.setContent {
            EyespieTheme {
                FakeCameraCaptureSurface {
                    Box(Modifier.widthIn(max = 320.dp).heightIn(max = 480.dp)) {
                        CreateGameScreen(
                            state = CreateGameState(
                                name = "Road Trip",
                                clue = "Find the marker",
                                expectedAnswer = "Marker",
                            ),
                            dispatch = intents::add,
                        )
                    }
                }
            }
        }

        assertTrue(compose.onAllNodesWithText("Game name").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithContentDescription("Capture target").performClick()
        compose.waitForIdle()

        assertTrue(compose.onAllNodesWithText("Game name").fetchSemanticsNodes().isNotEmpty())
        assertTrue(intents.isEmpty())

        compose.onNodeWithText("Game name").performScrollTo().performClick().performImeAction()
        compose.onNodeWithText("Clue for the player").assertIsFocused().performImeAction()
        compose.onNodeWithText("Expected answer").assertIsFocused()
        compose.onNodeWithText("Create game").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Expected answer").assertIsFocused().performImeAction()
        compose.onNodeWithText("Expected answer").assertIsNotFocused()
        assertTrue(intents.isEmpty())

        compose.onNodeWithText("Create game").performScrollTo().performClick()
        assertEquals(1, intents.size)
        assertTrue(intents.single() is CreateGameIntent.TargetCaptured)
    }

    @Test
    fun game_detail_screen_dispatches_add_clue_intent() {
        val intents = mutableListOf<GameDetailIntent>()
        compose.setContent {
            EyespieTheme {
                GameDetailScreen(
                    state = GameDetailState(
                        content = GameDetailContent(
                            name = "Trip",
                            things = emptyList(),
                            localCreator = true,
                        ),
                        loading = false,
                    ),
                    dispatch = intents::add,
                )
            }
        }

        compose.onNodeWithText("Play clue", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Add clue").performScrollTo().performClick()

        assertEquals(listOf(GameDetailIntent.AddClueSelected), intents)
    }

    @Test
    fun clue_authoring_screen_dispatches_back_intent_without_capturing() {
        val intents = mutableListOf<ClueAuthoringIntent>()
        compose.setContent {
            EyespieTheme {
                FakeCameraCaptureSurface {
                    ClueAuthoringScreen(
                        state = ClueAuthoringState(),
                        dispatch = intents::add,
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("Back to game").performClick()

        assertEquals(listOf(ClueAuthoringIntent.Back), intents)
    }

    @Test
    fun clue_authoring_screen_retake_returns_to_live_camera_without_submitting() {
        val intents = mutableListOf<ClueAuthoringIntent>()
        val draft = mutableStateOf(ClueAuthoringState())
        compose.setContent {
            EyespieTheme {
                FakeCameraCaptureSurface {
                    ClueAuthoringScreen(draft.value) { intent ->
                        intents.add(intent)
                        draft.value = ClueAuthoringReducer.reduce(draft.value, intent)
                    }
                }
            }
        }

        assertTrue(compose.onAllNodesWithText("Expected answer (creator-only)").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithContentDescription("Capture clue target").performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText("Expected answer (creator-only)").fetchSemanticsNodes().isNotEmpty())

        compose.onNodeWithText("Clue").performScrollTo().performTextInput("Find the lighthouse")
        compose.onNodeWithText("Expected answer (creator-only)").performScrollTo().performTextInput("Lighthouse")
        compose.onNodeWithText("Lighthouse").assertIsFocused()
        compose.onNodeWithText("Add clue").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Lighthouse").assertIsFocused().performImeAction()
        compose.runOnIdle {
            assertTrue(intents.none { it is ClueAuthoringIntent.TargetCaptured })
            intents.clear()
        }

        compose.onNodeWithText("Retake target").performScrollTo().performClick()
        compose.waitForIdle()

        assertTrue(compose.onAllNodesWithText("Expected answer (creator-only)").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithContentDescription("Capture clue target").fetchSemanticsNodes().isNotEmpty())
        assertEquals(listOf(ClueAuthoringIntent.DismissFailure), intents)
        compose.onNodeWithContentDescription("Capture clue target").performClick()
        compose.onNodeWithText("Find the lighthouse").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Lighthouse").performScrollTo().assertIsDisplayed()
        assertEquals(listOf(ClueAuthoringIntent.DismissFailure), intents)
    }

    @Test
    fun play_screen_dispatches_back_intent_without_resolving_dependencies() {
        val intents = mutableListOf<PlayGameIntent>()
        compose.setContent {
            EyespieTheme {
                FakeCameraCaptureSurface {
                    PlayGameScreen(
                        state = PlayGameState(
                            gameId = GameId("game-1"),
                            thingId = ThingId("thing-1"),
                            content = PlayGameContent(
                                gameName = "Trip",
                                clueText = "Find it",
                                matched = false,
                                bestSimilarity = null,
                            ),
                            loading = false,
                        ),
                        dispatch = intents::add,
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("Back to game").performClick()

        assertEquals(listOf(PlayGameIntent.Back), intents)
    }

    @Test
    fun utility_screen_reopens_onboarding_after_scrolling_long_copy() {
        val intents = mutableListOf<UtilityIntent>()
        compose.setContent {
            EyespieTheme {
                UtilityScreen(
                    state = UtilityState(
                        content = UtilityContent("Agent", "player-1"),
                        loading = false,
                    ),
                    dispatch = intents::add,
                )
            }
        }

        compose.onNodeWithText("Back to field desk").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back to field desk").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Show how Eyespie works").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back to field desk").performScrollTo().performClick()

        assertEquals(listOf(UtilityIntent.OnboardingSelected, UtilityIntent.Back), intents)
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
