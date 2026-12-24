package com.micrantha.eyespie.features.gamedetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.micrantha.eyespie.presentation.ThumbnailOrAvatar
import com.micrantha.eyespie.presentation.localGameFailureMessage
import com.micrantha.eyespie.presentation.theme.EyespieEyebrow
import com.micrantha.eyespie.presentation.theme.EyespieHeader
import com.micrantha.eyespie.presentation.theme.EyespiePanel
import com.micrantha.eyespie.presentation.theme.EyespiePrimaryAction
import com.micrantha.eyespie.presentation.theme.EyespieSecondaryAction
import com.micrantha.eyespie.presentation.theme.EyespieSectionHeader
import com.micrantha.eyespie.presentation.theme.EyespieStatusBadge
import com.micrantha.eyespie.presentation.theme.EyespieTopBar
import com.micrantha.eyespie.presentation.theme.extendedColors

@Composable
fun GameDetailScreen(
    state: GameDetailState,
    dispatch: (GameDetailIntent) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        EyespieTopBar(
            onBack = { dispatch(GameDetailIntent.Back) },
            backContentDescription = "Back to field desk",
        )

        state.failure?.let { failure ->
            MessageCard(
                message = localGameFailureMessage(failure),
                onDismiss = { dispatch(GameDetailIntent.DismissFailure) },
            )
        }

        if (state.loading && state.content == null) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            return@Column
        }

        val content = state.content ?: return@Column
        val found = content.things.count { it.matched }
        val total = content.things.size

        EyespieHeader(
            eyebrow = if (content.localCreator) "Your field case" else "Shared field case",
            title = content.name,
            subtitle = when (total) {
                0 -> "No playable clues yet"
                1 -> if (found == 1) "Clue found" else "1 clue to find"
                else -> "$found of $total clues found"
            },
        )
        if (total > 0) {
            LinearProgressIndicator(
                progress = { found.toFloat() / total },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.secondaryContainer,
            )
        }

        val next = content.things.indexOfFirst { !it.matched }
        if (next >= 0) {
            val clue = content.things[next]
            EyespiePrimaryAction(
                text = "Play clue ${next + 1}",
                modifier = Modifier.fillMaxWidth(),
                onClick = { dispatch(GameDetailIntent.PlaySelected(clue.id)) },
            )
        }

        if (content.localCreator) {
            val transferInProgress = state.shareInProgress || state.saveInProgress
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EyespieSecondaryAction(
                    text = "Add clue",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { dispatch(GameDetailIntent.AddClueSelected) },
                )
                EyespieSecondaryAction(
                    text = if (state.shareInProgress) "Preparing…" else "Share game",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !transferInProgress,
                    onClick = { dispatch(GameDetailIntent.ShareSelected) },
                )
            }
            if (state.separateSaveAction) {
                EyespieSecondaryAction(
                    text = if (state.saveInProgress) "Preparing file…" else "Save game file",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !transferInProgress,
                    onClick = { dispatch(GameDetailIntent.SaveSelected) },
                )
            }
            Text(
                if (state.separateSaveAction) "Share or save a signed .eyespie file." else "Share a signed .eyespie file.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        EyespieSectionHeader(
            title = if (total > 0 && next < 0) "Case complete" else "Clues",
            supportingText = if (total == 0) null else "Choose any clue to play or revisit.",
        )

        if (content.things.isEmpty()) {
            EyespiePanel {
                Text(
                    if (content.localCreator) "This case does not have a playable clue yet." else "This shared case has no playable clues.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else {
            content.things.forEachIndexed { index, thing ->
                ClueCard(
                    index = index,
                    thing = thing,
                    onPlay = { dispatch(GameDetailIntent.PlaySelected(thing.id)) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ClueCard(
    index: Int,
    thing: GameDetailThing,
    onPlay: () -> Unit,
) {
    val colors = extendedColors
    Card(
        onClick = onPlay,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.size(58.dp),
            ) {
                ThumbnailOrAvatar(
                    thumbnail = thing.thumbnail,
                    modifier = Modifier.fillMaxSize(),
                    avatar = { Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(28.dp)) },
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EyespieEyebrow("Clue ${index + 1}")
                    EyespieStatusBadge(
                        text = if (thing.matched) "Found" else "To find",
                        containerColor = if (thing.matched) colors.successContainer else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (thing.matched) colors.onSuccessContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Text(thing.clueText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                thing.bestSimilarity?.let { similarity ->
                    Text(
                        "Best match ${formatSimilarity(similarity)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageCard(
    message: String,
    onDismiss: () -> Unit,
) {
    EyespiePanel(containerColor = MaterialTheme.colorScheme.errorContainer) {
        EyespieEyebrow("Case unavailable", color = MaterialTheme.colorScheme.onErrorContainer)
        Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
        EyespieSecondaryAction(
            text = "Dismiss",
            modifier = Modifier.fillMaxWidth(),
            onClick = onDismiss,
        )
    }
}

private fun formatSimilarity(value: Double): String {
    val percentageTenths = (value * 1000.0).toInt()
    return "${percentageTenths / 10.0}%"
}
