package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameMode
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.GameViewModel
import com.example.ui.components.ArenaCanvas
import com.example.ui.components.ArenaViewport
import com.example.ui.components.HouseholdItemIcon
import com.example.ui.components.HudPill
import com.example.ui.components.StatMiniBox
import java.util.Locale
import kotlin.math.abs

@Composable
fun ArenaScreen(
    state: GameUiState,
    viewModel: GameViewModel,
    onExitToLobby: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1920)) }

    BackHandler {
        when (state.phase) {
            GamePhase.PLAYING -> viewModel.pauseGame()
            GamePhase.PAUSED -> viewModel.resumeGame()
            else -> {
                viewModel.resetToIdle()
                onExitToLobby()
            }
        }
    }

    // 60fps simulation ticker while playing
    LaunchedEffect(state.phase) {
        if (state.phase == GamePhase.PLAYING) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val deltaSec = (frameNanos - lastNanos) / 1_000_000_000f
                        viewModel.onFrame(deltaSec)
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    // Tactile haptic feedback on kicks and window clears
    LaunchedEffect(state.hapticTrigger) {
        if (state.hapticTrigger > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(state.phase, canvasSize) {
                if (state.phase != GamePhase.PLAYING) return@pointerInput
                val vp = ArenaViewport(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                var lastX = 0f
                var lastY = 0f
                detectDragGestures(
                    onDragStart = { offset ->
                        lastX = offset.x
                        lastY = offset.y
                        viewModel.onDragStart(vp.toWorldX(offset.x), vp.toWorldY(offset.y))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        lastX = change.position.x
                        lastY = change.position.y
                        viewModel.onDragMove(vp.toWorldX(lastX), vp.toWorldY(lastY))
                    },
                    onDragEnd = {
                        viewModel.onDragEnd(vp.toWorldX(lastX), vp.toWorldY(lastY))
                    },
                    onDragCancel = {
                        viewModel.onDragCancel()
                    },
                )
            },
    ) {
        // Live Physics Canvas
        ArenaCanvas(state = state)

        // Safe-area HUD Overlay
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top HUD Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HudPill(
                        label = "Score",
                        value = "${state.score}",
                        accentColor = MaterialTheme.colorScheme.primary,
                    )
                    if (state.multiplier > 1) {
                        HudPill(
                            label = "Combo",
                            value = "${state.multiplier}x",
                            accentColor = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }

                if (state.mode == GameMode.ARCADE_RUSH) {
                    val urgent = state.timeRemainingSec <= 10f
                    HudPill(
                        label = "Time",
                        value = String.format(Locale.US, "%.1fs", state.timeRemainingSec),
                        accentColor = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(3) { idx ->
                                val filled = idx < state.strikesRemaining
                                Icon(
                                    imageVector = if (filled) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = if (filled) "Remaining life" else "Lost life",
                                    tint = if (filled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                ) {
                    IconButton(
                        onClick = { viewModel.pauseGame() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pause_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = stringResource(R.string.cd_pause_game),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Bottom Active Object Telemetry & Swipe Hint
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.objectsKicked == 0 && !state.activeBody.wasKicked && state.phase == GamePhase.PLAYING) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = stringResource(R.string.hint_swipe_to_kick),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HouseholdItemIcon(
                                itemType = state.activeBody.itemType,
                                modifier = Modifier.size(38.dp),
                            )
                            Column {
                                Text(
                                    text = state.activeBody.itemType.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.1f kg • %d pts",
                                        state.activeBody.itemType.massKg,
                                        state.activeBody.itemType.basePoints,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    if (abs(state.windX) > 0.3f) {
                        HudPill(
                            label = "Headwind",
                            value = String.format(Locale.US, "%.1f m/s", abs(state.windX)),
                            accentColor = Color(0xFF9DE6FF),
                        )
                    }
                }
            }
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = state.phase == GamePhase.PAUSED,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Game Paused",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Button(
                            onClick = { viewModel.resumeGame() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("resume_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_resume))
                        }
                        OutlinedButton(
                            onClick = { viewModel.startNewRun(state.mode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("restart_button"),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Restart")
                        }
                        OutlinedButton(
                            onClick = { viewModel.finishRunEarly() },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("end_run_button"),
                        ) {
                            Text(stringResource(R.string.btn_quit_run))
                        }
                    }
                }
            }
        }

        // Round Summary Overlay
        AnimatedVisibility(
            visible = state.phase == GamePhase.ROUND_OVER,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            RoundSummaryOverlay(
                state = state,
                onPlayAgain = { viewModel.startNewRun(state.mode) },
                onBackToLobby = {
                    viewModel.resetToIdle()
                    onExitToLobby()
                },
            )
        }
    }
}

@Composable
private fun RoundSummaryOverlay(
    state: GameUiState,
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.isNewBest) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "NEW PERSONAL BEST!",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }

                Text(
                    text = "${state.mode.displayName} Complete",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${state.score}",
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMiniBox(
                        label = "Kicked Out",
                        value = "${state.objectsKicked}",
                        modifier = Modifier.weight(1f),
                    )
                    StatMiniBox(
                        label = "Clean Swishes",
                        value = "${state.cleanSwishes}",
                        valueColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMiniBox(
                        label = "Max Combo",
                        value = "${state.maxCombo}x",
                        valueColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    StatMiniBox(
                        label = "Mid-Air Volleys",
                        value = "${state.midAirVolleys}",
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (state.newlyUnlockedBadges.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Badge Unlocked!",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            state.newlyUnlockedBadges.forEach { badge ->
                                Text(
                                    text = "${badge.title} — ${badge.description}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onPlayAgain,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("play_again_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_play_again))
                }
                OutlinedButton(
                    onClick = onBackToLobby,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("back_lobby_button"),
                ) {
                    Text(stringResource(R.string.btn_back_lobby))
                }
            }
        }
    }
}
