package com.micrantha.eyespie.features.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.micrantha.eyespie.presentation.theme.BrandScene
import com.micrantha.eyespie.presentation.theme.EyespieBackButton
import com.micrantha.eyespie.presentation.theme.EyespieEyebrow
import com.micrantha.eyespie.presentation.theme.EyespieLogo
import com.micrantha.eyespie.presentation.theme.EyespiePanel
import com.micrantha.eyespie.presentation.theme.EyespiePrimaryAction
import com.micrantha.eyespie.presentation.theme.EyespieStatusBadge
import com.micrantha.eyespie.presentation.theme.OnboardingIllustration

private fun OnboardingPage.toScene(): BrandScene = when (this) {
    OnboardingPage.Local -> BrandScene.Local
    OnboardingPage.Create -> BrandScene.Create
    OnboardingPage.Share -> BrandScene.Share
    OnboardingPage.Join -> BrandScene.Join
}

@Composable
fun OnboardingScreen(
    state: OnboardingState,
    dispatch: (OnboardingIntent) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.page == OnboardingPage.Local) {
                EyespieLogo(size = 40.dp)
            } else {
                EyespieBackButton(
                    enabled = !state.completing,
                    onClick = { dispatch(OnboardingIntent.Previous) },
                )
            }
            EyespieStatusBadge("${state.page.ordinal + 1} / ${OnboardingPage.entries.size}")
            TextButton(
                enabled = !state.completing,
                onClick = { dispatch(OnboardingIntent.Skip) },
            ) {
                Text(if (state.completing) "Saving…" else "Skip")
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(key(state.page, state.completionFailed) { rememberScrollState() }),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            if (state.completionFailed) {
                EyespiePanel(containerColor = MaterialTheme.colorScheme.errorContainer) {
                    EyespieEyebrow("Could not save", color = MaterialTheme.colorScheme.onErrorContainer)
                    Text(
                        "Your choice wasn’t saved. Try again.",
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            OnboardingIllustration(scene = state.page.toScene(), height = 150.dp)

            val eyebrow: String
            val title: String
            val body: String
            when (state.page) {
                OnboardingPage.Local -> {
                    eyebrow = "Discover"
                    title = "Play locally"
                    body = "Turn a walk into a spy game. Your cases and progress stay on this device. No account needed."
                }
                OnboardingPage.Create -> {
                    eyebrow = "Hide"
                    title = "Hide a clue"
                    body = "Photograph a landmark, then write a hint that leads another player to it."
                }
                OnboardingPage.Share -> {
                    eyebrow = "Share"
                    title = "Send your case"
                    body = "Share the .eyespie file with a friend. Anyone with the file can read the clues."
                }
                OnboardingPage.Join -> {
                    eyebrow = "Find"
                    title = "Follow the clues"
                    body = "Open a shared .eyespie file and review the case. Add it, then use your camera to match each clue."
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EyespieEyebrow(eyebrow)
                Text(
                    title,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    body,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.page == OnboardingPage.Create) {
                EyespiePanel {
                    EyespieEyebrow("CAMERA ACCESS")
                    Text("Use your camera to hide and find clues. Photos are processed on this device.")
                    OnboardingCameraPermission()
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EyespiePrimaryAction(
                text = when {
                    state.page != OnboardingPage.Join -> "Next"
                    state.completing -> "Saving…"
                    else -> "Start playing"
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.completing,
                onClick = {
                    if (state.page == OnboardingPage.Join) {
                        dispatch(OnboardingIntent.Done)
                    } else {
                        dispatch(OnboardingIntent.Next)
                    }
                },
            )
        }
    }
}
