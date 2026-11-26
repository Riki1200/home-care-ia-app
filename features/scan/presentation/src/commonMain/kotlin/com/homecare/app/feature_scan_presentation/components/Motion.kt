package com.homecare.app.feature_scan_presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Progress card that walks through what is happening, one step at a time. */
@Composable
fun WorkingCard(title: String, steps: List<String>, modifier: Modifier = Modifier) {
    var index by remember(steps) { mutableIntStateOf(0) }
    LaunchedEffect(steps) {
        while (true) {
            delay(1600)
            index = (index + 1) % steps.size
        }
    }
    Section(title = title, modifier = modifier) {
        Column(Modifier.padding(Spacing.item), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AnimatedContent(
                targetState = steps[index],
                transitionSpec = {
                    (fadeIn(tween(300)) + slideInVertically { it / 2 }) togetherWith
                        (fadeOut(tween(200)) + slideOutVertically { -it / 2 })
                },
            ) { step ->
                Text(step, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

/** Tappable examples that fill a text field. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuggestionRow(suggestions: List<String>, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { s ->
            SuggestionChip(
                onClick = { onPick(s) },
                label = { Text(s, style = MaterialTheme.typography.labelLarge) },
                shape = RoundedCornerShape(10.dp),
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
            )
        }
    }
}
