package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CheckpointData
import com.example.model.Difficulty
import com.example.model.GameSettings
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BunkerSlate
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SignalCyan

@Composable
fun MainMenuScreen(
  settings: GameSettings,
  checkpoint: CheckpointData,
  onStartNewGame: (Difficulty) -> Unit,
  onContinueCheckpoint: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenControlsGuide: () -> Unit
) {
  var selectedDifficulty by remember(settings.difficulty) { mutableStateOf(settings.difficulty) }
  val pulseTransition = rememberInfiniteTransition(label = "beacon_pulse")
  val beaconAlpha by pulseTransition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
    label = "beacon_alpha"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(AbyssalBlack)
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_title_forest_1797578389558),
      contentDescription = "Abandoned research bunker in dark misty pine forest",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize()
    )

    // Atmospheric vignette gradient
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.horizontalGradient(
            colors = listOf(
              AbyssalBlack.copy(alpha = 0.94f),
              AbyssalBlack.copy(alpha = 0.78f),
              AbyssalBlack.copy(alpha = 0.35f)
            )
          )
        )
    )

    Row(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Left column: Title & Action Stack
      Column(
        modifier = Modifier
          .weight(1.1f)
          .fillMaxHeight()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .alpha(beaconAlpha)
              .background(EmergencyCrimson, CircleShape)
          )
          Icon(
            imageVector = Icons.Filled.Radio,
            contentDescription = null,
            tint = SignalCyan,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = stringResource(R.string.game_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = SignalCyan
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = "THE LAST SIGNAL",
          style = MaterialTheme.typography.displayLarge,
          color = MistText
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "Investigate the Sector 7 broadcast. Manage your flashlight, uncover classified files, and survive what answers in the dark.",
          style = MaterialTheme.typography.bodyMedium,
          color = MutedSteel,
          modifier = Modifier.widthIn(max = 460.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Difficulty selector
        Text(
          text = "THREAT LEVEL",
          style = MaterialTheme.typography.labelSmall,
          color = MutedSteel
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Difficulty.entries.forEach { diff ->
            FilterChip(
              selected = selectedDifficulty == diff,
              onClick = { selectedDifficulty = diff },
              label = {
                Text(
                  text = diff.label,
                  style = MaterialTheme.typography.labelSmall
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = SignalCyan.copy(alpha = 0.22f),
                selectedLabelColor = SignalCyan,
                labelColor = MutedSteel
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selectedDifficulty == diff,
                borderColor = BorderSteel,
                selectedBorderColor = SignalCyan
              ),
              modifier = Modifier
                .height(48.dp)
                .testTag("difficulty_${diff.name.lowercase()}")
            )
          }
        }
        Text(
          text = selectedDifficulty.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = SignalCyan.copy(alpha = 0.85f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Primary CTA Row
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Button(
            onClick = { onStartNewGame(selectedDifficulty) },
            colors = ButtonDefaults.buttonColors(
              containerColor = SignalCyan,
              contentColor = AbyssalBlack
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .height(50.dp)
              .testTag("new_game_button")
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.action_new_expedition),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold
            )
          }

          if (checkpoint.hasSave) {
            OutlinedButton(
              onClick = onContinueCheckpoint,
              border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.7f)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .height(50.dp)
                .testTag("continue_checkpoint_button")
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "CONTINUE (${checkpoint.zoneName.uppercase()})",
                style = MaterialTheme.typography.labelLarge,
                color = MistText
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.width(20.dp))

      // Right column: Quick Menu Panel
      Surface(
        color = BunkerSlate.copy(alpha = 0.82f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderSteel.copy(alpha = 0.7f)),
        modifier = Modifier.widthIn(min = 220.dp, max = 270.dp)
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = "FIELD BRIEFING",
            style = MaterialTheme.typography.labelSmall,
            color = SignalCyan
          )
          Text(
            text = "• Dual-stick 3D touch controls\n• Crouch through low vents\n• Watch battery & sound levels\n• Unlock 2 distinct endings",
            style = MaterialTheme.typography.bodyMedium,
            color = MistText.copy(alpha = 0.88f)
          )

          Spacer(modifier = Modifier.height(4.dp))

          OutlinedButton(
            onClick = onOpenSettings,
            border = BorderStroke(1.dp, BorderSteel),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("menu_settings_button")
          ) {
            Icon(Icons.Filled.Settings, contentDescription = null, tint = MistText, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_settings), style = MaterialTheme.typography.labelLarge, color = MistText)
          }

          OutlinedButton(
            onClick = onOpenControlsGuide,
            border = BorderStroke(1.dp, BorderSteel),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("menu_controls_guide_button")
          ) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = MistText, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("CONTROLS", style = MaterialTheme.typography.labelLarge, color = MistText)
          }
        }
      }
    }
  }
}
