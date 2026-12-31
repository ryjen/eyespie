package com.micrantha.eyespie.features.play

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.micrantha.eyespie.imaging.CameraAvailability
import com.micrantha.eyespie.presentation.CameraLayout
import com.micrantha.eyespie.presentation.cameraUnavailableMessage
import com.micrantha.eyespie.presentation.localGameFailureMessage
import com.micrantha.eyespie.presentation.playCameraPermissionMessage
import com.micrantha.eyespie.presentation.theme.EyespieBackButton
import com.micrantha.eyespie.presentation.theme.EyespieEyebrow
import com.micrantha.eyespie.presentation.theme.EyespiePanel
import com.micrantha.eyespie.presentation.theme.EyespiePrimaryAction
import com.micrantha.eyespie.presentation.theme.EyespieSecondaryAction
import com.micrantha.eyespie.presentation.theme.EyespieStatusBadge
import com.micrantha.eyespie.presentation.theme.EyespieTopBar
import com.micrantha.eyespie.presentation.theme.extendedColors

@Composable
fun PlayGameScreen(
    state: PlayGameState,
    dispatch: (PlayGameIntent) -> Unit,
) {
    if (state.loading && state.content == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }
        return
    }

    val content = state.content
    if (content == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            EyespieTopBar(
                onBack = { dispatch(PlayGameIntent.Back) },
                backContentDescription = "Back to game",
            )
            EyespiePanel {
                EyespieEyebrow("Field case")
                Text("Case unavailable", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("This local game or clue is no longer available on this device.")
            }
        }
        return
    }

    // A resolved clue needs no camera, including when reopened without permission.
    if (state.matched) {
        DiscoveryResult(state, content, dispatch)
        return
    }

    CameraLayout(
        onBack = { dispatch(PlayGameIntent.Back) },
        onCaptured = { dispatch(PlayGameIntent.GuessCaptured(it)) },
        onCameraError = { dispatch(PlayGameIntent.CameraFailed) },
        onAvailabilityChanged = { availability ->
            if (availability == CameraAvailability.Unavailable) {
                dispatch(PlayGameIntent.CameraFailed)
            }
        },
        busy = state.busy,
        recoveryMessage = playCameraPermissionMessage(),
        backLabel = "Back to game",
        captureButton = { capture, enabled, capturing ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledIconButton(
                    onClick = capture,
                    enabled = enabled,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surface,
                        disabledContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .size(72.dp)
                        .semantics {
                            contentDescription = if (state.busy) "Checking object" else "Check this object"
                        },
                ) {
                    if (state.busy || capturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 3.dp,
                            color = LocalContentColor.current,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .border(3.dp, LocalContentColor.current, CircleShape),
                        )
                    }
                }
                Text(
                    when {
                        state.busy -> "Checking…"
                        capturing -> "Capturing…"
                        else -> "Check this object"
                    },
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .then(if (capturing) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        state.failure?.let { failure ->
            EyespiePanel(containerColor = MaterialTheme.colorScheme.errorContainer) {
                EyespieEyebrow("Capture problem", color = MaterialTheme.colorScheme.onErrorContainer)
                Text(
                    when (failure) {
                        PlayGameFailure.CameraUnavailable -> cameraUnavailableMessage()
                        is PlayGameFailure.Game -> localGameFailureMessage(failure.failure)
                    },
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                EyespieSecondaryAction(
                    text = "Dismiss",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { dispatch(PlayGameIntent.DismissFailure) },
                )
            }
        }

        EyespiePanel(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EyespieEyebrow("Field case")
                EyespieStatusBadge("${state.matchedClues} / ${content.clueCount} found")
            }
            Text(content.gameName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Clue ${content.clueNumber} of ${content.clueCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(content.clueText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val progress = if (content.clueCount == 0) 0f else state.matchedClues.toFloat() / content.clueCount
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.secondaryContainer,
            )
        }

        if (state.busy) {
            EyespiePanel(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(30.dp)
                            .semantics { contentDescription = "Checking clue progress" },
                        strokeWidth = 3.dp,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        EyespieEyebrow("Matching", color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            "Checking clue…",
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Comparing this photo on your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        } else if (state.failure == null && state.latestOutcome?.match?.matched == false) {
            val colors = MaterialTheme.colorScheme
            EyespiePanel(
                containerColor = colors.tertiaryContainer.copy(alpha = 0.94f),
                contentColor = colors.onTertiaryContainer,
            ) {
                Text(
                    "Not quite. Try again.",
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text("Move closer or try a different angle.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DiscoveryResult(
    state: PlayGameState,
    content: PlayGameContent,
    dispatch: (PlayGameIntent) -> Unit,
) {
    val colors = extendedColors
    val complete = state.completed
    // Only accent a new match. Compose animation respects the system duration scale.
    val scale = remember(state.thingId) { Animatable(if (state.latestOutcome == null) 1f else 0.85f) }
    LaunchedEffect(scale) { scale.animateTo(1f, tween(180)) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        EyespieTopBar(
            onBack = { dispatch(PlayGameIntent.Back) },
            backContentDescription = "Back to game",
        )
        Text(content.gameName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        EyespiePanel(containerColor = colors.successContainer, contentColor = colors.onSuccessContainer) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(if (complete) 64.dp else 48.dp).graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    },
                )
                Text(
                    if (complete) "Case complete" else "Clue found",
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(content.clueText, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    "${state.matchedClues} of ${content.clueCount} found · Saved on this device",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            if (complete) {
                EyespieBackButton(
                    onClick = { dispatch(PlayGameIntent.Back) },
                    accessibilityLabel = "Back to game",
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            } else {
                EyespiePrimaryAction(
                    text = "Next clue",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { dispatch(PlayGameIntent.NextClueSelected) },
                )
            }
        }
    }
}
